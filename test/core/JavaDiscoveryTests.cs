using System;
using System.IO;
using GalaxyKernelShared;

namespace GalaxyKernelCore.Tests
{
    internal static class JavaDiscoveryTests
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
            string root = Path.Combine(Path.GetTempPath(), "gk-java-discovery-" + Guid.NewGuid().ToString("N"));
            try
            {
                string jdk = Path.Combine(root, "Program Files", "Eclipse Adoptium", "jdk-17.0.10");
                string bin = Path.Combine(jdk, "bin");
                Directory.CreateDirectory(bin);
                string javaExe = Path.Combine(bin, "java.exe");
                string javawExe = Path.Combine(bin, "javaw.exe");
                File.WriteAllText(javaExe, "fake");
                File.WriteAllText(javawExe, "fake");
                File.WriteAllText(Path.Combine(jdk, "release"), "JAVA_VERSION=\"17.0.10\"\nIMPLEMENTOR=\"Eclipse Adoptium\"\n");
                Check(JavaDiscovery.FindJavaExe(jdk) == javaExe, "find home prefers bin java.exe");
                Check(JavaDiscovery.FindJavaExe(bin) == javaExe, "find bin directory");
                Check(JavaDiscovery.FindJavaExe(javawExe) == javaExe, "javaw path resolves sibling java.exe");
                Check(JavaDiscovery.FindJavaExe(Path.Combine(root, "missing")) == null, "missing path returns null");
                Check(JavaDiscovery.HomeFromExe(javaExe) == jdk, "home derived from bin exe");
                Check(JavaDiscovery.DetectVendor(jdk, javaExe, "17.0.10") == "Eclipse Temurin", "vendor from release file");
                Check(JavaDiscovery.DetectVendor("C:\\Program Files\\Microsoft\\jdk-17.0.13.11-hotspot", null, "17.0.13") == "Microsoft", "vendor from microsoft path");
                Check(JavaDiscovery.DetectVendor("C:\\Program Files\\Zulu\\zulu-17", null, "17.0.12") == "Azul Zulu", "vendor from zulu path");
                Check(JavaDiscovery.DetectVendor("C:\\custom\\jdk", null, "21.0.2") == "未知厂商", "unknown vendor fallback");
                Check(JavaDiscovery.ReadReleaseValue(Path.Combine(jdk, "release"), "IMPLEMENTOR") == "Eclipse Adoptium", "quoted release value parsed");
                string odd = Path.Combine(root, "odd-jdk");
                Directory.CreateDirectory(Path.Combine(odd, "bin"));
                File.WriteAllText(Path.Combine(odd, "bin", "javaw.exe"), "fake");
                Check(JavaDiscovery.FindJavaExe(odd) == Path.Combine(odd, "bin", "javaw.exe"), "javaw-only fallback");
            }
            finally
            {
                try { Directory.Delete(root, true); } catch { }
            }
            Console.WriteLine("JAVA_DISCOVERY_TESTS passed=" + passed + " failed=" + failed);
            Environment.Exit(failed == 0 ? 0 : 1);
        }
    }
}
