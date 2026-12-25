using System;
using System.Collections.Generic;
using System.Text;
using GalaxyKernelCore.Baking;
using GalaxyKernelCore.Game;

namespace GalaxyKernelCore.Tests
{
    /// <summary>Offline regression tests for game-version reading and VO release selection.</summary>
    internal static class VramVersionSelectionTests
    {
        private static int passed;
        private static int failed;

        private static void Check(bool condition, string name)
        {
            if (condition) { passed++; Console.WriteLine("PASS " + name); }
            else { failed++; Console.WriteLine("FAIL " + name); }
        }

        private static void Main()
        {
            Check(GameVersionReader.ExtractVersionOnly(BuildVersionClass("0.98a-RC8")) == "0.98a-RC8", "class file versionOnly parse");
            Check(GameVersionReader.ExtractVersionOnly(new byte[] { 1, 2, 3 }) == null, "malformed class rejected");
            Check(VramReleasePolicy.IsCompatible("0.98a-RC5", "0.98a-RC8"), "same 0.98a line older RC compatible");
            Check(!VramReleasePolicy.IsCompatible("0.98.5a-RC3", "0.98a-RC8"), "0.98.5a target rejected for 0.98a game");
            Check(!VramReleasePolicy.IsCompatible("0.98a-RC9", "0.98a-RC8"), "newer RC rejected");
            Check(VramReleasePolicy.IsCompatible("0.98a", "0.98a-RC8"), "base line without RC compatible");
            List<string> tags = new List<string> { "v1.0.51", "v1.0.50", "v1.0.49", "v1.0.48", "v1.0.47" };
            Dictionary<string, string> gameVersions = new Dictionary<string, string>();
            gameVersions["v1.0.51"] = "0.98.5a-RC3";
            gameVersions["v1.0.50"] = "0.98.5a-RC3";
            gameVersions["v1.0.49"] = "0.98.5a-RC3";
            gameVersions["v1.0.48"] = "0.98a-RC5";
            gameVersions["v1.0.47"] = "0.98a-RC5";
            Func<string, string> lookup = delegate(string tag) { return gameVersions[tag]; };
            Check(VramReleasePolicy.SelectTag(tags, lookup, "0.98a-RC8") == "v1.0.48", "0.98a-RC8 selects v1.0.48");
            Check(VramReleasePolicy.SelectTag(tags, lookup, "0.98.5a-RC3") == "v1.0.51", "0.98.5a-RC3 selects v1.0.51");
            Check(VramReleasePolicy.SelectTag(tags, lookup, "0.99a-RC1") == null, "unknown game line has no compatible release");
            Check(VramReleasePolicy.ShouldInstall("v1.0.51", "0.98.5a-RC3", "v1.0.48", "0.98a-RC8"), "incompatible newer install is downgraded");
            Check(!VramReleasePolicy.ShouldInstall("v1.0.48", "0.98a-RC5", "v1.0.48", "0.98a-RC8"), "compatible current install is kept");
            Check(VramReleasePolicy.ShouldInstall("v1.0.48", "0.98a-RC5", "v1.0.49", "0.98a-RC8"), "compatible older install is updated to newer compatible release");
            Console.WriteLine("VRAM_VERSION_TESTS passed=" + passed + " failed=" + failed);
            Environment.Exit(failed == 0 ? 0 : 1);
        }

        private static byte[] BuildVersionClass(string version)
        {
            List<byte> b = new List<byte>();
            WriteU4(b, 0xCAFEBABEu); WriteU2(b, 0); WriteU2(b, 52);
            WriteU2(b, 10);
            WriteUtf8(b, "com/fs/starfarer/Version");
            WriteClass(b, 1);
            WriteUtf8(b, "java/lang/Object");
            WriteClass(b, 3);
            WriteUtf8(b, "versionOnly");
            WriteUtf8(b, "Ljava/lang/String;");
            WriteUtf8(b, "ConstantValue");
            WriteUtf8(b, version);
            WriteString(b, 8);
            WriteU2(b, 0x0021); WriteU2(b, 2); WriteU2(b, 4); WriteU2(b, 0);
            WriteU2(b, 1);
            WriteU2(b, 0x0019); WriteU2(b, 5); WriteU2(b, 6); WriteU2(b, 1);
            WriteU2(b, 7); WriteU4(b, 2); WriteU2(b, 9);
            WriteU2(b, 0); WriteU2(b, 0);
            return b.ToArray();
        }

        private static void WriteUtf8(List<byte> b, string text)
        {
            byte[] bytes = Encoding.UTF8.GetBytes(text);
            WriteU1(b, 1); WriteU2(b, bytes.Length); b.AddRange(bytes);
        }

        private static void WriteClass(List<byte> b, int nameIndex) { WriteU1(b, 7); WriteU2(b, nameIndex); }
        private static void WriteString(List<byte> b, int utf8Index) { WriteU1(b, 8); WriteU2(b, utf8Index); }
        private static void WriteU1(List<byte> b, int value) { b.Add((byte)(value & 255)); }
        private static void WriteU2(List<byte> b, int value) { b.Add((byte)((value >> 8) & 255)); b.Add((byte)(value & 255)); }
        private static void WriteU4(List<byte> b, uint value) { b.Add((byte)((value >> 24) & 255)); b.Add((byte)((value >> 16) & 255)); b.Add((byte)((value >> 8) & 255)); b.Add((byte)(value & 255)); }
    }
}
