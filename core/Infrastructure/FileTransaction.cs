using System;
using System.IO;
using System.Security.Cryptography;
using System.Text;

namespace GalaxyKernelCore.Infrastructure
{
    internal static class FileTransaction
    {
        public static void WriteAllTextAtomic(string path, string content)
        {
            EnsureParent(path);
            string temp = path + ".tmp." + Guid.NewGuid().ToString("N");
            try
            {
                File.WriteAllText(temp, content, new UTF8Encoding(false));
                Replace(temp, path);
            }
            finally
            {
                if (File.Exists(temp)) File.Delete(temp);
            }
        }

        public static string Sha256(string path)
        {
            if (!File.Exists(path)) return string.Empty;
            using (SHA256 sha = SHA256.Create())
            using (FileStream stream = File.OpenRead(path))
            {
                return BitConverter.ToString(sha.ComputeHash(stream)).Replace("-", string.Empty);
            }
        }

        public static void CopyAtomic(string source, string destination)
        {
            EnsureParent(destination);
            string temp = destination + ".tmp." + Guid.NewGuid().ToString("N");
            try
            {
                File.Copy(source, temp, true);
                Replace(temp, destination);
            }
            finally
            {
                if (File.Exists(temp)) File.Delete(temp);
            }
        }

        private static void Replace(string temp, string path)
        {
            if (File.Exists(path)) File.Replace(temp, path, null);
            else File.Move(temp, path);
        }

        private static void EnsureParent(string path)
        {
            string parent = Path.GetDirectoryName(path);
            if (!string.IsNullOrEmpty(parent)) Directory.CreateDirectory(parent);
        }
    }
}
