using System;
using System.Collections.Generic;

namespace GalaxyKernelCore.Baking
{
    /// <summary>
    /// State, cancellation and progress/log event stream for one bake run. Pure data/state:
    /// no filesystem, network or process access. UI/log console subscribes to ProgressChanged and
    /// should marshal to its own thread when using a background worker.
    /// </summary>
    public sealed class BakeJob
    {
        private readonly object sync = new object();
        private readonly List<BakeProgressEventArgs> events = new List<BakeProgressEventArgs>();
        private readonly List<string> componentIds;
        private volatile bool cancelRequested;
        private BakeJobStatus status;
        private int percent;
        private BakeStage currentStage;
        private string currentStep;
        private string errorMessage;
        private int sequence;

        public string JobId { get; private set; }
        public DateTime CreatedUtc { get; private set; }
        public BakeProfile Profile { get; private set; }

        public BakeJobStatus Status { get { lock (sync) { return status; } } }
        public int Percent { get { lock (sync) { return percent; } } }
        public BakeStage CurrentStage { get { lock (sync) { return currentStage; } } }
        public string CurrentStep { get { lock (sync) { return currentStep; } } }
        public string ErrorMessage { get { lock (sync) { return errorMessage; } } }
        public bool IsCancelRequested { get { return cancelRequested; } }

        public string[] ComponentIds
        {
            get { lock (sync) { return componentIds.ToArray(); } }
        }

        public BakeProgressEventArgs[] Events
        {
            get { lock (sync) { return events.ToArray(); } }
        }

        public event EventHandler<BakeProgressEventArgs> ProgressChanged;

        public BakeJob(BakeProfile profile, string[] componentIds)
        {
            if (profile == null) throw new ArgumentNullException("profile");
            if (componentIds == null) throw new ArgumentNullException("componentIds");
            JobId = Guid.NewGuid().ToString("N");
            CreatedUtc = DateTime.UtcNow;
            Profile = profile;
            this.componentIds = new List<string>(componentIds);
            status = BakeJobStatus.Pending;
            currentStage = BakeStage.Validate;
        }

        public void RequestCancel()
        {
            cancelRequested = true;
        }

        internal void Begin()
        {
            lock (sync)
            {
                status = BakeJobStatus.Running;
                currentStage = BakeStage.Validate;
            }
        }

        internal void Complete(BakeJobStatus finalStatus, string error)
        {
            lock (sync)
            {
                status = finalStatus;
                errorMessage = error;
                if (finalStatus == BakeJobStatus.Succeeded)
                {
                    percent = 100;
                    currentStage = BakeStage.Complete;
                }
            }
        }

        internal void Report(BakeStage stage, string stepName, string componentId, string message,
                             int percentValue, bool isError)
        {
            BakeProgressEventArgs args = CreateEvent(stage, stepName, componentId, message, percentValue, isError);
            EventHandler<BakeProgressEventArgs> handler = ProgressChanged;
            if (handler != null) handler(this, args);
        }

        private BakeProgressEventArgs CreateEvent(BakeStage stage, string stepName, string componentId,
                                                  string message, int percentValue, bool isError)
        {
            BakeProgressEventArgs args;
            lock (sync)
            {
                int clamped = Math.Max(0, Math.Min(100, percentValue));
                if (stage != BakeStage.Complete && clamped > 99) clamped = 99;
                if (clamped > percent) percent = clamped;
                currentStage = stage;
                currentStep = stepName;
                args = new BakeProgressEventArgs(JobId, ++sequence, DateTime.UtcNow, stage, stepName,
                    componentId, message, percent, isError);
                events.Add(args);
            }
            return args;
        }
    }
}
