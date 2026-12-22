using System;
using GalaxyKernelShared;
using System.IO;
using System.Windows.Forms;

namespace GalaxyKernelCore
{
    internal sealed class PathOptions
    {
        public string GameRoot;
        public string PackageRoot;
        public string JavaHome;
        public string JavaExe;
        public string Installer;
        public string EnvEntry;
        public string DetectionSource;

        public static PathOptions Detect(string[] args)
        {
            PathOptions options = new PathOptions();
            string argGame = Option(args, "--game-root");
            string argPackage = Option(args, "--package-root");
            string exeDir = Path.GetDirectoryName(Application.ExecutablePath);
            string detected = FindGameRoot(exeDir);
            string savedFile = Path.Combine(exeDir, "galaxy-kernel-game-root.txt");
            string saved = File.Exists(savedFile) ? File.ReadAllText(savedFile).Trim() : null;
            if (argGame != null) { options.GameRoot = argGame; options.DetectionSource = "命令行 --game-root"; }
            else if (saved != null && GameRootLocator.IsGameRoot(saved)) { options.GameRoot = saved; options.DetectionSource = "已保存的游戏目录"; }
            else
            {
                GameRootCandidate hit = GameRootLocator.Detect(exeDir);
                if (hit != null) { options.GameRoot = hit.Root; options.DetectionSource = hit.Source; }
                else { options.GameRoot = detected; options.DetectionSource = "默认路径回退（未自动识别到）"; }
            }
            options.PackageRoot = argPackage != null ? argPackage : FindPackageRoot(exeDir, options.GameRoot);
            options.JavaHome = Path.Combine(options.GameRoot, EnvContract.JavaDirName);
            options.JavaExe = Path.Combine(options.JavaHome, "bin", "java.exe");
            options.Installer = Path.Combine(options.PackageRoot, "scripts", "Install-GalaxyKernel.ps1");
            options.EnvEntry = Path.Combine(options.PackageRoot, "scripts", "Configure-GalaxyEnv.ps1");
            return options;
        }

        public void ApplyGameRoot(string root, string source)
        {
            GameRoot = root; DetectionSource = source;
            JavaHome = Path.Combine(root, EnvContract.JavaDirName);
            JavaExe = Path.Combine(JavaHome, "bin", "java.exe");
        }

        public static GameRootCandidate AutoDetect()
        {
            return GameRootLocator.Detect(Path.GetDirectoryName(Application.ExecutablePath));
        }

        public static void SaveGameRoot(string root)
        {
            string savedFile = Path.Combine(Path.GetDirectoryName(Application.ExecutablePath), "galaxy-kernel-game-root.txt");
            File.WriteAllText(savedFile, root);
        }

        private static string Option(string[] args, string key)
        {
            for (int index = 0; index + 1 < args.Length; index++)
            {
                if (key == args[index]) return args[index + 1];
            }
            return null;
        }

        private static string FindGameRoot(string exeDir)
        {
            if (GameRootLocator.IsGameRoot(exeDir)) return exeDir;
            string baseDir = Path.GetFullPath(exeDir);
            for (int level = 0; level < 5; level++)
            {
                string candidate = Path.Combine(baseDir, "Starsector");
                if (GameRootLocator.IsGameRoot(candidate)) return candidate;
                DirectoryInfo parent = Directory.GetParent(baseDir);
                if (parent == null) break;
                baseDir = parent.FullName;
            }
            string fallback = Path.GetFullPath(Path.Combine(exeDir, "..", "Starsector"));
            return fallback;
        }

        private static string FindPackageRoot(string exeDir, string gameRoot)
        {
            if (File.Exists(Path.Combine(exeDir, "scripts", "Install-GalaxyKernel.ps1"))) return exeDir;
            string parent = Path.GetFullPath(Path.Combine(exeDir, ".."));
            if (File.Exists(Path.Combine(parent, "config", "engine-version.txt")) || File.Exists(Path.Combine(parent, "scripts", "Install-GalaxyKernel.ps1"))) return parent;
            string sibling = Path.GetFullPath(Path.Combine(exeDir, "..", "galaxy-kernel"));
            if (File.Exists(Path.Combine(sibling, "scripts", "Install-GalaxyKernel.ps1"))) return sibling;
            string gameSibling = Path.GetFullPath(Path.Combine(gameRoot, "..", "galaxy-kernel"));
            if (File.Exists(Path.Combine(gameSibling, "scripts", "Install-GalaxyKernel.ps1"))) return gameSibling;
            string[] organized = { Path.GetFullPath(Path.Combine(exeDir, "..", "GalaxyKernel", "package")), Path.GetFullPath(Path.Combine(gameRoot, "..", "GalaxyKernel", "package")) };
            foreach (string candidate in organized)
            {
                if (File.Exists(Path.Combine(candidate, "scripts", "Install-GalaxyKernel.ps1"))) return candidate;
            }
            return exeDir;
        }
    }

}