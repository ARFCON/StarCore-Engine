/*
 * StarCore Engine self-developed Vulkan B (Mesa Zink) module.
 * Copyright (c) 2026 StarCore Engine Contributors (ARFCON / StarCore-Engine).
 * Attribution required when borrowing, copying or adapting this code/design:
 * keep "StarCore Engine / ARFCON" and https://github.com/ARFCON/StarCore-Engine .
 * See docs/VULKAN-ATTRIBUTION.md and the MIT license notice.
 */
package perf.galaxy.render;

import java.awt.Color;

/** Pure in-game copy and state wording for the battle render mode selector (no game API dependency). */
public final class BattleRenderGuidance {
    public static final String TITLE = "星核 · 战斗渲染模式";
    public static final String RECOMMENDATION = "★ 推荐方案（实验）：Vulkan B — Mesa Zink";
    public static final String VULKAN_SUBTITLE = "让《远行星号》通过 Mesa Zink 使用 Vulkan 渲染；这是当前推荐方案（实验）。";
    public static final String VULKAN_OPTION = "★ 推荐方案（实验） · Vulkan B（Mesa Zink）";
    public static final String A_OPTION = "方式 A · 星核 GL 合批";
    public static final String VANILLA_OPTION = "原版 OpenGL";
    public static final String CLOSE_OPTION = "沿用已选方案并关闭";
    public static final String VULKAN_STEPS = "Vulkan B 启动步骤：① 选择 Vulkan B（推荐方案） → ② 保存进度并关闭游戏 → ③ 用星核启动器重启（自动加载 Mesa Zink） → ④ 读取你的正常存档进入生涯 → ⑤ 再进战斗时沿用 Vulkan B（普通遭遇会新生成固定临时存档 save_StarCoreBattleTemp）";
    public static final String VULKAN_NOTE = "Vulkan B 为实验方案；Mesa Zink 不可用或启动失败会自动回退 GL，并在游戏内显示原因。";
    public static final String TEMP_SAVE_NOTE = "普通战役遭遇先保存固定临时存档槽 save_StarCoreBattleTemp（失败只提示、不阻断）；战役任务/直接战斗/模拟战不写临时存档，直接应用已选渲染模式。";
    public static final String ENCOUNTER_TIMING_NOTE = "普通战役遭遇沿用当前已选方案；战斗结束返回战役地图后会再次打开本界面，可确认或更改下一场方案。";
    public static final Color RECOMMEND_COLOR = new Color(255, 196, 64);
    public static final Color WARN_COLOR = new Color(255, 120, 96);
    public static final Color ACTIVE_COLOR = new Color(124, 232, 168);
    public static final Color TEXT_COLOR = new Color(214, 228, 240);
    public static final Color MUTED_COLOR = new Color(160, 180, 196);

    private BattleRenderGuidance() {
    }

    /** Current visible status derived from the live GL probe and persisted render-backend entry. */
    public static final class Status {
        public final String headline;
        public final String detail;
        public final String key;
        public final boolean fallback;
        public final boolean restartRequired;
        public final boolean active;

        Status(final String key, final String headline, final String detail,
               final boolean fallback, final boolean restartRequired, final boolean active) {
            this.key = key;
            this.headline = headline;
            this.detail = detail;
            this.fallback = fallback;
            this.restartRequired = restartRequired;
            this.active = active;
        }
    }

    public static Status status(final String selectedMode, final RenderBackendState.Entry entry, final boolean zinkActive) {
        String mode = normalize(selectedMode);
        if (zinkActive) return statusActive();
        if (entry != null) {
            Status fromEntry = statusFromEntry(mode, entry);
            if (fromEntry != null) return fromEntry;
        }
        return statusPending(mode);
    }

    private static Status statusActive() {
        return new Status("active", "Vulkan B 已生效（Mesa Zink）",
                "当前渲染：" + modeLabel(RenderBackendState.MODE_VULKAN) + "；已通过 GL_RENDERER 检测到 Mesa Zink。",
                false, false, true);
    }

    private static Status statusFromEntry(final String mode, final RenderBackendState.Entry entry) {
        if (RenderBackendState.STATUS_FALLBACK.equals(entry.status)) return statusFallback(entry);
        if (RenderBackendState.STATUS_RESTART_REQUIRED.equals(entry.status)) return statusRestart(entry);
        if (RenderBackendState.STATUS_APPLIED.equals(entry.status)) return statusApplied(mode);
        return null;
    }

    private static Status statusFallback(final RenderBackendState.Entry entry) {
        String reason = reasonLabel(entry.reason);
        return new Status("fallback", "已回退 GL：" + reason,
                "上次选择：" + modeLabel(entry.mode) + "；当前按 GL 渲染。可重新选择 Vulkan B 重试，或改用方式 A/原版。",
                true, false, false);
    }

    private static Status statusRestart(final RenderBackendState.Entry entry) {
        String label = modeLabel(entry.mode);
        boolean toZink = RenderBackendState.BACKEND_VULKAN.equals(entry.backend);
        String headline = toZink ? "Vulkan B 待重启：请关闭游戏并用星核启动器重启"
                : "已切换到 " + label + "，待重启生效";
        String detail = "原因：" + reasonLabel(entry.reason)
                + "；重启后读取你的正常存档进入生涯，再进战斗会沿用该模式（普通遭遇会新生成固定临时存档 save_StarCoreBattleTemp）。";
        return new Status("restart-required", headline, detail, false, true, false);
    }

    private static Status statusApplied(final String mode) {
        String label = modeLabel(mode);
        if (RenderBackendState.MODE_VULKAN.equals(mode)) {
            return new Status("pending", "Vulkan B 尚未生效（当前进程未检测到 Mesa Zink）",
                    "请关闭游戏，用星核启动器重启后再读档。", false, true, false);
        }
        return new Status("applied", label + " 已生效", "当前渲染：" + label + "。", false, false, false);
    }

    private static Status statusPending(final String mode) {
        String label = modeLabel(mode);
        return new Status("pending", "当前选择：" + label,
                "首次选择 Vulkan B 需保存进度并关闭游戏，再用星核启动器重启生效；重启后读取你的正常存档。",
                false, RenderBackendState.MODE_VULKAN.equals(mode), false);
    }


    public static String modeLabel(final String mode) {
        String normalized = normalize(mode);
        if (RenderBackendState.MODE_VULKAN.equals(normalized)) return "Vulkan B（Mesa Zink，实验）";
        if (RenderBackendState.MODE_VANILLA.equals(normalized)) return "原版 OpenGL";
        return "方式 A（星核 GL 合批）";
    }

    public static String reasonLabel(final String reason) {
        String r = reason == null ? "" : reason.trim();
        if (r.isEmpty()) return "未知原因";
        if (r.startsWith("zink-agent-jar-missing")) return "星核启动器找不到 agent JAR（组件缺失）";
        if (r.startsWith("zink-stage-failed")) return "星核启动器暂存 Mesa Zink 驱动失败（组件缺失或校验失败）";
        if (r.startsWith("zink-exit-")) return "上次 Vulkan 启动异常退出（" + r.substring("zink-exit-".length()) + "）";
        if (r.startsWith("zink-launch-failed") || r.equals("launch-failed")) return "Vulkan 启动失败";
        if (r.startsWith("zink-not-active")) return "已请求 Vulkan，但 OpenGL 未报告 Mesa Zink";
        if (r.startsWith("vulkan-payload-missing")) return "未找到 Mesa Zink 组件";
        if (r.startsWith("vulkan-payload-invalid")) return "Mesa Zink 组件校验失败";
        if (r.startsWith("vulkan-loader-missing")) return "缺少 Vulkan loader（vulkan-1.dll）";
        if (r.startsWith("a-unavailable")) return "星核 GL 合批不可用";
        if (r.startsWith("restart-to-zink")) return "等待重启以启用 Mesa Zink";
        if (r.startsWith("zink-active-restart-to-gl")) return "等待重启以切回 GL";
        if (r.startsWith("battle-mode-error")) return "渲染模式初始化异常";
        return r;
    }

    public static String resultNotice(final String mode, final String applied) {
        String result = applied == null ? "" : applied;
        String label = modeLabel(mode);
        if ("vulkan".equals(result)) return "星核渲染：Vulkan B 已生效（Mesa Zink）。";
        if ("a".equals(result)) return "星核渲染：方式 A 已应用（星核 GL 合批）。";
        if ("vanilla".equals(result)) return "星核渲染：原版 OpenGL 已应用。";
        if (result.startsWith("restart-required:vulkan")) {
            return "星核渲染：Vulkan B 已选定，需重启生效。" + VULKAN_STEPS;
        }
        if (result.startsWith("restart-required:")) {
            return "星核渲染：已切换到 " + label + "，需重启生效；请关闭游戏并用星核启动器重启。";
        }
        if (result.startsWith("fallback:")) {
            return "星核渲染回退：已自动回退当前 GL；原因：" + reasonLabel(result.substring("fallback:".length()))
                    + "。详见 galaxy-battle-mode.log。";
        }
        if (result.startsWith("unavailable:")) {
            return "星核渲染模式不可用：" + result.substring("unavailable:".length()) + "；本次沿用当前渲染。";
        }
        return "星核渲染：" + label + " → " + result;
    }

    public static Color resultColor(final String applied) {
        String result = applied == null ? "" : applied;
        if (result.startsWith("fallback:") || result.startsWith("unavailable:")) return WARN_COLOR;
        if (result.startsWith("restart-required:")) return RECOMMEND_COLOR;
        return ACTIVE_COLOR;
    }

    private static String normalize(final String mode) {
        String value = mode == null ? "" : mode.trim().toLowerCase();
        if ("vulkan".equals(value) || "vulkan-zink".equals(value) || "zink".equals(value) || "b".equals(value)) {
            return RenderBackendState.MODE_VULKAN;
        }
        if ("vanilla".equals(value) || "original".equals(value) || "off".equals(value)) {
            return RenderBackendState.MODE_VANILLA;
        }
        return RenderBackendState.MODE_A;
    }
}
