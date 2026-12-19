using System;
using System.Collections.Generic;

namespace GalaxyKernelCore.Baking
{
    public enum BakeQualityTier
    {
        Safe,
        Balanced,
        Extreme
    }

    /// <summary>
    /// Quality tier for a bake job. Mirrors the three UI choices and maps them to the existing
    /// config profile values (safe / aggressive / all) without redefining performance semantics.
    /// </summary>
    public sealed class BakeProfile
    {
        private static readonly BakeProfile SafeInstance = new BakeProfile(
            BakeQualityTier.Safe, "safe", "safe", "安全", "仅基础索引/快路径，保守启用优化", false);
        private static readonly BakeProfile BalancedInstance = new BakeProfile(
            BakeQualityTier.Balanced, "balanced", "aggressive", "均衡", "经济调度：在安全基础上启用调度类优化", false);
        private static readonly BakeProfile ExtremeInstance = new BakeProfile(
            BakeQualityTier.Extreme, "extreme", "all", "极限", "全部优化（推荐，默认档）", true);

        private static readonly BakeProfile[] Profiles = new BakeProfile[]
        {
            SafeInstance, BalancedInstance, ExtremeInstance
        };

        public BakeQualityTier Tier { get; private set; }
        public string Id { get; private set; }
        public string PropertyProfile { get; private set; }
        public string DisplayName { get; private set; }
        public string Description { get; private set; }
        public bool IsDefault { get; private set; }

        public bool AllowsAggressiveOptimizations
        {
            get { return Tier != BakeQualityTier.Safe; }
        }

        private BakeProfile(BakeQualityTier tier, string id, string propertyProfile, string displayName,
                            string description, bool isDefault)
        {
            Tier = tier;
            Id = id;
            PropertyProfile = propertyProfile;
            DisplayName = displayName;
            Description = description;
            IsDefault = isDefault;
        }

        public static BakeProfile Safe { get { return SafeInstance; } }
        public static BakeProfile Balanced { get { return BalancedInstance; } }
        public static BakeProfile Extreme { get { return ExtremeInstance; } }
        public static BakeProfile Default { get { return ExtremeInstance; } }

        public static BakeProfile[] All()
        {
            return (BakeProfile[])Profiles.Clone();
        }

        public static BakeProfile FromTier(BakeQualityTier tier)
        {
            switch (tier)
            {
                case BakeQualityTier.Safe:
                    return SafeInstance;
                case BakeQualityTier.Balanced:
                    return BalancedInstance;
                default:
                    return ExtremeInstance;
            }
        }

        public static BakeProfile Parse(string value)
        {
            if (string.IsNullOrEmpty(value)) throw new ArgumentException("profile value is required", "value");
            string key = value.Trim().ToLowerInvariant();
            if (key == "safe" || key == "安全") return SafeInstance;
            if (key == "balanced" || key == "aggressive" || key == "均衡") return BalancedInstance;
            if (key == "extreme" || key == "all" || key == "极限") return ExtremeInstance;
            throw new ArgumentException("unknown bake profile: " + value, "value");
        }

        public string ToPropertyLine()
        {
            return "profile=" + PropertyProfile;
        }

        public override string ToString()
        {
            return Id + " (" + PropertyProfile + "): " + DisplayName;
        }
    }
}
