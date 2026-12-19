using System;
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

        public static PathOptions Detect(string[] args)
        {
            PathOptions options = new PathOptions();
            string argGame = Option(args, "--game-root");
            string argPackage = Option(args, "--package-root");
            string exeDir = Path.GetDirectoryName(Application.ExecutablePath);
            string detected = FindGameRoot(exeDir);
            string savedFile = Path.Combine(exeDir, "galaxy-kernel-game-root.txt");
            string saved = File.Exists(savedFile) ? File.ReadAllText(savedFile).Trim() : null;
            if (argGame != null) options.GameRoot = argGame;
            else if (saved != null && File.Exists(Path.Combine(saved, "starsector-core", "starfarer_obf.jar"))) options.GameRoot = saved;
            else options.GameRoot = detected;
            options.PackageRoot = argPackage != null ? argPackage : FindPackageRoot(exeDir, options.GameRoot);
            options.JavaHome = Path.Combine(options.GameRoot, "jdk-28+13");
            options.JavaExe = Path.Combine(options.JavaHome, "bin", "java.exe");
            options.Installer = Path.Combine(options.PackageRoot, "scripts", "Install-GalaxyKernel.ps1");
            return options;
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
            if (File.Exists(Path.Combine(exeDir, "starsector-core", "starfarer_obf.jar"))) return exeDir;
            string baseDir = Path.GetFullPath(exeDir);
            for (int level = 0; level < 5; level++)
            {
                string candidate = Path.Combine(baseDir, "Starsector");
                if (File.Exists(Path.Combine(candidate, "starsector-core", "starfarer_obf.jar"))) return candidate;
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
