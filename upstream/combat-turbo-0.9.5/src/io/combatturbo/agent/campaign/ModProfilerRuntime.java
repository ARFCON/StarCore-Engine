package io.combatturbo.agent.campaign;

import com.sun.management.ThreadMXBean;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Formatter;
import java.util.Locale;

public final class ModProfilerRuntime {
   static final String[] PH = new String[]{
      "campaign.advance",
      "campaign.substep",
      "economy",
      "reach.index",
      "economy.stepper",
      "market",
      "script",
      "event",
      "combat.plugin",
      "market.callback",
      "economy.task",
      "hull.combat",
      "hull.campaign",
      "location.script"
   };
   static final int SIZE = 512 * PH.length;
   static final int DEPTH = 128;
   static final long[] LIMITS = new long[]{16700000L, 33300000L, 50000000L};
   static volatile Thread mainThread;
   static ModProfilerRuntime.Frame mainFrame;
   static final ThreadLocal<ModProfilerRuntime.Frame> LOCAL = new ThreadLocal<>();
   static final int HOT_MASK = 63;
   static final Object lock = new Object();
   static ModProfilerRuntime.Window window = new ModProfilerRuntime.Window();
   static volatile boolean running;
   static volatile String lastError = "";

   static ModProfilerRuntime.Frame current() {
      return Thread.currentThread() == mainThread ? mainFrame : LOCAL.get();
   }

   static ModProfilerRuntime.Frame startFrame() {
      ModProfilerRuntime.Frame var0 = current();
      if (var0 != null) {
         return var0;
      } else {
         synchronized (lock) {
            if (mainThread == null) {
               mainFrame = new ModProfilerRuntime.Frame();
               mainThread = Thread.currentThread();
               return mainFrame;
            }
         }

         var0 = new ModProfilerRuntime.Frame();
         LOCAL.set(var0);
         return var0;
      }
   }

   static boolean hot(int var0) {
      return var0 == 9 || var0 == 12 || var0 == 13;
   }

   static int tag(ModProfilerRuntime.Frame var0, Object var1, int var2) {
      if (var2 <= 4 || var2 == 10) {
         return 0;
      } else if (var1 == null) {
         return 1;
      } else {
         Class var3 = var1.getClass();
         if (var3 == var0.lastClass) {
            return var0.lastTag;
         } else {
            int var4 = var2 == 5
                  && var3.getClassLoader() == ClassLoader.getSystemClassLoader()
                  && var3.getName().equals("com.fs.starfarer.campaign.econ.Market")
               ? 0
               : ModAttribution.of(var3).number();
            var0.lastClass = var3;
            return var0.lastTag = var4;
         }
      }
   }

   static long allocated(ModProfilerRuntime.Frame var0) {
      var0.allocReads++;

      try {
         return ModProfilerRuntime.Alloc.bean == null ? -1L : ModProfilerRuntime.Alloc.bean.getThreadAllocatedBytes(Thread.currentThread().getId());
      } catch (Throwable var2) {
         return -1L;
      }
   }

   public static void frameStart(int var0) {
      try {
         ModProfilerRuntime.Frame var1 = var0 == 0 ? current() : startFrame();
         if (var1 == null) {
            return;
         }

         var1.reset();
         if (var0 == 0) {
            return;
         }

         startReporter();
         var1.mode = var0;
         var1.alloc = (++var1.seq & 127) == 0;
         var1.frameAllocStart = var1.alloc ? allocated(var1) : -1L;
         var1.start = System.nanoTime();
      } catch (Throwable var2) {
         abortFrame();
      }
   }

   public static void abortFrame() {
      try {
         ModProfilerRuntime.Frame var0 = current();
         if (var0 != null) {
            var0.reset();
         }
      } catch (Throwable var1) {
      }
   }

   public static void frameEnd() {
      try {
         commit(current(), System.nanoTime());
      } catch (Throwable var1) {
         abortFrame();
      }
   }

   static void commit(ModProfilerRuntime.Frame var0, long var1) {
      if (var0 != null && var0.mode != 0) {
         if (var0.sp != 0) {
            var0.reset();
         } else {
            long var3 = Math.max(0L, var1 - var0.start);
            long var5 = 0L;
            long var7 = var0.alloc ? allocated(var0) : -1L;
            synchronized (lock) {
               ModProfilerRuntime.Window var10 = window;
               var10.frames++;
               if (var0.alloc && var0.frameAllocStart >= 0L && var7 >= var0.frameAllocStart) {
                  var10.sampledFrames++;
                  var10.allocBytes = var10.allocBytes + (var7 - var0.frameAllocStart);
               }

               if (var0.mode == 1) {
                  var10.campaign++;
                  var10.n[Math.min(var0.steps, 64)]++;
               } else {
                  var10.combat++;
               }

               var10.wall += var3;
               var10.dropped = var10.dropped + var0.dropped;

               for (int var11 = 0; var11 < 3; var11++) {
                  if (var3 > LIMITS[var11]) {
                     var10.heavy[var11]++;
                  }
               }

               for (int var17 = 0; var17 < var0.n; var17++) {
                  int var12 = var0.used[var17];
                  if (var12 % PH.length == 1) {
                     var5 += var0.inclusive[var12];
                  }

                  ModProfilerRuntime.Row var13 = var10.rows[var12];
                  if (var13 == null) {
                     var10.rows[var12] = var13 = new ModProfilerRuntime.Row();
                  }

                  var13.calls = var13.calls + var0.calls[var12];
                  var13.self = var13.self + var0.self[var12];
                  var13.incl = var13.incl + var0.inclusive[var12];
                  var13.max = Math.max(var13.max, var0.max[var12]);
                  var13.errors = var13.errors + var0.bad[var12];
                  var13.samples = var13.samples + var0.samples[var12];

                  for (int var14 = 0; var14 < 3; var14++) {
                     if (var3 > LIMITS[var14] && (!hot(var12 % PH.length) || var0.samples[var12] > 0L)) {
                        if (var13.heavy[var14] == null) {
                           var13.heavy[var14] = new ModProfilerRuntime.Dist();
                        }

                        var13.heavy[var14].add(var0.max[var12]);
                     }
                  }
               }

               if (var0.mode == 1) {
                  var10.sim += var5;
                  var10.residual = var10.residual + Math.max(0L, var3 - var5);
               }
            }

            var0.reset();
         }
      }
   }

   public static int begin(Object var0, int var1) {
      try {
         ModProfilerRuntime.Frame var2 = current();
         return var2 != null && var2.mode != 0 ? push(var2, tag(var2, var0, var1) * PH.length + var1, var1, System.nanoTime()) : 0;
      } catch (Throwable var3) {
         return 0;
      }
   }

   static int push(ModProfilerRuntime.Frame var0, int var1, int var2, long var3) {
      if (var0.sp >= 128) {
         var0.dropped++;
         return 0;
      } else {
         int var5 = var0.sp;
         var0.ids[var5] = var1;
         var0.ts[var5] = var3;
         var0.child[var5] = 0L;
         if (var2 == 1) {
            var0.steps++;
         }

         return ++var0.sp;
      }
   }

   public static void end(int var0, boolean var1) {
      if (var0 != 0) {
         try {
            ModProfilerRuntime.Frame var2 = current();
            if (var2 != null) {
               pop(var2, var0, var1, System.nanoTime());
            }
         } catch (Throwable var3) {
            abortFrame();
         }
      }
   }

   static void pop(ModProfilerRuntime.Frame var0, int var1, boolean var2, long var3) {
      if (var1 > 0 && var1 == var0.sp) {
         int var5 = --var0.sp;
         int var6 = var0.ids[var5];
         long var7 = Math.max(0L, var3 - var0.ts[var5]);
         if (var0.calls[var6]++ == 0L) {
            var0.used[var0.n++] = var6;
         }

         var0.self[var6] = var0.self[var6] + Math.max(0L, var7 - var0.child[var5]);
         var0.inclusive[var6] = var0.inclusive[var6] + var7;
         var0.max[var6] = Math.max(var0.max[var6], var7);
         if (var2) {
            var0.bad[var6]++;
         }

         if (var5 > 0) {
            var0.child[var5 - 1] = var0.child[var5 - 1] + var7;
         }
      } else {
         var0.reset();
      }
   }

   public static long hotStart(Object var0, int var1) {
      try {
         ModProfilerRuntime.Frame var2 = current();
         if (var2 != null && var2.mode != 0) {
            int var3 = tag(var2, var0, var1) * PH.length + var1;
            if (var2.calls[var3]++ == 0L) {
               var2.used[var2.n++] = var3;
            }

            int var4 = var2.rng;
            var4 ^= var4 << 13;
            var4 ^= var4 >>> 17;
            var4 ^= var4 << 5;
            var2.rng = var4;
            return (var4 & 63) == 0 ? System.nanoTime() : 0L;
         } else {
            return 0L;
         }
      } catch (Throwable var5) {
         return 0L;
      }
   }

   public static void hotEnd(long var0, Object var2, int var3) {
      if (var0 != 0L) {
         long var4 = Math.max(0L, System.nanoTime() - var0);

         try {
            ModProfilerRuntime.Frame var6 = current();
            if (var6 == null || var6.mode == 0) {
               return;
            }

            int var7 = tag(var6, var2, var3) * PH.length + var3;
            if (var6.calls[var7] == 0L) {
               return;
            }

            var6.samples[var7]++;
            var6.inclusive[var7] = var6.inclusive[var7] + var4;
            var6.max[var7] = Math.max(var6.max[var7], var4);
         } catch (Throwable var8) {
         }
      }
   }

   static void startReporter() {
      if (!running) {
         synchronized (lock) {
            if (!running) {
               Thread var1 = new Thread(() -> {
                  long var0 = 5000L;

                  try {
                     var0 = Math.max(100L, Math.min(600000L, Long.getLong("combatturbo.profiler.reportIntervalMs", 5000L)));
                  } catch (Exception var4) {
                  }

                  while (true) {
                     try {
                        Thread.sleep(var0);
                        flush();
                        lastError = "";
                     } catch (InterruptedException var5) {
                        return;
                     } catch (Throwable var6) {
                        String var3 = var6.getClass().getSimpleName() + ": " + var6.getMessage();
                        if (!var3.equals(lastError)) {
                           lastError = var3;
                           System.err.println("[combat-turbo profiler] " + var3);
                        }
                     }
                  }
               }, "CombatTurbo-profiler-writer");
               var1.setDaemon(true);
               var1.setPriority(1);
               var1.setContextClassLoader(null);
               var1.start();
               running = true;
            }
         }
      }
   }

   static Path reportPath() throws Exception {
      String var0 = System.getProperty("combatturbo.profiler.reportPath");
      Path var1;
      if (var0 != null && !var0.isBlank()) {
         var1 = Path.of(var0);
      } else {
         Path var2 = Path.of(ModProfilerRuntime.class.getProtectionDomain().getCodeSource().getLocation().toURI()).toAbsolutePath();
         var1 = (Files.isDirectory(var2) ? var2 : var2.getParent()).resolve("logs/combat-turbo-profiler.log");
         if (!permitted(var1)) {
            var1 = Path.of(System.getProperty("user.home"), ".combat-turbo", "logs", "combat-turbo-profiler.log");
         }
      }

      var1 = var1.toAbsolutePath().normalize();
      if (permitted(var1) && var1.getParent() != null) {
         Path var6 = var1;

         while (var6 != null && !Files.exists(var6, LinkOption.NOFOLLOW_LINKS)) {
            var6 = var6.getParent();
         }

         if (var6 != null && permitted(var6.toRealPath())) {
            Path var3 = var6.toRealPath().resolve(var6.relativize(var1)).normalize();
            if (!permitted(var3)) {
               throw new IOException("untrusted report destination");
            } else {
               Files.createDirectories(var1.getParent());
               Path var4 = var1.getParent().toRealPath();
               if (permitted(var4) && permitted(var4.resolve(var1.getFileName())) && !Files.isSymbolicLink(var1)) {
                  return var4.resolve(var1.getFileName());
               } else {
                  throw new IOException("untrusted report directory");
               }
            }
         } else {
            throw new IOException("untrusted report path");
         }
      } else {
         throw new IOException("profiler report destination forbidden");
      }
   }

   static boolean permitted(Path var0) {
      String var1 = var0.toAbsolutePath().normalize().toString().replace('\\', '/').toLowerCase(Locale.ROOT);
      if (var1.startsWith("//")) {
         return false;
      } else {
         for (String var5 : System.getProperty("combatturbo.profiler.denyPrefix", "").split(",")) {
            String var6 = var5.trim().replace('\\', '/').toLowerCase(Locale.ROOT);
            if (!var6.isEmpty() && var1.startsWith(var6)) {
               return false;
            }
         }

         return true;
      }
   }

   static synchronized void flush() throws Exception {
      synchronized (lock) {
         if (window.frames == 0L) {
            return;
         }
      }

      Path var13 = reportPath();
      ModProfilerRuntime.Window var1;
      synchronized (lock) {
         var1 = window;
         window = new ModProfilerRuntime.Window();
      }

      Path var14 = Files.createTempFile(var13.getParent(), ".ct-profiler-", ".tmp");

      try {
         Files.writeString(var14, report(var1));

         try {
            Files.move(var14, var13, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
         } catch (AtomicMoveNotSupportedException var9) {
            Files.move(var14, var13, StandardCopyOption.REPLACE_EXISTING);
         }
      } finally {
         Files.deleteIfExists(var14);
      }
   }

   static String report(ModProfilerRuntime.Window var0) {
      StringBuilder var1 = new StringBuilder();
      Formatter var2 = new Formatter(var1, Locale.ROOT);
      var2.format(
         "Combat Turbo profiler %s | frames=%d campaign=%d combat=%d droppedSpans=%d%nFrame wall: GLListManager.nextFrame to Display.update inclusive; excludes subsequent FPS sleep.%nCampaign substep simulation=%.3f ms | other (render/input/swap/overhead)=%.3f ms%nN histogram (64=64+): ",
         Instant.now(),
         var0.frames,
         var0.campaign,
         var0.combat,
         var0.dropped,
         var0.sim / 1000000.0,
         var0.residual / 1000000.0
      );

      for (int var3 = 0; var3 < var0.n.length; var3++) {
         if (var0.n[var3] != 0L) {
            var2.format("%d:%d ", var3, var0.n[var3]);
         }
      }

      ArrayList<Integer> var9 = new ArrayList<>();
      long[] var4 = new long[512];

      for (int var5 = 0; var5 < var0.rows.length; var5++) {
         if (var0.rows[var5] != null) {
            var9.add(var5);
            var4[var5 / PH.length] = var4[var5 / PH.length] + var0.rows[var5].self;
         }
      }

      ArrayList<Integer> var10 = new ArrayList<>();

      for (int var6 = 0; var6 < var4.length; var6++) {
         if (var4[var6] > 0L) {
            var10.add(var6);
         }
      }

      var10.sort((var1x, var2x) -> Long.compare(var4[var2x], var4[var1x]));
      var2.format("%nTop Mod self ms%n");

      for (int var7 : var10) {
         var2.format("%s (%s) %.3f%n", ModAttribution.tags[var7].id(), ModAttribution.tags[var7].name(), var4[var7] / 1000000.0);
      }

      var2.format("Frame allocation samples=%d bytes=%d (frame boundaries only)%n", var0.sampledFrames, var0.allocBytes);
      var9.sort((var1x, var2x) -> Long.compare(var0.rows[var2x].self, var0.rows[var1x].self));
      var2.format("Timed Mod/phase: calls errors self_ms inclusive_ms mean_ms max_ms%n");

      for (int var15 : var9) {
         if (!hot(var15 % PH.length)) {
            ModProfilerRuntime.Row var8 = var0.rows[var15];
            var2.format(
               "%s/%s %d %d %.4f %.4f %.5f %.4f%n",
               ModAttribution.tags[var15 / PH.length].id(),
               PH[var15 % PH.length],
               var8.calls,
               var8.errors,
               var8.self / 1000000.0,
               var8.incl / 1000000.0,
               var8.incl / 1000000.0 / var8.calls,
               var8.max / 1000000.0
            );
         }
      }

      var2.format(
         "Hot callbacks: exact attempts, timed completions (~1/64), sampled mean_ms, sampled max_ms. Not added to self totals; included in timed parent. Exceptions untimed.%n"
      );

      for (int var16 : var9) {
         if (hot(var16 % PH.length)) {
            ModProfilerRuntime.Row var18 = var0.rows[var16];
            var2.format(
               "%s/%s %d %d %s %s%n",
               ModAttribution.tags[var16 / PH.length].id(),
               PH[var16 % PH.length],
               var18.calls,
               var18.samples,
               var18.samples == 0L ? "N/A" : String.format(Locale.ROOT, "%.5f", var18.incl / 1000000.0 / var18.samples),
               var18.samples == 0L ? "N/A" : String.format(Locale.ROOT, "%.5f", var18.max / 1000000.0)
            );
         }
      }

      for (int var14 = 0; var14 < 3; var14++) {
         int var17 = var14;
         var2.format(
            "Top heavy-frame spikes >%.1f ms (frames=%d; inclusive per-frame peak; p95/p99 recent 256 sampled peaks; ms)%n",
            LIMITS[var14] / 1000000.0,
            var0.heavy[var14]
         );
         var9.stream()
            .filter(var2x -> var0.rows[var2x].heavy[var17] != null)
            .sorted((var2x, var3x) -> Long.compare(var0.rows[var3x].heavy[var17].max, var0.rows[var2x].heavy[var17].max))
            .limit(24L)
            .forEach(
               var3x -> {
                  ModProfilerRuntime.Dist var4x = var0.rows[var3x].heavy[var17];
                  var2.format(
                     "%s/%s max=%.3f n=%d p95=%s p99=%s%n",
                     ModAttribution.tags[var3x / PH.length].id(),
                     PH[var3x % PH.length],
                     var4x.max / 1000000.0,
                     var4x.n,
                     var4x.n < 20 ? "N/A" : String.format(Locale.ROOT, "%.3f", var4x.q(0.95) / 1000000.0),
                     var4x.n < 100 ? "N/A" : String.format(Locale.ROOT, "%.3f", var4x.q(0.99) / 1000000.0)
                  );
               }
            );
      }

      return var1.toString();
   }

   private ModProfilerRuntime() {
   }

   static final class Alloc {
      static final ThreadMXBean bean = get();

      static ThreadMXBean get() {
         try {
            return ManagementFactory.getThreadMXBean() instanceof ThreadMXBean var1
                  && var1.isThreadAllocatedMemorySupported()
                  && var1.isThreadAllocatedMemoryEnabled()
               ? var1
               : null;
         } catch (Throwable var2) {
            return null;
         }
      }
   }

   static final class Dist {
      final long[] recent = new long[256];
      int index;
      int n;
      long max;

      void add(long var1) {
         this.recent[this.index++ & 0xFF] = var1;
         if (this.n < 256) {
            this.n++;
         }

         this.max = Math.max(this.max, var1);
      }

      long q(double var1) {
         long[] var3 = Arrays.copyOf(this.recent, this.n);
         Arrays.sort(var3);
         return this.n == 0 ? 0L : var3[(int)Math.ceil(var1 * this.n) - 1];
      }
   }

   static final class Frame {
      int mode;
      int sp;
      int steps;
      int seq;
      int n;
      int lastTag;
      int rng = 342343379;
      Class<?> lastClass;
      boolean alloc;
      long start;
      long dropped;
      long frameAllocStart;
      long allocReads;
      final int[] ids = new int[128];
      final int[] used = new int[ModProfilerRuntime.SIZE];
      final long[] ts = new long[128];
      final long[] child = new long[128];
      final long[] calls = new long[ModProfilerRuntime.SIZE];
      final long[] self = new long[ModProfilerRuntime.SIZE];
      final long[] inclusive = new long[ModProfilerRuntime.SIZE];
      final long[] max = new long[ModProfilerRuntime.SIZE];
      final long[] bad = new long[ModProfilerRuntime.SIZE];
      final long[] samples = new long[ModProfilerRuntime.SIZE];

      void reset() {
         for (int var1 = 0; var1 < this.n; var1++) {
            int var2 = this.used[var1];
            this.calls[var2] = this.self[var2] = this.inclusive[var2] = this.max[var2] = this.bad[var2] = this.samples[var2] = 0L;
         }

         this.mode = this.sp = this.steps = this.n = 0;
         this.dropped = 0L;
         this.lastClass = null;
      }
   }

   static final class Row {
      long calls;
      long self;
      long incl;
      long max;
      long errors;
      long samples;
      ModProfilerRuntime.Dist[] heavy = new ModProfilerRuntime.Dist[3];
   }

   static final class Window {
      ModProfilerRuntime.Row[] rows = new ModProfilerRuntime.Row[ModProfilerRuntime.SIZE];
      long[] n = new long[65];
      long[] heavy = new long[3];
      long frames;
      long combat;
      long campaign;
      long wall;
      long sim;
      long residual;
      long dropped;
      long allocBytes;
      long sampledFrames;
   }
}
