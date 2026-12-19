using System;
using System.Web.Script.Serialization;

namespace GalaxyKernelCore.Infrastructure
{
    internal static class Json
    {
        private static JavaScriptSerializer Create()
        {
            JavaScriptSerializer serializer = new JavaScriptSerializer();
            serializer.MaxJsonLength = 16 * 1024 * 1024;
            serializer.RecursionLimit = 100;
            return serializer;
        }

        public static string Serialize(object value)
        {
            return Create().Serialize(value);
        }

        public static T Deserialize<T>(string json)
        {
            if (string.IsNullOrEmpty(json)) return default(T);
            return Create().Deserialize<T>(LooseJson.ToStrict(json));
        }

        public static object Deserialize(string json)
        {
            if (string.IsNullOrEmpty(json)) return null;
            return Create().DeserializeObject(LooseJson.ToStrict(json));
        }
    }
}
