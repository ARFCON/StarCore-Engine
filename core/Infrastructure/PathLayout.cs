using System.IO;

namespace GalaxyKernelCore.Infrastructure
{
    internal static class PathLayout
    {
        public const string DataFolderName = "starcore-data";

        public static string DataRoot(string gameRoot)
        {
            return Path.Combine(gameRoot, DataFolderName);
        }

        public static string BackupsRoot(string gameRoot)
        {
            return Path.Combine(DataRoot(gameRoot), "backups");
        }

        public static string PresetsRoot(string gameRoot)
        {
            return Path.Combine(DataRoot(gameRoot), "presets");
        }

        public static string LogsRoot(string gameRoot)
        {
            return Path.Combine(DataRoot(gameRoot), "logs");
        }

        public static string LockFile(string gameRoot)
        {
            return Path.Combine(DataRoot(gameRoot), "transaction.lock");
        }
    }
}
