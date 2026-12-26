using System;
using System.Collections.Generic;
using System.IO;
using System.IO.Compression;
using System.Security.Cryptography;
using System.Text;

namespace GalaxyKernelCore
{
    internal sealed class DownloadCacheState
    {
        public string Url = string.Empty;
        public string Sha256 = string.Empty;
        public long Size;
        public int Segments;
        public long Chunk;
    }

    /// <summary>
    /// Local download cache: verified package.zip + state.txt + resumable segment directory per key
    /// (sha256 when known, otherwise sha256 of the URL). All failures are treated as cache misses.
    /// </summary>
    internal static class DownloadCache
    {
        public const long DefaultMaxBytes = 536870912L;

        internal static string RootOverride = null;

        public static string Root
        {
            get
            {
                if (!string.IsNullOrEmpty(RootOverride)) return RootOverride;
                string text = Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData);
                if (string.IsNullOrEmpty(text)) text = Path.GetTempPath();
                return Path.Combine(text, "GalaxyKernel", "downloads");
            }
        }

        public static string NormalizeSha(string sha)
        {
            if (string.IsNullOrEmpty(sha)) return string.Empty;
            string text = sha.Trim();
            if (text.StartsWith("sha256:", StringComparison.OrdinalIgnoreCase)) text = text.Substring(7);
            if (text.Length != 64) return string.Empty;
            for (int i = 0; i < text.Length; i++)
            {
                char c = text[i];
                bool hex = (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F');
                if (!hex) return string.Empty;
            }
            return text.ToLowerInvariant();
        }

        public static string KeyFor(string url, string expectedSha256)
        {
            string normalized = NormalizeSha(expectedSha256);
            if (normalized.Length == 64) return normalized;
            return Sha256Hex(Encoding.UTF8.GetBytes(url ?? string.Empty));
        }

        public static string DirectoryFor(string key) { return Path.Combine(Root, key); }
        public static string PackagePath(string key) { return Path.Combine(DirectoryFor(key), "package.zip"); }
        public static string StatePath(string key) { return Path.Combine(DirectoryFor(key), "state.txt"); }
        public static string PartsDirectory(string key) { return Path.Combine(DirectoryFor(key), "parts"); }
        public static string TempPath(string key, string name) { return Path.Combine(DirectoryFor(key), name); }

        public static DownloadCacheState LoadState(string key)
        {
            try
            {
                string path = StatePath(key);
                if (!File.Exists(path)) return null;
                DownloadCacheState state = new DownloadCacheState();
                string[] lines = File.ReadAllLines(path);
                for (int i = 0; i < lines.Length; i++) ApplyStateLine(state, lines[i]);
                return state;
            }
            catch (Exception) { return null; }
        }

        private static void ApplyStateLine(DownloadCacheState state, string line)
        {
            int eq = line.IndexOf('=');
            if (eq <= 0) return;
            string name = line.Substring(0, eq).Trim();
            string value = line.Substring(eq + 1).Trim();
            switch (name)
            {
                case "url": state.Url = value; break;
                case "sha256": state.Sha256 = value; break;
                case "size": long.TryParse(value, out state.Size); break;
                case "segments": int.TryParse(value, out state.Segments); break;
                case "chunk": long.TryParse(value, out state.Chunk); break;
            }
        }

        public static void SaveState(string key, DownloadCacheState state)
        {
            Directory.CreateDirectory(DirectoryFor(key));
            StringBuilder builder = new StringBuilder();
            builder.AppendLine("url=" + (state.Url ?? string.Empty));
            builder.AppendLine("sha256=" + (state.Sha256 ?? string.Empty));
            builder.AppendLine("size=" + state.Size);
            builder.AppendLine("segments=" + state.Segments);
            builder.AppendLine("chunk=" + state.Chunk);
            File.WriteAllText(StatePath(key), builder.ToString(), new UTF8Encoding(false));
        }

        public static bool TryGetVerified(string key, string expectedSha, long expectedSize, out string zipPath, out string note)
        {
            zipPath = PackagePath(key);
            note = null;
            try
            {
                if (!File.Exists(zipPath)) return false;
                DownloadCacheState state = LoadState(key);
                long length = new FileInfo(zipPath).Length;
                long size = expectedSize > 0 ? expectedSize : (state != null ? state.Size : 0);
                if (size > 0 && length != size) return false;
                string sha = NormalizeSha(expectedSha);
                if (sha.Length == 0 && state != null) sha = NormalizeSha(state.Sha256);
                if (sha.Length > 0 && !string.Equals(ComputeSha256(zipPath), sha, StringComparison.OrdinalIgnoreCase))
                {
                    TryDeleteFile(zipPath);
                    return false;
                }
                if (!IsZipReadable(zipPath))
                {
                    TryDeleteFile(zipPath);
                    return false;
                }
                note = sha.Length > 0 ? "cache-verified" : "cache";
                return true;
            }
            catch (Exception) { return false; }
        }

        public static void StoreValidated(string key, string sourcePath, string url, string sha256, long size, int segments, long chunk)
        {
            Directory.CreateDirectory(DirectoryFor(key));
            File.Copy(sourcePath, PackagePath(key), true);
            DownloadCacheState state = new DownloadCacheState();
            state.Url = url ?? string.Empty;
            state.Sha256 = NormalizeSha(sha256);
            state.Size = size;
            state.Segments = segments;
            state.Chunk = chunk;
            SaveState(key, state);
        }

        public static string ComputeSha256(string path)
        {
            using (SHA256 sha = SHA256.Create())
            using (FileStream input = new FileStream(path, FileMode.Open, FileAccess.Read, FileShare.Read))
            {
                return ToHex(sha.ComputeHash(input));
            }
        }

        public static string Sha256Hex(byte[] data)
        {
            using (SHA256 sha = SHA256.Create()) return ToHex(sha.ComputeHash(data));
        }

        private static string ToHex(byte[] data)
        {
            StringBuilder builder = new StringBuilder(data.Length * 2);
            for (int i = 0; i < data.Length; i++) builder.Append(data[i].ToString("x2"));
            return builder.ToString();
        }

        public static bool IsZipReadable(string path)
        {
            try
            {
                if (!File.Exists(path)) return false;
                using (ZipArchive archive = ZipFile.OpenRead(path)) return archive.Entries.Count > 0;
            }
            catch (Exception) { return false; }
        }

        public static void DeleteParts(string key)
        {
            try
            {
                string path = PartsDirectory(key);
                if (Directory.Exists(path)) Directory.Delete(path, true);
            }
            catch (Exception) { }
        }

        public static void DeletePackage(string key)
        {
            try { TryDeleteFile(PackagePath(key)); } catch (Exception) { }
            try { TryDeleteFile(StatePath(key)); } catch (Exception) { }
        }

        public static void ClearAll()
        {
            try { if (Directory.Exists(Root)) Directory.Delete(Root, true); } catch (Exception) { }
        }

        public static void Prune(long maxBytes, string keepKey)
        {
            try
            {
                if (!Directory.Exists(Root)) return;
                List<KeyValuePair<string, long>> candidates = new List<KeyValuePair<string, long>>();
                long total = 0L;
                string[] directories = Directory.GetDirectories(Root);
                for (int i = 0; i < directories.Length; i++)
                {
                    string dir = directories[i];
                    long bytes = PackageBytes(dir);
                    total += bytes;
                    if (!string.Equals(Path.GetFileName(dir), keepKey, StringComparison.OrdinalIgnoreCase))
                    {
                        candidates.Add(new KeyValuePair<string, long>(dir, bytes));
                    }
                }
                candidates.Sort(CompareDirectoriesByWriteTime);
                for (int i = 0; i < candidates.Count && total > maxBytes; i++)
                {
                    try
                    {
                        Directory.Delete(candidates[i].Key, true);
                        total -= candidates[i].Value;
                    }
                    catch (Exception) { }
                }
            }
            catch (Exception) { }
        }

        private static long PackageBytes(string dir)
        {
            string package = Path.Combine(dir, "package.zip");
            return File.Exists(package) ? new FileInfo(package).Length : 0L;
        }

        private static int CompareDirectoriesByWriteTime(KeyValuePair<string, long> a, KeyValuePair<string, long> b)
        {
            return File.GetLastWriteTimeUtc(a.Key).CompareTo(File.GetLastWriteTimeUtc(b.Key));
        }

        private static void TryDeleteFile(string path)
        {
            try { if (File.Exists(path)) File.Delete(path); } catch (Exception) { }
        }
    }
}
