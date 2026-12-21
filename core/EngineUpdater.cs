using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.IO;
using System.IO.Compression;
using System.Net;
using System.Security.Cryptography;
using System.Text;
using System.Text.RegularExpressions;
using System.Threading;

namespace GalaxyKernelCore
{
    internal sealed class EngineRelease
    {
        public string Version;
        public string Tag;
        public string FinalZipUrl;
        public long ExpectedSize;
        public string ExpectedSha256;
    }

    internal static class EngineUpdater
    {
        private const string ReleasesApi = "https://api.github.com/repos/ARFCON/StarCore-Engine/releases/latest";
        private const int ProbeBytes = 4 * 1024 * 1024;
        private static readonly string[] MirrorPrefixes = {
            "https://gh-proxy.com/", "https://gh.moeyy.xyz/", "https://ghfast.top/", "https://ghproxy.net/",
            "https://gh.llkk.cc/", "https://ghproxy.cc/", "https://gh-proxy.net/", "https://gh-proxy.org/"
        };

        private sealed class SourceResult
        {
            public string Label;
            public string Url;
            public double Speed;
            public long Total;
            public bool SupportsRange;
            public string Error;
        }

        public static EngineRelease FetchLatest()
        {
            string json = TlsBootstrap.GetText(ReleasesApi, 15000, 2);
            Match tagMatch = Regex.Match(json, "\"tag_name\"\\s*:\\s*\"([^\"]+)\"");
            if (!tagMatch.Success) throw new InvalidOperationException("GitHub latest tag 缺失");
            EngineRelease release = new EngineRelease();
            release.Tag = tagMatch.Groups[1].Value.Trim();
            release.Version = release.Tag.StartsWith("v", StringComparison.OrdinalIgnoreCase) ? release.Tag.Substring(1) : release.Tag;
            foreach (Match match in Regex.Matches(json, "\"browser_download_url\"\\s*:\\s*\"([^\"]+)\""))
            {
                string prefix = json.Substring(Math.Max(0, match.Index - 3500), Math.Min(3500, match.Index));
                MatchCollection names = Regex.Matches(prefix, "\"name\"\\s*:\\s*\"([^\"]+)\"");
                if (names.Count == 0) continue;
                string name = names[names.Count - 1].Groups[1].Value;
                if (!name.EndsWith("-final.zip", StringComparison.OrdinalIgnoreCase)) continue;
                release.FinalZipUrl = match.Groups[1].Value;
                MatchCollection sizes = Regex.Matches(prefix, "\"size\"\\s*:\\s*(\\d+)");
                if (sizes.Count > 0) { long size; if (long.TryParse(sizes[sizes.Count - 1].Groups[1].Value, out size)) release.ExpectedSize = size; }
                Match digest = Regex.Match(prefix, "\"digest\"\\s*:\\s*\"sha256:([0-9a-fA-F]{64})\"");
                if (digest.Success) release.ExpectedSha256 = digest.Groups[1].Value;
                break;
            }
            if (string.IsNullOrEmpty(release.FinalZipUrl)) throw new InvalidOperationException("GitHub latest 未找到 final.zip 资产");
            return release;
        }

        public static bool IsNewer(string latestVersion, string currentVersion)
        {
            return EngineVersion.CompareVersionStrings(latestVersion, currentVersion) > 0;
        }

        public static string DownloadLatest(EngineRelease release, Action<string> log)
        {
            if (release == null || string.IsNullOrEmpty(release.FinalZipUrl)) throw new InvalidOperationException("缺少下载地址");
            string destination = BuildDestination(release);
            List<SourceResult> sources = ProbeSources(release.FinalZipUrl, log);
            List<SourceResult> order = new List<SourceResult>();
            order.AddRange(sources);
            bool hasDirect = false;
            foreach (SourceResult source in order) if (source.Label == "GitHub直连") hasDirect = true;
            if (!hasDirect) order.Add(new SourceResult { Label = "GitHub直连", Url = release.FinalZipUrl, Speed = 0, Total = release.ExpectedSize, SupportsRange = false });
            foreach (string mirror in MirrorPrefixes)
            {
                string candidateUrl = mirror + release.FinalZipUrl;
                bool present = false;
                foreach (SourceResult source in order) if (source.Url == candidateUrl) present = true;
                if (!present)
                {
                    string label = mirror;
                    try { label = new Uri(mirror).Host; } catch { }
                    order.Add(new SourceResult { Label = label, Url = candidateUrl, Speed = 0, Total = release.ExpectedSize, SupportsRange = false });
                }
            }
            Exception last = null;
            foreach (SourceResult source in order)
            {
                try
                {
                    log("使用下载源: " + source.Label + (source.Speed > 0 ? " (" + source.Speed.ToString("F2") + " MB/s)" : ""));
                    CleanupParts(destination);
                    DownloadFromSource(source, release, destination, log);
                    VerifyArchive(destination, release);
                    log("下载完成: " + destination + " (" + new FileInfo(destination).Length + " bytes)");
                    return destination;
                }
                catch (Exception failure)
                {
                    last = failure;
                    log("下载源失败: " + source.Label + " - " + failure.Message);
                    try { if (File.Exists(destination)) File.Delete(destination); } catch { }
                    CleanupParts(destination);
                }
            }
            throw new InvalidOperationException("所有下载源均失败: " + (last == null ? "未知" : last.Message), last);
        }

        private static string BuildDestination(EngineRelease release)
        {
            string folder = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.UserProfile), "Downloads");
            try { if (string.IsNullOrEmpty(folder) || (!Directory.Exists(folder) && Directory.Exists(Path.GetDirectoryName(folder)))) Directory.CreateDirectory(folder); } catch { }
            if (string.IsNullOrEmpty(folder) || !Directory.Exists(folder))
            {
                folder = Path.Combine(Path.GetTempPath(), "GalaxyKernelDownloads");
                Directory.CreateDirectory(folder);
            }
            string fileName = "StarCore-Engine-v" + release.Version + "-final.zip";
            try
            {
                string urlName = Path.GetFileName(new Uri(release.FinalZipUrl).AbsolutePath);
                if (!string.IsNullOrEmpty(urlName) && urlName.EndsWith(".zip", StringComparison.OrdinalIgnoreCase)) fileName = urlName;
            }
            catch { }
            return Path.Combine(folder, fileName);
        }

        private static List<SourceResult> ProbeSources(string url, Action<string> log)
        {
            List<string[]> candidates = new List<string[]>();
            candidates.Add(new string[] { "GitHub直连", url });
            foreach (string mirror in MirrorPrefixes)
            {
                string host = mirror;
                try { host = new Uri(mirror).Host; } catch { }
                candidates.Add(new string[] { host, mirror + url });
            }
            SourceResult[] results = new SourceResult[candidates.Count];
            List<Thread> threads = new List<Thread>();
            for (int i = 0; i < candidates.Count; i++)
            {
                int index = i;
                Thread thread = new Thread(delegate() { results[index] = ProbeOne(candidates[index][0], candidates[index][1]); });
                thread.IsBackground = true;
                threads.Add(thread);
                thread.Start();
            }
            Stopwatch probeClock = Stopwatch.StartNew();
            foreach (Thread thread in threads)
            {
                int remaining = 9000 - (int)probeClock.ElapsedMilliseconds;
                if (remaining > 0) thread.Join(remaining);
            }
            List<SourceResult> valid = new List<SourceResult>();
            foreach (SourceResult result in results)
            {
                if (result == null)
                {
                    log("测速: 超时");
                    continue;
                }
                if (result.Speed > 0)
                {
                    log("测速 " + result.Label + ": " + result.Speed.ToString("F2") + " MB/s");
                    valid.Add(result);
                }
                else log("测速 " + result.Label + ": 不可用" + (result.Error == null ? "" : " (" + result.Error + ")"));
            }
            valid.Sort(delegate(SourceResult a, SourceResult b) { return b.Speed.CompareTo(a.Speed); });
            if (valid.Count == 0) log("所有下载源测速失败或超时，改为直接尝试 GitHub 直连");
            return valid;
        }

        private static SourceResult ProbeOne(string label, string url)
        {
            SourceResult result = new SourceResult();
            result.Label = label;
            result.Url = url;
            try
            {
                HttpWebRequest request = TlsBootstrap.CreateRequest(url, 9000, 10000);
                request.AddRange(0, ProbeBytes - 1);
                Stopwatch watch = Stopwatch.StartNew();
                using (HttpWebResponse response = (HttpWebResponse)request.GetResponse())
                using (Stream stream = response.GetResponseStream())
                {
                    byte[] buffer = new byte[65536];
                    int total = 0;
                    byte[] head = new byte[4];
                    int headRead = 0;
                    int read;
                    while ((read = stream.Read(buffer, 0, buffer.Length)) > 0)
                    {
                        if (headRead < 4)
                        {
                            int copy = Math.Min(4 - headRead, read);
                            Buffer.BlockCopy(buffer, 0, head, headRead, copy);
                            headRead += copy;
                        }
                        total += read;
                        if (total >= ProbeBytes) break;
                    }
                    watch.Stop();
                    if (headRead < 2 || head[0] != 0x50 || head[1] != 0x4B) { result.Error = "非 ZIP 响应"; return result; }
                    if (total < 65536) { result.Error = "样本过小"; return result; }
                    result.SupportsRange = response.StatusCode == HttpStatusCode.PartialContent;
                    string range = response.Headers["Content-Range"];
                    if (!string.IsNullOrEmpty(range))
                    {
                        Match totalMatch = Regex.Match(range, "/(\\d+)\\s*$");
                        long size; if (totalMatch.Success && long.TryParse(totalMatch.Groups[1].Value, out size)) result.Total = size;
                    }
                    if (result.Total <= 0 && response.ContentLength > 0) result.Total = response.ContentLength;
                    result.Speed = (total / 1048576.0) / Math.Max(0.001, watch.Elapsed.TotalSeconds);
                }
            }
            catch (Exception failure)
            {
                result.Error = failure.Message;
                result.Speed = 0;
            }
            return result;
        }

        private static void DownloadFromSource(SourceResult source, EngineRelease release, string destination, Action<string> log)
        {
            long total = source.Total > 0 ? source.Total : release.ExpectedSize;
            int threads = Environment.ProcessorCount / 2;
            if (threads < 2) threads = 2;
            if (threads > 6) threads = 6;
            if (!source.SupportsRange || total <= 8 * 1024 * 1024 || threads <= 1)
            {
                DownloadSingle(source.Url, destination, log);
                return;
            }
            log("多线程下载: " + threads + " 线程 / 总计 " + (total / 1048576.0).ToString("F1") + " MB");
            string[] partFiles = new string[threads];
            Exception failure = null;
            long downloaded = 0;
            long lastReport = 0;
            List<Thread> workers = new List<Thread>();
            long chunk = total / threads;
            for (int i = 0; i < threads; i++)
            {
                int index = i;
                long start = i * chunk;
                long end = (i == threads - 1) ? total - 1 : start + chunk - 1;
                partFiles[index] = destination + ".part" + index;
                Thread worker = new Thread(delegate()
                {
                    try
                    {
                        DownloadRange(source.Url, start, end, partFiles[index], delegate(long delta)
                        {
                            long current = Interlocked.Add(ref downloaded, delta);
                            long now = Stopwatch.GetTimestamp();
                            long previous = Interlocked.Read(ref lastReport);
                            if (now - previous > Stopwatch.Frequency * 2 || current >= total)
                            {
                                if (Interlocked.CompareExchange(ref lastReport, now, previous) == previous)
                                log("下载中 " + (current / 1048576.0).ToString("F1") + "/" + (total / 1048576.0).ToString("F1") + " MB");
                            }
                        });
                    }
                    catch (Exception error) { lock (partFiles) { if (failure == null) failure = error; } }
                });
                worker.IsBackground = true;
                workers.Add(worker);
                worker.Start();
            }
            foreach (Thread worker in workers) worker.Join();
            if (failure != null) throw new InvalidOperationException("分块下载失败: " + failure.Message, failure);
            string merged = destination + ".merge";
            using (FileStream output = new FileStream(merged, FileMode.Create, FileAccess.Write, FileShare.None))
            {
                for (int i = 0; i < threads; i++)
                {
                    using (FileStream input = File.OpenRead(partFiles[i])) input.CopyTo(output);
                    File.Delete(partFiles[i]);
                }
            }
            if (File.Exists(destination)) File.Delete(destination);
            File.Move(merged, destination);
        }

        private static void DownloadRange(string url, long start, long end, string partPath, Action<long> progress)
        {
            Exception last = null;
            for (int attempt = 0; attempt < 2; attempt++)
            {
                try
                {
                    HttpWebRequest request = TlsBootstrap.CreateRequest(url, 15000, 18000);
                    request.AddRange(start, end);
                    using (HttpWebResponse response = (HttpWebResponse)request.GetResponse())
                    {
                        if (response.StatusCode != HttpStatusCode.PartialContent)
                            throw new InvalidOperationException("源不支持分段下载或 HTTP " + (int)response.StatusCode);
                        using (Stream stream = response.GetResponseStream())
                        using (FileStream file = new FileStream(partPath, FileMode.Create, FileAccess.Write, FileShare.None))
                        {
                            byte[] buffer = new byte[65536];
                            int read;
                            long written = 0;
                            long expected = end - start + 1;
                            while ((read = stream.Read(buffer, 0, buffer.Length)) > 0)
                            {
                                if (written + read > expected) read = (int)(expected - written);
                                file.Write(buffer, 0, read);
                                written += read;
                                progress(read);
                                if (written >= expected) break;
                            }
                            if (written != expected) throw new IOException("分块长度不符: " + written + "/" + expected);
                        }
                    }
                    return;
                }
                catch (Exception error) { last = error; try { if (File.Exists(partPath)) File.Delete(partPath); } catch { } }
            }
            throw last;
        }

        private static void DownloadSingle(string url, string destination, Action<string> log)
        {
            long lastReport = 0;
            TlsBootstrap.DownloadFile(url, destination, 20000, 45000, 2, delegate(long done, long total)
            {
                long now = Stopwatch.GetTimestamp();
                long previous = Interlocked.Read(ref lastReport);
                if (now - previous > Stopwatch.Frequency * 2 || (total > 0 && done >= total))
                {
                    if (Interlocked.CompareExchange(ref lastReport, now, previous) == previous)
                    log("下载中 " + (done / 1048576.0).ToString("F1") + "/" + (total > 0 ? (total / 1048576.0).ToString("F1") : "?") + " MB");
                }
            });
        }

        private static void VerifyArchive(string path, EngineRelease release)
        {
            if (!File.Exists(path)) throw new IOException("下载文件不存在");
            FileInfo info = new FileInfo(path);
            if (release.ExpectedSize > 0 && info.Length != release.ExpectedSize) throw new IOException("文件大小不符: " + info.Length + "/" + release.ExpectedSize);
            if (!string.IsNullOrEmpty(release.ExpectedSha256))
            {
                using (SHA256 sha = SHA256.Create())
                using (FileStream stream = File.OpenRead(path))
                {
                    string actual = BitConverter.ToString(sha.ComputeHash(stream)).Replace("-", string.Empty);
                    if (!string.Equals(actual, release.ExpectedSha256, StringComparison.OrdinalIgnoreCase)) throw new IOException("SHA256 校验失败");
                }
            }
            using (ZipArchive archive = ZipFile.OpenRead(path))
            {
                bool core = false, installer = false, scripts = false;
                foreach (ZipArchiveEntry entry in archive.Entries)
                {
                    if (entry.FullName.EndsWith("GalaxyKernelCore.exe", StringComparison.OrdinalIgnoreCase)) core = true;
                    if (entry.FullName.EndsWith("scripts/Install-GalaxyKernel.ps1", StringComparison.OrdinalIgnoreCase)) installer = true;
                    if (entry.FullName.EndsWith("scripts/Apply-SelfUpdate.ps1", StringComparison.OrdinalIgnoreCase)) scripts = true;
                }
                if (!core || !installer || !scripts) throw new IOException("更新包内容不完整");
            }
        }

        private static void CleanupParts(string destination)
        {
            try
            {
                foreach (string file in Directory.GetFiles(Path.GetDirectoryName(destination), Path.GetFileName(destination) + ".part*")) { try { File.Delete(file); } catch { } }
                string merge = destination + ".merge"; if (File.Exists(merge)) File.Delete(merge);
            }
            catch { }
        }

        public static string ExtractRelease(string zipPath, Action<string> log)
        {
            string staging = Path.Combine(Path.GetTempPath(), "galaxy-kernel-update-" + DateTime.Now.ToString("yyyyMMdd-HHmmss"));
            if (Directory.Exists(staging)) Directory.Delete(staging, true);
            ZipFile.ExtractToDirectory(zipPath, staging);
            string core = null;
            foreach (string file in Directory.GetFiles(staging, "GalaxyKernelCore.exe", SearchOption.AllDirectories)) { core = file; break; }
            if (core == null) throw new InvalidOperationException("更新包中未找到 GalaxyKernelCore.exe");
            string folder = Path.GetDirectoryName(core);
            if (!File.Exists(Path.Combine(folder, "scripts", "Install-GalaxyKernel.ps1"))) throw new InvalidOperationException("更新包缺少安装脚本");
            log("更新包已解压: " + folder);
            return folder;
        }

        public static string EnsureUpdateLogPath()
        {
            string dir = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "GalaxyKernel");
            Directory.CreateDirectory(dir);
            return Path.Combine(dir, "self-update.log");
        }

        public static void StartApplyScript(PathOptions paths, string staging, string logPath)
        {
            string script = Path.Combine(paths.PackageRoot, "scripts", "Apply-SelfUpdate.ps1");
            if (!File.Exists(script)) throw new FileNotFoundException("缺少自更新脚本", script);
            string powershell = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.System), "WindowsPowerShell", "v1.0", "powershell.exe");
            if (!File.Exists(powershell)) powershell = "powershell.exe";
            string args = "-NoProfile -ExecutionPolicy Bypass -WindowStyle Hidden -File \"" + script + "\" -WaitPid " + Process.GetCurrentProcess().Id
                + " -Staging \"" + staging + "\" -PackageRoot \"" + paths.PackageRoot + "\" -GameRoot \"" + paths.GameRoot + "\" -LogPath \"" + logPath + "\"";
            Process.Start(new ProcessStartInfo { FileName = powershell, Arguments = args, WorkingDirectory = paths.PackageRoot, UseShellExecute = false, CreateNoWindow = true });
        }
    }
}
