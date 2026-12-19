using System;
using System.Collections.Generic;
using GalaxyKernelCore.Game;

namespace GalaxyKernelCore.Tests
{
    internal static class JavaPreferencesTests
    {
        private static int passed;
        private static int failed;
        private static void Check(bool condition, string name) { if (condition) { passed++; Console.WriteLine("PASS " + name); } else { failed++; Console.WriteLine("FAIL " + name); } }

        private static void Main()
        {
            Check(JavaPreferencesCodec.EncodeName("controlsVersion") == "controls/Version", "encode controlsVersion");
            Check(JavaPreferencesCodec.EncodeName("gameplaySettings") == "gameplay/Settings", "encode gameplaySettings");
            Check(JavaPreferencesCodec.EncodeName("screenScale") == "screen/Scale", "encode screenScale");
            Check(JavaPreferencesCodec.EncodeName("numAASamples") == "num/A/A/Samples", "encode numAASamples");
            Check(JavaPreferencesCodec.DecodeName("controls/Version") == "controlsVersion", "decode controlsVersion");
            Check(JavaPreferencesCodec.EncodeValue("damageFloaties") == "damage/Floaties", "encode value uppercase");
            Check(JavaPreferencesCodec.DecodeValue("damage/Floaties") == "damageFloaties", "decode value uppercase");
            Check(JavaPreferencesCodec.DecodeValue(JavaPreferencesCodec.EncodeValue("a/b\\cABC中\u0001")) == "a/b\\cABC中\u0001", "value roundtrip");
            string encoded = JavaPreferencesCodec.EncodeName("中文表");
            Check(encoded.StartsWith("/!", StringComparison.Ordinal) && JavaPreferencesCodec.DecodeName(encoded) == "中文表", "altBase64 name roundtrip");
            JavaPreferencesStore store = new JavaPreferencesStore();
            Dictionary<string, string> values = store.ReadDecoded();
            if (values.ContainsKey("gameplaySettings")) Check(values["gameplaySettings"].TrimStart().StartsWith("{", StringComparison.Ordinal), "read registry gameplaySettings");
            if (values.ContainsKey("controlsVersion")) Check(values["controlsVersion"].Length > 0, "read registry controlsVersion");
            Console.WriteLine("JAVA_PREFS_TESTS passed=" + passed + " failed=" + failed);
            Environment.Exit(failed == 0 ? 0 : 1);
        }
    }
}
