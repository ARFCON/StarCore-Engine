using System;
using System.Drawing;
using System.Windows.Forms;
using GalaxyKernelCore.Infrastructure;

namespace GalaxyKernelCore.UI
{
    internal sealed class ConsoleLogView : RichTextBox
    {
        private JobLog source;
        public bool Paused { get; set; }

        public ConsoleLogView(JobLog log)
        {
            source = log;
            ReadOnly = true;
            BorderStyle = BorderStyle.None;
            BackColor = ConsoleTheme.Background;
            ForeColor = ConsoleTheme.Text;
            Font = ConsoleTheme.MonoSmall;
            WordWrap = false;
            DetectUrls = false;
            ScrollBars = RichTextBoxScrollBars.Vertical;
            if (source != null) source.EntryAdded += OnEntry;
        }

        public void Bind(JobLog log)
        {
            if (source != null) source.EntryAdded -= OnEntry;
            source = log;
            if (source != null) source.EntryAdded += OnEntry;
        }

        private void OnEntry(LogEntry entry)
        {
            if (InvokeRequired) { BeginInvoke((Action)(() => OnEntry(entry))); return; }
            if (IsDisposed) return;
            AppendText(entry.Time + " [" + entry.Level + "] " + entry.Message + Environment.NewLine);
            if (!Paused) { SelectionStart = TextLength; ScrollToCaret(); }
            if (Lines.Length > 4000) { Select(0, TextLength - (TextLength / 2)); SelectedText = string.Empty; }
        }

        public void ClearLog()
        {
            Clear();
        }
    }
}
