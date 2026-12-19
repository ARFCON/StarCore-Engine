using System;
using System.Collections.Generic;
using System.Text;

namespace GalaxyKernelCore.Infrastructure
{
    internal static class LooseJson
    {
        public static string ToStrict(string text)
        {
            if (string.IsNullOrEmpty(text)) return text;
            StringBuilder output = new StringBuilder(text.Length + 16);
            Stack<char> containers = new Stack<char>();
            bool inString = false;
            char quote = '\0';
            bool expectKey = false;
            for (int i = 0; i < text.Length; i++)
            {
                char c = text[i];
                if (inString)
                {
                    AppendStringChar(output, text, ref i, c, quote, ref inString);
                    continue;
                }
                if (c == '#') { SkipLine(text, ref i); output.Append('\n'); continue; }
                if (c == '"' || c == '\'') { quote = c; inString = true; output.Append('"'); continue; }
                if (c == ',') { if (NextNonSpaceIs(text, i + 1, '}', ']')) continue; output.Append(c); expectKey = containers.Count > 0 && containers.Peek() == '{'; continue; }
                if (c == '{' || c == '[') { containers.Push(c); output.Append(c); expectKey = c == '{'; continue; }
                if (c == '}' || c == ']') { if (containers.Count > 0) containers.Pop(); output.Append(c); expectKey = false; continue; }
                if (char.IsWhiteSpace(c)) { output.Append(c); continue; }
                if (expectKey && IsIdentifierStart(c))
                {
                    int start = i;
                    while (i + 1 < text.Length && IsIdentifierPart(text[i + 1])) i++;
                    string token = text.Substring(start, i - start + 1);
                    if (NextNonSpaceIs(text, i + 1, ':')) { output.Append('"').Append(token).Append('"'); }
                    else output.Append(token);
                    expectKey = false;
                    continue;
                }
                output.Append(c);
                if (c == ':') expectKey = false;
            }
            return output.ToString();
        }

        private static void AppendStringChar(StringBuilder output, string text, ref int index, char c, char quote, ref bool inString)
        {
            if (c == '\\')
            {
                output.Append(c);
                if (index + 1 < text.Length) { index++; output.Append(text[index]); }
                return;
            }
            if (c == quote) { output.Append('"'); inString = false; return; }
            if (c == '"') { output.Append('\\').Append('"'); return; }
            output.Append(c);
        }

        private static void SkipLine(string text, ref int index)
        {
            while (index + 1 < text.Length && text[index + 1] != '\n') index++;
        }

        private static bool NextNonSpaceIs(string text, int start, params char[] expected)
        {
            for (int i = start; i < text.Length; i++)
            {
                if (char.IsWhiteSpace(text[i])) continue;
                foreach (char c in expected) if (text[i] == c) return true;
                return false;
            }
            return false;
        }

        private static bool IsIdentifierStart(char c) { return char.IsLetter(c) || c == '_' || c == '$'; }
        private static bool IsIdentifierPart(char c) { return char.IsLetterOrDigit(c) || c == '_' || c == '$'; }
    }
}
