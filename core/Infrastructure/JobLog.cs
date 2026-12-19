using System;
using System.Collections.Generic;
using System.IO;
using System.Text;

namespace GalaxyKernelCore.Infrastructure
{
    internal sealed class LogEntry
    {
        public string Time { get; set; }
        public string Level { get; set; }
        public string Message { get; set; }
    }

    internal sealed class JobLog
    {
        private readonly object sync = new object();
        private readonly List<LogEntry> entries = new List<LogEntry>();

        public event Action<LogEntry> EntryAdded;

        public void Info(string message) { Add("INFO", message); }
        public void Warn(string message) { Add("WARN", message); }
        public void Error(string message) { Add("ERROR", message); }

        public void Add(string level, string message)
        {
            LogEntry entry = new LogEntry();
            entry.Time = DateTime.Now.ToString("HH:mm:ss");
            entry.Level = level;
            entry.Message = message == null ? string.Empty : message;
            lock (sync) { entries.Add(entry); }
            Action<LogEntry> handler = EntryAdded;
            if (handler != null) handler(entry);
        }

        public LogEntry[] Snapshot()
        {
            lock (sync) { return entries.ToArray(); }
        }

        public void Save(string path)
        {
            StringBuilder builder = new StringBuilder();
            foreach (LogEntry entry in Snapshot())
            {
                builder.Append(entry.Time).Append(" [").Append(entry.Level).Append("] ").AppendLine(entry.Message);
            }
            FileTransaction.WriteAllTextAtomic(path, builder.ToString());
        }
    }
}
