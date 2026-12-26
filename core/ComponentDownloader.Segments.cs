using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.IO;
using System.Net;
using System.Text;
using System.Threading;
using System.Threading.Tasks;

namespace GalaxyKernelCore
{
    internal static partial class ComponentDownloader
    {
        private static List<ProbeResult> ProbeAll(string[] candidates, Func<bool> isCancelled)
        {
            ProbeResult[] results = new ProbeResult[candidates.Length];
            Task[] tasks = new Task[candidates.Length];
            for (int i = 0; i < candidates.Length; i++)
            {
                int index = i;
                tasks[i] = Task.Factory.StartNew(delegate { results[index] = Probe(candidates[index]); });
            }
            try { Task.WaitAll(tasks, ProbeWaitMs); } catch (Exception) { }
            CheckCancel(isCancelled);
            List<ProbeResult> list = new List<ProbeResult>();
            for (int i = 0; i < candidates.Length; i++)
            {
                ProbeResult item = results[i];
                if (item == null)
                {
                    item = new ProbeResult();
                    item.Url = candidates[i];
                    item.Speed = 0.0;
                }
                list.Add(item);
            }
            return list;
        }

        private static ProbeResult Probe(string url)
        {
            ProbeResult result = new ProbeResult();
            result.Url = url;
            result.Speed = 0.0;
            try
            {
                HttpWebRequest request = TlsBootstrap.CreateRequest(url, ProbeTimeoutMs, ProbeReadWindowMs);
                request.AddRange(0, ProbeBytes - 1);
                Stopwatch watch = Stopwatch.StartNew();
                using (HttpWebResponse response = (HttpWebResponse)request.GetResponse())
                using (Stream stream = response.GetResponseStream())
                {
                    byte[] buffer = new byte[32768];
                    int total = 0;
                    while (total < ProbeBytes && watch.ElapsedMilliseconds < ProbeReadWindowMs)
                    {
                        int read = stream.Read(buffer, 0, buffer.Length);
                        if (read <= 0) break;
                        total += read;
                    }
                    watch.Stop();
                    if (total >= ProbeMinBytes && watch.Elapsed.TotalSeconds > 0.001)
                    {
                        result.Speed = (double)total / 1048576.0 / watch.Elapsed.TotalSeconds;
                    }
                }
            }
            catch (Exception) { result.Speed = 0.0; }
            return result;
        }

        private static int MarkHealthy(List<ProbeResult> probed)
        {
            double max = 0.0;
            for (int i = 0; i < probed.Count; i++) if (probed[i].Speed > max) max = probed[i].Speed;
            double threshold = Math.Max(0.015, max * 0.25);
            int healthy = 0;
            for (int i = 0; i < probed.Count; i++)
            {
                probed[i].Healthy = probed[i].Speed > 0.0 && probed[i].Speed >= threshold;
                if (probed[i].Healthy) healthy++;
            }
            return healthy;
        }

        private static List<string> BuildSourceOrder(List<ProbeResult> probed, string directUrl)
        {
            List<ProbeResult> sorted = new List<ProbeResult>(probed);
            sorted.Sort(delegate(ProbeResult a, ProbeResult b) { return b.Speed.CompareTo(a.Speed); });
            List<string> order = new List<string>();
            for (int i = 0; i < sorted.Count; i++)
            {
                if (sorted[i].Healthy && !order.Contains(sorted[i].Url)) order.Add(sorted[i].Url);
            }
            if (!order.Contains(directUrl)) order.Add(directUrl);
            return order;
        }

        private static string FormatProbeSummary(List<ProbeResult> probed)
        {
            StringBuilder summary = new StringBuilder();
            for (int i = 0; i < probed.Count; i++)
            {
                ProbeResult item = probed[i];
                if (summary.Length > 0) summary.Append("；");
                summary.Append(TlsBootstrap.HostOf(item.Url)).Append(' ').Append(FormatSpeed(item.Speed));
                if (item.Healthy) summary.Append('*');
            }
            return summary.ToString();
        }

        private static string FormatSpeed(double speed)
        {
            if (speed >= 0.1) return speed.ToString("F2") + " MB/s";
            if (speed > 0.0) return (int)Math.Round(speed * 1024.0) + " KB/s";
            return "0 MB/s";
        }

        private static long GetRangeTotal(string url)
        {
            try
            {
                HttpWebRequest request = TlsBootstrap.CreateRequest(url, PreflightTimeoutMs, PreflightTimeoutMs);
                request.AddRange(0, 0);
                using (HttpWebResponse response = (HttpWebResponse)request.GetResponse())
                {
                    if (response.StatusCode != HttpStatusCode.PartialContent) return -1L;
                    string contentRange = response.Headers["Content-Range"];
                    if (string.IsNullOrEmpty(contentRange)) return -1L;
                    int slash = contentRange.LastIndexOf('/');
                    if (slash < 0) return -1L;
                    long total;
                    if (!long.TryParse(contentRange.Substring(slash + 1).Trim(), out total)) return -1L;
                    return total;
                }
            }
            catch (Exception) { return -1L; }
        }

        private static string DownloadSegmented(DownloadRequest request, string key, long total,
                List<string> sourceOrder, int healthyCount, Action<string, int> report, Func<bool> isCancelled,
                string label, string destination, Stopwatch overall)
        {
            int count;
            long chunk;
            PrepareSegmentWorkspace(request, key, total, out count, out chunk);
            string[] parts = new string[count];
            long[] expected = new long[count];
            long existing = PrepareParts(DownloadCache.PartsDirectory(key), count, chunk, total, parts, expected);
            if (existing > 0)
            {
                report("检测到已下载分段，断点续传: " + FormatBytes(existing) + "/" + FormatBytes(total), 10);
            }
            long[] done = new long[] { existing };
            int[] retries = new int[1];
            int reportedSources = Math.Max(1, healthyCount);
            Action<long> progress = BuildSegmentProgress(total, count, reportedSources, report, isCancelled, overall);
            Exception[] errors = RunSegmentTasks(count, chunk, total, parts, expected, sourceOrder, healthyCount,
                    done, progress, isCancelled, retries);
            ThrowSegmentFailure(errors, isCancelled);
            VerifyParts(parts, expected);
            string temp = AssembleParts(key, parts, count, total);
            string result = "多源分段 " + count + " 连接/" + reportedSources + " 源"
                    + (retries[0] > 0 ? ("（切换重试 " + retries[0] + " 次）") : string.Empty);
            try
            {
                FinalizePackage(key, temp, request.Url, request.Sha256, total, count, chunk, destination, label,
                        report, isCancelled);
            }
            catch (InvalidDataException)
            {
                TryDelete(temp);
                DownloadCache.DeleteParts(key);
                throw;
            }
            catch (Exception)
            {
                TryDelete(temp);
                throw;
            }
            DownloadCache.DeleteParts(key);
            return result;
        }

        private static void PrepareSegmentWorkspace(DownloadRequest request, string key, long total,
                out int count, out long chunk)
        {
            count = 16;
            long maxCount = Math.Max(1L, total / 262144L);
            if (count > (int)maxCount) count = (int)maxCount;
            chunk = (total + count - 1) / count;
            count = (int)((total + chunk - 1) / chunk);
            DownloadCacheState state = DownloadCache.LoadState(key);
            if (state == null || state.Size != total || state.Chunk != chunk || state.Segments != count)
            {
                DownloadCache.DeleteParts(key);
            }
            Directory.CreateDirectory(DownloadCache.PartsDirectory(key));
            SaveSegmentState(key, request, total, count, chunk);
        }

        private static void SaveSegmentState(string key, DownloadRequest request, long total, int count, long chunk)
        {
            DownloadCacheState state = new DownloadCacheState();
            state.Url = request.Url ?? string.Empty;
            state.Sha256 = DownloadCache.NormalizeSha(request.Sha256);
            state.Size = total;
            state.Segments = count;
            state.Chunk = chunk;
            DownloadCache.SaveState(key, state);
        }

        private static long PrepareParts(string partsDir, int count, long chunk, long total, string[] parts,
                long[] expected)
        {
            long existing = 0L;
            for (int i = 0; i < count; i++)
            {
                long start = i * chunk;
                long end = Math.Min(total - 1, start + chunk - 1);
                expected[i] = end - start + 1;
                parts[i] = Path.Combine(partsDir, "seg-" + i + ".part");
                long onDisk = File.Exists(parts[i]) ? new FileInfo(parts[i]).Length : 0L;
                if (onDisk > expected[i])
                {
                    TryDelete(parts[i]);
                    onDisk = 0L;
                }
                if (onDisk > 0) existing += onDisk;
            }
            return existing;
        }

        private static Action<long> BuildSegmentProgress(long total, int count, int reportedSources,
                Action<string, int> report, Func<bool> isCancelled, Stopwatch overall)
        {
            long[] lastTicks = new long[1];
            int[] lastPercent = new int[1] { -1 };
            object reportSync = new object();
            return delegate(long current)
            {
                if (isCancelled != null && isCancelled()) throw new OperationCanceledException("用户已取消下载");
                long capped = Math.Min(current, total);
                int percent = total > 0 ? (int)(capped * 80 / total) + 10 : 30;
                if (percent > 90) percent = 90;
                long elapsed = overall.ElapsedMilliseconds;
                lock (reportSync)
                {
                    if (percent == lastPercent[0] && elapsed - lastTicks[0] < 500) return;
                    lastPercent[0] = percent;
                    lastTicks[0] = elapsed;
                }
                double seconds = Math.Max(0.2, overall.Elapsed.TotalSeconds);
                double speed = (double)current / 1048576.0 / seconds;
                string eta = speed > 0.01
                        ? FormatEta((double)Math.Max(0L, total - current) / 1048576.0 / speed) : "较慢";
                report("下载中 " + FormatBytes(capped) + "/" + FormatBytes(total) + " · "
                        + speed.ToString("F2") + " MB/s · 剩余 " + eta + " · " + count + " 连接/"
                        + reportedSources + " 源", percent);
            };
        }

        private static Exception[] RunSegmentTasks(int count, long chunk, long total, string[] parts,
                long[] expected, List<string> sourceOrder, int healthyCount, long[] done, Action<long> progress,
                Func<bool> isCancelled, int[] retries)
        {
            Exception[] errors = new Exception[count];
            Task[] tasks = new Task[count];
            for (int i = 0; i < count; i++)
            {
                long rangeStart = i * chunk;
                long rangeEnd = Math.Min(total - 1, rangeStart + chunk - 1);
                int index = i;
                string part = parts[i];
                tasks[index] = Task.Factory.StartNew(delegate
                {
                    try
                    {
                        DownloadSegmentWithSources(sourceOrder, healthyCount, index, rangeStart, rangeEnd, part,
                                expected[index], done, progress, isCancelled, retries);
                    }
                    catch (Exception failure) { errors[index] = failure; }
                });
            }
            Task.WaitAll(tasks);
            return errors;
        }

        private static void ThrowSegmentFailure(Exception[] errors, Func<bool> isCancelled)
        {
            OperationCanceledException cancelled = null;
            Exception first = null;
            for (int i = 0; i < errors.Length; i++)
            {
                if (errors[i] is OperationCanceledException) cancelled = (OperationCanceledException)errors[i];
                else if (errors[i] != null && first == null) first = errors[i];
            }
            if (cancelled != null || (isCancelled != null && isCancelled()))
            {
                throw new OperationCanceledException("用户已取消下载");
            }
            if (first != null) throw new IOException("多源分段下载失败: " + first.Message, first);
        }

        private static void VerifyParts(string[] parts, long[] expected)
        {
            for (int i = 0; i < parts.Length; i++)
            {
                long length = File.Exists(parts[i]) ? new FileInfo(parts[i]).Length : 0L;
                if (length != expected[i])
                {
                    throw new IOException("分段长度不完整: " + (i + 1) + "/" + parts.Length
                            + " (" + length + "/" + expected[i] + ")");
                }
            }
        }

        private static string AssembleParts(string key, string[] parts, int count, long total)
        {
            string temp = DownloadCache.TempPath(key, "assembled.tmp");
            TryDelete(temp);
            using (FileStream output = new FileStream(temp, FileMode.Create, FileAccess.Write, FileShare.None))
            {
                byte[] buffer = new byte[65536];
                for (int i = 0; i < count; i++) CopyFileInto(parts[i], output, buffer);
                output.Flush();
            }
            if (new FileInfo(temp).Length != total)
            {
                TryDelete(temp);
                throw new IOException("分段合并后大小不符");
            }
            return temp;
        }

        private static void CopyFileInto(string path, FileStream output, byte[] buffer)
        {
            using (FileStream input = new FileStream(path, FileMode.Open, FileAccess.Read, FileShare.Read))
            {
                int read;
                while ((read = input.Read(buffer, 0, buffer.Length)) > 0) output.Write(buffer, 0, read);
            }
        }

        private static void DownloadSegmentWithSources(List<string> sourceOrder, int healthyCount, int segmentIndex,
                long start, long end, string part, long expected, long[] done, Action<long> progress,
                Func<bool> isCancelled, int[] retries)
        {
            long written = File.Exists(part) ? new FileInfo(part).Length : 0L;
            if (written > expected)
            {
                TryDelete(part);
                written = 0L;
            }
            int count = sourceOrder.Count;
            int startSource = healthyCount > 0 ? (segmentIndex % healthyCount) : 0;
            Exception last = null;
            int attempt = 0;
            while (written < expected && attempt < SegmentAttempts)
            {
                CheckCancel(isCancelled);
                long onDisk = File.Exists(part) ? new FileInfo(part).Length : 0L;
                if (onDisk < written)
                {
                    Interlocked.Add(ref done[0], onDisk - written);
                    written = onDisk;
                }
                string url = sourceOrder[(startSource + attempt) % count];
                attempt++;
                try
                {
                    DownloadRangeOnce(url, part, start, end, written, delegate(int bytes)
                    {
                        written += bytes;
                        long current = Interlocked.Add(ref done[0], bytes);
                        progress(current);
                    }, isCancelled);
                    if (written < expected) last = new IOException("分段不完整: " + written + "/" + expected);
                }
                catch (OperationCanceledException) { throw; }
                catch (Exception failure)
                {
                    last = failure;
                    if (written < expected) Interlocked.Increment(ref retries[0]);
                }
                if (written < expected && attempt < SegmentAttempts) SleepQuiet(150 * attempt);
            }
            if (written < expected)
            {
                throw new IOException("分段 " + segmentIndex + " 下载失败: "
                        + (last != null ? last.Message : "unknown"), last);
            }
        }

        private static void SleepQuiet(int milliseconds)
        {
            try { Thread.Sleep(milliseconds); } catch (Exception) { }
        }

        private static void DownloadRangeOnce(string url, string part, long start, long end, long alreadyWritten,
                Action<int> onBytes, Func<bool> isCancelled)
        {
            long totalLength = end - start + 1;
            if (alreadyWritten >= totalLength) return;
            long requestStart = start + alreadyWritten;
            HttpWebRequest request = TlsBootstrap.CreateRequest(url, SegmentTimeoutMs, SegmentTimeoutMs);
            request.AddRange(requestStart, end);
            using (HttpWebResponse response = (HttpWebResponse)request.GetResponse())
            using (Stream stream = response.GetResponseStream())
            {
                if (response.StatusCode != HttpStatusCode.PartialContent)
                {
                    throw new IOException("服务器未返回 206 分段响应");
                }
                long remaining = totalLength - alreadyWritten;
                if (response.ContentLength >= 0 && response.ContentLength != remaining)
                {
                    throw new IOException("分段长度不符: " + response.ContentLength + "/" + remaining);
                }
                using (FileStream file = new FileStream(part, alreadyWritten == 0 ? FileMode.Create : FileMode.Append,
                        FileAccess.Write, FileShare.None))
                {
                    byte[] buffer = new byte[32768];
                    int read;
                    while ((read = stream.Read(buffer, 0, buffer.Length)) > 0)
                    {
                        CheckCancel(isCancelled);
                        file.Write(buffer, 0, read);
                        if (onBytes != null) onBytes(read);
                    }
                    file.Flush();
                }
            }
        }

        private static string FormatEta(double seconds)
        {
            if (seconds < 1.0) return "<1s";
            if (seconds < 60.0) return (int)Math.Ceiling(seconds) + "s";
            int minutes = (int)(seconds / 60.0);
            int rest = (int)(seconds % 60.0);
            return minutes + "m" + rest.ToString("00") + "s";
        }
    }
}
