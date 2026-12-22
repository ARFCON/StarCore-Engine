using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.IO;
using System.Text;
using System.Text.RegularExpressions;

namespace GalaxyKernelShared
{
    public sealed class JavaInfo
    {
        public bool VersionKnown;
        public int MajorVersion;
        public string VersionText;
        public bool PrintFlagsOk;
        public bool ProbeFailed;
        public bool TimedOut;
    }

    /// <summary>Single source of truth for JVM argument compatibility across launcher and core.</summary>
    public static class JvmArgumentSanitizer
    {
        public const int RequiredJavaMajor = 25;
        public const string JavaDisplayName = "Java 25";
        public const string JavaDirName = "jdk-25";
        public const string BundledArchiveName = "jdk25.zip";
        public static bool IsSupportedJavaMajor(int major) { return major >= RequiredJavaMajor; }
        private const int ProbeTimeoutMs = 5000;
        private const int MaxValidationRounds = 64;
        private static readonly Regex RemovedPattern = new Regex(
            @"(?<!\S)(?:-noverify|-Xverify:none|-Xincgc|--enable-final-field-mutation(?:=\S+)?|-XX:[+-](?:UseXMMForArrayCopy|UseXMMForArrayCopyStub|UseVectorStubs|AlwaysCompileLoopMethods|UseCompressedClassPointers|ParallelRefProcEnabled|AlwaysAtomicAccesses|UseConcMarkSweepGC|UseParNewGC|HotCodeHeap|BytecodeVerificationLocal|BytecodeVerificationRemote|ZGenerational)|-XX:MaxPermSize=\S+)(?!\S)",
            RegexOptions.Compiled);
        private static readonly Regex FallbackPattern = new Regex(
            @"(?<!\S)-XX:ShenandoahGCMode(?:=\S+)?(?!\S)", RegexOptions.Compiled);
        private static readonly Regex VmOptionPattern = new Regex(
            @"(?<!\S)-XX:([+-])?([A-Za-z_][A-Za-z0-9_]*)(?:=\S+)?(?!\S)", RegexOptions.Compiled);
        private static readonly Regex CandidatePattern = new Regex(
            @"(?<!\S)(?:-XX:[+-]?[A-Za-z_][A-Za-z0-9_]*(?:=\S+)?|-X[A-Za-z0-9][^\s]*|--[A-Za-z][A-Za-z0-9._-]*(?:=\S+)?)(?!\S)", RegexOptions.Compiled);
        private static readonly Regex FlagNamePattern = new Regex(
            @"^\s*\S+\s+([A-Za-z_][A-Za-z0-9_]*)\s*=", RegexOptions.Compiled);
        private static readonly Regex VersionPattern = new Regex(
            @"version\s+""([^""]+)""", RegexOptions.Compiled);
        private static readonly Regex UnknownLongPattern = new Regex(
            @"Unknown\s+-XX:[+-]?([A-Za-z_][A-Za-z0-9_]*)(?:=\S+)?", RegexOptions.Compiled);
        private static readonly Regex QuotedVmOptionPattern = new Regex(
            @"(?:Unrecognized|Improperly\s+specified)\s+VM\s+option\s+'([^']+)'", RegexOptions.Compiled);
        private static readonly Regex UnrecognizedOptionPattern = new Regex(
            @"Unrecognized\s+(?:verification\s+)?option:\s*(\S+)", RegexOptions.Compiled);
        private static readonly Regex InvalidXlogPattern = new Regex(
            @"Invalid\s+-Xlog\s+option\s+'([^']+)'", RegexOptions.Compiled);
        private static readonly Regex InvalidSizePattern = new Regex(
            @"Invalid\s+(?:maximum\s+heap\s+size|initial\s+heap\s+size|thread\s+stack\s+size|initial\s+young\s+generation\s+size):\s*(\S+)",
            RegexOptions.Compiled);
        private static readonly Regex GcSelectorPattern = new Regex(
            @"(?<!\S)-XX:\+(?:UseSerialGC|UseParallelGC|UseG1GC|UseZGC|UseShenandoahGC|UseEpsilonGC)(?!\S)", RegexOptions.Compiled);
        private static readonly HashSet<string> KeepOptions = new HashSet<string>(StringComparer.Ordinal)
        {
            "VMOptionsFile", "Flags", "OnError", "OnOutOfMemoryError", "ErrorFile", "HeapDumpPath",
            "StartFlightRecording", "FlightRecorderOptions", "NativeMemoryTracking"
        };
        private static readonly HashSet<string> FileOptions = new HashSet<string>(StringComparer.Ordinal)
        {
            "CompileCommandFile", "CompilerDirectivesFile", "LogFile", "SharedArchiveFile", "ReplayDataFile", "DumpLoadedClassList",
            "LoadClassList", "ShowMessageBoxOnError", "HeapDumpOnOutOfMemoryError", "HeapDumpBeforeFullGC",
            "HeapDumpAfterFullGC"
        };
        private static readonly Dictionary<string, ProbeInfo> ProbeCache = new Dictionary<string, ProbeInfo>(StringComparer.OrdinalIgnoreCase);
        private static readonly Dictionary<string, JavaInfo> JavaCache = new Dictionary<string, JavaInfo>(StringComparer.OrdinalIgnoreCase);
        private static readonly object ProbeGate = new object();

        private sealed class ProbeInfo
        {
            public HashSet<string> Supported;
            public readonly HashSet<string> ValidatedSignatures = new HashSet<string>(StringComparer.Ordinal);
        }

        private sealed class ProbeRun
        {
            public bool StartFailed;
            public bool TimedOut;
            public int ExitCode;
            public string Output;
        }

        public static string[] SanitizeLines(string[] lines, string javaExe, out int removed)
        {
            removed = 0;
            if (lines == null) return new string[0];
            ProbeInfo probe = ProbeJdkInfo(javaExe);
            bool probeOk = probe != null && probe.Supported != null && probe.Supported.Count > 0;
            List<string> result = new List<string>(lines.Length);
            foreach (string rawLine in lines)
            {
                string line = rawLine ?? string.Empty;
                removed += ReplaceCount(ref line, RemovedPattern);
                if (!probeOk) removed += ReplaceCount(ref line, FallbackPattern);
                else if (line.IndexOf("-XX:", StringComparison.Ordinal) >= 0) removed += FilterByPrintFlags(ref line, probe);
                result.Add(line);
            }
            if (probeOk)
            {
                removed += ValidateCandidates(javaExe, result, probe);
            }
            return result.ToArray();
        }

        public static JavaInfo InspectJava(string javaExe)
        {
            JavaInfo result = new JavaInfo();
            if (string.IsNullOrEmpty(javaExe) || !File.Exists(javaExe)) { result.ProbeFailed = true; return result; }
            string key;
            try { key = "java|" + javaExe + "|" + File.GetLastWriteTimeUtc(javaExe).Ticks; } catch { result.ProbeFailed = true; return result; }
            lock (ProbeGate) { JavaInfo cached; if (JavaCache.TryGetValue(key, out cached)) return cached; }
            ProbeRun run = RunJavaProbe(javaExe, new List<string> { "-version" }, ProbeTimeoutMs);
            if (run.StartFailed) { result.ProbeFailed = true; result.VersionText = "start failed"; }
            else if (run.TimedOut) { result.ProbeFailed = true; result.TimedOut = true; result.VersionText = "timeout"; }
            else { ParseJavaVersion(run.Output, result); if (!result.VersionKnown) result.ProbeFailed = true; }
            if (!result.TimedOut && !run.StartFailed)
            {
                ProbeInfo info = ProbeJdkInfo(javaExe);
                result.PrintFlagsOk = info != null && info.Supported != null && info.Supported.Count > 0;
                if (!result.PrintFlagsOk) result.ProbeFailed = true;
            }
            lock (ProbeGate) { JavaCache[key] = result; }
            return result;
        }

        public static bool ValidateJvmArguments(string[] lines, string javaExe, out string error)
        {
            error = null;
            if (lines == null) return true;
            ProbeInfo probe = ProbeJdkInfo(javaExe) ?? new ProbeInfo();
            List<string> tokens = new List<string>(); HashSet<string> seen = new HashSet<string>(StringComparer.Ordinal);
            foreach (string line in lines) CollectCandidates(line, probe, tokens, seen);
            if (tokens.Count == 0) return true;
            ProbeRun run = RunJavaProbe(javaExe, BuildCandidateArguments(tokens), ProbeTimeoutMs);
            if (run.StartFailed) { error = "无法启动 Java 进行参数校验"; return false; }
            if (run.TimedOut) { error = "Java 参数校验超时（" + (ProbeTimeoutMs / 1000) + " 秒）"; return false; }
            if (run.ExitCode == 0) return true;
            error = SummarizeOutput(run.Output);
            return false;
        }

        private static int ReplaceCount(ref string line, Regex pattern)
        {
            int count = pattern.Matches(line).Count;
            if (count > 0) line = pattern.Replace(line, string.Empty);
            return count;
        }

        private static int FilterByPrintFlags(ref string line, ProbeInfo probe)
        {
            int removed = 0;
            line = VmOptionPattern.Replace(line, delegate(Match match)
            {
                string name = match.Groups[2].Value; string token = match.Value;
                bool known = probe.Supported.Contains(name) || KeepOptions.Contains(name);
                if (known) return token;
                removed++; return string.Empty;
            });
            return removed;
        }

        private static int ValidateCandidates(string javaExe, List<string> lines, ProbeInfo probe)
        {
            int removed = 0;
            for (int round = 0; round < MaxValidationRounds; round++)
            {
                List<string> tokens = CollectCandidates(lines, probe);
                if (tokens.Count == 0) break;
                string signature = BuildSignature(tokens);
                if (IsValidated(probe, signature)) break;
                ProbeRun run = RunJavaProbe(javaExe, BuildCandidateArguments(tokens), ProbeTimeoutMs);
                if (run.StartFailed || run.TimedOut) break;
                if (run.ExitCode == 0)
                {
                    lock (ProbeGate) { probe.ValidatedSignatures.Add(signature); }
                    break;
                }
                int count = ResolveProbeFailure(run.Output, lines, probe);
                if (count <= 0) break;
                removed += count;
            }
            return removed;
        }

        private static List<string> CollectCandidates(List<string> lines, ProbeInfo probe)
        {
            List<string> tokens = new List<string>(); HashSet<string> seen = new HashSet<string>(StringComparer.Ordinal);
            foreach (string line in lines) CollectCandidates(line, probe, tokens, seen);
            return tokens;
        }

        private static void CollectCandidates(string line, ProbeInfo probe, List<string> tokens, HashSet<string> seen)
        {
            if (line.IndexOf('-') < 0) return;
            foreach (Match match in CandidatePattern.Matches(line))
            {
                string token = match.Value;
                if (IsProbeSkipToken(token)) continue;
                if (seen.Add(token)) tokens.Add(token);
            }
        }

        private static string BuildSignature(List<string> tokens)
        {
            return string.Join("\u0001", tokens.ToArray());
        }

        private static bool IsValidated(ProbeInfo probe, string signature)
        {
            lock (ProbeGate) { return probe.ValidatedSignatures.Contains(signature); }
        }

        private static bool IsProbeSkipToken(string token)
        {
            if (token.StartsWith("--", StringComparison.Ordinal)) return IsSkippedLongOption(token);
            if (token.StartsWith("-Xlog", StringComparison.Ordinal))
            {
                return token.IndexOf("file=", StringComparison.OrdinalIgnoreCase) >= 0 || token.IndexOf(":file", StringComparison.OrdinalIgnoreCase) >= 0 || token.IndexOf('*') >= 0;
            }
            if (token.StartsWith("-Xbootclasspath", StringComparison.Ordinal)) return true;
            if (!token.StartsWith("-XX:", StringComparison.Ordinal)) return false;
            Match match = VmOptionPattern.Match(token);
            if (!match.Success) return true;
            string name = match.Groups[2].Value;
            if (KeepOptions.Contains(name) || FileOptions.Contains(name)) return true;
            return name.StartsWith("Print", StringComparison.Ordinal) || name.StartsWith("Log", StringComparison.Ordinal);
        }

        private static bool IsSkippedLongOption(string token)
        {
            string[] prefixes = { "--class-path", "--module-path", "--add-modules", "--limit-modules", "--patch-module", "--module", "--source", "--describe-module", "--dry-run", "--validate-modules", "--list-modules", "--show-module-resolution", "--help", "--version", "--disable-@files" };
            foreach (string prefix in prefixes) if (string.Equals(token, prefix, StringComparison.Ordinal) || token.StartsWith(prefix + "=", StringComparison.Ordinal)) return true;
            return false;
        }

        private static List<string> BuildCandidateArguments(List<string> tokens)
        {
            List<string> arguments = new List<string>(tokens.Count + 1);
            arguments.AddRange(tokens);
            arguments.Add("-version");
            return arguments;
        }

        private static int ResolveProbeFailure(string output, List<string> lines, ProbeInfo probe)
        {
            if (string.IsNullOrEmpty(output)) return 0;
            if (output.IndexOf("Multiple garbage collectors selected", StringComparison.Ordinal) >= 0) return ResolveGcConflict(lines);
            string name; string exactToken;
            if (!ExtractProblem(output, out name, out exactToken)) return 0;
            if (!string.IsNullOrEmpty(exactToken))
            {
                if (IsProtectedToken(exactToken)) return 0;
                int exactCount = RemoveExactToken(lines, exactToken);
                if (exactCount > 0) return exactCount;
            }
            if (string.IsNullOrEmpty(name)) return 0;
            List<string> removedTokens = new List<string>();
            int count = RemoveByOptionName(lines, name, removedTokens);
            return count;
        }

        private static bool ExtractProblem(string output, out string name, out string exactToken)
        {
            name = null; exactToken = null;
            Match match = UnknownLongPattern.Match(output);
            if (match.Success) { name = match.Groups[1].Value; return true; }
            match = QuotedVmOptionPattern.Match(output);
            if (match.Success)
            {
                string content = match.Groups[1].Value;
                int equals = content.IndexOf('=');
                if (equals > 0) { name = content.Substring(0, equals); exactToken = "-XX:" + content; }
                else name = content;
                return true;
            }
            match = UnrecognizedOptionPattern.Match(output);
            if (match.Success) { exactToken = match.Groups[1].Value; return true; }
            match = InvalidXlogPattern.Match(output);
            if (match.Success) { exactToken = match.Groups[1].Value; return true; }
            match = InvalidSizePattern.Match(output);
            if (match.Success) { exactToken = match.Groups[1].Value; return true; }
            return false;
        }

        private static int RemoveExactToken(List<string> lines, string token)
        {
            Regex pattern = new Regex(@"(?<!\S)" + Regex.Escape(token) + @"(?!\S)", RegexOptions.Compiled);
            int removed = 0;
            for (int index = 0; index < lines.Count; index++)
            {
                string line = lines[index]; removed += ReplaceCount(ref line, pattern); lines[index] = line;
            }
            return removed;
        }

        private static int RemoveByOptionName(List<string> lines, string name, List<string> removedTokens)
        {
            if (KeepOptions.Contains(name) || FileOptions.Contains(name)) return 0;
            int removed = 0;
            for (int index = 0; index < lines.Count; index++)
            {
                string line = lines[index];
                if (line.IndexOf("-XX:", StringComparison.Ordinal) < 0) continue;
                line = VmOptionPattern.Replace(line, delegate(Match match)
                {
                    if (!string.Equals(match.Groups[2].Value, name, StringComparison.OrdinalIgnoreCase)) return match.Value;
                    removed++; removedTokens.Add(match.Value); return string.Empty;
                });
                lines[index] = line;
            }
            return removed;
        }

        private static bool IsProtectedToken(string token)
        {
            if (token.StartsWith("-javaagent", StringComparison.OrdinalIgnoreCase) || token.StartsWith("-agentlib", StringComparison.OrdinalIgnoreCase) || token.StartsWith("-agentpath", StringComparison.OrdinalIgnoreCase)) return true;
            if (string.Equals(token, "-classpath", StringComparison.OrdinalIgnoreCase) || string.Equals(token, "-cp", StringComparison.OrdinalIgnoreCase) || string.Equals(token, "--class-path", StringComparison.OrdinalIgnoreCase)) return true;
            if (string.Equals(token, "-jar", StringComparison.OrdinalIgnoreCase) || string.Equals(token, "-p", StringComparison.OrdinalIgnoreCase) || string.Equals(token, "-m", StringComparison.OrdinalIgnoreCase) || token.StartsWith("-D", StringComparison.Ordinal) || token.StartsWith("@", StringComparison.Ordinal)) return true;
            if (!token.StartsWith("-XX:", StringComparison.Ordinal)) return false;
            Match match = VmOptionPattern.Match(token);
            if (!match.Success) return true;
            string name = match.Groups[2].Value;
            return KeepOptions.Contains(name) || FileOptions.Contains(name);
        }

        private static int ResolveGcConflict(List<string> lines)
        {
            List<KeyValuePair<int, string>> selectors = new List<KeyValuePair<int, string>>();
            for (int index = 0; index < lines.Count; index++)
            {
                foreach (Match match in GcSelectorPattern.Matches(lines[index])) selectors.Add(new KeyValuePair<int, string>(index, match.Value));
            }
            if (selectors.Count < 2) return 0;
            int keepLine = selectors[selectors.Count - 1].Key; string keepToken = selectors[selectors.Count - 1].Value;
            bool kept = false; int removed = 0;
            for (int index = 0; index < lines.Count; index++)
            {
                string line = lines[index];
                if (line.IndexOf("-XX:+", StringComparison.Ordinal) < 0) continue;
                line = GcSelectorPattern.Replace(line, delegate(Match match)
                {
                    if (index == keepLine && match.Value == keepToken && !kept) { kept = true; return match.Value; }
                    removed++; return string.Empty;
                });
                lines[index] = line;
            }
            return removed;
        }

        private static void ParseJavaVersion(string output, JavaInfo info)
        {
            if (string.IsNullOrEmpty(output)) return;
            Match match = VersionPattern.Match(output);
            if (!match.Success) return;
            string version = match.Groups[1].Value.Trim();
            string majorText = version;
            if (majorText.StartsWith("1.", StringComparison.Ordinal)) { int dot = majorText.IndexOf('.', 2); majorText = dot > 2 ? majorText.Substring(2, dot - 2) : majorText.Substring(2); }
            int end = 0; while (end < majorText.Length && char.IsDigit(majorText[end])) end++;
            int major;
            if (end > 0 && int.TryParse(majorText.Substring(0, end), out major) && major > 0)
            {
                info.VersionKnown = true; info.MajorVersion = major; info.VersionText = version;
            }
        }

        private static string SummarizeOutput(string output)
        {
            if (string.IsNullOrEmpty(output)) return "Java 参数校验失败（exit 非 0）";
            string[] parts = output.Split(new char[] { '\r', '\n' }, StringSplitOptions.RemoveEmptyEntries);
            StringBuilder builder = new StringBuilder(); int count = 0;
            foreach (string part in parts)
            {
                string trimmed = part.Trim(); if (trimmed.Length == 0) continue;
                if (builder.Length > 0) builder.Append(" | ");
                builder.Append(trimmed); count++;
                if (count >= 3 || builder.Length > 400) break;
            }
            string text = builder.ToString();
            return text.Length > 500 ? text.Substring(0, 500) : text;
        }

        private static ProbeInfo ProbeJdkInfo(string javaExe)
        {
            if (string.IsNullOrEmpty(javaExe) || !File.Exists(javaExe)) return null;
            string key;
            try { key = javaExe + "|" + File.GetLastWriteTimeUtc(javaExe).Ticks; } catch { return null; }
            lock (ProbeGate) { ProbeInfo cached; if (ProbeCache.TryGetValue(key, out cached)) return cached; }
            HashSet<string> parsed = ProbeJdk(javaExe);
            ProbeInfo info = null;
            if (parsed != null) { info = new ProbeInfo(); info.Supported = parsed; }
            lock (ProbeGate) { ProbeCache[key] = info; }
            return info;
        }

        private static HashSet<string> ProbeJdk(string javaExe)
        {
            List<string> arguments = new List<string>();
            arguments.Add("-XX:+UnlockDiagnosticVMOptions");
            arguments.Add("-XX:+UnlockExperimentalVMOptions");
            arguments.Add("-XX:+PrintFlagsFinal");
            arguments.Add("-version");
            ProbeRun run = RunJavaProbe(javaExe, arguments, ProbeTimeoutMs);
            if (run.StartFailed || run.TimedOut) return null;
            HashSet<string> names = new HashSet<string>(StringComparer.Ordinal);
            string[] outputLines = (run.Output ?? string.Empty).Split(new char[] { '\r', '\n' }, StringSplitOptions.RemoveEmptyEntries);
            foreach (string line in outputLines)
            {
                Match match = FlagNamePattern.Match(line);
                if (match.Success) names.Add(match.Groups[1].Value);
            }
            return names.Count >= 50 ? names : null;
        }

        private static ProbeRun RunJavaProbe(string javaExe, List<string> arguments, int timeoutMs)
        {
            ProbeRun result = new ProbeRun();
            StringBuilder output = new StringBuilder(); object gate = new object();
            ProcessStartInfo info = BuildProbeStartInfo(javaExe, arguments);
            DataReceivedEventHandler handler = delegate(object sender, DataReceivedEventArgs e)
            {
                if (e.Data == null) return;
                lock (gate) output.AppendLine(e.Data);
            };
            try
            {
                using (Process process = new Process())
                {
                    process.StartInfo = info;
                    process.OutputDataReceived += handler; process.ErrorDataReceived += handler;
                    process.Start(); process.BeginOutputReadLine(); process.BeginErrorReadLine();
                    if (!process.WaitForExit(timeoutMs))
                    {
                        result.TimedOut = true; try { process.Kill(); } catch { } return result;
                    }
                    process.WaitForExit(500);
                    result.ExitCode = process.ExitCode;
                }
            }
            catch { result.StartFailed = true; return result; }
            lock (gate) { result.Output = output.ToString(); }
            return result;
        }

        private static ProcessStartInfo BuildProbeStartInfo(string javaExe, List<string> arguments)
        {
            ProcessStartInfo info = new ProcessStartInfo();
            info.FileName = javaExe;
            info.Arguments = JoinArguments(arguments);
            info.UseShellExecute = false;
            info.RedirectStandardOutput = true; info.RedirectStandardError = true; info.CreateNoWindow = true;
            string workingDirectory = ResolveProbeWorkingDirectory(javaExe);
            if (workingDirectory != null) info.WorkingDirectory = workingDirectory;
            return info;
        }

        private static string JoinArguments(List<string> arguments)
        {
            StringBuilder builder = new StringBuilder();
            foreach (string argument in arguments)
            {
                if (builder.Length > 0) builder.Append(' ');
                bool needsQuotes = argument.IndexOfAny(new char[] { ' ', '\t', '\"' }) >= 0;
                if (!needsQuotes) { builder.Append(argument); continue; }
                builder.Append('\"').Append(argument.Replace("\"", "\\\"")).Append('\"');
            }
            return builder.ToString();
        }

        private static string ResolveProbeWorkingDirectory(string javaExe)
        {
            try
            {
                string bin = Path.GetDirectoryName(Path.GetFullPath(javaExe));
                if (string.IsNullOrEmpty(bin)) return null;
                string javaHome = Path.GetDirectoryName(bin);
                if (string.IsNullOrEmpty(javaHome)) return null;
                string gameRoot = Path.GetDirectoryName(javaHome);
                if (string.IsNullOrEmpty(gameRoot)) return null;
                string core = Path.Combine(gameRoot, "starsector-core");
                return Directory.Exists(core) ? core : null;
            }
            catch { return null; }
        }
    }
}
