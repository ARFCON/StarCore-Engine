using System;
using System.Collections.Generic;
using System.IO;
using System.IO.Compression;
using System.Text;
using System.Web.Script.Serialization;

namespace GalaxyKernelShared
{
    internal sealed class CompatStatus
    {
        public bool NeedsFrfix;
        public bool CoreHasFrfix;
        public bool FontCacheApplicable;
        public int FontStaleTotal;
        public int FontStaleDdsMissing;
        public int FontStaleDimension;
        public int FontStaleSourceMissing;
        public List<string> LunaJars = new List<string>();
        public List<string> Warnings = new List<string>();

        public bool Healthy { get { return (!NeedsFrfix || CoreHasFrfix) && FontStaleTotal == 0; } }

        public string Summary
        {
            get
            {
                if (Healthy) return "LunaLib frfix 就绪；字体 DDS 缓存正常";
                List<string> parts = new List<string>();
                if (NeedsFrfix && !CoreHasFrfix) parts.Add("核心 JAR 缺少 frfix/CsvFix.class（LunaLib 需要）");
                if (FontStaleTotal > 0) parts.Add("DDSCache 有 " + FontStaleTotal + " 条过期字体缓存（缺 DDS " + FontStaleDdsMissing + " / 尺寸不符 " + FontStaleDimension + " / 源缺失备份 " + FontStaleSourceMissing + "）");
                return string.Join("；", parts.ToArray());
            }
        }
    }

    internal static class CompatHealth
    {
        public static CompatStatus Inspect(string gameRoot)
        {
            CompatStatus status = new CompatStatus();
            try
            {
                string modsDir = Path.Combine(gameRoot, "mods");
                if (Directory.Exists(modsDir))
                {
                    foreach (string modDir in Directory.GetDirectories(modsDir))
                    {
                        if (!string.Equals(Path.GetFileName(modDir), "Lunalib", StringComparison.OrdinalIgnoreCase)) continue;
                        string jarDir = Path.Combine(modDir, "jars");
                        if (!Directory.Exists(jarDir)) continue;
                        foreach (string jar in Directory.GetFiles(jarDir, "*.jar"))
                        {
                            if (JarReferences(jar, "LunaSettingsLoader.class", "frfix/CsvFix"))
                            {
                                status.NeedsFrfix = true;
                                status.LunaJars.Add(Path.GetFileName(jar));
                            }
                        }
                    }
                }
                string coreJar = Path.Combine(gameRoot, "starsector-core", "starfarer_obf.jar");
                status.CoreHasFrfix = JarHasEntry(coreJar, "frfix/CsvFix.class");
            }
            catch (Exception failure)
            {
                status.Warnings.Add("LUNA_SCAN_ERROR " + failure.Message);
            }
            string meta = Path.Combine(Path.Combine(gameRoot, "mods", "DDSCache"), Path.Combine("starsector-core", "dds_metadata.json"));
            if (File.Exists(meta))
            {
                status.FontCacheApplicable = true;
                try
                {
                    JavaScriptSerializer serializer = new JavaScriptSerializer();
                    serializer.MaxJsonLength = int.MaxValue;
                    object[] entries = serializer.DeserializeObject(File.ReadAllText(meta, Encoding.UTF8)) as object[];
                    if (entries == null)
                    {
                        status.Warnings.Add("FONT_METADATA_INVALID");
                    }
                    else
                    {
                        string gameFull = Path.GetFullPath(gameRoot).TrimEnd('\\', '/');
                        string ddsBase = Path.GetFullPath(Path.Combine(gameRoot, Path.Combine("mods", "DDSCache"))).TrimEnd('\\', '/') + Path.DirectorySeparatorChar;
                        foreach (object item in entries)
                        {
                            IDictionary<string, object> entry = item as IDictionary<string, object>;
                            if (entry == null) continue;
                            string rel = GetString(entry, "RelativeImagePath");
                            string relNorm = rel.Replace('/', '\\');
                            if (!relNorm.StartsWith("graphics\\fonts\\", StringComparison.OrdinalIgnoreCase)) continue;
                            string ddsRaw = GetString(entry, "DDSFilePath");
                            string ddsPath = "";
                            if (ddsRaw.Length > 0)
                            {
                                try { ddsPath = Path.GetFullPath(Path.Combine(gameRoot, ddsRaw.TrimStart('\\', '/').Replace('/', '\\'))); }
                                catch { ddsPath = ""; }
                            }
                            if (ddsPath.Length > 0 && !ddsPath.StartsWith(ddsBase, StringComparison.OrdinalIgnoreCase)) ddsPath = "";
                            if (ddsRaw.Length == 0 || ddsPath.Length == 0 || !File.Exists(ddsPath))
                            {
                                status.FontStaleTotal++;
                                status.FontStaleDdsMissing++;
                                continue;
                            }
                            string modFolder = GetString(entry, "ModFolderName");
                            if (modFolder.Length == 0) modFolder = "starsector-core";
                            string srcRoot = string.Equals(modFolder, "starsector-core", StringComparison.OrdinalIgnoreCase)
                                ? Path.Combine(gameRoot, "starsector-core")
                                : Path.Combine(Path.Combine(gameRoot, "mods"), modFolder);
                            string srcPath = "";
                            try { srcPath = Path.GetFullPath(Path.Combine(srcRoot, relNorm)); }
                            catch { srcPath = ""; }
                            if (srcPath.Length == 0 || !srcPath.StartsWith(gameFull + Path.DirectorySeparatorChar, StringComparison.OrdinalIgnoreCase) || !File.Exists(srcPath))
                            {
                                if (relNorm.IndexOf("_bak", StringComparison.OrdinalIgnoreCase) >= 0 || ddsRaw.IndexOf("_bak", StringComparison.OrdinalIgnoreCase) >= 0)
                                {
                                    status.FontStaleTotal++;
                                    status.FontStaleSourceMissing++;
                                }
                                continue;
                            }
                            int sw, sh, dw, dh;
                            bool srcOk = TryPngSize(srcPath, out sw, out sh);
                            if (!srcOk) continue;
                            bool ddsOk = TryDdsSize(ddsPath, out dw, out dh);
                            int mw = 0, mh = 0;
                            bool mwOk = TryInt(entry, "Width", out mw);
                            bool mhOk = TryInt(entry, "Height", out mh);
                            bool metaOk = mwOk && mhOk;
                            bool mismatch = false;
                            if (ddsOk && (dw != sw || dh != sh)) mismatch = true;
                            if (metaOk && mw > 0 && mh > 0 && (mw != sw || mh != sh)) mismatch = true;
                            if (mismatch)
                            {
                                status.FontStaleTotal++;
                                status.FontStaleDimension++;
                            }
                        }
                    }
                }
                catch (Exception failure)
                {
                    status.Warnings.Add("FONT_METADATA_INVALID " + failure.Message);
                }
            }
            return status;
        }

        private static string GetString(IDictionary<string, object> entry, string key)
        {
            object value;
            if (entry.TryGetValue(key, out value) && value != null) return Convert.ToString(value);
            return "";
        }

        private static bool TryInt(IDictionary<string, object> entry, string key, out int value)
        {
            value = 0;
            object raw;
            if (!entry.TryGetValue(key, out raw) || raw == null) return false;
            try { value = Convert.ToInt32(raw); return true; }
            catch { return false; }
        }

        private static bool JarHasEntry(string jarPath, string entryName)
        {
            try
            {
                if (!File.Exists(jarPath)) return false;
                using (ZipArchive zip = ZipFile.OpenRead(jarPath))
                {
                    foreach (ZipArchiveEntry entry in zip.Entries)
                    {
                        if (string.Equals(entry.FullName, entryName, StringComparison.OrdinalIgnoreCase)) return true;
                    }
                }
            }
            catch { }
            return false;
        }

        private static bool JarReferences(string jarPath, string classSuffix, string needle)
        {
            try
            {
                if (!File.Exists(jarPath)) return false;
                using (ZipArchive zip = ZipFile.OpenRead(jarPath))
                {
                    foreach (ZipArchiveEntry entry in zip.Entries)
                    {
                        if (!entry.FullName.EndsWith(classSuffix, StringComparison.OrdinalIgnoreCase)) continue;
                        using (Stream stream = entry.Open())
                        {
                            using (MemoryStream memory = new MemoryStream())
                            {
                                stream.CopyTo(memory);
                                string text = Encoding.ASCII.GetString(memory.ToArray());
                                if (text.IndexOf(needle, StringComparison.Ordinal) >= 0) return true;
                            }
                        }
                    }
                }
            }
            catch { }
            return false;
        }

        private static byte[] ReadHead(string path, int count)
        {
            try
            {
                using (FileStream stream = new FileStream(path, FileMode.Open, FileAccess.Read, FileShare.ReadWrite))
                {
                    byte[] buffer = new byte[count];
                    int total = 0;
                    while (total < count)
                    {
                        int read = stream.Read(buffer, total, count - total);
                        if (read <= 0) break;
                        total += read;
                    }
                    return total == count ? buffer : null;
                }
            }
            catch { return null; }
        }

        private static bool TryPngSize(string path, out int width, out int height)
        {
            width = 0; height = 0;
            byte[] head = ReadHead(path, 24);
            if (head == null) return false;
            if (head[0] != 0x89 || head[1] != 0x50 || head[2] != 0x4E || head[3] != 0x47) return false;
            width = (head[16] << 24) | (head[17] << 16) | (head[18] << 8) | head[19];
            height = (head[20] << 24) | (head[21] << 16) | (head[22] << 8) | head[23];
            return width > 0 && height > 0;
        }

        private static bool TryDdsSize(string path, out int width, out int height)
        {
            width = 0; height = 0;
            byte[] head = ReadHead(path, 20);
            if (head == null) return false;
            if (head[0] != 0x44 || head[1] != 0x44 || head[2] != 0x53 || head[3] != 0x20) return false;
            height = head[12] | (head[13] << 8) | (head[14] << 16) | (head[15] << 24);
            width = head[16] | (head[17] << 8) | (head[18] << 16) | (head[19] << 24);
            return width > 0 && height > 0;
        }
    }
}
