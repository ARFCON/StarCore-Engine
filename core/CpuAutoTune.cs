using System;
using System.IO;

namespace GalaxyKernelCore
{
    internal sealed class CpuAutoTunePlan
    {
        public int LogicalCores;
        public int PhysicalCores;
        public int PerformanceCores;
        public int EfficiencyCores;
        public bool IsHybrid;
        public bool IsAmd;
        public int RecommendedMaxWorkers;
        public string ParallelThreads;
        public int ActualParallelWorkers;
        public string Summary;
        public string Details;
    }

    internal sealed class CpuAutoTuneResult
    {
        public bool Changed;
        public bool Applied;
        public string Message;
        public CpuAutoTunePlan Plan;
    }

    /// <summary>CPU auto tune: recommend maxWorkers and keep parallelThreads=auto; Apply only writes installed config.</summary>
    internal static class CpuAutoTune
    {
        public const int MinWorkers = 4;
        public const int MaxWorkers = 64;
        public const int ReferenceLogical = 24;
        public const string FixedParallelThreads = "auto";

        public static CpuAutoTunePlan Detect()
        {
            CpuTopologyInfo info = null;
            try { info = CpuTopology.Read(); } catch { }
            return FromTopology(info);
        }

        public static CpuAutoTunePlan FromTopology(CpuTopologyInfo info)
        {
            CpuAutoTunePlan plan = new CpuAutoTunePlan();
            FillTopology(plan, info);
            plan.RecommendedMaxWorkers = RecommendMaxWorkers(plan.LogicalCores);
            plan.ParallelThreads = FixedParallelThreads;
            plan.ActualParallelWorkers = ResolveActualParallel(plan.RecommendedMaxWorkers, plan.LogicalCores);
            plan.Summary = string.Format("CPU: P={0} E={1} logical={2} -> maxWorkers={3} 实际并行={4}",
                    plan.PerformanceCores, plan.EfficiencyCores, plan.LogicalCores, plan.RecommendedMaxWorkers, plan.ActualParallelWorkers);
            plan.Details = BuildDetails(info, plan);
            return plan;
        }

        private static void FillTopology(CpuAutoTunePlan plan, CpuTopologyInfo info)
        {
            if (info == null)
            {
                int fallback = Math.Max(Environment.ProcessorCount, 1);
                plan.LogicalCores = fallback;
                plan.PhysicalCores = fallback;
                plan.PerformanceCores = fallback;
                plan.EfficiencyCores = 0;
                return;
            }
            plan.LogicalCores = Math.Max(info.LogicalCores, 1);
            plan.PhysicalCores = Math.Max(info.PhysicalCores, 1);
            plan.PerformanceCores = Math.Max(info.PerformanceCores, 0);
            plan.EfficiencyCores = Math.Max(info.EfficiencyCores, 0);
            plan.IsHybrid = info.IsHybrid;
            plan.IsAmd = info.IsAmd;
        }

        private static string BuildDetails(CpuTopologyInfo info, CpuAutoTunePlan plan)
        {
            return string.Format("物理核={0} 混合={1} AMD={2} groups={3} parallelThreads=auto（运行时取 min(maxWorkers,logical-1)）",
                    plan.PhysicalCores, plan.IsHybrid ? "是" : "否", plan.IsAmd ? "是" : "否",
                    info == null ? 1 : Math.Max(info.ProcessorGroups, 1));
        }

        public static int RecommendMaxWorkers(int logicalCores)
        {
            int logical = Math.Max(logicalCores, 1);
            int workers = Math.Max(logical, ReferenceLogical);
            if (workers < MinWorkers) workers = MinWorkers;
            if (workers > MaxWorkers) workers = MaxWorkers;
            return workers;
        }

        public static int ResolveActualParallel(int maxWorkers, int logicalCores)
        {
            int logical = Math.Max(logicalCores, 1);
            int available = Math.Max(1, logical - 1);
            int workers = Math.Min(Math.Max(maxWorkers, 1), available);
            return Math.Max(1, workers);
        }

        public static string InstalledConfigPath(string gameRoot)
        {
            if (string.IsNullOrEmpty(gameRoot)) return string.Empty;
            return Path.Combine(gameRoot, "mods", "galaxy-kernel", "config", "galaxy-kernel.properties");
        }

        private static bool HasConfigTarget(PathOptions paths)
        {
            if (paths == null) return false;
            if (File.Exists(InstalledConfigPath(paths.GameRoot))) return true;
            if (string.IsNullOrEmpty(paths.PackageRoot)) return false;
            string pkg = Path.Combine(paths.PackageRoot, "config", "galaxy-kernel.properties");
            if (File.Exists(pkg)) return true;
            return File.Exists(Path.Combine(paths.PackageRoot, "mod", "galaxy-kernel", "config", "galaxy-kernel.properties"));
        }

        public static CpuAutoTuneResult Apply(PathOptions paths)
        {
            CpuAutoTunePlan plan = Detect();
            CpuAutoTuneResult result = new CpuAutoTuneResult();
            result.Plan = plan;
            if (!HasConfigTarget(paths))
            {
                result.Message = plan.Summary + "；未发现已安装/包内 galaxy-kernel.properties，未写入";
                return result;
            }
            PerformanceValues current = GameConfig.ReadPerformance(paths);
            if (current.MaxWorkers == plan.RecommendedMaxWorkers && current.ParallelThreads == FixedParallelThreads)
            {
                result.Message = plan.Summary + "；配置已是推荐值，未变更";
                return result;
            }
            current.MaxWorkers = plan.RecommendedMaxWorkers;
            current.ParallelThreads = FixedParallelThreads;
            return WriteAndDescribe(paths, plan, current);
        }

        private static CpuAutoTuneResult WriteAndDescribe(PathOptions paths, CpuAutoTunePlan plan, PerformanceValues values)
        {
            CpuAutoTuneResult result = new CpuAutoTuneResult();
            result.Plan = plan;
            try
            {
                GameConfig.WritePerformance(paths, values);
            }
            catch (Exception failure)
            {
                result.Message = plan.Summary + "；写入失败（已按 GameConfig 回滚）: " + failure.Message;
                return result;
            }
            result.Changed = true;
            result.Applied = true;
            result.Message = plan.Summary + "；已写入 " + GameConfig.PerformancePath(paths);
            return result;
        }
    }
}
