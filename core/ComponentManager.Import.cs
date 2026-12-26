using System;
using System.IO;

namespace GalaxyKernelCore
{
    internal static partial class ComponentManager
    {
        public static bool ImportLocalZip(PathOptions paths, string componentId, string zipPath, out string message)
        {
            message = string.Empty;
            string localCopy = null;
            try
            {
                if (string.IsNullOrEmpty(zipPath) || !File.Exists(zipPath))
                {
                    message = "找不到本地压缩包: " + zipPath;
                    return false;
                }
                if (!DownloadCache.IsZipReadable(zipPath))
                {
                    message = "不是有效的 zip 压缩包或已损坏。";
                    return false;
                }
                localCopy = Path.Combine(paths.GameRoot, "local-import-" + Guid.NewGuid().ToString("N").Substring(0, 8) + ".zip");
                File.Copy(zipPath, localCopy, true);
                if (string.Equals(componentId, "fr", StringComparison.OrdinalIgnoreCase))
                {
                    InstallFrZip(paths, localCopy);
                    message = "已从本地压缩包安装 FR";
                }
                else if (string.Equals(componentId, "hypernova", StringComparison.OrdinalIgnoreCase))
                {
                    InstallHypernovaZip(paths, localCopy);
                    message = "已从本地压缩包安装 Hypernova";
                }
                else if (string.Equals(componentId, "vram", StringComparison.OrdinalIgnoreCase))
                {
                    string tag = "local-" + Path.GetFileNameWithoutExtension(zipPath);
                    InstallVramZip(paths, localCopy, tag);
                    message = "已从本地压缩包安装 VramOptimizer";
                }
                else
                {
                    message = "未知组件类型: " + componentId;
                    return false;
                }
                message = message + "（" + Path.GetFileName(zipPath) + "）";
                return true;
            }
            catch (Exception failure)
            {
                message = failure.Message;
                return false;
            }
            finally
            {
                try { if (!string.IsNullOrEmpty(localCopy) && File.Exists(localCopy)) File.Delete(localCopy); } catch { }
            }
        }

        public static bool ClearDownloadCache()
        {
            try { ComponentDownloader.ClearCache(); return true; }
            catch (Exception failure) { Report("清空下载缓存失败: " + failure.Message, 0); return false; }
        }
    }
}
