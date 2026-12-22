using System;
using System.Collections.Generic;
using System.IO;
using System.Text;
using System.Text.RegularExpressions;

namespace GalaxyKernelShared
{
    public sealed class Jdk25ProfileResult
    {
        public string[] Lines;
        public int Replaced;
        public int Sanitized;
        public int OriginalLines;
        public int HeapMb;
        public bool SafeMode;
        public string[] SafeModeApplied;
        public int KeptUser;
        public int AddedDefaults;
        public int Reordered;
        public string HeapSource = "memoryAdvisor";
        public string GcSource = "default";
        public bool HeapOutOfRange;
        public string HeapNote = "";
    }

    /// <summary>Single source for the StarCore JDK 25 launch profile. User argfile parameters are preserved; only missing defaults are added, retired/harmful/illegal tokens are removed.</summary>
    public static class Jdk25LaunchProfile
    {
        public const string ProfileId = "jdk25-v1";
        public const string XmlMaxElementDepth = "300";
        public static readonly string[] AddOpens = new string[]
        {
            "--add-opens=java.base/sun.nio.ch=ALL-UNNAMED",
            "--add-opens=java.base/java.nio=ALL-UNNAMED",
            "--add-opens=java.base/java.util=ALL-UNNAMED",
            "--add-opens=java.base/java.util.concurrent=ALL-UNNAMED",
            "--add-opens=java.base/java.util.concurrent.locks=ALL-UNNAMED",
            "--add-opens=java.base/jdk.internal.ref=ALL-UNNAMED",
            "--add-opens=java.base/java.lang.reflect=ALL-UNNAMED",
            "--add-opens=java.base/java.lang.ref=ALL-UNNAMED",
            "--add-opens=java.base/java.lang=ALL-UNNAMED",
            "--add-opens=java.management/javax.management=ALL-UNNAMED",
            "--add-opens=java.base/java.util.concurrent.atomic=ALL-UNNAMED",
            "--add-opens=java.base/java.text=ALL-UNNAMED",
            "--add-opens=java.desktop/java.awt.font=ALL-UNNAMED",
            "--add-opens=java.desktop/java.awt=ALL-UNNAMED"
        };
        public static readonly string[] SafeModeProperties = new string[]
        {
            "starsector.galaxy.hotspotProbe=false",
            "starsector.galaxy.genirBatch=false",
            "starsector.galaxy.frameBatch=false",
            "starsector.galaxy.aggressiveCampaignParallel=false",
            "starsector.galaxy.aggressiveManagerParallel=false",
            "starsector.galaxy.aggressiveEntityParallel=false",
            "starsector.galaxy.aggressiveMarketParallel=false",
            "starsector.galaxy.aggressiveScriptParallel=false",
            "starsector.galaxy.mergeMarketPhases=false",
            "starsector.galaxy.fleetViewBatch=false",
            "starsector.galaxy.parallelMetrics=false",
            "starsector.galaxy.fleetCacheMetrics=false",
            "hypernova.frameProbe=false"
        };
        private static readonly Regex HeapOptionPattern = new Regex(@"^-X(ms|mx)(\d+)([kKmMgGtT]?)$", RegexOptions.Compiled);
        private static readonly Regex XssPattern = new Regex(@"^-Xss", RegexOptions.Compiled);
        private static readonly Regex GcSelectorRegex = new Regex(@"^-XX:\+(?:UseSerialGC|UseParallelGC|UseConcMarkSweepGC|UseG1GC|UseZGC|UseShenandoahGC|UseEpsilonGC)$", RegexOptions.Compiled);

        public static int ResolveHeapMb(MemoryAdvice advice)
        {
            int min = advice != null ? advice.RecommendMinMb : 0;
            int max = advice != null ? advice.RecommendMaxMb : 0;
            if (min <= 0) min = 2048;
            if (max < min) max = min;
            long mid = ((long)min + max) / 2;
            int heap = (int)((mid / 1024) * 1024);
            if (heap < MemoryAdvice.MinHeapMb) heap = MemoryAdvice.MinHeapMb;
            if (heap > MemoryAdvice.HardMaxMb) heap = MemoryAdvice.HardMaxMb;
            return heap;
        }

        public static string[] BuildDefaultJvmLines(int heapMb)
        {
            List<string> lines = new List<string>();
            lines.Add("-XX:+UseG1GC");
            lines.Add("-Xss4m");
            lines.Add("-Xms" + heapMb + "m");
            lines.Add("-Xmx" + heapMb + "m");
            lines.Add("-XX:+UseCompactObjectHeaders");
            lines.Add("-XX:+UseStringDeduplication");
            lines.Add("-XX:ReservedCodeCacheSize=256m");
            lines.Add("-Dsun.reflect.inflationThreshold=2147483647");
            lines.AddRange(AddOpens);
            lines.Add("--enable-native-access=ALL-UNNAMED");
            lines.Add("-Djdk.xml.maxElementDepth=" + XmlMaxElementDepth);
            return lines.ToArray();
        }

        public static bool IsManagedLine(string line)
        {
            if (string.IsNullOrEmpty(line)) return false;
            if (line.StartsWith("-Dstarsector.galaxy.", StringComparison.Ordinal)) return true;
            if (line.StartsWith("-Dcombatturbo.dev.allowRetiredExperimental", StringComparison.Ordinal)) return true;
            if (line.StartsWith("-Djava.xml.config.file=", StringComparison.Ordinal)) return true;
            if (line.StartsWith("-Dhypernova.frameProbe", StringComparison.OrdinalIgnoreCase)) return true;
            return false;
        }

        private static bool ReferencesMikohime(string line)
        {
            return line.IndexOf("mikohime", StringComparison.OrdinalIgnoreCase) >= 0;
        }

        private static string StripMikohimeClasspath(string line)
        {
            string prefix = line.StartsWith("-classpath ", StringComparison.OrdinalIgnoreCase) ? "-classpath " : "-cp ";
            if (!line.StartsWith(prefix, StringComparison.OrdinalIgnoreCase)) return line;
            string body = line.Substring(prefix.Length);
            string[] parts = body.Split(new char[] { ';' }, StringSplitOptions.RemoveEmptyEntries);
            List<string> kept = new List<string>();
            foreach (string part in parts)
            {
                if (part.IndexOf("mikohime", StringComparison.OrdinalIgnoreCase) >= 0) continue;
                kept.Add(part);
            }
            if (kept.Count == 0) return string.Empty;
            return prefix + string.Join(";", kept.ToArray());
        }

        private static List<string> ExpandTokens(string[] lines)
        {
            List<string> tokens = new List<string>();
            foreach (string raw in lines)
            {
                string line = raw == null ? string.Empty : raw.Trim();
                if (line.Length == 0 || line.StartsWith("#")) continue;
                if (line.IndexOf(' ') < 0 && line.IndexOf('\t') < 0) { tokens.Add(line); continue; }
                bool quoted = false; StringBuilder current = new StringBuilder();
                foreach (char ch in line)
                {
                    if (ch == '"') { quoted = !quoted; current.Append(ch); continue; }
                    if (!quoted && (ch == ' ' || ch == '\t'))
                    {
                        if (current.Length > 0) { tokens.Add(current.ToString()); current.Length = 0; }
                        continue;
                    }
                    current.Append(ch);
                }
                if (current.Length > 0) tokens.Add(current.ToString());
            }
            List<string> merged = new List<string>();
            for (int index = 0; index < tokens.Count; index++)
            {
                string token = tokens[index];
                if ((token == "-classpath" || token == "-cp") && index + 1 < tokens.Count)
                {
                    merged.Add(token + " " + tokens[index + 1]);
                    index++;
                    continue;
                }
                merged.Add(token);
            }
            return merged;
        }

        private static string AgentKey(string token)
        {
            string body = token.Substring("-javaagent:".Length);
            int eq = body.IndexOf('=');
            if (eq >= 0) body = body.Substring(0, eq);
            return body.Trim().Trim('"').ToLowerInvariant();
        }

        private static bool IsHeapToken(string token, out string key)
        {
            key = null;
            if (!token.StartsWith("-Xms", StringComparison.Ordinal) && !token.StartsWith("-Xmx", StringComparison.Ordinal)) return false;
            if (!HeapOptionPattern.IsMatch(token)) return false;
            key = token.Substring(0, 4);
            return true;
        }

        private static int ManagedAgentRank(string token)
        {
            if (!token.StartsWith("-javaagent:", StringComparison.OrdinalIgnoreCase)) return -1;
            string key = AgentKey(token);
            int slash = key.LastIndexOfAny(new char[] { '/', '\\' });
            string file = slash >= 0 ? key.Substring(slash + 1) : key;
            if (file == "galaxy-kernel-agent.jar" || file == "combat-turbo-agent.jar") return 0;
            if (file == "hypernova.agent.jar") return 1;
            if (file == "fr-resource-cache-agent.jar") return 2;
            if (file == "fr.jar") return 3;
            return -1;
        }

        private static void OrderManagedAgents(List<string> tokens, ref int reordered)
        {
            List<int> slots = new List<int>();
            List<int> ranks = new List<int>();
            for (int i = 0; i < tokens.Count; i++)
            {
                int rank = ManagedAgentRank(tokens[i]);
                if (rank >= 0) { slots.Add(i); ranks.Add(rank); }
            }
            if (slots.Count < 2) return;
            List<int> order = new List<int>();
            for (int i = 0; i < slots.Count; i++) order.Add(i);
            order.Sort(delegate(int x, int y) { int cmp = ranks[x].CompareTo(ranks[y]); if (cmp != 0) return cmp; return x.CompareTo(y); });
            for (int dst = 0; dst < slots.Count; dst++)
            {
                int srcSlot = order[dst];
                if (srcSlot != dst) reordered++;
            }
            string[] snapshot = new string[slots.Count];
            for (int i = 0; i < slots.Count; i++) snapshot[i] = tokens[slots[i]];
            for (int dst = 0; dst < slots.Count; dst++) tokens[slots[dst]] = snapshot[order[dst]];
        }

        private static List<string> DedupeUserTokens(List<string> tokens, ref int replaced)
        {
            List<string> result = new List<string>();
            Dictionary<string, int> lastWin = new Dictionary<string, int>(StringComparer.Ordinal);
            HashSet<string> exact = new HashSet<string>(StringComparer.Ordinal);
            HashSet<string> agents = new HashSet<string>(StringComparer.Ordinal);
            foreach (string t in tokens)
            {
                if (string.IsNullOrEmpty(t)) continue;
                if (t.StartsWith("-javaagent:", StringComparison.OrdinalIgnoreCase))
                {
                    string key = AgentKey(t);
                    if (agents.Add(key)) result.Add(t); else replaced++;
                    continue;
                }
                string heapKey;
                if (IsHeapToken(t, out heapKey))
                {
                    int previous;
                    if (lastWin.TryGetValue(heapKey, out previous)) { result[previous] = null; replaced++; }
                    lastWin[heapKey] = result.Count; result.Add(t);
                    continue;
                }
                if (GcSelectorRegex.IsMatch(t))
                {
                    int previousGc;
                    if (lastWin.TryGetValue("gc", out previousGc)) { result[previousGc] = null; replaced++; }
                    lastWin["gc"] = result.Count; result.Add(t);
                    continue;
                }
                if (t.StartsWith("-", StringComparison.Ordinal))
                {
                    if (exact.Add(t)) result.Add(t); else replaced++;
                    continue;
                }
                result.Add(t);
            }
            List<string> compact = new List<string>();
            foreach (string t in result) { if (t != null) compact.Add(t); }
            return compact;
        }

        private static int ParseSizeMb(string token, out bool ok)
        {
            ok = false;
            Match match = HeapOptionPattern.Match(token);
            if (!match.Success) return 0;
            long value;
            if (!long.TryParse(match.Groups[2].Value, out value)) return 0;
            string unit = match.Groups[3].Value.ToLowerInvariant();
            long bytes = value;
            if (unit == "k") bytes = value * 1024L;
            else if (unit == "m") bytes = value * 1024L * 1024L;
            else if (unit == "g") bytes = value * 1024L * 1024L * 1024L;
            else if (unit == "t") bytes = value * 1024L * 1024L * 1024L * 1024L;
            long mb = bytes / (1024L * 1024L);
            if (mb <= 0) return 0;
            ok = true;
            if (mb > int.MaxValue) return int.MaxValue;
            return (int)mb;
        }

        private static int InsertionIndex(List<string> tokens)
        {
            for (int index = 0; index < tokens.Count; index++)
            {
                string t = tokens[index];
                if (t == "-classpath" || t.StartsWith("-classpath ", StringComparison.OrdinalIgnoreCase) || t == "-cp" || t.StartsWith("-cp ", StringComparison.OrdinalIgnoreCase)) return index;
                if (t == "--class-path" || t.StartsWith("--class-path=", StringComparison.OrdinalIgnoreCase)) return index;
                if (t == "-jar" || t == "-m" || t == "-p") return index;
                if (!t.StartsWith("-", StringComparison.Ordinal)) return index;
            }
            return tokens.Count;
        }

        public static Jdk25ProfileResult Build(string[] originalLines, string gameRoot, bool safeMode, string javaExe)
        {
            MemoryAdvice advice = MemoryAdvice.Detect();
            int advisorHeap = ResolveHeapMb(advice);
            bool hasMikohime = false;
            try { hasMikohime = Directory.Exists(Path.Combine(gameRoot, "mikohime")); } catch { }
            string[] lines = originalLines != null ? originalLines : new string[0];
            List<string> tokens = ExpandTokens(lines);
            int replaced = 0;
            List<string> filtered = new List<string>();
            foreach (string token in tokens)
            {
                string line = token;
                if (line.StartsWith("-Dstarsector.galaxy.", StringComparison.Ordinal)) { replaced++; continue; }
                if (line.StartsWith("-Dcombatturbo.dev.allowRetiredExperimental", StringComparison.Ordinal)) { replaced++; continue; }
                if (line.StartsWith("-Djava.xml.config.file=", StringComparison.Ordinal)) { replaced++; continue; }
                if (line == "--enable-preview" || line.StartsWith("--enable-preview=", StringComparison.Ordinal)) { replaced++; continue; }
                if (line.StartsWith("-Dhypernova.frameProbe=", StringComparison.OrdinalIgnoreCase))
                {
                    if (!string.Equals(line, "-Dhypernova.frameProbe=false", StringComparison.OrdinalIgnoreCase)) { line = "-Dhypernova.frameProbe=false"; replaced++; }
                    filtered.Add(line); continue;
                }
                if (!hasMikohime && ReferencesMikohime(line))
                {
                    if (line.StartsWith("-classpath ", StringComparison.OrdinalIgnoreCase) || line.StartsWith("-cp ", StringComparison.OrdinalIgnoreCase))
                    {
                        string stripped = StripMikohimeClasspath(line);
                        replaced++;
                        if (stripped.Length == 0) continue;
                        line = stripped;
                    }
                    else { replaced++; continue; }
                }
                filtered.Add(line);
            }
            int sanitized = 0;
            string[] cleaned = JvmArgumentSanitizer.SanitizeLines(filtered.ToArray(), javaExe, out sanitized);
            List<string> cleanedList = new List<string>();
            foreach (string line in cleaned) { if (!string.IsNullOrEmpty(line)) cleanedList.Add(line); }
            List<string> kept = DedupeUserTokens(cleanedList, ref replaced);
            int reordered = 0;
            OrderManagedAgents(kept, ref reordered);
            bool userXms = false, userXmx = false, userXss = false, userCodeCache = false, userCompact = false, userStringDedup = false;
            bool userInflation = false, userXmlDepth = false, userNative = false, userFrameProbe = false, userGc = false;
            int userXmxMb = 0; int userXmsMb = 0;
            bool heapRangeWarn = false; string heapNote = "";
            foreach (string t in kept)
            {
                bool ok;
                if (t.StartsWith("-Xms", StringComparison.Ordinal) && HeapOptionPattern.IsMatch(t))
                {
                    userXms = true; int mb = ParseSizeMb(t, out ok); if (ok) userXmsMb = mb;
                    if (ok && (mb < MemoryAdvice.MinHeapMb || mb > MemoryAdvice.HardMaxMb)) { heapRangeWarn = true; heapNote = "xms=" + mb; }
                }
                else if (t.StartsWith("-Xmx", StringComparison.Ordinal) && HeapOptionPattern.IsMatch(t))
                {
                    userXmx = true; int mb = ParseSizeMb(t, out ok); if (ok) userXmxMb = mb;
                    if (ok && (mb < MemoryAdvice.MinHeapMb || mb > MemoryAdvice.HardMaxMb)) { heapRangeWarn = true; heapNote = "xmx=" + mb; }
                }
                else if (XssPattern.IsMatch(t)) userXss = true;
                else if (t.StartsWith("-XX:ReservedCodeCacheSize=", StringComparison.Ordinal)) userCodeCache = true;
                else if (t.IndexOf("UseCompactObjectHeaders", StringComparison.Ordinal) >= 0) userCompact = true;
                else if (t.IndexOf("UseStringDeduplication", StringComparison.Ordinal) >= 0) userStringDedup = true;
                else if (t.StartsWith("-Dsun.reflect.inflationThreshold=", StringComparison.Ordinal)) userInflation = true;
                else if (t.StartsWith("-Djdk.xml.maxElementDepth=", StringComparison.Ordinal)) userXmlDepth = true;
                else if (t.StartsWith("--enable-native-access", StringComparison.Ordinal)) userNative = true;
                else if (t.StartsWith("-Dhypernova.frameProbe=", StringComparison.OrdinalIgnoreCase)) userFrameProbe = true;
                else if (GcSelectorRegex.IsMatch(t)) userGc = true;
            }
            int effectiveHeap = advisorHeap;
            if (userXmx && userXmxMb > 0) effectiveHeap = userXmxMb;
            else if (userXms && userXmsMb > 0) effectiveHeap = userXmsMb;
            string heapSource = "memoryAdvisor";
            if (userXms && userXmx) heapSource = "user";
            else if (userXms || userXmx) heapSource = "mixed";
            List<string> defaults = new List<string>();
            if (!userGc) defaults.Add("-XX:+UseG1GC");
            if (!userXss) defaults.Add("-Xss4m");
            if (!userXms) defaults.Add("-Xms" + advisorHeap + "m");
            if (!userXmx) defaults.Add("-Xmx" + advisorHeap + "m");
            if (!userCompact) defaults.Add("-XX:+UseCompactObjectHeaders");
            if (!userStringDedup) defaults.Add("-XX:+UseStringDeduplication");
            if (!userCodeCache) defaults.Add("-XX:ReservedCodeCacheSize=256m");
            if (!userInflation) defaults.Add("-Dsun.reflect.inflationThreshold=2147483647");
            foreach (string addOpen in AddOpens)
            {
                int eq = addOpen.LastIndexOf('=');
                string prefix = eq >= 0 ? addOpen.Substring(0, eq + 1) : addOpen;
                bool present = false;
                foreach (string t in kept) { if (t.StartsWith(prefix, StringComparison.Ordinal)) { present = true; break; } }
                if (!present) defaults.Add(addOpen);
            }
            if (!userNative) defaults.Add("--enable-native-access=ALL-UNNAMED");
            if (!userXmlDepth) defaults.Add("-Djdk.xml.maxElementDepth=" + XmlMaxElementDepth);
            if (!userFrameProbe) defaults.Add("-Dhypernova.frameProbe=false");
            string[] safeApplied = new string[0];
            if (safeMode)
            {
                safeApplied = SafeModeProperties;
                foreach (string prop in safeApplied)
                {
                    string token = "-D" + prop;
                    int eq = token.IndexOf('=');
                    string prefix = eq >= 0 ? token.Substring(0, eq + 1) : token;
                    List<string> replacedTokens = new List<string>();
                    foreach (string t in kept)
                    {
                        if (t.StartsWith(prefix, StringComparison.Ordinal))
                        {
                            if (!string.Equals(t, token, StringComparison.Ordinal)) { replacedTokens.Add(t); }
                        }
                    }
                    foreach (string t in replacedTokens)
                    {
                        kept.Remove(t);
                        if (!defaults.Contains(token)) defaults.Add(token);
                    }
                    bool already = false;
                    foreach (string t in kept) { if (string.Equals(t, token, StringComparison.Ordinal)) { already = true; break; } }
                    if (!already && !defaults.Contains(token)) defaults.Add(token);
                }
            }
            int insertAt = InsertionIndex(kept);
            List<string> result = new List<string>();
            for (int index = 0; index < insertAt; index++) result.Add(kept[index]);
            result.AddRange(defaults);
            for (int index = insertAt; index < kept.Count; index++) result.Add(kept[index]);
            Jdk25ProfileResult output = new Jdk25ProfileResult();
            output.Lines = result.ToArray();
            output.Replaced = replaced;
            output.Sanitized = sanitized;
            output.OriginalLines = lines.Length;
            output.HeapMb = effectiveHeap;
            output.SafeMode = safeMode;
            output.SafeModeApplied = safeApplied;
            output.KeptUser = kept.Count;
            output.AddedDefaults = defaults.Count;
            output.Reordered = reordered;
            output.HeapSource = heapSource;
            output.GcSource = userGc ? "user" : "default";
            output.HeapOutOfRange = heapRangeWarn;
            output.HeapNote = heapNote;
            return output;
        }
    }
}
