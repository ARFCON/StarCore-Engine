using System;
using System.IO;
using System.IO.Compression;
using System.Text;

namespace GalaxyKernelCore.Game
{
    /// <summary>
    /// Reads Starsector's compiled game version from starsector-core/starfarer_obf.jar.
    /// The jar has no version manifest; com/fs/starfarer/Version.class stores
    /// "public static final String versionOnly = ..." as a ConstantValue.
    /// </summary>
    internal static class GameVersionReader
    {
        private const int Magic = unchecked((int)0xCAFEBABE);

        public static string Read(string gameRoot)
        {
            if (string.IsNullOrEmpty(gameRoot)) return null;
            string jar = Path.Combine(gameRoot, "starsector-core", "starfarer_obf.jar");
            if (!File.Exists(jar)) return null;
            try
            {
                using (ZipArchive archive = ZipFile.OpenRead(jar))
                {
                    ZipArchiveEntry entry = archive.GetEntry("com/fs/starfarer/Version.class");
                    if (entry == null) return null;
                    using (Stream stream = entry.Open()) return ExtractVersionOnly(ReadAll(stream));
                }
            }
            catch (Exception) { return null; }
        }

        internal static string ExtractVersionOnly(byte[] data)
        {
            if (data == null || data.Length < 24 || U4(data, 0) != Magic) return null;
            int count = U2(data, 8);
            string[] utf8;
            int[] stringRefs;
            int pos = 10;
            if (!ReadConstantPool(data, ref pos, count, out utf8, out stringRefs)) return null;
            pos += 6;
            int interfaces = U2(data, pos);
            pos += 2 + interfaces * 2;
            if (pos + 2 > data.Length) return null;
            int fields = U2(data, pos);
            pos += 2;
            return FindVersionField(data, pos, fields, utf8, stringRefs);
        }

        private static bool ReadConstantPool(byte[] d, ref int pos, int count, out string[] utf8, out int[] stringRefs)
        {
            utf8 = new string[count];
            stringRefs = new int[count];
            for (int i = 1; i < count; i++)
            {
                if (pos >= d.Length) return false;
                int tag = d[pos++];
                if (tag == 1)
                {
                    if (pos + 2 > d.Length) return false;
                    int length = U2(d, pos); pos += 2;
                    if (pos + length > d.Length) return false;
                    utf8[i] = Encoding.UTF8.GetString(d, pos, length);
                    pos += length;
                }
                else if (tag == 8)
                {
                    if (pos + 2 > d.Length) return false;
                    stringRefs[i] = U2(d, pos); pos += 2;
                }
                else
                {
                    if (!SkipConstant(d, ref pos, tag)) return false;
                    if (tag == 5 || tag == 6) i++;
                }
            }
            return true;
        }

        private static bool SkipConstant(byte[] d, ref int pos, int tag)
        {
            int size;
            if (tag == 3 || tag == 4 || tag == 9 || tag == 10 || tag == 11 || tag == 12 || tag == 17 || tag == 18) size = 4;
            else if (tag == 5 || tag == 6) size = 8;
            else if (tag == 7 || tag == 16 || tag == 19 || tag == 20) size = 2;
            else if (tag == 15) size = 3;
            else return false;
            if (pos + size > d.Length) return false;
            pos += size;
            return true;
        }

        private static string FindVersionField(byte[] d, int pos, int fields, string[] utf8, int[] stringRefs)
        {
            for (int i = 0; i < fields; i++)
            {
                if (pos + 8 > d.Length) return null;
                int name = U2(d, pos + 2);
                int descriptor = U2(d, pos + 4);
                int attributes = U2(d, pos + 6);
                pos += 8;
                bool isVersion = utf8[name] == "versionOnly" && utf8[descriptor] == "Ljava/lang/String;";
                for (int a = 0; a < attributes; a++)
                {
                    if (pos + 6 > d.Length) return null;
                    int attrName = U2(d, pos);
                    int length = U4(d, pos + 2);
                    int body = pos + 6;
                    if (length < 0 || body + length > d.Length) return null;
                    if (isVersion && utf8[attrName] == "ConstantValue" && length >= 2)
                    {
                        int constant = U2(d, body);
                        if (constant > 0 && constant < stringRefs.Length)
                        {
                            int textIndex = stringRefs[constant];
                            if (textIndex > 0 && textIndex < utf8.Length) return utf8[textIndex];
                        }
                    }
                    pos = body + length;
                }
            }
            return null;
        }

        private static byte[] ReadAll(Stream stream)
        {
            byte[] buffer = new byte[8192];
            MemoryStream output = new MemoryStream();
            int read;
            while ((read = stream.Read(buffer, 0, buffer.Length)) > 0) output.Write(buffer, 0, read);
            return output.ToArray();
        }

        private static int U2(byte[] d, int pos) { return (d[pos] << 8) | d[pos + 1]; }
        private static int U4(byte[] d, int pos) { return (d[pos] << 24) | (d[pos + 1] << 16) | (d[pos + 2] << 8) | d[pos + 3]; }
    }
}
