using System;

namespace GalaxyKernelCore.Baking
{
    public enum ComponentKind
    {
        Renderer,
        Mod,
        Tool,
        Runtime
    }

    public enum VersionSourceKind
    {
        MarkerFile,
        ModInfoJson,
        MarkerWithModInfoFallback,
        MarkerOrDirectory,
        ExecutablePresence
    }

    /// <summary>
    /// Read-only metadata for one bakeable component, audited from core/ComponentManager.cs and
    /// core/ComponentTab.cs. Paths are relative to the game root; catalog owns construction.
    /// </summary>
    public sealed class ComponentSpec
    {
        public string Id { get; internal set; }
        public string DisplayName { get; internal set; }
        public string Description { get; internal set; }
        public ComponentKind Kind { get; internal set; }
        public string GithubRepo { get; internal set; }
        public string AssetMatch { get; internal set; }
        public string[] DirectDownloadUrls { get; internal set; }
        public VersionSourceKind VersionSource { get; internal set; }
        public string VersionMarkerPath { get; internal set; }
        public string ModInfoPath { get; internal set; }
        public string[] FallbackPaths { get; internal set; }
        public string[] EntryPaths { get; internal set; }
        public string[] RequiredDirectories { get; internal set; }
        public string[] AgentTokens { get; internal set; }
        public string[] AgentLines { get; internal set; }
        public string EnabledModId { get; internal set; }
        public string InstallDirectory { get; internal set; }
        public string EntryNote { get; internal set; }
        public bool IsBuiltIn { get; internal set; }
        public bool SupportsAutomatedBake { get; internal set; }

        public bool IsGithubHosted
        {
            get { return !string.IsNullOrEmpty(GithubRepo); }
        }

        public string GetLatestReleaseApiUrl()
        {
            if (!IsGithubHosted) return null;
            return "https://api.github.com/repos/" + GithubRepo + "/releases/latest";
        }

        public string GetLatestReleasePageUrl()
        {
            if (!IsGithubHosted) return null;
            return "https://github.com/" + GithubRepo + "/releases/latest";
        }
    }

    /// <summary>Installation/readiness snapshot matching ComponentManager.Status semantics.</summary>
    public sealed class ComponentInstallState
    {
        public ComponentSpec Spec { get; internal set; }
        public string InstalledVersion { get; internal set; }
        public bool EntryPresent { get; internal set; }
        public bool AgentsConfigured { get; internal set; }
        public bool Ready { get; internal set; }

        public string Summary
        {
            get
            {
                if (Ready) return InstalledVersion == null ? "已就绪" : "已就绪（" + InstalledVersion + "）";
                if (InstalledVersion != null) return "版本 " + InstalledVersion + "，但入口/配置不完整";
                return "未安装或未检测到";
            }
        }
    }
}
