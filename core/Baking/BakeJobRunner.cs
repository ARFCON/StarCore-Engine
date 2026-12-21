using System;
using System.Collections.Generic;

namespace GalaxyKernelCore.Baking
{
    /// <summary>
    /// Deterministic synchronous job runner: per-step retry, cancellation, monotonic progress and
    /// reverse-order rollback of completed steps on failure/cancel. Integration layer runs this on
    /// a background worker; pure tests can invoke it directly.
    /// </summary>
    public static class BakeJobRunner
    {
        public static BakeJob Run(BakeJob job, IList<BakeStep> steps)
        {
            if (job == null) throw new ArgumentNullException("job");
            if (steps == null) throw new ArgumentNullException("steps");
            job.Begin();
            job.Report(BakeStage.Validate, null, null, "开始组件安装任务: " + job.Profile.DisplayName + "，步骤数=" + steps.Count, 0, false);
            if (steps.Count == 0) return FailWithoutSteps(job);
            List<BakeStep> completed = new List<BakeStep>();
            int totalWeight = TotalWeight(steps);
            try
            {
                RunSteps(job, steps, completed, totalWeight);
                job.Complete(BakeJobStatus.Succeeded, null);
                job.Report(BakeStage.Complete, null, null, "组件安装任务完成", 100, false);
                return job;
            }
            catch (OperationCanceledException)
            {
                return FinishCanceled(job, completed);
            }
            catch (Exception failure)
            {
                return FinishFailed(job, completed, failure);
            }
        }

        private static void RunSteps(BakeJob job, IList<BakeStep> steps, List<BakeStep> completed, int totalWeight)
        {
            int completedWeight = 0;
            for (int i = 0; i < steps.Count; i++)
            {
                BakeStep step = RequireStep(steps[i]);
                ExecuteStep(job, step);
                completed.Add(step);
                completedWeight += step.Weight;
                job.Report(step.Stage, step.Name, step.ComponentId, "步骤完成: " + step.Name,
                    StepPercent(completedWeight, totalWeight), false);
            }
        }

        private static void ExecuteStep(BakeJob job, BakeStep step)
        {
            int attempts = Math.Max(1, step.MaxAttempts);
            for (int attempt = 1; attempt <= attempts; attempt++)
            {
                if (job.IsCancelRequested) throw new OperationCanceledException();
                BakeStepContext context = new BakeStepContext(job, step, attempt);
                job.Report(step.Stage, step.Name, step.ComponentId,
                    "开始步骤: " + step.Name + " (尝试 " + attempt + "/" + attempts + ")", job.Percent, false);
                try
                {
                    step.Execute(context);
                    return;
                }
                catch (OperationCanceledException)
                {
                    throw;
                }
                catch (Exception failure)
                {
                    if (attempt < attempts && !job.IsCancelRequested)
                    {
                        job.Report(step.Stage, step.Name, step.ComponentId,
                            "步骤失败，准备重试 (" + attempt + "/" + attempts + "): " + failure.Message, job.Percent, true);
                        continue;
                    }
                    throw new InvalidOperationException("步骤失败 [" + step.Name + "]: " + failure.Message, failure);
                }
            }
        }

        private static BakeJob FailWithoutSteps(BakeJob job)
        {
            job.Report(BakeStage.Validate, null, null, "没有可执行的组件安装步骤", 0, true);
            job.Complete(BakeJobStatus.Failed, "没有可执行的组件安装步骤");
            return job;
        }

        private static BakeJob FinishCanceled(BakeJob job, List<BakeStep> completed)
        {
            job.Report(BakeStage.Rollback, null, null, "任务已取消，开始回滚已完成步骤", job.Percent, true);
            RollbackCompleted(job, completed);
            job.Complete(BakeJobStatus.Canceled, "任务已取消");
            return job;
        }

        private static BakeJob FinishFailed(BakeJob job, List<BakeStep> completed, Exception failure)
        {
            job.Report(BakeStage.Rollback, null, null, "任务失败: " + failure.Message + "；开始回滚已完成步骤", job.Percent, true);
            RollbackCompleted(job, completed);
            job.Complete(BakeJobStatus.Failed, failure.Message);
            return job;
        }

        private static void RollbackCompleted(BakeJob job, List<BakeStep> completed)
        {
            for (int i = completed.Count - 1; i >= 0; i--)
            {
                BakeStep step = completed[i];
                if (step.Rollback == null) continue;
                try
                {
                    step.Rollback(new BakeStepContext(job, step, 1));
                    job.Report(BakeStage.Rollback, step.Name, step.ComponentId, "已回滚: " + step.Name, job.Percent, false);
                }
                catch (Exception failure)
                {
                    job.Report(BakeStage.Rollback, step.Name, step.ComponentId,
                        "回滚失败: " + step.Name + ": " + failure.Message, job.Percent, true);
                }
            }
        }

        private static BakeStep RequireStep(BakeStep step)
        {
            if (step == null) throw new InvalidOperationException("步骤列表包含 null");
            return step;
        }

        private static int TotalWeight(IList<BakeStep> steps)
        {
            int total = 0;
            for (int i = 0; i < steps.Count; i++)
            {
                if (steps[i] != null) total += steps[i].Weight;
            }
            return Math.Max(1, total);
        }

        private static int StepPercent(int completedWeight, int totalWeight)
        {
            int percent = (int)((long)completedWeight * 100L / Math.Max(1, totalWeight));
            return Math.Max(0, Math.Min(99, percent));
        }
    }
}
