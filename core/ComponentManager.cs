using System;
using GalaxyKernelShared;
using System.Collections.Generic;
using System.Diagnostics;
using System.IO;
using System.IO.Compression;
using System.Net;
using System.Text;
using System.Text.RegularExpressions;
using System.Threading;
using System.Windows.Forms;
using GalaxyKernelCore.Game;

namespace GalaxyKernelCore
{
    internal sealed class ComponentStatus
    {
        public string Baked;
        public string Versions;
        public bool AllBaked;
    }

    internal sealed class ReleaseInfo
    {
        public string Tag;
        public string Url;
    }

    internal static class ComponentManager
    {
        private static readonly string[] Mirrors = { "https://gh-proxy.com/", "https://gh.moeyy.xyz/", "https://ghfast.top/", "https://ghproxy.net/" };
        public static Action<string, int> Progress;

        private static void Report(string text, int percent) { if (Progress != null) Progress(text, percent); }

        public static ReleaseInfo Latest(string repo, string assetMatch)
        {
            string json = GetText("https://api.github.com/repos/" + repo + "/releases/latest");
            Match tag = Regex.Match(json, "\"tag_name\"\\s*:\\s*\"([^\"]+)\"");
            if (!tag.Success) throw new InvalidOperationException("latest tag missing for " + repo);
            ReleaseInfo info = new ReleaseInfo(); info.Tag = tag.Groups[1].Value;
            foreach (Match match in Regex.Matches(json, "\"browser_download_url\"\\s*:\\s*\"([^\"]+)\""))
            {
                string prefix = json.Substring(Math.Max(0, match.Index - 2500), Math.Min(2500, match.Index));
                MatchCollection names = Regex.Matches(prefix, "\"name\"\\s*:\\s*\"([^\"]+)\"");
                if (names.Count == 0) continue;
                string name = names[names.Count - 1].Groups[1].Value;
                if (name.IndexOf(assetMatch, StringComparison.OrdinalIgnoreCase) >= 0) { info.Url = match.Groups[1].Value; break; }
            }
            if (info.Url == null) throw new InvalidOperationException("asset not found for " + repo + " / " + assetMatch);
            return info;
        }

        private static string GetText(string url)
        {
            try { return TlsBootstrap.GetText(url, 15000, 3); }
            catch (Exception failure) { throw new InvalidOperationException("GitHub API 请求失败: " + failure.Message, failure); }
        }

        public static string InstalledFr(PathOptions paths)
        {
            string path = Path.Combine(paths.GameRoot, "starsector-core", "fr.version.txt");
            return File.Exists(path) ? File.ReadAllText(path).Trim() : null;
        }

        public static string InstalledHypernova(PathOptions paths)
        {
            string path = Path.Combine(paths.GameRoot, "mods", "hypernova_infinite_engine", "mod_info.json");
            if (!File.Exists(path)) return null;
            string text = File.ReadAllText(path);
            Match major = Regex.Match(text, "\"major\"\\s*:\\s*(\\d+)");
            Match minor = Regex.Match(text, "\"minor\"\\s*:\\s*(\\d+)");
            Match patch = Regex.Match(text, "\"patch\"\\s*:\\s*(\\d+)");
            if (!major.Success || !minor.Success) return null;
            return major.Groups[1].Value + "." + minor.Groups[1].Value + "." + (patch.Success ? patch.Groups[1].Value : "0");
        }

        public static string InstalledVram(PathOptions paths)
        {
            string marker = Path.Combine(paths.GameRoot, "mods", "VramOptimizer", "galaxy-kernel-component-version.txt");
            if (File.Exists(marker)) return File.ReadAllText(marker).Trim();
            string info = Path.Combine(paths.GameRoot, "mods", "VramOptimizer", "mod_info.json");
            if (!File.Exists(info)) return null;
            string text = File.ReadAllText(info);
            Match version = Regex.Match(text, "\"version\"\\s*:\\s*\"([^\"]+)\"");
            return version.Success ? version.Groups[1].Value : "已安装";
        }

        public static string InstalledVramGameVersion(PathOptions paths)
        {
            string info = Path.Combine(paths.GameRoot, "mods", "VramOptimizer", "mod_info.json");
            if (!File.Exists(info)) return null;
            try { return ModInfo.Load(info).GameVersion; }
            catch (Exception) { return null; }
        }

        public static void InstallVram(PathOptions paths, ReleaseInfo release)
        {
            string zip = Path.Combine(paths.GameRoot, "vramoptimizer-latest.zip");
            DownloadFast(release.Url, zip);
            InstallVramZip(paths, zip, release.Tag);
        }

        private static void InstallVramZip(PathOptions paths, string zip, string tag)
        {
            string temp = Path.Combine(paths.GameRoot, "vramoptimizer-extract");
            if (Directory.Exists(temp)) Directory.Delete(temp, true);
            ZipFile.ExtractToDirectory(zip, temp);
            string tool = FindFile(temp, "DDSCreator.exe");
            if (tool == null) throw new InvalidOperationException("VramOptimizer zip 中未找到 DDSCreator.exe");
            string source = Directory.GetParent(Path.GetDirectoryName(tool)).FullName;
            string target = Path.Combine(paths.GameRoot, "mods", "VramOptimizer");
            if (Directory.Exists(target)) Directory.Move(target, target + ".bak-galaxykernel-" + DateTime.Now.ToString("yyyyMMdd-HHmmss"));
            CopyDirectory(source, target);
            File.WriteAllText(Path.Combine(target, "galaxy-kernel-component-version.txt"), tag);
            EnsureEnabledMod(paths, "VramOptimizer");
            Cleanup(zip, temp);
        }

        public static DownloadResult DownloadFast(string url, string destination)
        {
            List<string> candidates = new List<string>();
            if (url.IndexOf("github.com", StringComparison.OrdinalIgnoreCase) >= 0)
            {
                foreach (string mirror in Mirrors) candidates.Add(mirror + url);
            }
            candidates.Add(url);
            string best = null; double bestSpeed = 0;
            foreach (string candidate in candidates)
            {
                double speed = Probe(candidate);
                Report("测试下载源: " + candidate + " " + speed.ToString("F2") + " MB/s", 5);
                if (speed > bestSpeed) { bestSpeed = speed; best = candidate; }
            }
            if (best == null) best = url;
            Report("使用下载源: " + best, 8);
            try { Download(best, destination); return new DownloadResult(best, true, null); }
            catch (Exception failure)
            {
                if (best != url)
                {
                    try { Download(url, destination); return new DownloadResult(url, true, failure.Message); }
                    catch (Exception direct)
                    {
                        throw new InvalidOperationException("下载失败（镜像与直连均失败）。镜像: " + failure.Message + "；直连: " + direct.Message);
                    }
                }
                throw;
            }
        }

        private static double Probe(string url)
        {
            try
            {
                HttpWebRequest request = TlsBootstrap.CreateRequest(url, 6000, 6000);
                request.AddRange(0, 1048575);
                Stopwatch watch = Stopwatch.StartNew();
                using (HttpWebResponse response = (HttpWebResponse)request.GetResponse())
                using (Stream stream = response.GetResponseStream())
                {
                    byte[] buffer = new byte[65536]; int total = 0, read;
                    while ((read = stream.Read(buffer, 0, buffer.Length)) > 0 && total < 1048576) total += read;
                    watch.Stop();
                    return total > 65536 ? total / 1048576.0 / Math.Max(0.001, watch.Elapsed.TotalSeconds) : 0;
                }
            }
            catch { return 0; }
        }

        private static void Download(string url, string destination)
        {
            TlsBootstrap.DownloadFile(url, destination, 30000, 60000, 2, delegate(long done, long total)
            {
                int percent = total > 0 ? (int)(done * 80 / total) + 10 : 30;
                Report("下载中 " + (done / 1048576).ToString("F1") + "/" + (total > 0 ? (total / 1048576).ToString("F1") : "?") + " MB", Math.Min(90, percent));
            });
        }

        public static void InstallFr(PathOptions paths, ReleaseInfo release)
        {
            string zip = Path.Combine(paths.GameRoot, "fr-latest.zip");
            DownloadFast(release.Url, zip);
            InstallFrZip(paths, zip);
        }

        private static void InstallFrZip(PathOptions paths, string zip)
        {
            string temp = CreateExtractDirectory(paths, "fr-extract");
            try
            {
                ExtractZipSafe(zip, temp, "FR");
                string frJar = FindFile(temp, "fr.jar");
                if (frJar == null) throw new InvalidOperationException("FR zip 中未找到 fr.jar（压缩包可能损坏或版本不符）。");
                string coreDir = Path.Combine(paths.GameRoot, "starsector-core");
                CopyDirectory(Path.GetDirectoryName(frJar), coreDir);
            }
            finally { CleanupAfter(zip, temp, "FR"); }
        }

        public static void InstallHypernova(PathOptions paths, ReleaseInfo release)
        {
            string zip = Path.Combine(paths.GameRoot, "hypernova-latest.zip");
            DownloadFast(release.Url, zip);
            InstallHypernovaZip(paths, zip);
        }

        private static void InstallHypernovaZip(PathOptions paths, string zip)
        {
            string temp = CreateExtractDirectory(paths, "hypernova-extract");
            string backup = null;
            try
            {
                ExtractZipSafe(zip, temp, "Hypernova");
                string info = FindFile(temp, "mod_info.json", "hypernova_infinite_engine");
                if (info == null) throw new InvalidOperationException("Hypernova zip 中未找到 mod_info.json（压缩包可能损坏或版本不符）。");
                string source = Path.GetDirectoryName(info);
                string target = Path.Combine(paths.GameRoot, "mods", "hypernova_infinite_engine");
                Dictionary<string, byte[]> savedConfigs = new Dictionary<string, byte[]>(StringComparer.OrdinalIgnoreCase);
                if (Directory.Exists(target))
                {
                    backup = target + ".bak-galaxykernel-" + DateTime.Now.ToString("yyyyMMdd-HHmmss") + "-" + Guid.NewGuid().ToString("N").Substring(0, 6);
                    Directory.Move(target, backup);
                    foreach (string cf in Directory.GetFiles(backup, "*", SearchOption.AllDirectories))
                    {
                        string rel = cf.Substring(backup.Length + 1);
                        if (IsUserConfigRelative(rel)) savedConfigs[rel] = File.ReadAllBytes(cf);
                    }
                }
                try
                {
                    CopyDirectory(source, target);
                    foreach (KeyValuePair<string, byte[]> kv in savedConfigs)
                    {
                        string dest = Path.Combine(target, kv.Key);
                        string dir = Path.GetDirectoryName(dest);
                        if (!Directory.Exists(dir)) Directory.CreateDirectory(dir);
                        File.WriteAllBytes(dest, kv.Value);
                    }
                    EnsureEnabledMod(paths, "hypernova_infinite_engine");
                }
                catch (Exception failure)
                {
                    string restoreError = RestoreOldDirectory(target, backup);
                    if (restoreError != null) throw new InvalidOperationException("Hypernova 安装失败且恢复旧目录失败: " + failure.Message + "；恢复错误: " + restoreError + "；旧目录备份: " + backup, failure);
                    throw;
                }
            }
            finally { CleanupAfter(zip, temp, "Hypernova"); }
        }

        public static bool IsNewer(string installed, string latest)
        {
            if (installed == null) return true;
            if (latest == null) return false;
            string[] left = installed.TrimStart('v', 'V').Split('.');
            string[] right = latest.TrimStart('v', 'V').Split('.');
            int first;
            if (left.Length == 0 || !int.TryParse(left[0], out first)) return true;
            for (int index = 0; index < Math.Max(left.Length, right.Length); index++)
            {
                int a = 0, b = 0;
                if (index < left.Length) int.TryParse(left[index], out a);
                if (index < right.Length) int.TryParse(right[index], out b);
                if (a != b) return a < b;
            }
            return false;
        }

        private static string CreateExtractDirectory(PathOptions paths, string purpose)
        {
            string root = Path.Combine(paths.GameRoot, ".galaxy-kernel-tmp");
            try
            {
                Directory.CreateDirectory(root);
                string dir = Path.Combine(root, purpose + "-" + Process.GetCurrentProcess().Id + "-" + Guid.NewGuid().ToString("N").Substring(0, 8));
                Directory.CreateDirectory(dir);
                return dir;
            }
            catch (Exception failure) { throw BuildFsError("创建临时解压目录", root, failure); }
        }

        private static void CleanupAfter(string zip, string temp, string label)
        {
            try { Cleanup(zip, temp); }
            catch (Exception failure) { Report("清理 " + label + " 临时文件失败（可稍后手动删除）: " + failure.Message, 0); }
        }

        private static void ExtractZipSafe(string zip, string temp, string label)
        {
            try { ZipFile.ExtractToDirectory(zip, temp); }
            catch (Exception failure) { throw BuildFsError("解压 " + label, temp, failure); }
        }

        private static string RestoreOldDirectory(string target, string backup)
        {
            if (string.IsNullOrEmpty(backup) || !Directory.Exists(backup)) return null;
            try
            {
                if (Directory.Exists(target)) DeleteDirectoryRobust(target, "不完整的新目录");
                Directory.Move(backup, target);
                return null;
            }
            catch (Exception failure) { return failure.Message; }
        }

        private static InvalidOperationException BuildFsError(string action, string path, Exception failure)
        {
            string reason;
            if (failure is UnauthorizedAccessException) reason = "访问被拒绝/权限不足（目录可能含只读文件，或被安全软件拦截）";
            else if (failure is PathTooLongException) reason = "路径过长";
            else if (failure is InvalidDataException) reason = "压缩包损坏或格式无效";
            else if (failure is NotSupportedException || failure is ArgumentException) reason = "路径格式无效（含非法字符或卷标问题）";
            else if (failure is IOException) reason = "文件被占用或路径不可访问（请关闭占用 Java/临时目录的程序）";
            else reason = "文件系统错误";
            string message = action + "失败：" + reason + "。路径: " + path;
            if (failure != null && !string.IsNullOrEmpty(failure.Message)) message += "；原始错误: " + failure.Message;
            return new InvalidOperationException(message + "。请确认游戏目录可写（路径可含空格/中文）、关闭占用程序并清除只读属性后重试。", failure);
        }

        public static ComponentStatus Status(PathOptions paths, bool wantFr, bool wantHypernova, bool wantVram)
        {
            ComponentStatus status = new ComponentStatus();
            StringBuilder missing = new StringBuilder(); List<string> versions = new List<string>();
            bool ours = File.Exists(Path.Combine(paths.GameRoot, "starsector-core", "starfarer_obf.jar")) && ModPresent(paths) && LiveBaked(paths);
            if (!ours) missing.Append("GalaxyKernel ");
            versions.Add("GK=" + (ours ? "OK" : "missing"));
            if (wantFr)
            {
                string ver = InstalledFr(paths); bool ok = ver != null && File.Exists(Path.Combine(paths.GameRoot, "starsector-core", "fr.jar"));
                if (!ok) missing.Append("FR "); versions.Add("FR=" + (ver ?? "missing"));
            }
            if (wantHypernova)
            {
                string ver = InstalledHypernova(paths); bool ok = ver != null && File.Exists(Path.Combine(paths.GameRoot, "mods", "hypernova_infinite_engine", "jars", "hypernova.agent.jar"));
                if (!ok) missing.Append("Hypernova "); versions.Add("Hypernova=" + (ver ?? "missing"));
            }
            if (wantVram)
            {
                string ver = InstalledVram(paths); bool ok = ver != null && File.Exists(Path.Combine(paths.GameRoot, "mods", "VramOptimizer", "bin", "DDSCreator.exe"));
                if (!ok) missing.Append("VramOptimizer "); versions.Add("VramOptimizer=" + (ver ?? "missing"));
            }
            status.AllBaked = missing.Length == 0;
            status.Baked = status.AllBaked ? "组件齐全: 是" : "组件齐全: 否（缺失: " + missing.ToString().Trim() + "）";
            status.Versions = string.Join(", ", versions.ToArray());
            return status;
        }

        private static bool LiveBaked(PathOptions paths)
        {
            return EngineVersion.LiveBaked(paths);
        }

        private static bool ModPresent(PathOptions paths)
        {
            return File.Exists(Path.Combine(paths.GameRoot, "mods", "galaxy-kernel", "jars", "galaxy-kernel-mod.jar")) && File.Exists(Path.Combine(paths.GameRoot, "mods", "galaxy-kernel", "agent", "galaxy-kernel-agent.jar"));
        }

        private static bool IsUserConfigRelative(string rel)
        {
            string r = "\\" + rel.Replace('/', '\\');
            return r.IndexOf("\\config\\", StringComparison.OrdinalIgnoreCase) >= 0;
        }
        private static void EnsureEnabledMod(PathOptions paths, string id)
        {
            string path = Path.Combine(paths.GameRoot, "mods", "enabled_mods.json");
            if (!File.Exists(path)) return;
            List<string> ids = EnabledModsStore.Load(path);
            if (ids.Exists(delegate(string existing) { return string.Equals(existing, id, StringComparison.OrdinalIgnoreCase); })) return;
            GameConfig.Backup(path);
            ids.Add(id);
            EnabledModsStore.Save(path, ids);
        }

        private static string FindFile(string root, string fileName, string contains = null)
        {
            foreach (string candidate in Directory.GetFiles(root, fileName, SearchOption.AllDirectories))
            {
                if (contains == null || File.ReadAllText(candidate).IndexOf(contains, StringComparison.OrdinalIgnoreCase) >= 0) return candidate;
            }
            return null;
        }

        private static void CopyMatches(string root, string gameRoot, string fileName, string targetDir)
        {
            string fullTarget = Path.IsPathRooted(targetDir) ? targetDir : Path.Combine(gameRoot, targetDir);
            foreach (string candidate in Directory.GetFiles(root, fileName, SearchOption.AllDirectories))
            {
                Directory.CreateDirectory(fullTarget);
                string target = Path.Combine(fullTarget, Path.GetFileName(candidate));
                if (File.Exists(target)) GameConfig.Backup(target);
                File.Copy(candidate, target, true);
            }
        }

        private static void CopyNative(string root, string targetDir)
        {
            Directory.CreateDirectory(targetDir);
            foreach (string candidate in Directory.GetFiles(root, "*.dll", SearchOption.AllDirectories))
            {
                string target = Path.Combine(targetDir, Path.GetFileName(candidate));
                if (File.Exists(target)) GameConfig.Backup(target);
                File.Copy(candidate, target, true);
            }
        }

        private static void CopyDirectory(string source, string destination)
        {
            Directory.CreateDirectory(destination);
            foreach (string file in Directory.GetFiles(source, "*", SearchOption.AllDirectories))
            {
                string relative = file.Substring(source.Length).TrimStart('\\');
                string target = Path.Combine(destination, relative);
                Directory.CreateDirectory(Path.GetDirectoryName(target));
                if (File.Exists(target)) GameConfig.Backup(target);
                File.Copy(file, target, true);
            }
        }

        private static void Cleanup(string zip, string temp)
        {
            if (!string.IsNullOrEmpty(temp) && Directory.Exists(temp)) DeleteDirectoryRobust(temp, "临时目录");
            if (string.IsNullOrEmpty(zip) || !File.Exists(zip)) return;
            try
            {
                FileAttributes attributes = File.GetAttributes(zip);
                if ((attributes & FileAttributes.ReadOnly) != 0) File.SetAttributes(zip, attributes & ~FileAttributes.ReadOnly);
                File.Delete(zip);
            }
            catch (Exception failure) { throw BuildFsError("清理临时压缩包", zip, failure); }
        }

        private static void ClearReadOnly(string root)
        {
            try { FileAttributes attributes = File.GetAttributes(root); if ((attributes & FileAttributes.ReadOnly) != 0) File.SetAttributes(root, attributes & ~FileAttributes.ReadOnly); } catch { }
            try
            {
                foreach (string file in Directory.GetFiles(root, "*", SearchOption.AllDirectories))
                {
                    try { FileAttributes attributes = File.GetAttributes(file); if ((attributes & FileAttributes.ReadOnly) != 0) File.SetAttributes(file, attributes & ~FileAttributes.ReadOnly); } catch { }
                }
                foreach (string directory in Directory.GetDirectories(root, "*", SearchOption.AllDirectories))
                {
                    try { FileAttributes attributes = File.GetAttributes(directory); if ((attributes & FileAttributes.ReadOnly) != 0) File.SetAttributes(directory, attributes & ~FileAttributes.ReadOnly); } catch { }
                }
            }
            catch { }
        }

        private static void DeleteDirectoryRobust(string path, string label)
        {
            if (string.IsNullOrEmpty(path) || !Directory.Exists(path)) return;
            Exception last = null;
            for (int attempt = 0; attempt < 5; attempt++)
            {
                try { ClearReadOnly(path); Directory.Delete(path, true); return; }
                catch (Exception failure)
                {
                    last = failure;
                    if (attempt < 4) Thread.Sleep(200 * (attempt + 1));
                }
            }
            throw BuildFsError("清理临时目录(" + label + ")", path, last);
        }
    }

    internal sealed class DownloadResult
    {
        public string Source; public bool Ok; public string Note;
        public DownloadResult(string source, bool ok, string note) { Source = source; Ok = ok; Note = note; }
    }
}
