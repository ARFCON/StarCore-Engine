using System;
using System.Collections.Generic;
using System.IO;
using System.IO.Compression;
using System.Net;
using System.Net.Sockets;
using System.Text;
using System.Threading;

namespace GalaxyKernelCore.Tests
{
    internal static class ComponentDownloaderTests
    {
        private static int passed;
        private static int failed;

        private static void Main()
        {
            string temp = Path.Combine(Path.GetTempPath(), "gk-downloader-tests-" + Guid.NewGuid().ToString("N"));
            DownloadCache.RootOverride = temp;
            string oldEnv = Environment.GetEnvironmentVariable("GALAXYKERNEL_DOWNLOAD_MIRRORS");
            TestHttpServer server = null;
            try
            {
                server = new TestHttpServer();
                RunGroup("cache", delegate { CacheUnitTests(temp); });
                RunGroup("candidates", delegate { CandidateTests(); });
                RunGroup("single", delegate { SingleDownloadTests(server, temp); });
                RunGroup("segmented", delegate { SegmentedDownloadTests(server, temp); });
                RunGroup("resume", delegate { CancelAndResumeTests(server, temp); });
                RunGroup("validation", delegate { ValidationFallbackTests(server, temp); });
            }
            catch (Exception failure)
            {
                failed++;
                Console.WriteLine("FAIL uncaught: " + failure);
            }
            finally
            {
                if (server != null) server.Dispose();
                DownloadCache.RootOverride = null;
                Environment.SetEnvironmentVariable("GALAXYKERNEL_DOWNLOAD_MIRRORS", oldEnv);
                try { if (Directory.Exists(temp)) Directory.Delete(temp, true); } catch (Exception) { }
            }
            Console.WriteLine("COMPONENT_DOWNLOADER_TESTS passed=" + passed + " failed=" + failed);
            Environment.Exit(failed == 0 ? 0 : 1);
        }

        private static void RunGroup(string name, Action action)
        {
            try { action(); }
            catch (Exception failure) { failed++; Console.WriteLine("FAIL " + name + " threw " + failure.GetType().Name + ": " + failure.Message); }
        }

        private static void Check(bool condition, string name)
        {
            if (condition) { passed++; Console.WriteLine("PASS " + name); }
            else { failed++; Console.WriteLine("FAIL " + name); }
        }

        private static bool SameBytes(byte[] a, byte[] b) { return a != null && b != null && a.Length == b.Length && EqualsSlice(a, b); }
        private static bool EqualsSlice(byte[] a, byte[] b)
        {
            for (int i = 0; i < a.Length; i++) if (a[i] != b[i]) return false;
            return true;
        }

        private static bool Contains(string[] values, string expected)
        {
            for (int i = 0; i < values.Length; i++) if (values[i] == expected) return true;
            return false;
        }

        private static bool HasDuplicate(string[] values)
        {
            for (int i = 0; i < values.Length; i++) for (int j = i + 1; j < values.Length; j++) if (values[i] == values[j]) return true;
            return false;
        }

        private static bool ReportsContain(List<string> reports, string fragment)
        {
            lock (reports) { for (int i = 0; i < reports.Count; i++) if (reports[i].IndexOf(fragment, StringComparison.Ordinal) >= 0) return true; }
            return false;
        }

        private static void CacheUnitTests(string temp)
        {
            DownloadCache.ClearAll();
            Check(DownloadCache.DefaultMaxBytes == 536870912L, "default max bytes is 512MB");
            string sha = DownloadCache.Sha256Hex(Encoding.UTF8.GetBytes("sample"));
            Check(DownloadCache.NormalizeSha("sha256:" + sha.ToUpperInvariant()) == sha, "normalize sha strips prefix and lowercases");
            Check(DownloadCache.NormalizeSha("xyz") == string.Empty, "normalize rejects invalid sha");
            Check(DownloadCache.KeyFor("https://example/x.zip", "sha256:" + sha) == sha, "key uses normalized sha256");
            Check(DownloadCache.KeyFor("https://example/x.zip", null) == DownloadCache.Sha256Hex(Encoding.UTF8.GetBytes("https://example/x.zip")), "key falls back to url hash");
            DownloadCacheState state = new DownloadCacheState(); state.Url = "https://example/x.zip"; state.Sha256 = sha; state.Size = 1234; state.Segments = 16; state.Chunk = 77;
            DownloadCache.SaveState(sha, state);
            DownloadCacheState loaded = DownloadCache.LoadState(sha);
            Check(loaded != null && loaded.Url == state.Url && loaded.Sha256 == sha && loaded.Size == 1234 && loaded.Segments == 16 && loaded.Chunk == 77, "state roundtrips");
            byte[] zip = BuildZip(2048, 7);
            string zipSha = DownloadCache.Sha256Hex(zip);
            string zipPath = Path.Combine(temp, "cache-valid.zip"); File.WriteAllBytes(zipPath, zip);
            DownloadCache.StoreValidated(zipSha, zipPath, "https://example/x.zip", zipSha, zip.Length, 1, 0);
            string hitPath; string hitNote;
            Check(DownloadCache.TryGetVerified(zipSha, zipSha, zip.Length, out hitPath, out hitNote) && hitNote == "cache-verified", "verified cache hit");
            Check(File.Exists(DownloadCache.PackagePath(zipSha)) && File.Exists(DownloadCache.StatePath(zipSha)), "cache files stored");
            Check(!DownloadCache.TryGetVerified(zipSha, new string('0', 64), zip.Length, out hitPath, out hitNote), "sha mismatch cache rejected");
            Check(!File.Exists(DownloadCache.PackagePath(zipSha)), "sha mismatch cache package deleted");
            string badZip = Path.Combine(temp, "bad.zip"); File.WriteAllBytes(badZip, new byte[] { 1, 2, 3, 4 });
            Check(!DownloadCache.IsZipReadable(badZip), "invalid zip rejected");
            string key = "parts-key"; string parts = DownloadCache.PartsDirectory(key); Directory.CreateDirectory(parts); File.WriteAllBytes(Path.Combine(parts, "seg-0.part"), new byte[] { 1 });
            DownloadCache.DeleteParts(key);
            Check(!Directory.Exists(parts), "DeleteParts removes segment directory");
            DownloadCache.DeletePackage(zipSha);
            Check(!File.Exists(DownloadCache.PackagePath(zipSha)) && !File.Exists(DownloadCache.StatePath(zipSha)), "DeletePackage removes package and state");
            DownloadCache.ClearAll();
            for (int i = 0; i < 3; i++)
            {
                string dir = DownloadCache.DirectoryFor("prune-" + i); Directory.CreateDirectory(dir);
                File.WriteAllBytes(Path.Combine(dir, "package.zip"), new byte[100]);
                Directory.SetLastWriteTimeUtc(dir, new DateTime(2026, 1, 1 + i, 0, 0, 0, DateTimeKind.Utc));
            }
            DownloadCache.Prune(250L, "prune-2");
            Check(!Directory.Exists(DownloadCache.DirectoryFor("prune-0")), "prune removes oldest cache entry");
            Check(Directory.Exists(DownloadCache.DirectoryFor("prune-1")) && Directory.Exists(DownloadCache.DirectoryFor("prune-2")), "prune stops under limit and keeps current key");
            DownloadCache.ClearAll();
            Check(!Directory.Exists(DownloadCache.Root) && DownloadCache.Root == temp, "ClearAll removes root and keeps RootOverride");
        }

        private static void CandidateTests()
        {
            Environment.SetEnvironmentVariable("GALAXYKERNEL_DOWNLOAD_MIRRORS", "https://mirror-a.example/, https://mirror-b.example;http://insecure.example;https://mirror-a.example");
            string url = "https://github.com/example/demo/releases/download/v1/demo.zip";
            string[] candidates = ComponentDownloader.BuildCandidates(url);
            Check(Contains(candidates, "https://mirror-a.example/" + url), "custom https env mirror added");
            Check(Contains(candidates, "https://mirror-b.example/" + url), "second custom mirror added");
            Check(!Contains(candidates, "http://insecure.example/" + url), "insecure http mirror ignored");
            Check(candidates[candidates.Length - 1] == url, "direct github url kept last");
            Check(!HasDuplicate(candidates), "candidate list deduped");
            string[] other = ComponentDownloader.BuildCandidates("https://example.org/file.zip");
            Check(Contains(other, "https://example.org/file.zip") && !Contains(other, "https://mirror-a.example/https://example.org/file.zip"), "custom mirrors only for github urls");
            Check(ComponentDownloader.CacheDirectory == DownloadCache.Root, "CacheDirectory mirrors DownloadCache.Root");
            string cacheRoot = DownloadCache.Root; Directory.CreateDirectory(cacheRoot);
            ComponentDownloader.ClearCache();
            Check(!Directory.Exists(cacheRoot), "ClearCache delegates to DownloadCache.ClearAll");
        }

        private static DownloadRequest Request(string url, byte[] data, string[] candidates)
        {
            DownloadRequest request = new DownloadRequest();
            request.Url = url; request.Sha256 = DownloadCache.Sha256Hex(data); request.Size = data.Length;
            request.AssetName = "demo.zip"; request.Candidates = candidates;
            return request;
        }

        private static void SingleDownloadTests(TestHttpServer server, string temp)
        {
            DownloadCache.ClearAll();
            byte[] small = BuildZip(4096, 11);
            server.Add("/small.zip", small);
            string url = server.Url("/small.zip");
            string dest = Path.Combine(temp, "out-small.zip");
            List<string> reports = new List<string>();
            DownloadRequest request = Request(url, small, new string[] { url });
            DownloadResult result = ComponentDownloader.DownloadFast(request, dest, delegate(string text, int pct) { lock (reports) reports.Add(text); }, null);
            Check(result.Ok && result.Source == TlsBootstrap.HostOf(url), "single download succeeds and reports host source");
            Check(result.CachePath == DownloadCache.PackagePath(request.Sha256), "single download returns cache path");
            Check(File.Exists(dest) && SameBytes(small, File.ReadAllBytes(dest)), "single download destination exact bytes");
            Check(ReportsContain(reports, "单连接"), "single fallback path reported");
            int requestsBefore = server.Requests;
            File.Delete(dest);
            DownloadResult hit = ComponentDownloader.DownloadFast(Request(url, small, new string[] { url }), dest, null, null);
            Check(hit.Ok && hit.Source == "cache" && hit.Note == "cache-verified", "second download hits verified cache");
            Check(server.Requests == requestsBefore, "cache hit performs no network request");
            Check(File.Exists(dest) && SameBytes(small, File.ReadAllBytes(dest)), "cache hit copies package to destination");
            DownloadCache.ClearAll();
            server.DisableRange = true;
            try
            {
                byte[] big = BuildZip(2200000, 13);
                server.Add("/norange.zip", big);
                string norangeUrl = server.Url("/norange.zip");
                string norangeDest = Path.Combine(temp, "out-norange.zip");
                DownloadResult fallback = ComponentDownloader.DownloadFast(Request(norangeUrl, big, new string[] { norangeUrl }), norangeDest, null, null);
                Check(fallback.Ok && fallback.Source != "cache" && SameBytes(big, File.ReadAllBytes(norangeDest)), "no-range server falls back to single download");
            }
            finally { server.DisableRange = false; }
        }

        private static void SegmentedDownloadTests(TestHttpServer server, string temp)
        {
            DownloadCache.ClearAll();
            byte[] big = BuildZip(4300000, 17);
            server.Add("/big.zip", big);
            string url = server.Url("/big.zip");
            string dest = Path.Combine(temp, "out-big.zip");
            List<string> reports = new List<string>();
            int before = server.RangeRequests;
            DownloadResult result = ComponentDownloader.DownloadFast(Request(url, big, new string[] { url }), dest,
                    delegate(string text, int pct) { lock (reports) reports.Add(text); }, null);
            Check(result.Ok && result.Source.StartsWith("多源分段 16 连接/1 源"), "segmented download uses 16 connections: " + result.Source);
            Check(server.RangeRequests - before >= 17, "server saw preflight plus 16 range requests");
            Check(SameBytes(big, File.ReadAllBytes(dest)), "segmented destination exact bytes");
            string key = DownloadCache.Sha256Hex(big);
            string tmpZip; string note;
            Check(DownloadCache.TryGetVerified(key, key, big.Length, out tmpZip, out note), "segmented package verified in cache");
            Check(!Directory.Exists(DownloadCache.PartsDirectory(key)), "segmented parts cleaned after success");
            Check(ReportsContain(reports, "并行测速") && ReportsContain(reports, "多源分段"), "segmented progress reports emitted");
            DownloadCache.ClearAll();
        }

        private static void CancelAndResumeTests(TestHttpServer server, string temp)
        {
            byte[] big = BuildZip(2200000, 19);
            server.Add("/resume.zip", big);
            string url = server.Url("/resume.zip");
            string dest = Path.Combine(temp, "out-resume.zip");
            DownloadCache.ClearAll();
            bool cancelled = false;
            try { ComponentDownloader.DownloadFast(Request(url, big, new string[] { url }), dest, null, delegate { return true; }); }
            catch (OperationCanceledException) { cancelled = true; }
            Check(cancelled && !File.Exists(dest), "pre-cancel throws OperationCanceledException without destination");
            string key = DownloadCache.Sha256Hex(big);
            bool stop = false; object gate = new object();
            List<string> reports = new List<string>();
            Action<string, int> reporter = delegate(string text, int pct)
            {
                lock (gate) { reports.Add(text); if (text.StartsWith("下载中", StringComparison.Ordinal)) stop = true; }
            };
            Func<bool> cancel = delegate { lock (gate) return stop; };
            server.DelayMs = 25;
            cancelled = false;
            try { ComponentDownloader.DownloadFast(Request(url, big, new string[] { url }), dest, reporter, cancel); }
            catch (OperationCanceledException) { cancelled = true; }
            finally { server.DelayMs = 0; }
            Check(cancelled, "mid-download cancel throws OperationCanceledException");
            Check(!File.Exists(dest), "cancelled download leaves no destination");
            Check(Directory.Exists(DownloadCache.PartsDirectory(key)) && PartByteCount(DownloadCache.PartsDirectory(key)) > 0, "cancelled segmented download keeps resumable parts");
            List<string> reports2 = new List<string>();
            DownloadResult resumed = ComponentDownloader.DownloadFast(Request(url, big, new string[] { url }), dest,
                    delegate(string text, int pct) { lock (reports2) reports2.Add(text); }, null);
            Check(resumed.Ok && resumed.Source.StartsWith("多源分段"), "resumed download succeeds with segmented path");
            Check(ReportsContain(reports2, "断点续传"), "resume path reported existing parts");
            Check(SameBytes(big, File.ReadAllBytes(dest)), "resumed destination exact bytes");
            Check(!Directory.Exists(DownloadCache.PartsDirectory(key)), "parts cleaned after resumed success");
            DownloadCache.ClearAll();
        }

        private static long PartByteCount(string partsDir)
        {
            long total = 0L; string[] files = Directory.GetFiles(partsDir);
            for (int i = 0; i < files.Length; i++) total += new FileInfo(files[i]).Length;
            return total;
        }

        private static void ValidationFallbackTests(TestHttpServer server, string temp)
        {
            DownloadCache.ClearAll();
            Directory.CreateDirectory(temp);
            byte[] data = BuildZip(8192, 23);
            server.Add("/fallback.zip", data);
            string url = server.Url("/fallback.zip");
            string dest = Path.Combine(temp, "out-fallback.zip");
            DownloadRequest request = Request(url, data, new string[] { url });
            string key = request.Sha256;
            byte[] corrupt = new byte[data.Length]; for (int i = 0; i < corrupt.Length; i++) corrupt[i] = (byte)(i * 31 + 7);
            string corruptFile = Path.Combine(temp, "corrupt-input.zip"); File.WriteAllBytes(corruptFile, corrupt);
            DownloadCache.StoreValidated(key, corruptFile, url, key, data.Length, 0, 0L);
            string zipPath; string note;
            Check(!DownloadCache.TryGetVerified(key, key, data.Length, out zipPath, out note), "corrupt cache package rejected by sha");
            Check(!File.Exists(DownloadCache.PackagePath(key)), "corrupt cache package removed");
            List<string> reports = new List<string>();
            DownloadResult recovered = ComponentDownloader.DownloadFast(request, dest, delegate(string text, int pct) { lock (reports) reports.Add(text); }, null);
            Check(recovered.Ok && recovered.Source != "cache", "corrupt cache falls back to fresh download");
            Check(SameBytes(data, File.ReadAllBytes(dest)), "fallback download exact bytes");
            DownloadCache.ClearAll();
            byte[] tampered = BuildZip(4096, 29);
            server.Add("/tampered.zip", tampered);
            string turl = server.Url("/tampered.zip");
            string tdest = Path.Combine(temp, "out-tampered.zip");
            DownloadRequest bad = new DownloadRequest(); bad.Url = turl; bad.Sha256 = new string('0', 64); bad.Size = tampered.Length; bad.Candidates = new string[] { turl };
            bool shaFailed = false; string message = string.Empty;
            try { ComponentDownloader.DownloadFast(bad, tdest, null, null); }
            catch (InvalidOperationException failure) { shaFailed = true; message = failure.Message; }
            Check(shaFailed && message.IndexOf("SHA256 校验失败", StringComparison.Ordinal) >= 0, "sha mismatch fails with detailed error");
            Check(!File.Exists(tdest) && !File.Exists(DownloadCache.PackagePath(bad.Sha256)), "sha mismatch leaves no destination or cache package");
            DownloadCache.ClearAll();
        }

        private static byte[] BuildZip(int payloadBytes, int seed)
        {
            using (MemoryStream ms = new MemoryStream())
            {
                using (ZipArchive archive = new ZipArchive(ms, ZipArchiveMode.Create, true))
                {
                    ZipArchiveEntry entry = archive.CreateEntry("payload.bin", CompressionLevel.Optimal);
                    using (Stream stream = entry.Open())
                    {
                        byte[] buffer = new byte[8192]; uint state = (uint)(seed == 0 ? 1 : seed); int remaining = payloadBytes;
                        while (remaining > 0)
                        {
                            int n = Math.Min(buffer.Length, remaining);
                            for (int i = 0; i < n; i++) { state ^= state << 13; state ^= state >> 17; state ^= state << 5; buffer[i] = (byte)state; }
                            stream.Write(buffer, 0, n); remaining -= n;
                        }
                    }
                }
                return ms.ToArray();
            }
        }

        private sealed class TestHttpServer : IDisposable
        {
            private readonly TcpListener listener;
            private readonly Thread acceptThread;
            private readonly Dictionary<string, byte[]> files = new Dictionary<string, byte[]>(StringComparer.Ordinal);
            private readonly object sync = new object();
            private readonly int port;
            private volatile bool running = true;
            private int requestCount;
            private int rangeCount;
            private int active;
            private int maxActive;
            public volatile bool DisableRange;
            public volatile int DelayMs;

            public TestHttpServer()
            {
                listener = new TcpListener(IPAddress.Loopback, 0); listener.Start();
                port = ((IPEndPoint)listener.LocalEndpoint).Port;
                acceptThread = new Thread(AcceptLoop); acceptThread.IsBackground = true; acceptThread.Start();
            }

            public void Add(string path, byte[] data) { lock (sync) files[path] = data; }
            public string Url(string path) { return "http://127.0.0.1:" + port + path; }
            public int Requests { get { return Thread.VolatileRead(ref requestCount); } }
            public int RangeRequests { get { return Thread.VolatileRead(ref rangeCount); } }

            private void AcceptLoop()
            {
                while (running)
                {
                    try
                    {
                        TcpClient client = listener.AcceptTcpClient();
                        ThreadPool.QueueUserWorkItem(delegate(object state) { Serve((TcpClient)state); }, client);
                    }
                    catch (Exception) { if (!running) return; }
                }
            }

            private void Serve(TcpClient client)
            {
                int current = Interlocked.Increment(ref active);
                UpdateMax(current);
                try
                {
                    using (client)
                    {
                        client.ReceiveTimeout = 5000; client.SendTimeout = 5000;
                        NetworkStream stream = client.GetStream();
                        string head = ReadHead(stream);
                        if (head != null) ServeRequest(stream, head);
                    }
                }
                catch (Exception) { }
                finally { Interlocked.Decrement(ref active); }
            }

            private void UpdateMax(int current)
            {
                int max;
                do { max = maxActive; } while (current > max && Interlocked.CompareExchange(ref maxActive, current, max) != max);
            }

            private static string ReadHead(Stream stream)
            {
                MemoryStream ms = new MemoryStream(); int last = 0;
                while (ms.Length < 16384)
                {
                    int b = stream.ReadByte(); if (b < 0) return null;
                    ms.WriteByte((byte)b); last = (last << 8) | b;
                    if (last == 0x0D0A0D0A) return Encoding.ASCII.GetString(ms.ToArray());
                }
                return null;
            }

            private void ServeRequest(NetworkStream stream, string head)
            {
                string[] lines = head.Split(new string[] { "\r\n" }, StringSplitOptions.None);
                string[] first = lines[0].Split(' ');
                if (first.Length < 2) return;
                string path = first[1]; int query = path.IndexOf('?'); if (query >= 0) path = path.Substring(0, query);
                string range = null;
                for (int i = 1; i < lines.Length; i++) if (lines[i].StartsWith("Range:", StringComparison.OrdinalIgnoreCase)) range = lines[i].Substring(6).Trim();
                byte[] data; lock (sync) { files.TryGetValue(path, out data); }
                if (data == null) { WriteAscii(stream, "HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"); return; }
                Interlocked.Increment(ref requestCount);
                bool partial = false; int start = 0; int end = data.Length - 1;
                if (range != null && !DisableRange && range.StartsWith("bytes=", StringComparison.OrdinalIgnoreCase))
                {
                    Interlocked.Increment(ref rangeCount); partial = true;
                    string spec = range.Substring(6); int dash = spec.IndexOf('-');
                    long s = 0; long e = data.Length - 1;
                    if (dash >= 0)
                    {
                        long.TryParse(spec.Substring(0, dash), out s);
                        if (spec.Length > dash + 1) long.TryParse(spec.Substring(dash + 1), out e);
                        start = (int)Math.Max(0, Math.Min(data.Length - 1, s));
                        end = (int)Math.Max(start, Math.Min(data.Length - 1, e));
                    }
                }
                int length = end - start + 1;
                string header = "HTTP/1.1 " + (partial ? "206 Partial Content" : "200 OK") + "\r\nContent-Type: application/zip\r\nContent-Length: " + length
                        + (partial ? "\r\nContent-Range: bytes " + start + "-" + end + "/" + data.Length : "")
                        + "\r\nAccept-Ranges: bytes\r\nConnection: close\r\n\r\n";
                WriteAscii(stream, header);
                int pos = start;
                while (pos <= end)
                {
                    int n = Math.Min(8192, end - pos + 1); stream.Write(data, pos, n); pos += n;
                    if (DelayMs > 0) Thread.Sleep(DelayMs);
                }
                stream.Flush();
            }

            private static void WriteAscii(Stream stream, string text)
            {
                byte[] bytes = Encoding.ASCII.GetBytes(text); stream.Write(bytes, 0, bytes.Length);
            }

            public void Dispose()
            {
                running = false; try { listener.Stop(); } catch (Exception) { }
                try { acceptThread.Join(1000); } catch (Exception) { }
            }
        }
    }
}
