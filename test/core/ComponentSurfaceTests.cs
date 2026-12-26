using System;
using System.Reflection;
using GalaxyKernelCore;

namespace GalaxyKernelCore.Tests
{
    internal static class ComponentSurfaceTests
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
            Assembly assembly = typeof(RuntimeReportService).Assembly;
            Type[] types = assembly.GetTypes();
            bool hasBaking = false, hasComponent = false;
            foreach (Type type in types)
            {
                if (type.Namespace == "GalaxyKernelCore.Baking") hasBaking = true;
                string name = type.Name;
                if (name == "ComponentManager" || name == "ComponentDownloader" || name == "DownloadCache" || name == "ComponentCatalog" || name == "ComponentSpec" || name == "VramReleaseResolver" || name == "VramOptimizerBridge" || name == "ConsoleShellBake") hasComponent = true;
                if (name.StartsWith("ComponentManager") || name.StartsWith("ComponentDownloader") || name.StartsWith("DownloadCache")) hasComponent = true;
            }
            Check(types.Length > 0, "assembly types loaded");
            Check(hasBaking, "GalaxyKernelCore.Baking namespace restored");
            Check(hasComponent, "component manager/download/cache types restored");
            Check(Array.IndexOf(GalaxyKernelShared.GameLaunchSpec.SafeModeProperties, "hypernova.frameProbe=false") >= 0, "safe mode disables hypernova probe");
            Check(GalaxyKernelShared.GameLaunchSpec.FrPresentProperty == "-Dstarsector.galaxy.frPresent=true", "frPresent property constant");
            FieldInfo[] reportFields = typeof(RuntimeReport).GetFields(BindingFlags.Public | BindingFlags.Instance);
            bool hasComponentsField = false, hasSummaryField = false;
            foreach (FieldInfo field in reportFields)
            {
                if (field.Name == "Components") hasComponentsField = true;
                if (field.Name == "ComponentSummary") hasSummaryField = true;
            }
            Check(hasComponentsField && hasSummaryField, "RuntimeReport exposes component fields");
            Type manager = assembly.GetType("GalaxyKernelCore.ComponentManager");
            Check(manager != null && manager.GetMethod("ImportLocalZip", BindingFlags.Public | BindingFlags.Static) != null && manager.GetMethod("ClearDownloadCache", BindingFlags.Public | BindingFlags.Static) != null, "component import/cache methods restored");
            Type shell = assembly.GetType("GalaxyKernelCore.UI.ConsoleShell");
            Check(shell != null && shell.GetMethod("ShowBakeDialog", BindingFlags.Instance | BindingFlags.NonPublic, null, new Type[] { typeof(bool) }, null) != null, "ConsoleShell bake dialog restored");
            Console.WriteLine("COMPONENT_SURFACE_TESTS passed=" + passed + " failed=" + failed);
            Environment.Exit(failed == 0 ? 0 : 1);
        }
    }
}