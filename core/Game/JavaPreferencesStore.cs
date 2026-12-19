using System;
using System.Collections.Generic;
using GalaxyKernelCore.Infrastructure;
using Microsoft.Win32;

namespace GalaxyKernelCore.Game
{
    internal interface IPreferencesStore
    {
        Dictionary<string, string> ReadRaw();
        Dictionary<string, string> ReadDecoded();
        string GetDecoded(string javaName);
        void WriteDecoded(string javaName, string value);
        void RestoreRaw(Dictionary<string, string> snapshot);
    }

    internal sealed class JavaPreferencesStore : IPreferencesStore
    {
        private const string RegistryPath = @"Software\JavaSoft\Prefs\com\fs\starfarer";

        public Dictionary<string, string> ReadRaw()
        {
            Dictionary<string, string> result = new Dictionary<string, string>(StringComparer.Ordinal);
            using (RegistryKey key = Registry.CurrentUser.OpenSubKey(RegistryPath, false))
            {
                if (key == null) return result;
                foreach (string name in key.GetValueNames())
                {
                    object value = key.GetValue(name);
                    if (value != null) result[name] = Convert.ToString(value);
                }
            }
            return result;
        }

        public Dictionary<string, string> ReadDecoded()
        {
            Dictionary<string, string> result = new Dictionary<string, string>(StringComparer.Ordinal);
            foreach (KeyValuePair<string, string> pair in ReadRaw())
            {
                try { result[JavaPreferencesCodec.DecodeName(pair.Key)] = JavaPreferencesCodec.DecodeValue(pair.Value); } catch { }
            }
            return result;
        }

        public string GetDecoded(string javaName)
        {
            Dictionary<string, string> values = ReadDecoded();
            string value;
            return values.TryGetValue(javaName, out value) ? value : null;
        }

        public void WriteDecoded(string javaName, string value)
        {
            string encodedName = JavaPreferencesCodec.EncodeName(javaName);
            string encodedValue = JavaPreferencesCodec.EncodeValue(value);
            using (RegistryKey key = Registry.CurrentUser.CreateSubKey(RegistryPath))
            {
                if (key == null) throw new InvalidOperationException("无法打开 Java Preferences 注册表键");
                key.SetValue(encodedName, encodedValue, RegistryValueKind.String);
            }
        }

        public void DeleteEncodedName(string encodedName)
        {
            using (RegistryKey key = Registry.CurrentUser.OpenSubKey(RegistryPath, true))
            {
                if (key != null) key.DeleteValue(encodedName, false);
            }
        }

        public void RestoreRaw(Dictionary<string, string> snapshot)
        {
            Dictionary<string, string> current = ReadRaw();
            using (RegistryKey key = Registry.CurrentUser.CreateSubKey(RegistryPath))
            {
                if (key == null) throw new InvalidOperationException("无法打开 Java Preferences 注册表键");
                foreach (KeyValuePair<string, string> pair in current)
                {
                    if (!snapshot.ContainsKey(pair.Key)) key.DeleteValue(pair.Key, false);
                }
                foreach (KeyValuePair<string, string> pair in snapshot)
                {
                    key.SetValue(pair.Key, pair.Value, RegistryValueKind.String);
                }
            }
        }
    }
}
