using System;
using System.IO;

namespace GalaxyKernelCore.Infrastructure
{
    internal sealed class OperationLock : IDisposable
    {
        private readonly FileStream stream;

        private OperationLock(FileStream stream)
        {
            this.stream = stream;
        }

        public static OperationLock Acquire(string gameRoot)
        {
            Directory.CreateDirectory(PathLayout.DataRoot(gameRoot));
            try
            {
                FileStream stream = new FileStream(PathLayout.LockFile(gameRoot), FileMode.OpenOrCreate, FileAccess.ReadWrite, FileShare.None);
                return new OperationLock(stream);
            }
            catch (IOException)
            {
                throw new InvalidOperationException("另一个星核操作正在进行（安装/卸载/更新），请等待其完成");
            }
        }

        public void Dispose()
        {
            stream.Dispose();
        }
    }
}
