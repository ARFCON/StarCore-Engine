using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.IO;
using System.Net;
using System.Text;
using System.Threading;
using System.Threading.Tasks;
using GalaxyKernelCore.Baking;

namespace GalaxyKernelCore
{
    internal sealed class DownloadResult
    {
        public readonly string Source;
        public readonly bool Ok;
        public readonly string Note;
        public DownloadResult(string source, bool ok, string note) { Source = source; Ok = ok; Note = note; }
    }

    /// <summary>
    /// Optional-component downloader. Mirrors are probed in parallel with short bounded samples,
    /// the winning source is cached briefly, and large files use bounded parallel Range segments
    /// with a transparent single-stream fallback when Range is unsupported or a segment fails.
    /// </summary>
    internal static class ComponentDownloader
    {
        private const int ProbeBytes = 262144;
        private const int ProbeTimeoutMs = 3000;
        private const int ProbeReadWindowMs = 2200;
        private const int ProbeMinBytes = 4096;
        private const int ProbeWaitMs = 5000;
        private const int SegmentThresholdBytes = 2 * 1024 * 1024;
        private const int SegmentCount = 8;
        private const int SegmentTimeoutMs = 20000;
        private const int SegmentAttempts = 4;
        private const int PreflightTimeoutMs = 8000;
        private const int CacheMinutes = 10;

        private static readonly object CacheSync = new object();
        private static string cachedPrefix;
        private static DateTime cachedUntilUtc = DateTime.MinValue;

        private sealed class ProbeResult
        {
            public string Url;
            public double Speed;
        }

        public static DownloadResult DownloadFast(string url, string destination, Action<string, int> report)
        {
            if (string.IsNullOrEmpty(url)) throw new ArgumentException("url");
            string[] candidates = ComponentCatalog.BuildDownloadCandidates(url);
            if (candidates.Length == 0) candidates = new string[] { url };
            if (candidates.Length == 1)
            {
                DownloadSingle(url, destination, report);
                return new DownloadResult(url, true, null);
            }
            string cached = GetCachedCandidate(url, candidates);
            if (cached != null)
            {
                report("使用缓存下载源: " + TlsBootstrap.HostOf(cached) + "（10 分钟内有效）", 8);
                try
                {
                    DownloadCandidate(cached, destination, report);
                    return new DownloadResult(cached, true, null);
                }
                catch (Exception cachedFailure)
                {
                    ClearCache();
                    report("缓存下载源失败，重新并行测速: " + cachedFailure.Message, 8);
                }
            }
            List<ProbeResult> probed = ProbeAll(candidates);
            ProbeResult best = null;
            foreach (ProbeResult item in probed)
            {
                if (item.Speed > 0 && (best == null || item.Speed > best.Speed)) best = item;
            }
            if (best == null)
            {
                foreach (ProbeResult item in probed)
                {
                    if (string.Equals(item.Url, url, StringComparison.OrdinalIgnoreCase)) { best = item; break; }
                }
            }
            if (best == null) best = probed[0];
            report("并行测速: " + FormatProbeSummary(probed), 5);
            report("使用下载源: " + TlsBootstrap.HostOf(best.Url) + "（测速 " + best.Speed.ToString("F2") + " MB/s）", 8);
            try
            {
                DownloadCandidate(best.Url, destination, report);
                SaveCache(url, best.Url);
                return new DownloadResult(best.Url, true, null);
            }
            catch (Exception failure)
            {
                if (!string.Equals(best.Url, url, StringComparison.OrdinalIgnoreCase))
                {
                    report("镜像下载失败，回退直连: " + failure.Message, 8);
                    try
                    {
                        DownloadCandidate(url, destination, report);
                        SaveCache(url, url);
                        return new DownloadResult(url, true, failure.Message);
                    }
                    catch (Exception directFailure)
                    {
                        throw new InvalidOperationException("下载失败（镜像与直连均失败）。镜像: " + failure.Message + "；直连: " + directFailure.Message, directFailure);
                    }
                }
                throw new InvalidOperationException("下载失败: " + failure.Message, failure);
            }
        }

        private static List<ProbeResult> ProbeAll(string[] candidates)
        {
            ProbeResult[] results = new ProbeResult[candidates.Length];
            Task[] tasks = new Task[candidates.Length];
            for (int i = 0; i < candidates.Length; i++)
            {
                int index = i;
                tasks[i] = Task.Factory.StartNew(delegate { results[index] = Probe(candidates[index]); });
            }
            try { Task.WaitAll(tasks, ProbeWaitMs); } catch (Exception) { }
            List<ProbeResult> list = new List<ProbeResult>();
            for (int i = 0; i < results.Length; i++)
            {
                ProbeResult item = results[i];
                if (item == null) { item = new ProbeResult(); item.Url = candidates[i]; item.Speed = 0; }
                list.Add(item);
            }
            return list;
        }

        private static ProbeResult Probe(string url)
        {
            ProbeResult result = new ProbeResult(); result.Url = url; result.Speed = 0;
            try
            {
                HttpWebRequest request = TlsBootstrap.CreateRequest(url, ProbeTimeoutMs, ProbeReadWindowMs);
                request.AddRange(0, ProbeBytes - 1);
                Stopwatch watch = Stopwatch.StartNew();
                using (HttpWebResponse response = (HttpWebResponse)request.GetResponse())
                using (Stream stream = response.GetResponseStream())
                {
                    byte[] buffer = new byte[32768];
                    int total = 0, read;
                    while (total < ProbeBytes && watch.ElapsedMilliseconds < ProbeReadWindowMs)
                    {
                        read = stream.Read(buffer, 0, buffer.Length);
                        if (read <= 0) break;
                        total += read;
                    }
                    watch.Stop();
                    if (total >= ProbeMinBytes && watch.Elapsed.TotalSeconds > 0.001)
                    {
                        result.Speed = total / 1048576.0 / watch.Elapsed.TotalSeconds;
                    }
                }
            }
            catch (Exception) { result.Speed = 0; }
            return result;
        }

        private static string FormatProbeSummary(List<ProbeResult> probed)
        {
            StringBuilder summary = new StringBuilder();
            foreach (ProbeResult item in probed)
            {
                if (summary.Length > 0) summary.Append("；");
                summary.Append(TlsBootstrap.HostOf(item.Url)).Append(' ').Append(item.Speed.ToString("F2")).Append(" MB/s");
            }
            return summary.ToString();
        }

        private static void DownloadCandidate(string candidate, string destination, Action<string, int> report)
        {
            try
            {
                if (TryDownloadSegmented(candidate, destination, report)) return;
            }
            catch (Exception failure) { report("分段下载不可用，回退单连接: " + failure.Message, 8); }
            DownloadSingle(candidate, destination, report);
        }

        private static void DownloadSingle(string url, string destination, Action<string, int> report)
        {
            TlsBootstrap.DownloadFile(url, destination, 30000, 60000, 2, delegate(long done, long total)
            {
                int percent = total > 0 ? (int)(done * 80 / total) + 10 : 30;
                report("下载中 " + (done / 1048576.0).ToString("F1") + "/" + (total > 0 ? (total / 1048576.0).ToString("F1") : "?") + " MB", Math.Min(90, percent));
            });
        }

        private static bool TryDownloadSegmented(string url, string destination, Action<string, int> report)
        {
            long total = GetRangeTotal(url);
            if (total < SegmentThresholdBytes) return false;
            int count = SegmentCount;
            long chunk = (total + count - 1) / count;
            string[] parts = new string[count];
            long[] expected = new long[count];
            Exception[] errors = new Exception[count];
            long[] done = new long[1];
            int lastPercent = -1;
            object reportSync = new object();
            Task[] tasks = new Task[count];
            try
            {
                for (int i = 0; i < count; i++)
                {
                    long start = i * chunk;
                    long end = Math.Min(total - 1, start + chunk - 1);
                    if (start > end) continue;
                    expected[i] = end - start + 1;
                    parts[i] = destination + ".part" + i;
                    TryDeleteFile(parts[i]);
                    int index = i;
                    long rangeStart = start, rangeEnd = end;
                    tasks[index] = Task.Factory.StartNew(delegate
                    {
                        try
                        {
                            DownloadRange(url, parts[index], rangeStart, rangeEnd, done, delegate(long current)
                            {
                                int percent = total > 0 ? (int)(current * 80 / total) + 10 : 30;
                                if (percent > 90) percent = 90;
                                if (percent == lastPercent) return;
                                lock (reportSync)
                                {
                                    if (percent == lastPercent) return;
                                    lastPercent = percent;
                                    report("下载中 " + (current / 1048576.0).ToString("F1") + "/" + (total / 1048576.0).ToString("F1") + " MB（" + count + " 连接）", percent);
                                }
                            });
                        }
                        catch (Exception failure) { errors[index] = failure; }
                    });
                }
                Task.WaitAll(tasks);
                for (int i = 0; i < count; i++) if (errors[i] != null) return false;
                long assembled = 0;
                for (int i = 0; i < count; i++)
                {
                    if (parts[i] == null || expected[i] <= 0) continue;
                    if (!File.Exists(parts[i]) || new FileInfo(parts[i]).Length != expected[i]) return false;
                    assembled += expected[i];
                }
                if (assembled != total) return false;
                string assembledPath = destination + ".assembled";
                TryDeleteFile(assembledPath);
                using (FileStream output = new FileStream(assembledPath, FileMode.Create, FileAccess.Write, FileShare.None))
                {
                    byte[] buffer = new byte[65536];
                    for (int i = 0; i < count; i++)
                    {
                        if (parts[i] == null || expected[i] <= 0) continue;
                        using (FileStream input = new FileStream(parts[i], FileMode.Open, FileAccess.Read, FileShare.Read))
                        {
                            int read; while ((read = input.Read(buffer, 0, buffer.Length)) > 0) output.Write(buffer, 0, read);
                        }
                    }
                    output.Flush();
                }
                if (new FileInfo(assembledPath).Length != total) return false;
                if (File.Exists(destination)) File.Delete(destination);
                File.Move(assembledPath, destination);
                report("下载完成（" + count + " 连接）", 90);
                return true;
            }
            catch (Exception) { return false; }
            finally
            {
                for (int i = 0; i < count; i++) TryDeleteFile(parts[i]);
                TryDeleteFile(destination + ".assembled");
            }
        }

        private static long GetRangeTotal(string url)
        {
            try
            {
                HttpWebRequest request = TlsBootstrap.CreateRequest(url, PreflightTimeoutMs, PreflightTimeoutMs);
                request.AddRange(0, 0);
                using (HttpWebResponse response = (HttpWebResponse)request.GetResponse())
                {
                    if (response.StatusCode != HttpStatusCode.PartialContent) return -1;
                    string contentRange = response.Headers["Content-Range"];
                    if (string.IsNullOrEmpty(contentRange)) return -1;
                    int slash = contentRange.LastIndexOf('/');
                    if (slash < 0) return -1;
                    long total;
                    if (!long.TryParse(contentRange.Substring(slash + 1).Trim(), out total)) return -1;
                    return total;
                }
            }
            catch (Exception) { return -1; }
        }

        private static void DownloadRange(string url, string part, long start, long end, long[] done, Action<long> progress)
        {
            long expected = end - start + 1;
            long written = 0;
            Exception last = null;
            for (int attempt = 1; attempt <= SegmentAttempts; attempt++)
            {
                try
                {
                    long onDisk = File.Exists(part) ? new FileInfo(part).Length : 0;
                    if (onDisk > written)
                    {
                        Interlocked.Add(ref done[0], onDisk - written);
                        written = onDisk;
                    }
                    if (written == expected) return;
                    long rangeStart = start + written;
                    HttpWebRequest request = TlsBootstrap.CreateRequest(url, SegmentTimeoutMs, SegmentTimeoutMs);
                    request.AddRange(rangeStart, end);
                    using (HttpWebResponse response = (HttpWebResponse)request.GetResponse())
                    using (Stream input = response.GetResponseStream())
                    {
                        if (response.StatusCode != HttpStatusCode.PartialContent) throw new IOException("服务器未返回 206 分段响应");
                        long remaining = expected - written;
                        if (response.ContentLength >= 0 && response.ContentLength != remaining) throw new IOException("分段长度不符: " + response.ContentLength + "/" + remaining);
                        using (FileStream output = new FileStream(part, written == 0 ? FileMode.Create : FileMode.Append, FileAccess.Write, FileShare.None))
                        {
                            byte[] buffer = new byte[32768];
                            int read;
                            while ((read = input.Read(buffer, 0, buffer.Length)) > 0)
                            {
                                output.Write(buffer, 0, read);
                                written += read;
                                long current = Interlocked.Add(ref done[0], read);
                                if (progress != null) progress(current);
                            }
                            output.Flush();
                        }
                    }
                    if (written == expected) return;
                    last = new IOException("分段不完整: " + written + "/" + expected);
                }
                catch (Exception failure) { last = failure; }
                if (attempt < SegmentAttempts) { try { Thread.Sleep(250 * attempt); } catch (Exception) { } }
            }
            throw new IOException("分段下载失败: " + (last != null ? last.Message : "unknown"), last);
        }

        private static string GetCachedCandidate(string url, string[] candidates)
        {
            lock (CacheSync)
            {
                if (cachedPrefix == null || DateTime.UtcNow > cachedUntilUtc) return null;
                string candidate = cachedPrefix + url;
                return Array.IndexOf(candidates, candidate) >= 0 ? candidate : null;
            }
        }

        private static void SaveCache(string originalUrl, string candidate)
        {
            if (originalUrl.IndexOf("github.com", StringComparison.OrdinalIgnoreCase) < 0) return;
            if (!candidate.EndsWith(originalUrl, StringComparison.OrdinalIgnoreCase)) return;
            string prefix = candidate.Substring(0, candidate.Length - originalUrl.Length);
            lock (CacheSync)
            {
                cachedPrefix = prefix;
                cachedUntilUtc = DateTime.UtcNow.AddMinutes(CacheMinutes);
            }
        }

        private static void ClearCache()
        {
            lock (CacheSync)
            {
                cachedPrefix = null;
                cachedUntilUtc = DateTime.MinValue;
            }
        }

        private static void TryDeleteFile(string path)
        {
            try { if (!string.IsNullOrEmpty(path) && File.Exists(path)) File.Delete(path); } catch (Exception) { }
        }
    }
}
