using System;
using System.Collections.Generic;
using System.IO;
using System.Text;

namespace GalaxyKernelCore.Infrastructure
{
    internal sealed class BackupEntry
    {
        public string SourcePath { get; set; }
        public string BackupFile { get; set; }
        public string Sha256 { get; set; }
        public bool Existed { get; set; }
    }

    internal sealed class BackupManifest
    {
        public string Id { get; set; }
        public string Label { get; set; }
        public string CreatedAt { get; set; }
        public List<BackupEntry> Files { get; set; }
    }

    internal sealed class BackupStore
    {
        private readonly BackupManifest manifest;
        private readonly string directory;

        public string DirectoryPath { get { return directory; } }
        public string Id { get { return manifest.Id; } }

        public BackupStore(string gameRoot, string label)
        {
            string stamp = DateTime.Now.ToString("yyyyMMdd-HHmmss-fff");
            manifest = new BackupManifest();
            manifest.Id = stamp + "-" + Sanitize(label);
            manifest.Label = label;
            manifest.CreatedAt = DateTime.Now.ToString("o");
            manifest.Files = new List<BackupEntry>();
            directory = Path.Combine(PathLayout.BackupsRoot(gameRoot), manifest.Id);
            Directory.CreateDirectory(directory);
        }

        public void SaveFile(string sourcePath, string logicalName)
        {
            BackupEntry entry = new BackupEntry();
            entry.SourcePath = sourcePath;
            entry.BackupFile = logicalName;
            entry.Existed = File.Exists(sourcePath);
            if (entry.Existed)
            {
                string target = Path.Combine(directory, logicalName);
                string parent = Path.GetDirectoryName(target);
                if (!string.IsNullOrEmpty(parent)) Directory.CreateDirectory(parent);
                File.Copy(sourcePath, target, true);
                entry.Sha256 = FileTransaction.Sha256(target);
            }
            manifest.Files.Add(entry);
        }

        public void Commit()
        {
            FileTransaction.WriteAllTextAtomic(Path.Combine(directory, "manifest.json"), Json.Serialize(manifest));
        }

        public void Restore()
        {
            RestoreEntries(manifest, directory);
        }

        public static BackupManifest ReadManifest(string backupDirectory)
        {
            BackupManifest value = Json.Deserialize<BackupManifest>(File.ReadAllText(Path.Combine(backupDirectory, "manifest.json")));
            if (value == null || value.Files == null) throw new InvalidOperationException("备份清单无效: " + backupDirectory);
            return value;
        }

        public static void RestoreDirectory(string backupDirectory)
        {
            RestoreEntries(ReadManifest(backupDirectory), backupDirectory);
        }

        private static void RestoreEntries(BackupManifest manifest, string directory)
        {
            // Validate every backup before touching live files: no partial restore on a bad manifest.
            foreach (BackupEntry entry in manifest.Files)
            {
                if (!entry.Existed) continue;
                string backupFile = Path.Combine(directory, entry.BackupFile);
                if (!File.Exists(backupFile)) throw new InvalidOperationException("备份文件缺失: " + entry.BackupFile);
                if (!string.IsNullOrEmpty(entry.Sha256))
                {
                    string actual = FileTransaction.Sha256(backupFile);
                    if (!string.Equals(actual, entry.Sha256, StringComparison.OrdinalIgnoreCase))
                        throw new InvalidOperationException("备份文件校验失败(SHA256): " + entry.BackupFile);
                }
            }
            foreach (BackupEntry entry in manifest.Files)
            {
                if (entry.Existed)
                {
                    FileTransaction.CopyAtomic(Path.Combine(directory, entry.BackupFile), entry.SourcePath);
                }
                else if (File.Exists(entry.SourcePath))
                {
                    File.Delete(entry.SourcePath);
                }
            }
        }

        private static string Sanitize(string value)
        {
            StringBuilder builder = new StringBuilder();
            foreach (char c in value ?? "backup")
            {
                builder.Append(char.IsLetterOrDigit(c) || c == '-' || c == '_' ? c : '_');
            }
            return builder.ToString();
        }
    }
}
