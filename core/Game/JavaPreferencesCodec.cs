using System;
using System.Collections.Generic;
using System.Text;

namespace GalaxyKernelCore.Game
{
    internal static class JavaPreferencesCodec
    {
        private const string StandardAlphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";
        private const string AltAlphabet = "!\"#$%&'(),-.:;<>@[]^`_{|}~abcdefghijklmnopqrstuvwxyz0123456789+?";

        public static string EncodeName(string javaName)
        {
            foreach (char c in javaName) if (c < 0x20 || c > 0x7f) return "/!" + AltBase64Encode(Utf16Be(javaName));
            StringBuilder output = new StringBuilder();
            foreach (char c in javaName)
            {
                if (c == '\\') output.Append("//");
                else if (c == '/') output.Append('\\');
                else if (c >= 'A' && c <= 'Z') output.Append('/').Append(c);
                else output.Append(c);
            }
            return output.ToString();
        }

        public static string DecodeName(string windowsName)
        {
            if (windowsName.StartsWith("/!", StringComparison.Ordinal)) return Utf16BeToString(AltBase64Decode(windowsName.Substring(2)));
            StringBuilder output = new StringBuilder();
            for (int i = 0; i < windowsName.Length; i++)
            {
                char c = windowsName[i];
                if (c == '/' && i + 1 < windowsName.Length)
                {
                    char next = windowsName[i + 1];
                    if (next == '/') { output.Append('\\'); i++; continue; }
                    if (next >= 'A' && next <= 'Z') { output.Append(next); i++; continue; }
                }
                output.Append(c == '\\' ? '/' : c);
            }
            return output.ToString();
        }

        public static string EncodeValue(string javaValue)
        {
            StringBuilder output = new StringBuilder();
            foreach (char c in javaValue)
            {
                if (c < 0x20 || c > 0x7f) output.Append("/u").Append(((int)c).ToString("X4"));
                else if (c == '\\') output.Append("//");
                else if (c == '/') output.Append('\\');
                else if (c >= 'A' && c <= 'Z') output.Append('/').Append(c);
                else output.Append(c);
            }
            return output.ToString();
        }

        public static string DecodeValue(string windowsValue)
        {
            StringBuilder output = new StringBuilder();
            for (int i = 0; i < windowsValue.Length; i++)
            {
                char c = windowsValue[i];
                if (c == '/' && i + 1 < windowsValue.Length)
                {
                    char next = windowsValue[i + 1];
                    if (next == 'u' && i + 5 < windowsValue.Length)
                    {
                        int code = int.Parse(windowsValue.Substring(i + 2, 4), System.Globalization.NumberStyles.HexNumber);
                        output.Append((char)code); i += 5; continue;
                    }
                    if (next >= 'A' && next <= 'Z') { output.Append(next); i++; continue; }
                    if (next == '/') { output.Append('\\'); i++; continue; }
                }
                output.Append(c == '\\' ? '/' : c);
            }
            return output.ToString();
        }

        private static byte[] Utf16Be(string value)
        {
            byte[] bytes = new byte[value.Length * 2];
            for (int i = 0; i < value.Length; i++) { bytes[i * 2] = (byte)(value[i] >> 8); bytes[i * 2 + 1] = (byte)value[i]; }
            return bytes;
        }

        private static string Utf16BeToString(byte[] bytes)
        {
            StringBuilder output = new StringBuilder(bytes.Length / 2);
            for (int i = 0; i + 1 < bytes.Length; i += 2) output.Append((char)((bytes[i] << 8) | bytes[i + 1]));
            return output.ToString();
        }

        private static string AltBase64Encode(byte[] data)
        {
            string standard = Convert.ToBase64String(data);
            StringBuilder output = new StringBuilder(standard.Length);
            foreach (char c in standard) output.Append(c == '=' ? '=' : AltAlphabet[StandardAlphabet.IndexOf(c)]);
            return output.ToString();
        }

        private static byte[] AltBase64Decode(string text)
        {
            StringBuilder standard = new StringBuilder(text.Length);
            foreach (char c in text) standard.Append(c == '=' ? '=' : StandardAlphabet[AltAlphabet.IndexOf(c)]);
            return Convert.FromBase64String(standard.ToString());
        }
    }
}
