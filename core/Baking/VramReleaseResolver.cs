using System;
using System.Collections;
using System.Collections.Generic;
using System.Globalization;
using System.Text;
using GalaxyKernelCore.Infrastructure;

namespace GalaxyKernelCore.Baking
{
    internal sealed class VramReleaseChoice
    {
        public string Tag;
        public string Url;
        public string GameVersion;
        public string Digest;
        public long Size;
        public string AssetName;
    }

    internal sealed class VramReleaseCandidate
    {
        public string Tag;
        public string Url;
        public string Digest;
        public long Size;
        public string AssetName;
    }

    /// <summary>
    /// Resolves the newest official VramOptimizer release whose mod_info.json targets a
    /// game version compatible with the current Starsector install. Only metadata is fetched;
    /// the 50 MB release asset is never downloaded to inspect its version.
    /// </summary>
    internal static class VramReleaseResolver
    {
        private const string ReleasesApi = "https://api.github.com/repos/DeCEll-1/VramOptimizer/releases?per_page=100";
        private const string RawBase = "https://raw.githubusercontent.com/DeCEll-1/VramOptimizer/";
        private const string ContentsApi = "https://api.github.com/repos/DeCEll-1/VramOptimizer/contents/mod_info.json?ref=";
        private const string AssetMatch = "win-x64-sc.zip";

        public static VramReleaseChoice Resolve(string currentGameVersion)
        {
            if (string.IsNullOrEmpty(currentGameVersion) || currentGameVersion.Trim().Length == 0)
                throw new InvalidOperationException("无法确定当前游戏版本，已取消 VramOptimizer 自动安装/更新");
            List<VramReleaseCandidate> candidates = LoadCandidates();
            if (candidates.Count == 0) throw new InvalidOperationException("VramOptimizer 官方发布中未找到 " + AssetMatch + " 资产");
            List<string> tags = new List<string>();
            foreach (VramReleaseCandidate candidate in candidates) tags.Add(candidate.Tag);
            Dictionary<string, string> versions = new Dictionary<string, string>(StringComparer.OrdinalIgnoreCase);
            Func<string, string> read = delegate(string tag)
            {
                string version;
                if (!versions.TryGetValue(tag, out version))
                {
                    version = ReadTagGameVersion(tag);
                    versions[tag] = version;
                }
                return version;
            };
            string selectedTag = VramReleasePolicy.SelectTag(tags, read, currentGameVersion);
            if (selectedTag == null) throw new InvalidOperationException("VramOptimizer 没有兼容当前游戏版本 " + currentGameVersion + " 的官方发布版，已取消自动安装/更新");
            VramReleaseChoice choice = new VramReleaseChoice();
            choice.Tag = selectedTag;
            choice.GameVersion = read(selectedTag);
            VramReleaseCandidate selectedCandidate = FindCandidate(candidates, selectedTag);
            choice.Url = selectedCandidate.Url;
            choice.Digest = selectedCandidate.Digest;
            choice.Size = selectedCandidate.Size;
            choice.AssetName = selectedCandidate.AssetName;
            return choice;
        }

        private static List<VramReleaseCandidate> LoadCandidates()
        {
            string json = TlsBootstrap.GetText(ReleasesApi, 15000, 2);
            List<Dictionary<string, object>> releases = Json.Deserialize<List<Dictionary<string, object>>>(json);
            List<VramReleaseCandidate> result = new List<VramReleaseCandidate>();
            if (releases == null) return result;
            foreach (Dictionary<string, object> release in releases)
            {
                if (release == null || GetBool(release, "draft") || GetBool(release, "prerelease")) continue;
                string tag = GetString(release, "tag_name");
                VramReleaseCandidate candidate = new VramReleaseCandidate();
                candidate.Tag = tag;
                FillAsset(release, candidate);
                if (string.IsNullOrEmpty(tag) || string.IsNullOrEmpty(candidate.Url)) continue;
                result.Add(candidate);
            }
            return result;
        }

        private static void FillAsset(Dictionary<string, object> release, VramReleaseCandidate candidate)
        {
            object raw;
            if (release == null || !release.TryGetValue("assets", out raw)) return;
            IEnumerable assets = raw as IEnumerable;
            if (assets == null) return;
            foreach (object item in assets)
            {
                Dictionary<string, object> asset = item as Dictionary<string, object>;
                if (asset == null) continue;
                string name = GetString(asset, "name");
                if (name == null || name.IndexOf(AssetMatch, StringComparison.OrdinalIgnoreCase) < 0) continue;
                candidate.Url = GetString(asset, "browser_download_url");
                candidate.AssetName = name;
                candidate.Digest = GetString(asset, "digest");
                object rawSize;
                if (asset.TryGetValue("size", out rawSize) && rawSize != null)
                {
                    try { candidate.Size = Convert.ToInt64(rawSize, CultureInfo.InvariantCulture); }
                    catch (Exception) { candidate.Size = 0; }
                }
                break;
            }
        }

        private static VramReleaseCandidate FindCandidate(List<VramReleaseCandidate> candidates, string tag)
        {
            for (int i = 0; i < candidates.Count; i++)
                if (string.Equals(candidates[i].Tag, tag, StringComparison.OrdinalIgnoreCase)) return candidates[i];
            throw new InvalidOperationException("VramOptimizer 选中的发布版缺少下载信息: " + tag);
        }

        private static string ReadTagGameVersion(string tag)
        {
            string rawUrl = RawBase + Uri.EscapeDataString(tag) + "/mod_info.json";
            string json;
            try { json = TlsBootstrap.GetText(rawUrl, 10000, 2); }
            catch (InvalidOperationException rawError)
            {
                if (IsNotFound(rawError)) return null;
                return ReadTagGameVersionFromApi(tag, rawError);
            }
            return ParseGameVersion(tag, json);
        }

        private static string ReadTagGameVersionFromApi(string tag, Exception rawError)
        {
            string url = ContentsApi + Uri.EscapeDataString(tag);
            string json;
            try { json = TlsBootstrap.GetText(url, 10000, 2); }
            catch (InvalidOperationException error)
            {
                if (IsNotFound(error)) return null;
                throw new InvalidOperationException("VramOptimizer " + tag + " 的 mod_info.json 获取失败（raw: " + rawError.Message + "；API: " + error.Message + "）", error);
            }
            Dictionary<string, object> data = Json.Deserialize<Dictionary<string, object>>(json);
            if (data == null) throw new InvalidOperationException("VramOptimizer " + tag + " 的 mod_info.json 元数据无法解析");
            string content = GetString(data, "content");
            if (string.IsNullOrEmpty(content)) throw new InvalidOperationException("VramOptimizer " + tag + " 的 mod_info.json 元数据缺少 content");
            return ParseGameVersion(tag, Encoding.UTF8.GetString(Convert.FromBase64String(content)));
        }

        private static string ParseGameVersion(string tag, string json)
        {
            Dictionary<string, object> info = Json.Deserialize<Dictionary<string, object>>(json);
            if (info == null) throw new InvalidOperationException("VramOptimizer " + tag + " 的 mod_info.json 元数据无法解析");
            return GetString(info, "gameVersion");
        }

        private static bool IsNotFound(Exception error)
        {
            return error != null && error.Message != null && error.Message.IndexOf("HTTP 404", StringComparison.OrdinalIgnoreCase) >= 0;
        }

        private static string GetString(Dictionary<string, object> data, string key)
        {
            object value;
            if (data == null || !data.TryGetValue(key, out value) || value == null) return null;
            return Convert.ToString(value, CultureInfo.InvariantCulture);
        }

        private static bool GetBool(Dictionary<string, object> data, string key)
        {
            object value;
            if (data == null || !data.TryGetValue(key, out value) || value == null) return false;
            try { return Convert.ToBoolean(value, CultureInfo.InvariantCulture); } catch (Exception) { return false; }
        }
    }
}
