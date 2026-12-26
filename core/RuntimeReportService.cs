using System;
using System.Collections.Generic;
using System.IO;
using System.Text;
using GalaxyKernelCore.Game;
using GalaxyKernelCore.Infrastructure;
using GalaxyKernelShared;

namespace GalaxyKernelCore
{
    internal sealed class FeatureStateItem
    {
        public string Name;
        public string State;
        public string Detail;
        public bool Enabled;
    }

    internal sealed class RuntimeReport
    {
        public bool ModEnabled;
        public bool ModInstalled;
        public string ModNotice;
        public string GameRoot;
        public List<FeatureStateItem> Features = new List<FeatureStateItem>();
        public List<FeatureStateItem> Modules = new List<FeatureStateItem>();
        public List<FeatureStateItem> Components = new List<FeatureStateItem>();
        public List<string> Rollbacks = new List<string>();
        public List<string> Disabled = new List<string>();
        public List<string> Todos = new List<string>();
        public string MemorySummary = string.Empty;
        public string MemoryShort = string.Empty;
        public string MemoryState = "未知";
        public string CpuSummary = string.Empty;
        public string CpuShort = string.Empty;
        public string ModuleSummary = string.Empty;
        public string ComponentSummary = string.Empty;
        public string SystemSummary = string.Empty;
        public string SystemShort = string.Empty;
        public string SystemState = "未知";
        public string LastCrashSummary = "上次闪退: 无记录";
        public string LastCrashAvailability = "当前功能可读取";
        public bool HasLastCrash;
        public bool LastCrashMemory;
    }

    /// <summary>Read-only feature visibility, component and error-log report for the uplink panel.</summary>
    internal static class RuntimeReportService
    {
        public const string ModId = "galaxy_kernel";
        public const string ModName = "Galaxy Kernel 多核无损性能优化";

        public static RuntimeReport Build(PathOptions paths)
        {
            RuntimeReport report = new RuntimeReport();
            report.GameRoot = paths.GameRoot;
            PerformanceValues perf = GameConfig.ReadPerformance(paths);
            Dictionary<string, string> raw = ReadRawConfig(GameConfig.PerformancePath(paths));
            string gameRoot = paths.GameRoot;
            string enabledPath = Path.Combine(gameRoot, "mods", "enabled_mods.json");
            List<string> enabled = EnabledModsStore.Load(enabledPath);
            report.ModEnabled = ContainsIgnoreCase(enabled, ModId);
            report.ModInstalled = Directory.Exists(Path.Combine(gameRoot, "mods", "galaxy-kernel"));
            report.ModNotice = report.ModEnabled ? "已启用：" + ModName + " (" + ModId + ")" : (report.ModInstalled ? "已安装但未启用，请在 Mod 管理器启用 " + ModId : "未安装，请先点「一键安装 / 更新」");
            report.Rollbacks = ReadRollbacks(paths);
            string agentPath = Path.Combine(gameRoot, "mods", "galaxy-kernel", "agent", "galaxy-kernel-agent.jar");
            bool agent = File.Exists(agentPath);
            bool liveState = File.Exists(Path.Combine(gameRoot, "starsector-core", "starfarer_obf.jar.galaxy-kernel.state"));
            bool agentOk = agent && liveState;
            bool rbAny = report.Rollbacks.Count > 0;
            bool rbEntity = HasRollback(report.Rollbacks, "entity"); bool rbManager = HasRollback(report.Rollbacks, "manager"); bool rbScript = HasRollback(report.Rollbacks, "script");
            bool rbMarket = HasRollback(report.Rollbacks, "market"); bool rbWave4 = HasRollback(report.Rollbacks, "wave4"); bool rbRender = HasRollback(report.Rollbacks, "render") || HasRollback(report.Rollbacks, "genir"); bool rbFleet = HasRollback(report.Rollbacks, "fleet");
            AddState(report, "优化 Mod", report.ModEnabled, true, false, report.ModNotice);
            AddState(report, "激进并行", perf.AggressiveCampaignParallel, true, rbAny, "aggressiveCampaignParallel=" + BoolText(perf.AggressiveCampaignParallel) + (rbAny ? " / 回退=" + report.Rollbacks.Count : string.Empty));
            bool frameBatch = RawBool(raw, "frameBatch", true);
            AddState(report, "帧级统一批次", frameBatch, agentOk, rbAny, "frameBatch=" + BoolText(frameBatch) + (agentOk ? "" : " / Agent 缺失"));
            bool managerParallel = RawBool(raw, "aggressiveManagerParallel", true) && perf.AggressiveCampaignParallel;
            AddState(report, "人员/派系管理并行", managerParallel, agentOk, rbManager, "aggressiveManagerParallel=" + BoolText(RawBool(raw, "aggressiveManagerParallel", true)));
            bool entityParallel = RawBool(raw, "aggressiveEntityParallel", true) && perf.AggressiveCampaignParallel;
            AddState(report, "实体预跑并行", entityParallel, agentOk, rbEntity, "aggressiveEntityParallel=" + BoolText(RawBool(raw, "aggressiveEntityParallel", true)));
            bool scriptParallel = RawBool(raw, "aggressiveScriptParallel", true) && perf.AggressiveCampaignParallel;
            AddState(report, "脚本并行（实验）", scriptParallel, agentOk, rbScript, "aggressiveScriptParallel=" + BoolText(RawBool(raw, "aggressiveScriptParallel", true)));
            AddState(report, "市场商品并行", perf.MarketCommodityParallel, agentOk, rbMarket, "marketCommodityParallel=" + BoolText(perf.MarketCommodityParallel));
            AddState(report, "跨市场批次并行", perf.BatchCommodityParallel, agentOk, rbMarket, "batchCommodityParallel=" + BoolText(perf.BatchCommodityParallel));
            bool mergeMarket = RawBool(raw, "mergeMarketPhases", true);
            AddState(report, "合并市场阶段", mergeMarket, agentOk, false, "mergeMarketPhases=" + BoolText(mergeMarket));
            AddState(report, "星系 60 槽调度", perf.StarSystemSchedule, agentOk, false, "starSystemSchedule=" + BoolText(perf.StarSystemSchedule));
            AddState(report, "市场事件缓存", perf.MarketEventCache, agentOk, false, "marketEventCache=" + BoolText(perf.MarketEventCache));
            AddState(report, "Agent / Live JAR", agentOk, true, false, agent ? (liveState ? "Agent 已安装 / Live JAR 已转换" : "Live JAR 未转换") : "Agent 缺失");
            bool wave4 = RawBool(raw, "patch.wave4-ai-parallel-loop", true);
            AddState(report, "Wave4 AI 并行", wave4, agentOk, rbWave4, "patch.wave4-ai-parallel-loop=" + BoolText(wave4));
            bool bvh = RawBool(raw, "collisionGridBvh", true) && RawBool(raw, "wave4BvhCertified", true);
            AddState(report, "碰撞 BVH", bvh, agentOk, false, "collisionGridBvh + wave4BvhCertified");
            bool genir = RawBool(raw, "genirBatch", true);
            AddState(report, "渲染命令合批", genir, agentOk, rbRender, "genirBatch=" + BoolText(genir));
            Add(report, "精灵/火焰合批（CT 0.9.5 已退役）", "已退役", "render-sprite-batch + render-engine-flame-batch 已于 Combat Turbo 0.9.5 退役，由渲染命令合批替代，不参与未启用统计", false);
            bool fleetCache = RawBool(raw, "fleetMembership", true) && RawBool(raw, "fleetCounts", true) && RawBool(raw, "fleetStrength", true) && RawBool(raw, "fleetHullMod", true);
            AddState(report, "舰队缓存", fleetCache, agentOk, rbFleet, "membership/counts/strength/hullmod 缓存");
            bool fastMath = RawBool(raw, "fastMathHypot", true) && RawBool(raw, "fastMathNormalizeAngle", true);
            AddState(report, "数学快路径", fastMath, agentOk, false, "Hypot + NormalizeAngle");
            bool fastXml = RawBool(raw, "fastXmlReader", true) && RawBool(raw, "fastXmlWriter", true);
            AddState(report, "XML 读写快路径", fastXml, agentOk, false, "fastXmlReader + fastXmlWriter");
            bool container = RawBool(raw, "objectRepositoryBatch", true) && RawBool(raw, "layeredRendererIndex", true) && RawBool(raw, "combatMembership", true) && RawBool(raw, "frameClock", true);
            AddState(report, "容器/渲染索引", container, agentOk, false, "repositoryBatch + rendererIndex + combatMembership + frameClock");
            bool aux = RawBool(raw, "contrailScratch", true) && RawBool(raw, "factionRelationCache", true) && RawBool(raw, "baseLocationFastAdvance", true) && RawBool(raw, "fleetViewBatch", true);
            AddState(report, "辅助缓存/渲染", aux, agentOk, false, "contrailScratch + factionRelationCache + baseLocationFastAdvance + fleetViewBatch");
            bool impulse = RawBool(raw, "collisionImpulseClamp", true);
            AddState(report, "碰撞冲量钳制", impulse, agentOk, false, "collisionImpulseClamp=" + BoolText(impulse));
            bool listenerFast = RawBool(raw, "patch.listener-range-fastpath.enabled", true);
            bool nativeMarketFast = RawBool(raw, "feature.marketSkipGate", true);
            bool legacyHotspotOff = raw.ContainsKey("hotspotProbe") && !RawBool(raw, "hotspotProbe", true);
            bool nativeMemoryFast = RawBool(raw, "feature.memoryAdvanceFastPath", true) && !legacyHotspotOff;
            bool turboFast = listenerFast && nativeMarketFast && nativeMemoryFast;
            AddState(report, "战役快路径补丁", turboFast, agentOk, false, "listener-range=" + BoolText(listenerFast) + " / marketSkipGate=" + BoolText(nativeMarketFast) + " / memoryAdvanceFastPath=" + BoolText(nativeMemoryFast));
            bool launcherOk; string launcherDetail = CheckLauncher(paths, out launcherOk);
            AddState(report, "JVM 参数净化", true, launcherOk, false, launcherDetail);
            CompatStatus compat = CompatHealth.Inspect(gameRoot);
            AddState(report, "兼容修复", true, compat.Healthy, false, compat.Summary);
            BuildModules(report, agentOk, genir, rbRender, wave4, rbWave4, fastXml);
            BuildComponents(report, paths);
            BuildMemory(report, paths);
            BuildCpu(report, perf);
            BuildSystem(report);
            string marketState = perf.MarketCommodityParallel && perf.BatchCommodityParallel ? "正常" : (perf.MarketCommodityParallel || perf.BatchCommodityParallel ? "部分启用" : "未启用");
            BuildTodos(report, paths, perf, frameBatch, genir, agent, liveState, launcherOk, marketState, compat);
            BuildLastCrash(report, paths, agentOk);

            foreach (FeatureStateItem item in report.Features)
            {
                if (item.State == "未启用" || item.State == "未完成" || item.State == "部分启用" || item.State == "异常" || item.State == "回退" || item.State == "建议调整") report.Disabled.Add(item.Name + "：" + item.State);
            }
            return report;
        }

        private static void AddState(RuntimeReport report, string name, bool enabled, bool available, bool rollback, string detail)
        {
            string state;
            if (!enabled) state = "未启用";
            else if (!available) state = "异常";
            else if (rollback) state = "回退";
            else state = "正常";
            Add(report, name, state, detail, enabled && available && !rollback);
        }

        private static bool HasRollback(List<string> rollbacks, string keyword)
        {
            foreach (string line in rollbacks) if (line.IndexOf(keyword, StringComparison.OrdinalIgnoreCase) >= 0) return true;
            return false;
        }

        private static void BuildLastCrash(RuntimeReport report, PathOptions paths, bool agentOk)
        {
            CrashCacheInfo crash = CrashCache.Read();
            if (crash == null) { report.HasLastCrash = false; report.LastCrashSummary = "上次闪退: 无记录（启动游戏后自动记录）"; report.LastCrashAvailability = "当前可用性: 功能状态正常读取"; return; }
            report.HasLastCrash = true; report.LastCrashMemory = crash.Memory;
            string reason = crash.Memory ? "内存不足" : (report.Rollbacks.Count > 0 ? "异常退出 / 激进并行回退" : "游戏异常退出");
            report.LastCrashSummary = "上次闪退: " + crash.MarkerTime + "（exit=" + crash.ExitCode + "，" + reason + "）";
            if (crash.Memory)
            {
                MemoryValues cur = GameConfig.ReadMemory(paths); MemoryAdvice advice = MemoryAdvice.Detect();
                bool ok = cur.MaxMb >= advice.RecommendMinMb && cur.MaxMb <= advice.RecommendMaxMb;
                report.LastCrashAvailability = ok ? "当前内存 " + MemoryAdvice.FormatGb(cur.MinMb) + "–" + MemoryAdvice.FormatGb(cur.MaxMb) + "G 已在推荐区间，可用" : "当前内存 " + MemoryAdvice.FormatGb(cur.MinMb) + "–" + MemoryAdvice.FormatGb(cur.MaxMb) + "G 仍不在推荐 " + advice.RecommendText + " 内，建议调整";
                if (!ok) report.Todos.Insert(0, "上次因内存不足退出：" + report.LastCrashAvailability);
            }
            else if (report.Rollbacks.Count > 0) report.LastCrashAvailability = "当前有 " + report.Rollbacks.Count + " 条回退记录，主线程兜底已启用；可查看状态/日志";
            else if (!agentOk) report.LastCrashAvailability = "当前 Agent / Live JAR 异常，请先一键安装 / 更新";
            else report.LastCrashAvailability = "当前 Agent / Live JAR 可用，无回退记录；仍建议查看日志";
        }

        private static void BuildModules(RuntimeReport report, bool agentOk, bool genir, bool rbRender, bool wave4, bool rbWave4, bool fastXml)
        {
            string optState = agentOk ? "正常" : "异常";
            AddModule(report, "星核自研优化", optState, "并行 / 批次 / 缓存 / 快路径随本体启用", agentOk);
            string renderState = !genir ? "未启用" : (agentOk ? (rbRender ? "回退" : "正常") : "异常");
            AddModule(report, "星核渲染", renderState, "渲染命令合批 genirBatch=" + BoolText(genir) + (rbRender ? " / 回退" : string.Empty), renderState == "正常");
            string assetState = !fastXml ? "未启用" : (agentOk ? "正常" : "异常");
            AddModule(report, "星核资产", assetState, "XML 读写快路径 fastXml=" + BoolText(fastXml), assetState == "正常");
            string combatState = !wave4 ? "未启用" : (agentOk ? (rbWave4 ? "回退" : "正常") : "异常");
            AddModule(report, "星核战斗", combatState, "Wave4 AI 并行=" + BoolText(wave4) + (rbWave4 ? " / 回退" : string.Empty), combatState == "正常");
            List<string> issue = new List<string>();
            foreach (FeatureStateItem item in report.Modules) if (item.State != "正常") issue.Add(item.Name + "（" + item.State + "）");
            report.ModuleSummary = issue.Count == 0 ? "自研 4 项 · 全部正常" : "自研 4 项 · 需关注 " + issue.Count;
        }
        private static void AddModule(RuntimeReport report, string name, string state, string detail, bool enabled)
        {
            FeatureStateItem item = new FeatureStateItem(); item.Name = name; item.State = state; item.Detail = detail; item.Enabled = enabled; report.Modules.Add(item);
        }

        private static void BuildComponents(RuntimeReport report, PathOptions paths)
        {
            string root = paths.GameRoot;
            bool frMarker = File.Exists(Path.Combine(root, "starsector-core", "fr.version.txt"));
            bool frJar = File.Exists(Path.Combine(root, "starsector-core", "fr.jar"));
            bool frCache = File.Exists(Path.Combine(root, "starsector-core", "fr-resource-cache-agent.jar"));
            bool frReady = frMarker && frJar;
            string frState = frReady ? "已安装" : ((frMarker || frJar) ? "未更新" : "未安装");
            string frDetail = frReady ? ("fr.jar 就绪" + (frCache ? "，资源缓存 Agent 就绪" : "（可选资源缓存 Agent 未安装）"))
                : (frMarker ? "缺少 fr.jar" : (frJar ? "缺少 fr.version.txt" : "Fast Rendering 未安装"));
            AddComponent(report, "FR", frState, frDetail);
            bool hyperInstalled = File.Exists(Path.Combine(root, "mods", "hypernova_infinite_engine", "mod_info.json"));
            bool hyperAgent = File.Exists(Path.Combine(root, "mods", "hypernova_infinite_engine", "jars", "hypernova.agent.jar"));
            AddComponent(report, "Hypernova", hyperInstalled && hyperAgent ? "已安装" : (hyperInstalled ? "未更新" : "未安装"),
                hyperInstalled && hyperAgent ? "Mod 与 Agent 就绪" : (hyperInstalled ? "缺少 hypernova.agent.jar" : "Hypernova 未安装"));
            JavaRuntimeResolution java = JavaRuntime.Resolve(paths.GameRoot, paths.PackageRoot, null, true);
            string javaDetail = java.Ok ? ("Java " + java.Major + "：" + java.Exe + "（" + java.Source + "）") : "未找到 Java 17+；可在设置中手动指定 javaPath，或安装任意 Java 17+";
            AddComponent(report, "Java 运行时", java.Ok ? "已安装" : "未安装", javaDetail);
            bool vram = File.Exists(Path.Combine(root, "mods", "VramOptimizer", "bin", "DDSCreator.exe"));
            bool vramDir = Directory.Exists(Path.Combine(root, "mods", "VramOptimizer"));
            AddComponent(report, "VramOptimizer", vram ? "已安装" : (vramDir ? "未更新" : "未安装"), vram ? "DDSCreator 就绪" : "VramOptimizer 未安装");
            List<string> missing = new List<string>();
            foreach (FeatureStateItem item in report.Components) if (item.State != "已安装") missing.Add(item.Name);
            report.ComponentSummary = missing.Count == 0 ? "组件齐全且已启用" : "缺少 " + missing.Count + " 项: " + string.Join("、", missing.ToArray());
        }

        private static void AddComponent(RuntimeReport report, string name, string state, string detail)
        {
            FeatureStateItem item = new FeatureStateItem(); item.Name = name; item.State = state; item.Detail = detail; item.Enabled = state == "已安装"; report.Components.Add(item);
        }

        private static void BuildMemory(RuntimeReport report, PathOptions paths)
        {
            MemoryAdvice advice = MemoryAdvice.Detect();
            MemoryValues current = GameConfig.ReadMemory(paths);
            report.MemorySummary = "当前 " + MemoryAdvice.FormatGb(current.MinMb) + "–" + MemoryAdvice.FormatGb(current.MaxMb) + " GB / 推荐 " + advice.RecommendText + "（" + advice.Summary + "）";
            bool ok = current.MaxMb >= advice.RecommendMinMb && current.MaxMb <= advice.RecommendMaxMb;
            report.MemoryState = ok ? "正常" : "建议调整";
            report.MemoryShort = "当前 " + MemoryAdvice.FormatGb(current.MaxMb) + "G / 推荐 " + advice.RecommendText;
            Add(report, "运行内存", report.MemoryState, report.MemorySummary, ok);
        }

        private static void BuildCpu(RuntimeReport report, PerformanceValues perf)
        {
            CpuAutoTunePlan plan = CpuAutoTune.Detect();
            report.CpuSummary = "当前 maxWorkers=" + perf.MaxWorkers + " / 推荐 " + plan.RecommendedMaxWorkers + "（实际并行 " + plan.ActualParallelWorkers + " / logical=" + plan.LogicalCores + "）";
            report.CpuShort = "当前 " + perf.MaxWorkers + " / 推荐 " + plan.RecommendedMaxWorkers + "（并行 " + plan.ActualParallelWorkers + "）";
            int numericThreads = 0; bool threadsOk = string.Equals(perf.ParallelThreads, "auto", StringComparison.OrdinalIgnoreCase) || (int.TryParse(perf.ParallelThreads, out numericThreads) && numericThreads > 0 && numericThreads <= perf.MaxWorkers);
            bool cpuOk = perf.MaxWorkers >= plan.RecommendedMaxWorkers && threadsOk;
            Add(report, "CPU 自动调优", cpuOk ? "正常" : "建议调整", report.CpuSummary + " / parallelThreads=" + perf.ParallelThreads, cpuOk);
        }

        private static void BuildSystem(RuntimeReport report)
        {
            SystemInfoSnapshot sys = SystemInfoService.Detect();
            report.SystemSummary = sys.Summary; report.SystemShort = sys.Short; report.SystemState = sys.State;
        }

        private static void BuildTodos(RuntimeReport report, PathOptions paths, PerformanceValues perf, bool frameBatch, bool genir, bool agent, bool liveState, bool launcherOk, string marketState, CompatStatus compat)
        {
            if (compat != null && !compat.Healthy)
            {
                if (compat.NeedsFrfix && !compat.CoreHasFrfix) report.Todos.Add("修复 LunaLib 兼容：核心 JAR 缺少 frfix/CsvFix.class（运行一键安装 / 修复会自动注入）");
                if (compat.FontStaleTotal > 0) report.Todos.Add("修复字体 DDS 缓存：发现 " + compat.FontStaleTotal + " 条过期字体缓存（运行一键安装 / 修复会自动清理）");
            }
            if (compat != null) foreach (string warning in compat.Warnings) if (!string.IsNullOrEmpty(warning)) report.Todos.Add("兼容检查提示：" + warning);
            if (report.SystemState == "注意") report.Todos.Add("系统兼容提示：" + report.SystemShort);
            if (!report.ModEnabled) report.Todos.Add("启用优化 Mod：" + ModName + " (" + ModId + ")");
            List<string> moduleIssue = new List<string>();
            foreach (FeatureStateItem item in report.Modules) if (item.State != "正常") moduleIssue.Add(item.Name + "（" + item.State + "）");
            if (moduleIssue.Count > 0) report.Todos.Add("自研模块状态：" + string.Join("、", moduleIssue.ToArray()));
            List<string> missingComponents = new List<string>();
            foreach (FeatureStateItem item in report.Components) if (item.State != "已安装") missingComponents.Add(item.Name + "（" + item.State + "）");
            if (missingComponents.Count > 0) report.Todos.Add("可选组件（不强制安装；组件工坊手动选择后从 GitHub 官方发布渠道下载，VramOptimizer 按当前游戏版本选兼容版）：" + string.Join("、", missingComponents.ToArray()));
            if (!agent || !liveState) report.Todos.Add("修复 Live JAR / Agent（运行一键安装 / 更新）");
            if (!launcherOk) report.Todos.Add("更新 Launcher / 检查 Java 运行时");
            if (!perf.AggressiveCampaignParallel) report.Todos.Add("开启激进并行（aggressiveCampaignParallel）");
            if (!frameBatch) report.Todos.Add("启用帧级批次（frameBatch）");
            if (!genir) report.Todos.Add("启用渲染批处理（genirBatch）");
            if (marketState != "正常") report.Todos.Add("启用市场 / 商品并行");
            if (!perf.StarSystemSchedule) report.Todos.Add("启用星域调度");
            if (report.MemoryState != "正常")
            {
                MemoryAdvice advice = MemoryAdvice.Detect(); MemoryValues cur = GameConfig.ReadMemory(paths);
                string action = cur.MaxMb > advice.RecommendMaxMb ? "调低" : "调高";
                report.Todos.Add(action + "运行内存到推荐 " + advice.RecommendText + "（当前 " + MemoryAdvice.FormatGb(cur.MinMb) + "–" + MemoryAdvice.FormatGb(cur.MaxMb) + "G；" + advice.Note + "）");
            }
            CpuAutoTunePlan plan = CpuAutoTune.Detect();
            int numericThreads = 0; bool threadsOk = string.Equals(perf.ParallelThreads, "auto", StringComparison.OrdinalIgnoreCase) || (int.TryParse(perf.ParallelThreads, out numericThreads) && numericThreads > 0 && numericThreads <= perf.MaxWorkers);
            if (perf.MaxWorkers < plan.RecommendedMaxWorkers || !threadsOk) report.Todos.Add("应用 CPU 自动调优：maxWorkers=" + plan.RecommendedMaxWorkers + " / parallelThreads=auto");
            if (report.Rollbacks.Count > 0) report.Todos.Add("查看激进并行回退日志（" + report.Rollbacks.Count + " 条）");
        }

        public static string CopyLogs(PathOptions paths, JobLog uiLog)
        {
            StringBuilder text = new StringBuilder();
            text.AppendLine("=== StarCore Engine 错误日志汇总（请复制后发给开发者排查） ===");
            try { if (File.Exists(CrashCache.CachePath())) { text.AppendLine("--- 上次闪退缓存 ---"); text.AppendLine(File.ReadAllText(CrashCache.CachePath())); } } catch { }
            text.AppendLine("时间: " + DateTime.Now.ToString("yyyy-MM-dd HH:mm:ss"));
            text.AppendLine("游戏目录: " + paths.GameRoot);
            try { text.AppendLine("硬件/系统: " + SystemInfoService.Detect().Summary); } catch { }
            AppendTail(text, Path.Combine(paths.GameRoot, "starsector-core", "aggressive-errors.log"), 220);
            AppendTail(text, Path.Combine(paths.GameRoot, "starsector-core", "aggressive-errors.history.log"), 60);
            AppendTail(text, Path.Combine(paths.GameRoot, "starsector-core", "starsector.log"), 160);
            AppendTail(text, Path.Combine(paths.GameRoot, "galaxy-launcher.log"), 120);
            AppendTail(text, Path.Combine(paths.GameRoot, "galaxy-kernel-launcher-update.log"), 40);
            AppendTail(text, Path.Combine(paths.GameRoot, "starsector-core", "logs", "galaxy-agent.log"), 100);
            AppendTail(text, Path.Combine(paths.GameRoot, "logs", "galaxy-agent.log"), 100);
            AppendTail(text, Path.Combine(paths.GameRoot, "logs", "galaxy-parallel-metrics.log"), 60);
            if (uiLog != null)
            {
                text.AppendLine(); text.AppendLine("=== 控制台当前日志（末 200 行） ===");
                LogEntry[] entries = uiLog.Snapshot(); int start = Math.Max(0, entries.Length - 200);
                for (int i = start; i < entries.Length; i++) text.AppendLine(entries[i].Time + " [" + entries[i].Level + "] " + entries[i].Message);
            }
            return text.ToString();
        }

        private static void Add(RuntimeReport report, string name, string state, string detail, bool enabled)
        {
            FeatureStateItem item = new FeatureStateItem(); item.Name = name; item.State = state; item.Detail = detail; item.Enabled = enabled; report.Features.Add(item);
        }

        private static string CheckLauncher(PathOptions paths, out bool ok)
        {
            string installed = paths.InstalledLauncherPath();
            if (string.IsNullOrEmpty(installed)) { ok = false; return "Launcher 未安装"; }
            string package = paths.LauncherSourcePath();
            if (string.IsNullOrEmpty(package)) { ok = true; return "Launcher 已安装（包内无对比文件）"; }
            try
            {
                string a = FileTransaction.Sha256(installed); string b = FileTransaction.Sha256(package);
                if (!string.Equals(a, b, StringComparison.OrdinalIgnoreCase)) { ok = false; return "Launcher 为旧版，请一键更新 / 修复"; }
                ok = true; return "Launcher 已是最新";
            }
            catch (Exception error) { ok = false; return "Launcher 校验失败: " + error.Message; }
        }

        private static Dictionary<string, string> ReadRawConfig(string path)
        {
            Dictionary<string, string> values = new Dictionary<string, string>(StringComparer.OrdinalIgnoreCase);
            try
            {
                if (!File.Exists(path)) return values;
                foreach (string line in File.ReadAllLines(path))
                {
                    string text = line.Trim(); int eq = text.IndexOf('=');
                    if (text.Length == 0 || text.StartsWith("#") || eq <= 0) continue;
                    values[text.Substring(0, eq).Trim()] = text.Substring(eq + 1).Trim();
                }
            }
            catch { }
            return values;
        }

        private static bool RawBool(Dictionary<string, string> raw, string key, bool fallback)
        {
            string value; if (!raw.TryGetValue(key, out value)) return fallback; return string.Equals(value, "true", StringComparison.OrdinalIgnoreCase);
        }

        private static bool ContainsIgnoreCase(List<string> values, string target)
        {
            foreach (string value in values) if (string.Equals(value, target, StringComparison.OrdinalIgnoreCase)) return true;
            return false;
        }

        private static string BoolText(bool value) { return value ? "true" : "false"; }

        private static List<string> ReadRollbacks(PathOptions paths)
        {
            List<string> entries = new List<string>();
            string[] candidates = { Path.Combine(paths.GameRoot, "starsector-core", "aggressive-errors.log"), Path.Combine(paths.GameRoot, "starsector-core", "logs", "aggressive-errors.log") };
            foreach (string file in candidates)
            {
                if (!File.Exists(file)) continue;
                try
                {
                    string[] lines = File.ReadAllLines(file);
                    int start = LastRunStart(lines);
                    if (start == 0) continue;
                    for (int i = start; i < lines.Length && entries.Count < 20; i++)
                    {
                        if (lines[i].IndexOf("FALLBACK", StringComparison.OrdinalIgnoreCase) >= 0) entries.Add(lines[i].Trim());
                    }
                }
                catch { }
                break;
            }
            return entries;
        }

        private static int LastRunStart(string[] lines)
        {
            int start = 0;
            for (int i = 0; i < lines.Length; i++)
            {
                if (lines[i].TrimStart().StartsWith("# RUN ", StringComparison.Ordinal)) start = i + 1;
            }
            return start;
        }

        private static void AppendTail(StringBuilder text, string path, int maxLines)
        {
            if (!File.Exists(path)) return;
            try
            {
                string[] lines = File.ReadAllLines(path); int start = Math.Max(0, lines.Length - maxLines);
                text.AppendLine(); text.AppendLine("=== " + path + "（末 " + (lines.Length - start) + " 行） ===");
                for (int i = start; i < lines.Length; i++) text.AppendLine(lines[i]);
            }
            catch (Exception error) { text.AppendLine("读取失败: " + path + " - " + error.Message); }
        }
    }
}
