using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.IO;
using System.IO.Compression;
using System.Net;
using System.Text;
using System.Text.RegularExpressions;
using System.Threading;
using System.Windows.Forms;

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
            HttpWebRequest request = (HttpWebRequest)WebRequest.Create(url);
            request.UserAgent = "GalaxyKernelCore"; request.Timeout = 15000; request.ReadWriteTimeout = 15000;
            using (HttpWebResponse response = (HttpWebResponse)request.GetResponse())
            using (StreamReader reader = new StreamReader(response.GetResponseStream(), Encoding.UTF8)) return reader.ReadToEnd();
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

        public static void InstallVram(PathOptions paths, ReleaseInfo release)
        {
            string zip = Path.Combine(paths.GameRoot, "vramoptimizer-latest.zip");
            DownloadFast(release.Url, zip);
            string temp = Path.Combine(paths.GameRoot, "vramoptimizer-extract");
            if (Directory.Exists(temp)) Directory.Delete(temp, true);
            ZipFile.ExtractToDirectory(zip, temp);
            string tool = FindFile(temp, "DDSCreator.exe");
            if (tool == null) throw new InvalidOperationException("VramOptimizer zip 中未找到 DDSCreator.exe");
            string source = Directory.GetParent(Path.GetDirectoryName(tool)).FullName;
            string target = Path.Combine(paths.GameRoot, "mods", "VramOptimizer");
            if (Directory.Exists(target)) Directory.Move(target, target + ".bak-galaxykernel-" + DateTime.Now.ToString("yyyyMMdd-HHmmss"));
            CopyDirectory(source, target);
            File.WriteAllText(Path.Combine(target, "galaxy-kernel-component-version.txt"), release.Tag);
            EnsureEnabledMod(paths, "VramOptimizer");
            Cleanup(zip, temp);
        }

        public static string InstalledMiko(PathOptions paths)
        {
            string marker = Path.Combine(paths.GameRoot, "mikohime", "galaxy-kernel-component-version.txt");
            if (File.Exists(marker)) return File.ReadAllText(marker).Trim();
            if (File.Exists(Path.Combine(paths.GameRoot, "Miko_Info.txt")) || Directory.Exists(Path.Combine(paths.GameRoot, "mikohime"))) return "已安装";
            return null;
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
            catch (Exception failure) { if (best != url) { Download(url, destination); return new DownloadResult(url, true, failure.Message); } throw; }
        }

        private static double Probe(string url)
        {
            try
            {
                HttpWebRequest request = (HttpWebRequest)WebRequest.Create(url);
                request.UserAgent = "GalaxyKernelCore"; request.Timeout = 6000; request.ReadWriteTimeout = 6000;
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
            HttpWebRequest request = (HttpWebRequest)WebRequest.Create(url);
            request.UserAgent = "GalaxyKernelCore"; request.Timeout = 30000; request.ReadWriteTimeout = 60000;
            using (HttpWebResponse response = (HttpWebResponse)request.GetResponse())
            using (Stream input = response.GetResponseStream())
            using (FileStream output = new FileStream(destination, FileMode.Create, FileAccess.Write, FileShare.None))
            {
                long total = response.ContentLength; long done = 0; byte[] buffer = new byte[65536]; int read;
                while ((read = input.Read(buffer, 0, buffer.Length)) > 0)
                {
                    output.Write(buffer, 0, read); done += read;
                    int percent = total > 0 ? (int)(done * 80 / total) + 10 : 30;
                    Report("下载中 " + (done / 1048576).ToString("F1") + "/" + (total > 0 ? (total / 1048576).ToString("F1") : "?") + " MB", Math.Min(90, percent));
                }
            }
        }

        public static void InstallFr(PathOptions paths, ReleaseInfo release)
        {
            string zip = Path.Combine(paths.GameRoot, "fr-latest.zip");
            DownloadFast(release.Url, zip);
            string temp = Path.Combine(paths.GameRoot, "fr-extract");
            if (Directory.Exists(temp)) Directory.Delete(temp, true);
            ZipFile.ExtractToDirectory(zip, temp);
            string frJar = FindFile(temp, "fr.jar");
            if (frJar == null) throw new InvalidOperationException("FR zip 中未找到 fr.jar");
            CopyDirectory(Path.GetDirectoryName(frJar), Path.Combine(paths.GameRoot, "starsector-core"));
            EnsureAgent(paths, "-javaagent:fr.jar", "-javaagent:fr-resource-cache-agent.jar");
            Cleanup(zip, temp);
        }

        public static void InstallHypernova(PathOptions paths, ReleaseInfo release)
        {
            string zip = Path.Combine(paths.GameRoot, "hypernova-latest.zip");
            DownloadFast(release.Url, zip);
            string temp = Path.Combine(paths.GameRoot, "hypernova-extract");
            if (Directory.Exists(temp)) Directory.Delete(temp, true);
            ZipFile.ExtractToDirectory(zip, temp);
            string info = FindFile(temp, "mod_info.json", "hypernova_infinite_engine");
            if (info == null) throw new InvalidOperationException("Hypernova zip 中未找到 mod_info.json");
            string source = Path.GetDirectoryName(info);
            string target = Path.Combine(paths.GameRoot, "mods", "hypernova_infinite_engine");
            if (Directory.Exists(target)) Directory.Move(target, target + ".bak-galaxykernel-" + DateTime.Now.ToString("yyyyMMdd-HHmmss"));
            CopyDirectory(source, target);
            EnsureAgent(paths, "-javaagent:../mods/hypernova_infinite_engine/jars/hypernova.agent.jar", "-javaagent:fr.jar");
            EnsureEnabledMod(paths, "hypernova_infinite_engine");
            Cleanup(zip, temp);
        }

        public static void InstallMiko(PathOptions paths, ReleaseInfo release)
        {
            string zip = Path.Combine(paths.GameRoot, "mikohime-latest.zip");
            DownloadFast(release.Url, zip);
            string temp = Path.Combine(paths.GameRoot, "mikohime-extract");
            if (Directory.Exists(temp)) Directory.Delete(temp, true);
            ZipFile.ExtractToDirectory(zip, temp);
            CopyMatches(temp, paths.GameRoot, "mikohime.properties", "mikohime");
            CopyMatches(temp, paths.GameRoot, "miko_jxp.properties", "mikohime");
            CopyMatches(temp, paths.GameRoot, ".rouge_owo", "mikohime");
            CopyNative(temp, Path.Combine(paths.GameRoot, "mikohime", "windows"));
            Directory.CreateDirectory(Path.Combine(paths.GameRoot, "mikohime"));
            File.WriteAllText(Path.Combine(paths.GameRoot, "mikohime", "galaxy-kernel-component-version.txt"), release.Tag);
            EnsureJdk28(paths);
            Cleanup(zip, temp);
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

        public static void EnsureJdk28(PathOptions paths)
        {
            if (File.Exists(paths.JavaExe)) return;
            string zip = Path.Combine(paths.GameRoot, "jdk28-download.zip");
            string[] urls = { "https://api.adoptium.net/v3/binary/latest/28/ga/windows/x64/jdk/hotspot/normal/eclipse", "https://api.adoptium.net/v3/binary/latest/28/ea/windows/x64/jdk/hotspot/normal/eclipse" };
            Exception last = null;
            foreach (string url in urls) { try { DownloadFast(url, zip); last = null; break; } catch (Exception failure) { last = failure; } }
            if (last != null) throw new InvalidOperationException("Java 28 下载失败: " + last.Message);
            string temp = Path.Combine(paths.GameRoot, "jdk28-extract");
            if (Directory.Exists(temp)) Directory.Delete(temp, true);
            ZipFile.ExtractToDirectory(zip, temp);
            string java = FindFile(temp, "java.exe");
            if (java == null) throw new InvalidOperationException("JDK zip 中未找到 bin/java.exe");
            string home = Directory.GetParent(Directory.GetParent(java).FullName).FullName;
            if (Directory.Exists(paths.JavaHome)) Directory.Delete(paths.JavaHome, true);
            Directory.Move(home, paths.JavaHome);
            Cleanup(zip, temp);
        }

        public static ComponentStatus Status(PathOptions paths, bool wantFr, bool wantHypernova, bool wantMiko, bool wantVram)
        {
            ComponentStatus status = new ComponentStatus();
            StringBuilder missing = new StringBuilder(); List<string> versions = new List<string>();
            bool ours = File.Exists(Path.Combine(paths.GameRoot, "starsector-core", "starfarer_obf.jar")) && ModPresent(paths) && LiveBaked(paths);
            if (!ours) missing.Append("GalaxyKernel ");
            versions.Add("GK=" + (ours ? "OK" : "missing"));
            if (wantFr)
            {
                string ver = InstalledFr(paths); bool ok = ver != null && HasAgent(paths, "fr.jar");
                if (!ok) missing.Append("FR "); versions.Add("FR=" + (ver ?? "missing"));
            }
            if (wantHypernova)
            {
                string ver = InstalledHypernova(paths); bool ok = ver != null && File.Exists(Path.Combine(paths.GameRoot, "mods", "hypernova_infinite_engine", "jars", "hypernova.agent.jar")) && HasAgent(paths, "hypernova.agent.jar");
                if (!ok) missing.Append("Hypernova "); versions.Add("Hypernova=" + (ver ?? "missing"));
            }
            if (wantMiko)
            {
                bool ok = File.Exists(paths.JavaExe) && Directory.Exists(Path.Combine(paths.GameRoot, "mikohime"));
                if (!ok) missing.Append("Miko/JDK28 "); versions.Add("Miko=" + (InstalledMiko(paths) ?? "missing"));
            }
            if (wantVram)
            {
                string ver = InstalledVram(paths); bool ok = ver != null && File.Exists(Path.Combine(paths.GameRoot, "mods", "VramOptimizer", "bin", "DDSCreator.exe"));
                if (!ok) missing.Append("VramOptimizer "); versions.Add("VramOptimizer=" + (ver ?? "missing"));
            }
            status.AllBaked = missing.Length == 0;
            status.Baked = status.AllBaked ? "全部烘焙: 是" : "全部烘焙: 否（缺失: " + missing.ToString().Trim() + "）";
            status.Versions = string.Join(", ", versions.ToArray());
            return status;
        }

        private static bool LiveBaked(PathOptions paths)
        {
            string state = Path.Combine(paths.GameRoot, "starsector-core", "starfarer_obf.jar.galaxy-kernel.state");
            return File.Exists(state) && File.ReadAllText(state).IndexOf("profile=all", StringComparison.OrdinalIgnoreCase) >= 0;
        }

        private static bool ModPresent(PathOptions paths)
        {
            return File.Exists(Path.Combine(paths.GameRoot, "mods", "galaxy-kernel", "jars", "galaxy-kernel-mod.jar")) && File.Exists(Path.Combine(paths.GameRoot, "mods", "galaxy-kernel", "agent", "galaxy-kernel-agent.jar"));
        }

        private static bool HasAgent(PathOptions paths, string name)
        {
            string path = Path.Combine(paths.GameRoot, "Miko_Simple.txt");
            return File.Exists(path) && File.ReadAllText(path).IndexOf(name, StringComparison.OrdinalIgnoreCase) >= 0;
        }

        private static void EnsureAgent(PathOptions paths, string line, string before)
        {
            string path = Path.Combine(paths.GameRoot, "Miko_Simple.txt");
            if (!File.Exists(path)) return;
            string text = File.ReadAllText(path);
            if (text.IndexOf(line, StringComparison.OrdinalIgnoreCase) >= 0) return;
            GameConfig.Backup(path);
            if (before != null && text.IndexOf(before, StringComparison.OrdinalIgnoreCase) >= 0) text = text.Replace(before, line + "\r\n" + before);
            else text = text + "\r\n" + line;
            File.WriteAllText(path, text, new UTF8Encoding(false));
        }

        private static void EnsureEnabledMod(PathOptions paths, string id)
        {
            string path = Path.Combine(paths.GameRoot, "mods", "enabled_mods.json");
            if (!File.Exists(path)) return;
            string text = File.ReadAllText(path);
            if (text.IndexOf("\"" + id + "\"", StringComparison.OrdinalIgnoreCase) >= 0) return;
            GameConfig.Backup(path);
            int index = text.IndexOf("[");
            if (index >= 0) text = text.Insert(index + 1, "\r\n    \"" + id + "\",");
            File.WriteAllText(path, text, new UTF8Encoding(false));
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
            if (File.Exists(zip)) File.Delete(zip);
            if (Directory.Exists(temp)) Directory.Delete(temp, true);
        }
    }

    internal sealed class DownloadResult
    {
        public string Source; public bool Ok; public string Note;
        public DownloadResult(string source, bool ok, string note) { Source = source; Ok = ok; Note = note; }
    }
}
