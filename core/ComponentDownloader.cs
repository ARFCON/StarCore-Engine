using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.IO;
using System.Net;
using System.Text;
using System.Threading.Tasks;
using GalaxyKernelCore.Baking;

namespace GalaxyKernelCore
{
    internal sealed class DownloadRequest
    {
        public string Url;
        public string Sha256;
        public long Size;
        public string AssetName;
        public string[] Candidates = null;
    }

    internal sealed class DownloadResult
    {
        public readonly string Source;
        public readonly bool Ok;
        public readonly string Note;
        public readonly string CachePath;

        public DownloadResult(string source, bool ok, string note) : this(source, ok, note, null) { }

        public DownloadResult(string source, bool ok, string note, string cachePath)
        {
            Source = source;
            Ok = ok;
            Note = note;
            CachePath = cachePath;
        }
    }

    /// <summary>
    /// Optional-component downloader. Mirrors are probed in parallel with short bounded samples,
    /// slow sources are filtered, large files use up to 16 Range segments with per-segment retry/source
    /// switching, and any segmented failure falls back to the verified single-connection path.
    /// </summary>
    internal static partial class ComponentDownloader
    {
        internal sealed class ProbeResult
        {
            public string Url;
            public double Speed;
            public bool Healthy;
        }

        private const int ProbeBytes = 262144;
        private const int ProbeTimeoutMs = 3000;
        private const int ProbeReadWindowMs = 2200;
        private const int ProbeMinBytes = 4096;
        private const int ProbeWaitMs = 5000;
        private const int PreflightTimeoutMs = 8000;
        private const int SingleTimeoutMs = 30000;
        private const int SingleReadTimeoutMs = 60000;
        private const int SegmentThresholdBytes = 2097152;
        private const int SegmentAttempts = 4;
        private const int SegmentTimeoutMs = 30000;

        public static string CacheDirectory { get { return DownloadCache.Root; } }

        public static void ClearCache() { DownloadCache.ClearAll(); }

        public static DownloadResult DownloadFast(string url, string destination, Action<string, int> report)
        {
            DownloadRequest request = new DownloadRequest();
            request.Url = url;
            return DownloadFast(request, destination, report, null);
        }

        public static DownloadResult DownloadFast(DownloadRequest request, string destination,
                Action<string, int> report, Func<bool> isCancelled)
        {
            if (request == null) throw new ArgumentNullException("request");
            if (string.IsNullOrEmpty(request.Url)) throw new ArgumentException("url");
            if (string.IsNullOrEmpty(destination)) throw new ArgumentException("destination");
            if (report == null) report = delegate(string text, int percent) { };
            Stopwatch overall = Stopwatch.StartNew();
            string expectedSha = DownloadCache.NormalizeSha(request.Sha256);
            string label = string.IsNullOrEmpty(request.AssetName) ? FileNameFromUrl(request.Url) : request.AssetName;
            long expectedSize = request.Size > 0 ? request.Size : 0L;
            string key = DownloadCache.KeyFor(request.Url, expectedSha);
            CheckCancel(isCancelled);
            Directory.CreateDirectory(DownloadCache.DirectoryFor(key));
            DownloadCache.Prune(DownloadCache.DefaultMaxBytes, key);
            DownloadResult cached = TryCachedDownload(key, expectedSha, expectedSize, destination, label, report);
            if (cached != null) return cached;
            string[] candidates = ResolveCandidates(request);
            report("开始下载: " + label + (expectedSize > 0 ? ("（" + FormatBytes(expectedSize) + "）") : ""), 5);
            List<ProbeResult> probed = ProbeAll(candidates, isCancelled);
            int healthy = MarkHealthy(probed);
            report("并行测速: " + FormatProbeSummary(probed) + "；采用 " + Math.Max(1, healthy) + " 个可用源", 8);
            List<string> sourceOrder = BuildSourceOrder(probed, request.Url);
            long remoteTotal = FindRemoteTotal(probed, request.Url, isCancelled);
            CheckCancel(isCancelled);
            bool canSegment = remoteTotal > 0 && (expectedSize <= 0 || remoteTotal == expectedSize);
            if (remoteTotal > 0 && expectedSize > 0 && remoteTotal != expectedSize)
            {
                report("源文件大小与元数据不一致（" + FormatBytes(remoteTotal) + "/" + FormatBytes(expectedSize)
                        + "），回退单连接校验下载", 8);
            }
            if (!canSegment && remoteTotal <= 0) report("源不支持分段或测速全部失败，回退单连接", 8);
            long expectedTotal = canSegment ? remoteTotal : expectedSize;
            if (expectedTotal <= 0) expectedTotal = remoteTotal > 0 ? remoteTotal : 0L;
            if (canSegment && expectedTotal >= SegmentThresholdBytes)
            {
                DownloadResult result = TrySegmented(request, key, expectedTotal, expectedSize, sourceOrder, healthy,
                        report, isCancelled, label, destination, overall);
                if (result != null) return result;
            }
            return DownloadSingleWithFallback(request, key, sourceOrder, label, expectedSha, expectedTotal,
                    destination, report, isCancelled, overall);
        }

        private static DownloadResult TryCachedDownload(string key, string expectedSha, long expectedSize,
                string destination, string label, Action<string, int> report)
        {
            string zipPath;
            string note;
            if (!DownloadCache.TryGetVerified(key, expectedSha, expectedSize, out zipPath, out note)) return null;
            report("命中本地缓存，跳过下载: " + label + "（" + FormatBytes(new FileInfo(zipPath).Length) + "）", 85);
            CopyToDestination(zipPath, destination);
            report("本地缓存已就绪: " + label + "（未重新下载，SHA256 已校验）", 90);
            return new DownloadResult("cache", true, note, zipPath);
        }

        private static string[] ResolveCandidates(DownloadRequest request)
        {
            string[] candidates = (request.Candidates != null && request.Candidates.Length > 0)
                    ? Dedupe(request.Candidates) : BuildCandidates(request.Url);
            if (candidates.Length == 0) candidates = new string[] { request.Url };
            return candidates;
        }

        private static long FindRemoteTotal(List<ProbeResult> probed, string directUrl, Func<bool> isCancelled)
        {
            for (int i = 0; i < probed.Count; i++)
            {
                CheckCancel(isCancelled);
                if (probed[i].Speed <= 0.0) continue;
                long total = GetRangeTotal(probed[i].Url);
                if (total > 0) return total;
            }
            return GetRangeTotal(directUrl);
        }

        private static DownloadResult TrySegmented(DownloadRequest request, string key, long total, long expectedSize,
                List<string> sourceOrder, int healthyCount, Action<string, int> report, Func<bool> isCancelled,
                string label, string destination, Stopwatch overall)
        {
            try
            {
                string source = DownloadSegmented(request, key, total, sourceOrder, healthyCount, report,
                        isCancelled, label, destination, overall);
                long elapsed = Math.Max(1L, overall.ElapsedMilliseconds);
                double speed = total > 0 ? (double)total / 1048576.0 / ((double)elapsed / 1000.0) : 0.0;
                report("下载完成: " + label + " · " + FormatBytes(total) + " · 用时 "
                        + ((double)elapsed / 1000.0).ToString("F1") + "s · 平均 " + speed.ToString("F2")
                        + " MB/s · " + source, 92);
                return new DownloadResult(source, true, null, DownloadCache.PackagePath(key));
            }
            catch (OperationCanceledException) { throw; }
            catch (Exception failure)
            {
                report("多源分段未完成，回退单连接: " + failure.Message, 10);
                if (failure is InvalidDataException) DownloadCache.DeleteParts(key);
                if (!(failure is InvalidDataException))
                {
                    string zipPath;
                    string note;
                    long reuseSize = total > 0 ? total : expectedSize;
                    if (DownloadCache.TryGetVerified(key, DownloadCache.NormalizeSha(request.Sha256), reuseSize,
                            out zipPath, out note))
                    {
                        report("已存在校验通过的缓存包，复用本地缓存: " + label, 85);
                        CopyToDestination(zipPath, destination);
                        report("下载完成（本地缓存）: " + label + " · " + FormatBytes(new FileInfo(zipPath).Length), 92);
                        return new DownloadResult("cache", true, note, zipPath);
                    }
                }
                return null;
            }
        }

        private static DownloadResult DownloadSingleWithFallback(DownloadRequest request, string key,
                List<string> sourceOrder, string label, string expectedSha, long expectedTotal, string destination,
                Action<string, int> report, Func<bool> isCancelled, Stopwatch overall)
        {
            string[] urls = Dedupe(Prepend(request.Url, sourceOrder));
            Exception last = null;
            for (int i = 0; i < urls.Length; i++)
            {
                CheckCancel(isCancelled);
                string url = urls[i];
                string host = TlsBootstrap.HostOf(url);
                report("单连接下载: " + host, 10);
                string temp = DownloadCache.TempPath(key, "single.tmp");
                TryDelete(temp);
                try
                {
                    return FinishSingleSource(url, host, temp, request, key, label, expectedSha, expectedTotal,
                            destination, report, isCancelled, overall);
                }
                catch (OperationCanceledException)
                {
                    TryDelete(temp);
                    throw;
                }
                catch (Exception failure)
                {
                    TryDelete(temp);
                    if (isCancelled != null && isCancelled()) throw new OperationCanceledException("用户已取消下载");
                    last = failure;
                    report("单连接失败（" + host + "）: " + failure.Message, 10);
                }
            }
            throw new InvalidOperationException("下载失败（单连接回退仍未成功）: "
                    + (last != null ? last.Message : "unknown"), last);
        }

        private static DownloadResult FinishSingleSource(string url, string host, string temp, DownloadRequest request,
                string key, string label, string expectedSha, long expectedTotal, string destination,
                Action<string, int> report, Func<bool> isCancelled, Stopwatch overall)
        {
            TlsBootstrap.DownloadFile(url, temp, SingleTimeoutMs, SingleReadTimeoutMs, 2,
                    delegate(long done, long total)
                    {
                        CheckCancel(isCancelled);
                        long estimate = total > 0 ? total : expectedTotal;
                        int percent = estimate > 0 ? (int)(done * 80 / estimate) + 10 : 30;
                        report("下载中 " + FormatBytes(done) + "/"
                                + (estimate > 0 ? FormatBytes(estimate) : "?") + " MB · 单连接", Math.Min(90, percent));
                    });
            CheckCancel(isCancelled);
            long length = new FileInfo(temp).Length;
            FinalizePackage(key, temp, request.Url, expectedSha, expectedTotal > 0 ? expectedTotal : length,
                    0, 0L, destination, label, report, isCancelled);
            DownloadCache.DeleteParts(key);
            long elapsed = Math.Max(1L, overall.ElapsedMilliseconds);
            double speed = (double)length / 1048576.0 / ((double)elapsed / 1000.0);
            report("下载完成: " + label + " · " + FormatBytes(length) + " · 用时 "
                    + ((double)elapsed / 1000.0).ToString("F1") + "s · 平均 " + speed.ToString("F2")
                    + " MB/s · 单连接 " + host, 92);
            return new DownloadResult(host, true, null, DownloadCache.PackagePath(key));
        }

        private static string FinalizePackage(string key, string tempPath, string url, string expectedSha,
                long expectedSize, int segments, long chunk, string destination, string label,
                Action<string, int> report, Func<bool> isCancelled)
        {
            CheckCancel(isCancelled);
            if (!File.Exists(tempPath)) throw new IOException("下载临时文件不存在: " + tempPath);
            long length = new FileInfo(tempPath).Length;
            if (expectedSize > 0 && length != expectedSize)
            {
                TryDelete(tempPath);
                throw new InvalidDataException("下载大小校验失败: " + length + "/" + expectedSize);
            }
            string actualSha = DownloadCache.ComputeSha256(tempPath);
            string expected = DownloadCache.NormalizeSha(expectedSha);
            if (expected.Length > 0 && !string.Equals(actualSha, expected, StringComparison.OrdinalIgnoreCase))
            {
                TryDelete(tempPath);
                throw new InvalidDataException("SHA256 校验失败（期望 " + expected + "，实际 " + actualSha
                        + "，可能镜像返回了错误或被篡改内容）");
            }
            if (!DownloadCache.IsZipReadable(tempPath))
            {
                TryDelete(tempPath);
                throw new InvalidDataException("压缩包结构校验失败（不是有效 zip 或已损坏）");
            }
            DownloadCache.StoreValidated(key, tempPath, url, expected.Length > 0 ? expected : actualSha,
                    length, segments, chunk);
            TryDelete(tempPath);
            CopyToDestination(DownloadCache.PackagePath(key), destination);
            report("安装包已校验（SHA256 " + (expected.Length > 0 ? expected.Substring(0, 12) : actualSha.Substring(0, 12))
                    + "…）", 90);
            return actualSha;
        }

        private static void CopyToDestination(string cachePath, string destination)
        {
            string fullDestination = Path.GetFullPath(destination);
            string fullCache = Path.GetFullPath(cachePath);
            if (string.Equals(fullDestination, fullCache, StringComparison.OrdinalIgnoreCase)) return;
            string directory = Path.GetDirectoryName(fullDestination);
            if (!string.IsNullOrEmpty(directory)) Directory.CreateDirectory(directory);
            File.Copy(fullCache, destination, true);
        }

        internal static string[] BuildCandidates(string url)
        {
            List<string> list = new List<string>();
            string[] defaults = ComponentCatalog.BuildDownloadCandidates(url);
            if (defaults != null)
            {
                for (int i = 0; i < defaults.Length; i++)
                {
                    if (!string.Equals(defaults[i], url, StringComparison.OrdinalIgnoreCase)) list.Add(defaults[i]);
                }
            }
            string[] custom = LoadCustomMirrorPrefixes();
            for (int i = 0; i < custom.Length; i++)
            {
                string prefix = custom[i].TrimEnd('/');
                if (prefix.Length == 0 || !prefix.StartsWith("https://", StringComparison.OrdinalIgnoreCase)) continue;
                if (url == null || url.IndexOf("github.com", StringComparison.OrdinalIgnoreCase) < 0) continue;
                list.Add(prefix + "/" + url);
            }
            if (!string.IsNullOrEmpty(url)) list.Add(url);
            return Dedupe(list.ToArray());
        }

        private static string[] LoadCustomMirrorPrefixes()
        {
            List<string> raw = new List<string>();
            string env = Environment.GetEnvironmentVariable("GALAXYKERNEL_DOWNLOAD_MIRRORS");
            if (!string.IsNullOrEmpty(env))
            {
                raw.AddRange(env.Split(new char[] { ';', ',', '\r', '\n' }, StringSplitOptions.RemoveEmptyEntries));
            }
            try
            {
                string dir = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
                        "GalaxyKernel");
                string file = Path.Combine(dir, "download-mirrors.txt");
                if (File.Exists(file)) raw.AddRange(File.ReadAllLines(file));
            }
            catch (Exception) { }
            List<string> clean = new List<string>();
            for (int i = 0; i < raw.Count; i++)
            {
                string text = (raw[i] ?? string.Empty).Trim();
                if (text.Length != 0 && !text.StartsWith("#") && text.StartsWith("https://", StringComparison.OrdinalIgnoreCase))
                {
                    clean.Add(text);
                }
            }
            return clean.ToArray();
        }

        private static string[] Prepend(string first, List<string> rest)
        {
            string[] values = new string[rest.Count + 1];
            values[0] = first;
            for (int i = 0; i < rest.Count; i++) values[i + 1] = rest[i];
            return values;
        }

        private static string[] Dedupe(string[] values)
        {
            List<string> list = new List<string>();
            if (values == null) return list.ToArray();
            for (int i = 0; i < values.Length; i++)
            {
                string value = values[i];
                if (string.IsNullOrEmpty(value)) continue;
                bool exists = false;
                for (int j = 0; j < list.Count; j++)
                {
                    if (string.Equals(list[j], value, StringComparison.OrdinalIgnoreCase)) { exists = true; break; }
                }
                if (!exists) list.Add(value);
            }
            return list.ToArray();
        }

        private static void CheckCancel(Func<bool> isCancelled)
        {
            if (isCancelled != null && isCancelled()) throw new OperationCanceledException("用户已取消下载");
        }

        private static string FileNameFromUrl(string url)
        {
            try
            {
                Uri uri = new Uri(url);
                string name = Path.GetFileName(uri.AbsolutePath);
                return string.IsNullOrEmpty(name) ? "component.zip" : name;
            }
            catch (Exception) { return "component.zip"; }
        }

        private static string FormatBytes(long bytes)
        {
            if (bytes >= 1048576) return ((double)bytes / 1048576.0).ToString("F1") + " MB";
            if (bytes >= 1024) return ((double)bytes / 1024.0).ToString("F0") + " KB";
            return bytes + " B";
        }

        private static void TryDelete(string path)
        {
            try { if (!string.IsNullOrEmpty(path) && File.Exists(path)) File.Delete(path); } catch (Exception) { }
        }
    }
}
