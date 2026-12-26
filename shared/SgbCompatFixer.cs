using System;

namespace GalaxyKernelShared
{
    /// <summary>
    /// SGB (XXVIIBattleGroup) 2.0.0 calls getSpriteName("terrain", ...) for four planet textures that
    /// are missing from data/config/settings.json graphics.terrain; getSpriteName only reads the merged
    /// JSON map (it never scans folders), so a new campaign crashes. Thin policy wrapper: shared text
    /// patcher (SpriteMappingCompatFixer) inserts mappings pointing at existing graphics/planets PNGs.
    /// </summary>
    internal static class SgbCompatFixer
    {
        private static readonly SpriteMappingCompatSpec Spec = new SpriteMappingCompatSpec
        {
            ModId = "SGB",
            LegacyFolder = "XXVIIBattleGroup",
            Label = "SGB",
            Section = "terrain",
            AssetDir = "planets",
            Keys = new string[] { "SGB_Ostuon", "SGB_Ostuon_Cloud", "SGB_Ougest", "SGB_Ougest_v2" },
            CreateSectionIfMissing = false
        };

        public static SpriteMappingCompatResult Apply(string gameRoot, Action<string> log)
        {
            return SpriteMappingCompatFixer.Apply(Spec, gameRoot, log);
        }
    }
}
