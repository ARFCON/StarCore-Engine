using System;
using System.Collections.Generic;
using System.Text;

namespace GalaxyKernelShared
{
    /// <summary>
    /// Minimal JSON5-ish text scanner/inserter for Starsector settings.json:
    /// preserves comments, CRLF/LF, BOM and existing values; never rewrites the whole file.
    /// </summary>
    internal static class SettingsJsonText
    {
        private sealed class ObjectTail
        {
            public int PrevEnd;
            public bool HasMember;
            public bool LastHadComma;
            public string MemberIndent;
            public string CloseIndent;
        }

        public static bool FindTopObject(string text, out int open, out int close)
        {
            open = -1; close = -1;
            int i = 0;
            SkipWsComments(text, ref i, text.Length);
            if (i >= text.Length || text[i] != '{') return false;
            open = i;
            if (!SkipValue(text, ref i, text.Length)) return false;
            close = i - 1;
            return close > open && text[close] == '}';
        }

        public static bool FindMember(string text, int open, int close, string key, out int valueOpen, out int valueClose)
        {
            valueOpen = -1; valueClose = -1;
            int i = open + 1;
            while (true)
            {
                SkipWsComments(text, ref i, close);
                if (i >= close) return false;
                if (text[i] != '"') return false;
                string rawKey;
                if (!ReadJsonString(text, ref i, close, out rawKey)) return false;
                SkipWsComments(text, ref i, close);
                if (i >= close || text[i] != ':') return false;
                i++;
                SkipWsComments(text, ref i, close);
                if (i >= close) return false;
                if (IsKey(rawKey, key))
                {
                    valueOpen = i;
                    if (!SkipValue(text, ref i, close)) return false;
                    valueClose = i - 1;
                    return true;
                }
                if (!SkipValue(text, ref i, close)) return false;
                SkipWsComments(text, ref i, close);
                if (i < close && text[i] == ',') { i++; continue; }
                return false;
            }
        }

        public static List<string> ReadObjectKeys(string text, int open, int close, string[] wanted)
        {
            List<string> found = new List<string>();
            int i = open + 1;
            while (true)
            {
                SkipWsComments(text, ref i, close);
                if (i >= close) break;
                if (text[i] != '"') break;
                string rawKey;
                if (!ReadJsonString(text, ref i, close, out rawKey)) break;
                SkipWsComments(text, ref i, close);
                if (i >= close || text[i] != ':') break;
                i++;
                SkipWsComments(text, ref i, close);
                string key = rawKey.Length >= 2 ? rawKey.Substring(1, rawKey.Length - 2) : rawKey;
                if (Array.IndexOf(wanted, key) >= 0 && !found.Contains(key)) found.Add(key);
                if (!SkipValue(text, ref i, close)) break;
                SkipWsComments(text, ref i, close);
                if (i < close && text[i] == ',') { i++; continue; }
                break;
            }
            return found;
        }

        public static bool InsertKeys(string text, int open, int close, List<string> keys, string assetDir, string newline, out string updated, out string error)
        {
            updated = null;
            ObjectTail tail;
            if (!ScanObjectTail(text, open, close, out tail, out error)) return false;
            StringBuilder sb = new StringBuilder();
            if (tail.HasMember && !tail.LastHadComma) sb.Append(',');
            sb.Append(newline);
            for (int k = 0; k < keys.Count; k++)
            {
                if (k > 0) { sb.Append(','); sb.Append(newline); }
                AppendMapping(sb, tail.MemberIndent, keys[k], assetDir);
            }
            sb.Append(newline).Append(tail.CloseIndent);
            updated = text.Substring(0, tail.PrevEnd) + sb.ToString() + text.Substring(close);
            return true;
        }

        public static bool InsertSection(string text, int parentOpen, int parentClose, string section, List<string> keys, string assetDir, string newline, out string updated, out string error)
        {
            updated = null;
            ObjectTail tail;
            if (!ScanObjectTail(text, parentOpen, parentClose, out tail, out error)) return false;
            StringBuilder sb = new StringBuilder();
            if (tail.HasMember && !tail.LastHadComma) sb.Append(',');
            sb.Append(newline).Append(tail.MemberIndent).Append('"').Append(section).Append("\": {").Append(newline);
            string indent = tail.MemberIndent + "\t";
            for (int k = 0; k < keys.Count; k++)
            {
                if (k > 0) { sb.Append(','); sb.Append(newline); }
                AppendMapping(sb, indent, keys[k], assetDir);
            }
            sb.Append(newline).Append(tail.MemberIndent).Append('}');
            sb.Append(newline).Append(tail.CloseIndent);
            updated = text.Substring(0, tail.PrevEnd) + sb.ToString() + text.Substring(parentClose);
            return true;
        }

        private static void AppendMapping(StringBuilder sb, string indent, string key, string assetDir)
        {
            sb.Append(indent).Append('"').Append(key).Append("\": \"graphics/").Append(assetDir).Append('/').Append(key).Append(".png\"");
        }

        private static bool ScanObjectTail(string text, int open, int close, out ObjectTail tail, out string error)
        {
            tail = new ObjectTail { PrevEnd = open + 1 };
            error = null;
            int i = open + 1;
            while (true)
            {
                SkipWsComments(text, ref i, close);
                if (i >= close) break;
                if (text[i] != '"') { error = "对象成员格式无法识别"; return false; }
                int keyStart = i;
                string rawKey;
                if (!ReadJsonString(text, ref i, close, out rawKey)) { error = "对象键字符串无法解析"; return false; }
                CaptureIndent(text, open, keyStart, tail);
                SkipWsComments(text, ref i, close);
                if (i >= close || text[i] != ':') { error = "对象成员缺少冒号"; return false; }
                i++;
                SkipWsComments(text, ref i, close);
                if (!SkipValue(text, ref i, close)) { error = "对象成员值无法解析"; return false; }
                tail.PrevEnd = i; tail.HasMember = true; tail.LastHadComma = false;
                SkipWsComments(text, ref i, close);
                if (i < close && text[i] == ',') { i++; tail.PrevEnd = i; tail.LastHadComma = true; }
                else if (i < close && text[i] != '}') { error = "对象成员分隔符异常"; return false; }
            }
            string tailText = text.Substring(tail.PrevEnd, close - tail.PrevEnd);
            if (tailText.Trim().Length != 0) { error = "对象尾部含注释，无法安全插入"; return false; }
            tail.CloseIndent = LinePrefix(text, open, close);
            if (tail.CloseIndent.Trim().Length != 0) tail.CloseIndent = "";
            if (tail.MemberIndent == null) tail.MemberIndent = tail.CloseIndent + "\t";
            if (tail.MemberIndent.Length == 0) tail.MemberIndent = "\t";
            return true;
        }

        private static void CaptureIndent(string text, int open, int keyStart, ObjectTail tail)
        {
            if (tail.MemberIndent != null) return;
            string prefix = LinePrefix(text, open, keyStart);
            if (prefix.Trim().Length == 0) tail.MemberIndent = prefix;
        }

        private static string LinePrefix(string text, int lowerBound, int index)
        {
            int start = index;
            while (start > lowerBound && text[start - 1] != '\n' && text[start - 1] != '\r') start--;
            return text.Substring(start, index - start);
        }

        private static bool IsKey(string rawKey, string key)
        {
            return rawKey.Length >= 2 && rawKey[0] == '"' && rawKey[rawKey.Length - 1] == '"' && rawKey.Substring(1, rawKey.Length - 2) == key;
        }

        private static bool ReadJsonString(string text, ref int i, int end, out string raw)
        {
            raw = null;
            if (i >= end || text[i] != '"') return false;
            int start = i;
            i++;
            while (i < end)
            {
                char c = text[i];
                if (c == '\\') { i += 2; continue; }
                if (c == '"') { i++; raw = text.Substring(start, i - start); return true; }
                i++;
            }
            return false;
        }

        private static bool SkipValue(string text, ref int i, int end)
        {
            SkipWsComments(text, ref i, end);
            if (i >= end) return false;
            char c = text[i];
            if (c == '"') { string s; return ReadJsonString(text, ref i, end, out s); }
            if (c == '{' || c == '[')
            {
                int depth = 0;
                while (i < end)
                {
                    SkipWsComments(text, ref i, end);
                    if (i >= end) return false;
                    c = text[i];
                    if (c == '"') { string s; if (!ReadJsonString(text, ref i, end, out s)) return false; }
                    else if (c == '{' || c == '[') { depth++; i++; }
                    else if (c == '}' || c == ']') { depth--; i++; if (depth == 0) return true; }
                    else i++;
                }
                return false;
            }
            int start = i;
            while (i < end)
            {
                c = text[i];
                if (c == ',' || c == '}' || c == ']' || char.IsWhiteSpace(c) || c == '#') break;
                if (c == '/' && i + 1 < end && (text[i + 1] == '/' || text[i + 1] == '*')) break;
                i++;
            }
            return i > start;
        }

        private static void SkipWsComments(string text, ref int i, int end)
        {
            while (i < end)
            {
                char c = text[i];
                if (char.IsWhiteSpace(c) || c == '\uFEFF') { i++; continue; }
                if (c == '#') { while (i < end && text[i] != '\n') i++; continue; }
                if (c == '/' && i + 1 < end && text[i + 1] == '/') { i += 2; while (i < end && text[i] != '\n') i++; continue; }
                if (c == '/' && i + 1 < end && text[i + 1] == '*')
                {
                    i += 2;
                    while (i + 1 < end && !(text[i] == '*' && text[i + 1] == '/')) i++;
                    i = (i + 1 < end) ? i + 2 : end;
                    continue;
                }
                break;
            }
        }
    }
}
