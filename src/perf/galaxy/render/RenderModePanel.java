/*
 * StarCore Engine self-developed Vulkan B (Mesa Zink) module.
 * Copyright (c) 2026 StarCore Engine Contributors (ARFCON / StarCore-Engine).
 * Attribution required when borrowing, copying or adapting this code/design:
 * keep "StarCore Engine / ARFCON" and https://github.com/ARFCON/StarCore-Engine .
 * See docs/VULKAN-ATTRIBUTION.md and the MIT license notice.
 */
package perf.galaxy.render;

/** Game-independent render-mode dialog content: large gold Vulkan B recommendation, steps, status and options. */
public final class RenderModePanel {
    public static final String OPTION_VULKAN = "mode:vulkan";
    public static final String OPTION_A = "mode:a";
    public static final String OPTION_VANILLA = "mode:vanilla";
    public static final String OPTION_CLOSE = "close";

    private RenderModePanel() {
    }

    public static void render(final ModeDialogSurface surface, final String selectedMode,
                              final RenderBackendState.Entry entry, final boolean zinkActive) {
        surface.clearText();
        renderRecommendation(surface, selectedMode, entry, zinkActive);
        renderOptions(surface);
    }

    private static void renderRecommendation(final ModeDialogSurface surface, final String selectedMode,
                                             final RenderBackendState.Entry entry, final boolean zinkActive) {
        surface.setLargeFont();
        surface.addPara(BattleRenderGuidance.RECOMMENDATION, BattleRenderGuidance.RECOMMEND_COLOR);
        surface.highlight(BattleRenderGuidance.RECOMMEND_COLOR, "推荐方案", "Vulkan B");
        surface.setVictorFont();
        surface.addPara(BattleRenderGuidance.VULKAN_SUBTITLE, BattleRenderGuidance.TEXT_COLOR);
        BattleRenderGuidance.Status status = BattleRenderGuidance.status(selectedMode, entry, zinkActive);
        surface.setOrbitronFont();
        surface.addPara("当前选择：" + BattleRenderGuidance.modeLabel(selectedMode) + " ｜ 状态：" + status.headline,
                statusColor(status));
        surface.addPara(status.detail, BattleRenderGuidance.MUTED_COLOR);
        surface.setVictorFont();
        surface.addPara(BattleRenderGuidance.VULKAN_STEPS, BattleRenderGuidance.TEXT_COLOR);
        surface.highlight(BattleRenderGuidance.RECOMMEND_COLOR, "Vulkan B", "save_StarCoreBattleTemp", "星核启动器");
        surface.addPara(BattleRenderGuidance.VULKAN_NOTE, BattleRenderGuidance.MUTED_COLOR);
        surface.addPara(BattleRenderGuidance.TEMP_SAVE_NOTE, BattleRenderGuidance.MUTED_COLOR);
        surface.addPara(BattleRenderGuidance.ENCOUNTER_TIMING_NOTE, BattleRenderGuidance.MUTED_COLOR);
    }

    private static void renderOptions(final ModeDialogSurface surface) {
        surface.addOption(BattleRenderGuidance.VULKAN_OPTION, OPTION_VULKAN, BattleRenderGuidance.RECOMMEND_COLOR);
        surface.addOption(BattleRenderGuidance.A_OPTION, OPTION_A, BattleRenderGuidance.TEXT_COLOR);
        surface.addOption(BattleRenderGuidance.VANILLA_OPTION, OPTION_VANILLA, BattleRenderGuidance.TEXT_COLOR);
        surface.addOption(BattleRenderGuidance.CLOSE_OPTION, OPTION_CLOSE, BattleRenderGuidance.MUTED_COLOR);
        surface.setEscapeOption(BattleRenderGuidance.CLOSE_OPTION, OPTION_CLOSE);
    }

    private static java.awt.Color statusColor(final BattleRenderGuidance.Status status) {
        if (status.fallback) return BattleRenderGuidance.WARN_COLOR;
        if (status.active) return BattleRenderGuidance.ACTIVE_COLOR;
        if (status.restartRequired) return BattleRenderGuidance.RECOMMEND_COLOR;
        return BattleRenderGuidance.TEXT_COLOR;
    }

    /** Maps option data from the dialog to a render mode, or null for close/unknown. */
    public static String modeForOption(final Object optionData) {
        if (!(optionData instanceof String)) return null;
        String data = (String) optionData;
        if (OPTION_VULKAN.equals(data)) return RenderBackendState.MODE_VULKAN;
        if (OPTION_A.equals(data)) return RenderBackendState.MODE_A;
        if (OPTION_VANILLA.equals(data)) return RenderBackendState.MODE_VANILLA;
        return null;
    }

    public static boolean isCloseOption(final Object optionData) {
        return OPTION_CLOSE.equals(optionData);
    }
}
