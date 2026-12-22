using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.IO;
using System.IO.Compression;

namespace GalaxyKernelCore
{
    internal sealed class BundledArchiveInfo
    {
        public string Path;
        public long Size;
        public string Name { get { return string.IsNullOrEmpty(Path) ? string.Empty : System.IO.Path.GetFileName(Path); } }
        public string SizeText { get { return (Size / 1048576.0).ToString("F1") + " MB"; } }
    }

    /// <summary>Finds, extracts and (after a verified install) removes our separate Java/components archive.</summary>
    internal static class BundledArchiveService
    {
        private static readonly string[] RequiredZips = { "jdk25.zip", "fr.zip", "hypernova.zip", "vramoptimizer.zip" };
        private static readonly string[] EmbeddedComponentZips = { "fr.zip", "hypernova.zip", "vramoptimizer.zip" };

        public static BundledArchiveInfo Find(PathOptions paths)
        {
            List<string> roots = new List<string>();
            AddRoot(roots, paths.PackageRoot);
            AddRoot(roots, SafeParent(paths.PackageRoot));
            AddRoot(roots, paths.GameRoot);
            string downloads = System.IO.Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.UserProfile), "Downloads");
            AddRoot(roots, downloads);
            AddRoot(roots, Environment.GetFolderPath(Environment.SpecialFolder.DesktopDirectory));
            BundledArchiveInfo best = null;
            foreach (string root in roots)
            {
                string found = FindInRoot(root);
                if (found == null) continue;
                FileInfo info = new FileInfo(found);
                if (!info.Exists) continue;
                if (best == null || info.LastWriteTimeUtc > File.GetLastWriteTimeUtc(best.Path))
                {
                    best = new BundledArchiveInfo(); best.Path = info.FullName; best.Size = info.Length;
                }
            }
            return best;
        }

        private static void AddRoot(List<string> roots, string dir)
        {
            if (string.IsNullOrEmpty(dir)) return;
            string full;
            try { full = System.IO.Path.GetFullPath(dir); } catch { return; }
            foreach (string existing in roots) if (string.Equals(existing, full, StringComparison.OrdinalIgnoreCase)) return;
            if (Directory.Exists(full)) roots.Add(full);
        }

        private static string SafeParent(string dir)
        {
            try { return string.IsNullOrEmpty(dir) ? null : Directory.GetParent(dir).FullName; } catch { return null; }
        }

        private static string FindInRoot(string root)
        {
            if (string.IsNullOrEmpty(root) || !Directory.Exists(root)) return null;
            try
            {
                string[] files = Directory.GetFiles(root, "*.7z");
                string best = null;
                foreach (string file in files) if (LooksLikeBundled(file) && (best == null || string.CompareOrdinal(file, best) < 0)) best = file;
                if (best != null) return best;
                string zip = System.IO.Path.Combine(root, "bundled.zip");
                if (File.Exists(zip)) return zip;
            }
            catch { }
            return null;
        }

        private static bool LooksLikeBundled(string path)
        {
            string name = System.IO.Path.GetFileName(path).ToLowerInvariant();
            if (name == "bundled.7z" || name == "bundled.zip") return true;
            return name.EndsWith(".7z", StringComparison.OrdinalIgnoreCase) && name.Contains("bundled");
        }

        public static bool ExtractToBundled(PathOptions paths, string archivePath, Action<string> log, out string error)
        {
            error = null;
            if (string.IsNullOrEmpty(archivePath) || !File.Exists(archivePath)) { error = "组件压缩包不存在"; return false; }
            if (!LooksLikeBundled(archivePath)) { error = "不是星核组件压缩包: " + archivePath; return false; }
            string temp = System.IO.Path.Combine(System.IO.Path.GetTempPath(), "galaxy-kernel-bundled-" + Guid.NewGuid().ToString("N"));
            try
            {
                Directory.CreateDirectory(temp);
                if (log != null) log("正在解压组件压缩包: " + System.IO.Path.GetFileName(archivePath) + "（" + (new FileInfo(archivePath).Length / 1048576.0).ToString("F1") + " MB）");
                if (archivePath.EndsWith(".zip", StringComparison.OrdinalIgnoreCase)) ZipFile.ExtractToDirectory(archivePath, temp);
                else if (!Extract7z(archivePath, temp, log)) { error = "未找到 7-Zip 或 Windows tar 无法解压该 7z；请安装 7-Zip 或手动解压到程序目录生成 bundled 文件夹"; return false; }
                string source = FindBundledSource(temp);
                if (source == null) { error = "压缩包内未找到 bundled 组件目录（jdk25.zip/fr.zip/...）"; return false; }
                ValidateBundle(source, out error);
                if (error != null) return false;
                string target = System.IO.Path.Combine(paths.PackageRoot, "bundled");
                Directory.CreateDirectory(target);
                CopyDirectory(source, target);
                if (log != null) log("组件压缩包已解压到: " + target);
                return true;
            }
            catch (Exception failure) { error = "解压组件压缩包失败: " + failure.Message; return false; }
            finally { TryDeleteDirectory(temp); }
        }

        private static string FindBundledSource(string temp)
        {
            try
            {
                string[] hits = Directory.GetFiles(temp, "jdk25.zip", SearchOption.AllDirectories);
                if (hits.Length > 0) return System.IO.Path.GetDirectoryName(hits[0]);
                string bundled = System.IO.Path.Combine(temp, "bundled");
                return Directory.Exists(bundled) ? bundled : null;
            }
            catch { return null; }
        }

        private static void ValidateBundle(string source, out string error)
        {
            error = null;
            if (!File.Exists(System.IO.Path.Combine(source, "jdk25.zip"))) { error = "组件压缩包缺少 jdk25.zip"; return; }
            int count = 0;
            foreach (string name in RequiredZips) if (File.Exists(System.IO.Path.Combine(source, name))) count++;
            if (count < 2) error = "组件压缩包内容不完整（至少需要 jdk25.zip 与组件 zip）";
        }

        private static bool Extract7z(string archivePath, string temp, Action<string> log)
        {
            string exe = FindTool("7z.exe");
            if (exe != null)
            {
                if (RunTool(exe, "x -y -o\"" + temp + "\" \"" + archivePath + "\"", 180000, log)) return true;
            }
            string tar = System.IO.Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.System), "tar.exe");
            if (File.Exists(tar))
            {
                if (RunTool(tar, "-xf \"" + archivePath + "\" -C \"" + temp + "\"", 180000, log)) return true;
            }
            return false;
        }

        private static string FindTool(string name)
        {
            string[] candidates =
            {
                System.IO.Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFiles), "7-Zip\\" + name),
                System.IO.Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFilesX86), "7-Zip\\" + name),
                System.IO.Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.System), name)
            };
            foreach (string candidate in candidates) if (File.Exists(candidate)) return candidate;
            string pathVar = Environment.GetEnvironmentVariable("PATH") ?? string.Empty;
            foreach (string dir in pathVar.Split(';'))
            {
                if (string.IsNullOrEmpty(dir)) continue;
                try { string candidate = System.IO.Path.Combine(dir.Trim(), name); if (File.Exists(candidate)) return candidate; } catch { }
            }
            return null;
        }

        private static bool RunTool(string exe, string arguments, int timeoutMs, Action<string> log)
        {
            try
            {
                ProcessStartInfo info = new ProcessStartInfo(exe, arguments);
                info.UseShellExecute = false; info.CreateNoWindow = true; info.RedirectStandardOutput = true; info.RedirectStandardError = true;
                using (Process process = new Process())
                {
                    process.StartInfo = info; process.Start();
                    string output = process.StandardOutput.ReadToEnd() + process.StandardError.ReadToEnd();
                    if (!process.WaitForExit(timeoutMs)) { try { process.Kill(); } catch { } return false; }
                    if (process.ExitCode != 0) { if (log != null) log("解压工具失败: " + Shorten(output)); return false; }
                    return true;
                }
            }
            catch { return false; }
        }

        private static string Shorten(string text)
        {
            if (string.IsNullOrEmpty(text)) return string.Empty;
            string one = text.Replace("\r", " ").Replace("\n", " ").Trim();
            return one.Length > 240 ? one.Substring(0, 240) + "..." : one;
        }

        private static void CopyDirectory(string source, string target)
        {
            Directory.CreateDirectory(target);
            foreach (string dir in Directory.GetDirectories(source, "*", SearchOption.AllDirectories))
            {
                string rel = dir.Substring(source.Length).TrimStart(PathSeparatorChars);
                Directory.CreateDirectory(System.IO.Path.Combine(target, rel));
            }
            foreach (string file in Directory.GetFiles(source, "*", SearchOption.AllDirectories))
            {
                string rel = file.Substring(source.Length).TrimStart(PathSeparatorChars);
                string dest = System.IO.Path.Combine(target, rel);
                string parent = System.IO.Path.GetDirectoryName(dest); if (!string.IsNullOrEmpty(parent)) Directory.CreateDirectory(parent);
                File.Copy(file, dest, true);
            }
        }

        private static readonly char[] PathSeparatorChars = { '\\', '/' };

        public static bool IsFullyInstalled(PathOptions paths)
        {
            string root = paths.GameRoot;
            return File.Exists(System.IO.Path.Combine(root, "jdk-25", "bin", "java.exe"))
                && File.Exists(System.IO.Path.Combine(root, "starsector-core", "fr.version.txt"))
                && File.Exists(System.IO.Path.Combine(root, "mods", "hypernova_infinite_engine", "mod_info.json"))
                && File.Exists(System.IO.Path.Combine(root, "mods", "VramOptimizer", "bin", "DDSCreator.exe"));
        }

        public static bool DeleteArchive(PathOptions paths, string archivePath, Action<string> log, out string error)
        {
            error = null;
            if (string.IsNullOrEmpty(archivePath) || !File.Exists(archivePath)) return true;
            if (!LooksLikeBundled(archivePath)) { error = "拒绝删除非组件压缩包: " + archivePath; return false; }
            try
            {
                FileAttributes attributes = File.GetAttributes(archivePath);
                if ((attributes & FileAttributes.ReadOnly) != 0) File.SetAttributes(archivePath, attributes & ~FileAttributes.ReadOnly);
                File.Delete(archivePath);
                if (log != null) log("组件安装成功，已自动移除组件压缩包: " + System.IO.Path.GetFileName(archivePath));
                return true;
            }
            catch (Exception failure) { error = "安装成功但移除组件压缩包失败（请手动删除）: " + failure.Message; return false; }
        }

        public static bool ShouldPrompt(string archivePath)
        {
            try
            {
                string state = PromptStatePath();
                string key = archivePath + "|" + File.GetLastWriteTimeUtc(archivePath).Ticks;
                if (File.Exists(state) && string.Equals(File.ReadAllText(state).Trim(), key, StringComparison.OrdinalIgnoreCase)) return false;
                Directory.CreateDirectory(System.IO.Path.GetDirectoryName(state));
                File.WriteAllText(state, key);
                return true;
            }
            catch { return true; }
        }

        public static bool EnsureExtractedForInstall(PathOptions paths, Action<string> log, out string archivePath)
        {
            archivePath = null;
            string target = System.IO.Path.Combine(paths.PackageRoot, "bundled");
            if (AllEmbeddedComponentsPresent(target)) return false;
            BundledArchiveInfo archive = Find(paths);
            if (archive == null) return false;
            archivePath = archive.Path;
            if (AllBundledZipsPresent(target)) return true;
            string error;
            if (ExtractToBundled(paths, archive.Path, log, out error)) return true;
            if (log != null) log("自动解压组件压缩包失败: " + error);
            archivePath = null; return false;
        }

        private static bool AllBundledZipsPresent(string dir)
        {
            if (!Directory.Exists(dir)) return false;
            foreach (string name in RequiredZips) if (!File.Exists(System.IO.Path.Combine(dir, name))) return false;
            return true;
        }

        private static bool AllEmbeddedComponentsPresent(string dir)
        {
            if (!Directory.Exists(dir)) return false;
            foreach (string name in EmbeddedComponentZips) if (!File.Exists(System.IO.Path.Combine(dir, name))) return false;
            return true;
        }

        private static string PromptStatePath()
        {
            string dir = System.IO.Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "GalaxyKernel");
            return System.IO.Path.Combine(dir, "bundled-prompt.txt");
        }

        private static void TryDeleteDirectory(string dir)
        {
            try { if (Directory.Exists(dir)) Directory.Delete(dir, true); } catch { }
        }
    }
}
