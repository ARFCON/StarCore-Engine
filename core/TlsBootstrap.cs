using System;
using System.IO;
using System.Net;
using System.Text;
using System.Threading;

namespace GalaxyKernelCore
{
    /// <summary>
    /// Shared TLS / HTTP bootstrap for every network access in GalaxyKernelCore:
    /// enables TLS 1.2 (and TLS 1.3 only when the runtime and OS support it), keeps the
    /// system certificate validation untouched, disables Expect: 100-continue, applies
    /// bounded timeouts/redirects/retries and produces readable failure messages.
    /// </summary>
    internal static class TlsBootstrap
    {
        private const int Tls12Value = 3072;
        private const int Tls13Value = 12288;
        private const int MaxRedirects = 5;
        private const int DefaultAttempts = 2;
        private const int ReadBufferSize = 65536;
        private static readonly object Sync = new object();
        private static readonly byte[] Buffer = new byte[ReadBufferSize];
        private static bool initialized;
        private static bool tls13Active;

        public static bool Tls13Enabled { get { return tls13Active; } }

        public static string ActiveProtocolsLabel
        {
            get { return tls13Active ? "TLS 1.2 + TLS 1.3" : "TLS 1.2"; }
        }

        public static void EnsureInitialized()
        {
            if (initialized) return;
            lock (Sync)
            {
                if (initialized) return;
                ApplyProtocols(true);
                try { ServicePointManager.Expect100Continue = false; } catch (Exception) { }
                try
                {
                    if (ServicePointManager.DefaultConnectionLimit < 16) ServicePointManager.DefaultConnectionLimit = 16;
                }
                catch (Exception) { }
                initialized = true;
            }
        }

        private static void ApplyProtocols(bool allowTls13)
        {
            try
            {
                int mask = Tls12Value;
                bool use13 = allowTls13 && CanUseTls13();
                if (use13) mask |= Tls13Value;
                ServicePointManager.SecurityProtocol = (SecurityProtocolType)mask;
                tls13Active = use13;
            }
            catch (Exception)
            {
                tls13Active = false;
                try { ServicePointManager.SecurityProtocol = (SecurityProtocolType)Tls12Value; } catch (Exception) { }
            }
        }

        private static bool CanUseTls13()
        {
            try
            {
                if (!Enum.IsDefined(typeof(SecurityProtocolType), (SecurityProtocolType)Tls13Value)) return false;
                Version os = Environment.OSVersion.Version;
                return os.Major == 10 && os.Build >= 22000;
            }
            catch (Exception) { return false; }
        }

        private static void DisableTls13()
        {
            lock (Sync)
            {
                if (!tls13Active) return;
                tls13Active = false;
                try { ServicePointManager.SecurityProtocol = (SecurityProtocolType)Tls12Value; } catch (Exception) { }
            }
        }

        public static HttpWebRequest CreateRequest(string url, int timeoutMs, int readWriteTimeoutMs)
        {
            EnsureInitialized();
            HttpWebRequest request = (HttpWebRequest)WebRequest.Create(url);
            request.UserAgent = "GalaxyKernelCore";
            request.Timeout = timeoutMs;
            request.ReadWriteTimeout = readWriteTimeoutMs;
            request.AllowAutoRedirect = true;
            request.MaximumAutomaticRedirections = MaxRedirects;
            request.KeepAlive = true;
            try { request.Expect = string.Empty; } catch (Exception) { }
            return request;
        }

        public static string GetText(string url, int timeoutMs, int maxAttempts)
        {
            EnsureInitialized();
            Exception last = null;
            int attempts = Math.Max(1, maxAttempts);
            for (int attempt = 1; attempt <= attempts; attempt++)
            {
                try
                {
                    HttpWebRequest request = CreateRequest(url, timeoutMs, timeoutMs);
                    using (HttpWebResponse response = (HttpWebResponse)request.GetResponse())
                    using (StreamReader reader = new StreamReader(response.GetResponseStream(), Encoding.UTF8))
                    {
                        return reader.ReadToEnd();
                    }
                }
                catch (Exception failure)
                {
                    last = failure;
                    if (ShouldRetry(failure, attempt, attempts)) continue;
                    break;
                }
            }
            throw new InvalidOperationException(BuildError("请求", url, last));
        }

        public static void DownloadFile(string url, string destination, int timeoutMs, int readWriteTimeoutMs,
                                        int maxAttempts, Action<long, long> progress)
        {
            EnsureInitialized();
            Exception last = null;
            int attempts = Math.Max(1, maxAttempts);
            string partial = destination + ".part";
            for (int attempt = 1; attempt <= attempts; attempt++)
            {
                try
                {
                    DownloadOnce(url, partial, timeoutMs, readWriteTimeoutMs, progress);
                    if (File.Exists(destination)) File.Delete(destination);
                    File.Move(partial, destination);
                    return;
                }
                catch (Exception failure)
                {
                    last = failure;
                    TryDelete(partial);
                    if (ShouldRetry(failure, attempt, attempts)) continue;
                    break;
                }
            }
            throw new InvalidOperationException(BuildError("下载", url, last));
        }

        private static void DownloadOnce(string url, string partial, int timeoutMs, int readWriteTimeoutMs,
                                         Action<long, long> progress)
        {
            HttpWebRequest request = CreateRequest(url, timeoutMs, readWriteTimeoutMs);
            using (HttpWebResponse response = (HttpWebResponse)request.GetResponse())
            using (Stream input = response.GetResponseStream())
            using (FileStream output = new FileStream(partial, FileMode.Create, FileAccess.Write, FileShare.None))
            {
                long total = response.ContentLength;
                long done = 0;
                int read;
                while ((read = input.Read(Buffer, 0, Buffer.Length)) > 0)
                {
                    output.Write(Buffer, 0, read);
                    done += read;
                    if (progress != null) progress(done, total);
                }
                output.Flush();
                if (total > 0 && done != total)
                {
                    throw new IOException("下载不完整: " + done + "/" + total + " bytes");
                }
            }
        }

        private static bool ShouldRetry(Exception failure, int attempt, int attempts)
        {
            if (attempt >= attempts) return false;
            if (failure == null) return false;
            WebException web = failure as WebException;
            if (web != null && tls13Active)
            {
                if (web.Status == WebExceptionStatus.SecureChannelFailure
                    || web.Status == WebExceptionStatus.TrustFailure
                    || web.Status == WebExceptionStatus.ConnectFailure
                    || web.Status == WebExceptionStatus.ReceiveFailure)
                {
                    DisableTls13();
                    return true;
                }
            }
            bool transient = failure is IOException;
            if (web != null)
            {
                switch (web.Status)
                {
                    case WebExceptionStatus.Timeout:
                    case WebExceptionStatus.ConnectFailure:
                    case WebExceptionStatus.SendFailure:
                    case WebExceptionStatus.ReceiveFailure:
                    case WebExceptionStatus.ConnectionClosed:
                    case WebExceptionStatus.KeepAliveFailure:
                    case WebExceptionStatus.PipelineFailure:
                    case WebExceptionStatus.RequestCanceled:
                    case WebExceptionStatus.SecureChannelFailure:
                        transient = true;
                        break;
                    default:
                        transient = false;
                        break;
                }
            }
            if (!transient) return false;
            try { Thread.Sleep(attempt <= 1 ? 400 : 900); } catch (Exception) { }
            return true;
        }

        public static string BuildError(string action, string url, Exception failure)
        {
            return action + "（" + HostOf(url) + "）失败: " + DescribeFailure(failure);
        }

        public static string DescribeFailure(Exception failure)
        {
            WebException web = failure as WebException;
            if (web != null)
            {
                string hint = DescribeWebStatus(web);
                string detail = web.InnerException != null ? web.InnerException.Message : web.Message;
                return hint + " [" + detail + "]（协议: " + ActiveProtocolsLabel + "）";
            }
            if (failure is TimeoutException) return "请求超时（协议: " + ActiveProtocolsLabel + "）";
            if (failure is IOException) return "读写失败: " + failure.Message;
            return failure == null ? "未知错误" : (failure.GetType().Name + ": " + failure.Message);
        }

        private static string DescribeWebStatus(WebException web)
        {
            switch (web.Status)
            {
                case WebExceptionStatus.TrustFailure:
                case WebExceptionStatus.SecureChannelFailure:
                    return "TLS/SSL 握手失败：已启用 " + ActiveProtocolsLabel
                        + "，请检查系统时间、代理/防火墙与系统是否支持 TLS 1.2（未绕过证书校验）";
                case WebExceptionStatus.Timeout:
                    return "请求超时";
                case WebExceptionStatus.NameResolutionFailure:
                case WebExceptionStatus.ProxyNameResolutionFailure:
                    return "域名解析失败（DNS/代理）";
                case WebExceptionStatus.ConnectFailure:
                    return "无法连接服务器（网络/代理/防火墙）";
                case WebExceptionStatus.ProtocolError:
                    HttpWebResponse response = web.Response as HttpWebResponse;
                    return response != null
                        ? "HTTP " + (int)response.StatusCode + " " + response.StatusDescription
                        : "HTTP 协议错误";
                default:
                    return "网络错误 " + web.Status;
            }
        }

        public static string HostOf(string url)
        {
            try { return new Uri(url).Host; } catch (Exception) { return url ?? "?"; }
        }

        private static void TryDelete(string path)
        {
            try { if (File.Exists(path)) File.Delete(path); } catch (Exception) { }
        }
    }
}
