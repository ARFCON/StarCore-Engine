using System;

namespace GalaxyKernelCore.Baking
{
    public enum BakeStage
    {
        Validate,
        Download,
        Install,
        Verify,
        ExternalTool,
        Rollback,
        Complete
    }

    public enum BakeJobStatus
    {
        Pending,
        Running,
        Succeeded,
        Failed,
        Canceled
    }

    /// <summary>Progress/log event emitted by a BakeJob to subscribers such as the log console.</summary>
    public sealed class BakeProgressEventArgs : EventArgs
    {
        public string JobId { get; private set; }
        public int Sequence { get; private set; }
        public DateTime TimestampUtc { get; private set; }
        public BakeStage Stage { get; private set; }
        public string StepName { get; private set; }
        public string ComponentId { get; private set; }
        public string Message { get; private set; }
        public int Percent { get; private set; }
        public bool IsError { get; private set; }

        public BakeProgressEventArgs(string jobId, int sequence, DateTime timestampUtc, BakeStage stage,
                                     string stepName, string componentId, string message, int percent, bool isError)
        {
            JobId = jobId;
            Sequence = sequence;
            TimestampUtc = timestampUtc;
            Stage = stage;
            StepName = stepName;
            ComponentId = componentId;
            Message = message;
            Percent = percent;
            IsError = isError;
        }

        public string ToLogLine()
        {
            string step = string.IsNullOrEmpty(StepName) ? string.Empty : " [" + StepName + "]";
            string component = string.IsNullOrEmpty(ComponentId) ? string.Empty : " {" + ComponentId + "}";
            return TimestampUtc.ToString("HH:mm:ss") + " " + Stage + step + component + " " + Percent + "% "
                + (IsError ? "ERROR " : string.Empty) + Message;
        }
    }
}
