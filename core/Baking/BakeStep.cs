using System;

namespace GalaxyKernelCore.Baking
{
    /// <summary>
    /// One unit of work injected into BakeJobRunner. Execute/Rollback closures are supplied by
    /// the integration layer (download/install/external tool); the runner owns retry/cancel/rollback.
    /// </summary>
    public sealed class BakeStep
    {
        private int maxAttempts = 1;
        private int weight = 1;

        public string Name { get; private set; }
        public BakeStage Stage { get; private set; }
        public string ComponentId { get; private set; }
        public Action<BakeStepContext> Execute { get; private set; }
        public Action<BakeStepContext> Rollback { get; set; }

        public int MaxAttempts
        {
            get { return maxAttempts; }
            set
            {
                if (value < 1) throw new ArgumentOutOfRangeException("value", "MaxAttempts must be >= 1");
                maxAttempts = value;
            }
        }

        public int Weight
        {
            get { return weight; }
            set
            {
                if (value < 1) throw new ArgumentOutOfRangeException("value", "Weight must be >= 1");
                weight = value;
            }
        }

        public BakeStep(string name, BakeStage stage, Action<BakeStepContext> execute)
            : this(name, stage, null, execute)
        {
        }

        public BakeStep(string name, BakeStage stage, string componentId, Action<BakeStepContext> execute)
        {
            if (string.IsNullOrEmpty(name)) throw new ArgumentException("step name is required", "name");
            if (execute == null) throw new ArgumentNullException("execute");
            Name = name;
            Stage = stage;
            ComponentId = componentId;
            Execute = execute;
        }
    }

    public sealed class BakeStepContext
    {
        public BakeJob Job { get; private set; }
        public BakeStep Step { get; private set; }
        public int Attempt { get; private set; }
        public string StepName { get { return Step.Name; } }
        public string ComponentId { get { return Step.ComponentId; } }

        internal BakeStepContext(BakeJob job, BakeStep step, int attempt)
        {
            Job = job;
            Step = step;
            Attempt = attempt;
        }

        public void Report(string message, int percent)
        {
            Job.Report(Step.Stage, Step.Name, Step.ComponentId, message, percent, false);
        }

        public void ReportError(string message, int percent)
        {
            Job.Report(Step.Stage, Step.Name, Step.ComponentId, message, percent, true);
        }

        public void Log(string message)
        {
            Job.Report(Step.Stage, Step.Name, Step.ComponentId, message, Job.Percent, false);
        }

        public void ThrowIfCancellationRequested()
        {
            if (Job.IsCancelRequested) throw new OperationCanceledException();
        }
    }
}
