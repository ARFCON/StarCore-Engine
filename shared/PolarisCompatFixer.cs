using System;

namespace GalaxyKernelShared
{
    /// <summary>
    /// Polaris_Prime 0.4.3 calls setInteractionImage("illustrations", ...) for five system planets
    /// (PLSP_perun/veles/hors/chernobog/belobog) but its data/config/settings.json has no graphics.illustrations
    /// section, so a new campaign crashes on first system generation. Add the five mappings pointing at the
    /// existing graphics/illustrations PNGs; reuse the shared text patcher (backup, idempotent, fail-closed).
    /// </summary>
    internal static class PolarisCompatFixer
    {
        private static readonly SpriteMappingCompatSpec Spec = new SpriteMappingCompatSpec
        {
            ModId = "Polaris_Prime",
            LegacyFolder = "Polaris_Prime",
            Label = "Polaris Prime",
            Section = "illustrations",
            AssetDir = "illustrations",
            Keys = new string[] { "PLSP_perun", "PLSP_veles", "PLSP_hors", "PLSP_chernobog", "PLSP_belobog" },
            CreateSectionIfMissing = true
        };

        public static SpriteMappingCompatResult Apply(string gameRoot, Action<string> log)
        {
            return SpriteMappingCompatFixer.Apply(Spec, gameRoot, log);
        }
    }
}
