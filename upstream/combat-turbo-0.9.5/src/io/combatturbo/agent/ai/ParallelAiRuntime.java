package io.combatturbo.agent.ai;

import io.combatturbo.agent.FastGridState;
import io.combatturbo.agent.FighterAiReturningRaceGuardPatch;
import io.combatturbo.agent.FighterMissileSquadCachePatch;
import io.combatturbo.agent.FighterTargetLookup;
import io.combatturbo.agent.TurboRuntime;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.ref.WeakReference;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.LongAdder;
import java.util.function.IntConsumer;
import java.util.logging.Level;

public final class ParallelAiRuntime {
   public static final int SAFE = 0;
   public static final int WAVE1 = 1;
   public static final int WAVE2 = 2;
   public static final int MIN_FAST = 8;
   private static volatile boolean livePaused = false;
   private static final AtomicInteger TRIPPED_COUNT = new AtomicInteger();
   private static final boolean MEASURE = Boolean.getBoolean("combatturbo.ai.telemetry");
   private static final ThreadLocal<ParallelAiRuntime.Live> LIVE = new ThreadLocal<>();
   private static final ClassValue<MethodHandle> ADVANCE = new ClassValue<MethodHandle>() {
      protected MethodHandle computeValue(Class<?> var1) {
         try {
            Class var2 = Class.forName("com.fs.starfarer.combat.ai.AI", false, var1.getClassLoader());
            return MethodHandles.publicLookup()
               .findVirtual(var2, "advance", MethodType.methodType(void.class, float.class))
               .asType(MethodType.methodType(void.class, Object.class, float.class));
         } catch (ReflectiveOperationException var3) {
            throw new IllegalStateException(var3);
         }
      }
   };
   private static final ClassValue<MethodHandle> GET_FLAGS = new ClassValue<MethodHandle>() {
      protected MethodHandle computeValue(Class<?> var1) {
         try {
            Class var2 = Class.forName("com.fs.starfarer.api.combat.ShipAIPlugin", false, var1.getClassLoader());
            if (!var2.isAssignableFrom(var1)) {
               return null;
            } else {
               Class var3 = Class.forName("com.fs.starfarer.api.combat.ShipwideAIFlags", false, var1.getClassLoader());
               return MethodHandles.publicLookup()
                  .findVirtual(var2, "getAIFlags", MethodType.methodType(var3))
                  .asType(MethodType.methodType(Object.class, Object.class));
            }
         } catch (ReflectiveOperationException var4) {
            return null;
         }
      }
   };
   private static final ParallelAiRuntime.WingVerdict BAD_WING = new ParallelAiRuntime.WingVerdict(null, false, false, false, false, false);

   private ParallelAiRuntime() {
   }

   private static void clearAux() {
      ThreatShipSnapshot.unpublish();
      MissileCandidateRegistry.unpublish();
      FighterTargetLookup.clearLastCache();
   }

   static void logFailure(Throwable var0) {
      int var1 = TRIPPED_COUNT.incrementAndGet();
      System.setProperty("io.combatturbo.ai.trippedCount", Integer.toString(var1));
      String var2 = var0.getClass().getSimpleName() + (var0.getMessage() == null ? "" : ": " + var0.getMessage());
      System.setProperty("io.combatturbo.ai.lastTrip", var2);
      StringWriter var3 = new StringWriter();
      var0.printStackTrace(new PrintWriter(var3));
      TurboRuntime.log(Level.WARNING, "AI parallel execution disabled for battle: " + var3);
   }

   public static boolean isLivePaused() {
      return livePaused;
   }

   public static void setLivePaused(boolean var0) {
      livePaused = var0;
      System.setProperty("io.combatturbo.ai.paused", Boolean.toString(var0));
      TurboRuntime.log(Level.INFO, "AI parallel live pause set to " + var0);
   }

   public static int trippedCount() {
      return TRIPPED_COUNT.get();
   }

   public static long basicWorkerHits() {
      return MEASURE ? ParallelAiRuntime.Hits.BASIC.sum() : 0L;
   }

   public static long fighterWorkerHits() {
      return MEASURE ? ParallelAiRuntime.Hits.FIGHTER.sum() : 0L;
   }

   private static Object ownFlagsOf(Object var0) {
      if (var0 == null) {
         return null;
      } else {
         MethodHandle var1 = GET_FLAGS.get(var0.getClass());
         if (var1 == null) {
            return null;
         } else {
            try {
               return (Object)var1.invokeExact((Object)var0);
            } catch (Throwable var3) {
               return null;
            }
         }
      }
   }

   public static void begin(Object var0, Object var1, Object var2, Object var3, Object var4) {
      ParallelAiRuntime.Live var5 = LIVE.get();
      if (var5 != null && var5.depth > 0) {
         var5.depth++;
      } else {
         boolean var6 = false;
         if (var0 != null) {
            try {
               var6 = Wave4Ai.certified(var0);
            } catch (Throwable var9) {
               var6 = false;
            }
         }

         if (!var6) {
            if (var5 != null) {
               var5.batch.revokeWorkerAdmission();
            }
         } else {
            if (var5 == null || var5.battle.get() != var0) {
               if (var5 != null) {
                  var5.batch.close();
               }

               var5 = new ParallelAiRuntime.Live();
               var5.battle = new WeakReference<>(var0);
               LIVE.set(var5);
            }

            var5.depth = 1;
            var5.batch.admitCertifiedWorkers();
            if (!var5.batch.tripped()) {
               if (!livePaused) {
                  try {
                     var5.staged = var5.prepare(var0, var1, var2, var3, var4);
                  } catch (RuntimeException | LinkageError | ReflectiveOperationException var8) {
                     var5.batch.trip(var8);
                  }

                  if (!var5.staged) {
                     var5.clear();
                  }
               }
            }
         }
      }
   }

   public static boolean queue(Object var0, Object var1, float var2) {
      if (!compatAllows(var0, var1)) {
         return false;
      }
      ParallelAiRuntime.Live var3 = LIVE.get();
      if (var3 != null && var3.depth == 1 && var3.staged) {
         Integer var4 = var3.lanes.get(var0);
         if (var4 != null && var3.fastAI.get(var0) != var1) {
            var3.batch.forceSerial = true;
            var4 = null;
         }

         var3.batch.add(var4 == null ? 0 : var4, var1, var2, var4 == null ? null : var0, var4 == null ? null : ownFlagsOf(var1));
         return true;
      } else {
         return false;
      }
   }

   /** Frozen compat admission for one AI item; called only on the main thread collection path. */
   static boolean compatAllows(Object actor, Object ai) {
      try {
         if (!perf.galaxy.compat.CompatRuntime.isFeatureEnabled(perf.galaxy.api.FeatureIds.COMBAT_AI_PARALLEL)) {
            return false;
         }
         if (actor != null && !perf.galaxy.compat.CompatRuntime.isParallelItemAllowed("combat.ai", actor, actor.getClass().getName())) {
            return false;
         }
         if (ai != null && !perf.galaxy.compat.CompatRuntime.isParallelItemAllowed("combat.ai", ai, ai.getClass().getName())) {
            return false;
         }
         return true;
      } catch (Throwable failure) {
         return true;
      }
   }

   public static void finish() throws Throwable {
      ParallelAiRuntime.Live var0 = LIVE.get();
      if (var0 != null && var0.depth != 0) {
         if (var0.depth > 1) {
            var0.depth--;
         } else {
            if (var0.staged) {
               if (MEASURE) {
                  ParallelAiRuntime.Hits.FRAMES.increment();
                  ParallelAiRuntime.Hits.FAST_ITEMS.add(var0.batch.na + var0.batch.nb);
                  ParallelAiRuntime.Hits.SAFE_ITEMS.add(var0.batch.nc);
               }

               var0.batch.finish(var0.invoke, var0.publish, FastGridState::endReadOnlyAiPhase);
            }

            var0.clear();
            var0.depth = 0;
         }
      }
   }

   public static void abort() {
      ParallelAiRuntime.Live var0 = LIVE.get();
      if (var0 != null && var0.depth > 0 && --var0.depth == 0) {
         var0.clear();
      }
   }

   @FunctionalInterface
   public interface Advance {
      void advance(Object var1, float var2) throws Throwable;
   }

   public static final class Batch implements AutoCloseable {
      private final Thread owner = Thread.currentThread();
      private final int workers;
      private CombatWorkerPool pool;
      private final AtomicReference<Throwable> fault = new AtomicReference<>();
      private Object[] actors = new Object[64];
      private Object[] ownShips = new Object[64];
      private Object[] ownFlags = new Object[64];
      private float[] amounts = new float[64];
      private int[] a = new int[64];
      private int[] b = new int[64];
      private int[] c = new int[64];
      private final IntConsumer work = this::work;
      private ParallelAiRuntime.Advance callback;
      private int[] wave;
      private int waveLane;
      private int size;
      private int na;
      private int nb;
      private int nc;
      private boolean active;
      private boolean running;
      private boolean tripped;
      private boolean closed;
      private boolean forceSerial;
      private boolean productionAdmitted;
      private boolean testWorkerAdmission;

      public Batch(int var1) {
         if (var1 >= 1 && var1 <= 32) {
            this.workers = var1;
         } else {
            throw new IllegalArgumentException("workers");
         }
      }

      void allowWorkersForTests() {
         this.testWorkerAdmission = true;
      }

      void admitCertifiedWorkers() {
         this.productionAdmitted = true;
      }

      void revokeWorkerAdmission() {
         this.productionAdmitted = false;
      }

      private void checkOwner() {
         if (this.owner != Thread.currentThread() || this.running || this.closed) {
            throw new IllegalStateException("AI batch scope");
         }
      }

      public void begin() {
         this.checkOwner();
         this.clear();
         this.active = true;
      }

      public void add(int var1, Object var2, float var3) {
         this.add(var1, var2, var3, null, null);
      }

      public void add(int var1, Object var2, float var3, Object var4, Object var5) {
         this.checkOwner();
         if (this.active && var1 >= 0 && var1 <= 2 && var2 != null) {
            if (this.size == this.actors.length) {
               int var6 = Math.multiplyExact(this.size, 2);
               this.actors = Arrays.copyOf(this.actors, var6);
               this.ownShips = Arrays.copyOf(this.ownShips, var6);
               this.ownFlags = Arrays.copyOf(this.ownFlags, var6);
               this.amounts = Arrays.copyOf(this.amounts, var6);
               this.a = Arrays.copyOf(this.a, var6);
               this.b = Arrays.copyOf(this.b, var6);
               this.c = Arrays.copyOf(this.c, var6);
            }

            this.actors[this.size] = var2;
            this.ownShips[this.size] = var4;
            this.ownFlags[this.size] = var5;
            this.amounts[this.size] = var3;
            switch (var1) {
               case 1:
                  this.a[this.na++] = this.size;
                  break;
               case 2:
                  this.b[this.nb++] = this.size;
                  break;
               default:
                  this.c[this.nc++] = this.size;
            }

            this.size++;
         } else {
            throw new IllegalArgumentException("AI batch item");
         }
      }

      private void work(int var1) {
         if (this.fault.get() == null) {
            int var2 = this.wave[var1];
            WaveContext.enter(this.waveLane);
            SharedStateRuntime.setCurrentOwner(this.ownShips[var2], this.ownFlags[var2]);

            try {
               this.callback.advance(this.actors[var2], this.amounts[var2]);
            } catch (Throwable var7) {
               this.fault.compareAndSet(null, var7);
            } finally {
               SharedStateRuntime.clearCurrentOwner();
               WaveContext.clear();
               this.actors[var2] = null;
               this.ownShips[var2] = null;
               this.ownFlags[var2] = null;
            }
         }
      }

      public boolean finish(ParallelAiRuntime.Advance var1) throws Throwable {
         return this.finish(var1, null, null);
      }

      boolean finish(ParallelAiRuntime.Advance var1, Runnable var2, Runnable var3) throws Throwable {
         this.checkOwner();
         if (this.active && var1 != null) {
            this.running = true;
            this.callback = var1;

            try {
               if (!this.tripped && !this.forceSerial && this.na + this.nb >= 8 && (this.testWorkerAdmission || this.productionAdmitted)) {
                  try {
                     if (this.pool == null) {
                        this.pool = new CombatWorkerPool(this.workers);
                     }
                  } catch (LinkageError | RuntimeException var78) {
                     Throwable var81 = var78;

                     try {
                        this.trip(var81);

                        for (int var5 = 0; var5 < this.size; var5++) {
                           var1.advance(this.actors[var5], this.amounts[var5]);
                        }

                        return false;
                     } finally {
                        ParallelAiRuntime.clearAux();
                     }
                  }

                  try {
                     if (var2 != null) {
                        var2.run();
                     }

                     SharedStateRuntime.beginWave();
                     this.waveLane = 1;
                     this.wave = this.a;
                     if (!this.pool.run(this.na, this.work)) {
                        throw new IllegalStateException("AI wave 1 pool unavailable");
                     }

                     if (this.fault.get() == null) {
                        SharedStateRuntime.beginWave();
                        this.waveLane = 2;
                        this.wave = this.b;
                        if (!this.pool.run(this.nb, this.work)) {
                           throw new IllegalStateException("AI wave 2 pool unavailable");
                        }
                     }
                  } catch (LinkageError | RuntimeException var73) {
                     this.fault.compareAndSet(null, var73);
                  } finally {
                     try {
                        SharedStateRuntime.endWave();
                        if (var3 != null) {
                           var3.run();
                        }
                     } finally {
                        ParallelAiRuntime.clearAux();
                     }
                  }

                  Throwable var82 = this.fault.getAndSet(null);
                  if (var82 != null) {
                     this.trip(var82);
                     this.pool.close();
                     this.pool = null;
                  }

                  if (var82 != null) {
                     for (int var85 = 0; var85 < this.size; var85++) {
                        if (this.actors[var85] != null) {
                           var1.advance(this.actors[var85], this.amounts[var85]);
                        }
                     }
                  } else {
                     for (int var84 = 0; var84 < this.nc; var84++) {
                        int var6 = this.c[var84];
                        var1.advance(this.actors[var6], this.amounts[var6]);
                     }
                  }

                  return var82 == null;
               } else {
                  try {
                     for (int var4 = 0; var4 < this.size; var4++) {
                        var1.advance(this.actors[var4], this.amounts[var4]);
                     }

                     return !this.tripped;
                  } finally {
                     ParallelAiRuntime.clearAux();
                  }
               }
            } finally {
               this.callback = null;
               this.wave = null;
               this.waveLane = 0;
               this.running = false;
               this.productionAdmitted = false;
               this.clear();
            }
         } else {
            throw new IllegalStateException("AI batch not staged");
         }
      }

      private void trip(Throwable var1) {
         this.tripped = true;
         ParallelAiRuntime.logFailure(var1);
      }

      public boolean tripped() {
         return this.tripped;
      }

      public void clear() {
         this.checkOwner();
         Arrays.fill(this.actors, 0, this.size, null);
         Arrays.fill(this.ownShips, 0, this.size, null);
         Arrays.fill(this.ownFlags, 0, this.size, null);
         this.size = this.na = this.nb = this.nc = 0;
         this.fault.set(null);
         this.active = false;
         this.forceSerial = false;
      }

      @Override
      public void close() {
         this.checkOwner();
         this.clear();
         this.closed = true;
         if (this.pool != null) {
            this.pool.close();
         }
      }
   }

   private static final class Hits {
      static final LongAdder BASIC = new LongAdder();
      static final LongAdder FIGHTER = new LongAdder();
      static final LongAdder FRAMES = new LongAdder();
      static final LongAdder SAFE_ITEMS = new LongAdder();
      static final LongAdder FAST_ITEMS = new LongAdder();

      static {
         if (ParallelAiRuntime.MEASURE) {
            Runtime.getRuntime()
               .addShutdownHook(
                  new Thread(
                     () -> TurboRuntime.log(
                        Level.INFO,
                        "AI parallel telemetry: frames="
                           + FRAMES.sum()
                           + " fast="
                           + FAST_ITEMS.sum()
                           + " safe="
                           + SAFE_ITEMS.sum()
                           + " basicWorkerHits="
                           + BASIC.sum()
                           + " fighterWorkerHits="
                           + FIGHTER.sum()
                           + " fighterTargetLookup={"
                           + FighterTargetLookup.statsLine()
                           + "} missileCandidateCache={"
                           + MissileCandidateRuntime.statsLine()
                           + "}"
                     ),
                     "combat-turbo-ai-telemetry"
                  )
               );
         }
      }
   }

   private static final class Live {
      WeakReference<Object> battle;
      final ParallelAiRuntime.Batch batch = new ParallelAiRuntime.Batch(CombatWorkerPool.configuredWorkers());
      final IdentityHashMap<Object, Object> fastAI = new IdentityHashMap<>();
      final IdentityHashMap<Object, Integer> lanes = new IdentityHashMap<>();
      final IdentityHashMap<Object, Boolean> badWings = new IdentityHashMap<>();
      final IdentityHashMap<Object, Boolean> seen = new IdentityHashMap<>();
      final IdentityHashMap<Object, ParallelAiRuntime.WingVerdict> wingVerdicts = new IdentityHashMap<>();
      final DualLaneGate.ForeignFlags foreign = new DualLaneGate.ForeignFlags();
      Object[] entities = new Object[64];
      MethodHandle handle;
      ClassLoader threatLoader;
      final Runnable publish = this::publish;
      int depth;
      int count;
      boolean staged;
      final ParallelAiRuntime.Advance invoke = this::advance;

      void publish() {
         if (this.threatLoader != null) {
            ThreatShipSnapshot.nextEpoch();
            ThreatShipSnapshot.publish(this.threatLoader);
         }

         FastGridState.publishReadOnlyAiPhase();
      }

      void advance(Object var1, float var2) throws Throwable {
         if (!CombatWorkerPool.inParallelTask()) {
            this.handle.invokeExact((Object)var1, (float)var2);
         } else {
            SharedStateRuntime.enterParallelCall();

            try {
               this.handle.invokeExact((Object)var1, (float)var2);
               if (ParallelAiRuntime.MEASURE && CombatWorkerPool.isWorkerThread()) {
                  if (DualLaneGate.exact(var1, "com.fs.starfarer.combat.ai.BasicShipAI")) {
                     ParallelAiRuntime.Hits.BASIC.increment();
                  } else if (DualLaneGate.exact(var1, "com.fs.starfarer.combat.ai.FighterAI")) {
                     ParallelAiRuntime.Hits.FIGHTER.increment();
                  }
               }
            } finally {
               SharedStateRuntime.exitParallelCall();
            }
         }
      }

      void clear() {
         this.staged = false;
         this.foreign.clear();
         this.fastAI.clear();
         this.lanes.clear();
         this.badWings.clear();
         this.wingVerdicts.clear();
         this.seen.clear();
         Arrays.fill(this.entities, 0, this.count, null);
         this.count = 0;
         this.handle = null;
         this.threatLoader = null;
         this.batch.clear();
         this.batch.revokeWorkerAdmission();
         ParallelAiRuntime.clearAux();
      }

      ParallelAiRuntime.WingVerdict wingVerdict(Object var1) {
         ParallelAiRuntime.WingVerdict var2 = this.wingVerdicts.get(var1);
         if (var2 != null) {
            return var2;
         } else {
            ParallelAiRuntime.WingVerdict var3;
            try {
               Object var4 = DualLaneGate.leader(var1);
               Object var5 = var4 == null ? null : this.fastAI.get(var4);
               boolean var6 = DualLaneGate.cleanWingShape(var1);
               if (var6) {
                  for (Object var8 : DualLaneGate.wingMembers(var1)) {
                     boolean var9 = this.seen.containsKey(var8);
                     Object var10 = var9 ? this.fastAI.get(var8) : DualLaneGate.get(var8, "ai");
                     boolean var11 = var9
                        ? DualLaneGate.exact(var10, "com.fs.starfarer.combat.ai.FighterAI") && DualLaneGate.wing(var10, var8) == var1
                        : DualLaneGate.get(var8, "wing") == var1
                           && (
                              var10 == null
                                 || DualLaneGate.exact(var10, "com.fs.starfarer.combat.ai.FighterAI")
                                    && DualLaneGate.get(var10, "ship") == var8
                                    && DualLaneGate.wing(var10, var8) == var1
                           );
                     if (!var11) {
                        var6 = false;
                        break;
                     }
                  }
               }

               boolean var13 = DualLaneGate.carrierOrStandaloneOk(var1, var4);
               boolean var14 = var4 != null && DualLaneGate.exact(var5, "com.fs.starfarer.combat.ai.FighterAI") && DualLaneGate.wing(var5, var4) == var1;
               boolean var15 = DualLaneGate.isReturning(var1, var4);
               boolean var16 = DualLaneGate.returningEmpty(var1);
               var3 = new ParallelAiRuntime.WingVerdict(var4, var6, var13, var14, var15, var16);
            } catch (RuntimeException | LinkageError | ReflectiveOperationException var12) {
               var3 = ParallelAiRuntime.BAD_WING;
            }

            this.wingVerdicts.put(var1, var3);
            return var3;
         }
      }

      boolean prepare(Object var1, Object var2, Object var3, Object var4, Object var5) throws ReflectiveOperationException {
         if (var2 != null && !DualLaneGate.paused(var1) && var3 instanceof List var6 && DualLaneGate.knownList(var6)) {
            ClassLoader var7 = var1.getClass().getClassLoader();
            boolean var8 = FighterAiReturningRaceGuardPatch.isApplied(var7);
            int var9 = var6.size();
            if (this.entities.length < var9) {
               this.entities = new Object[var9];
            }

            this.count = var9;

            for (int var10 = 0; var10 < this.count; var10++) {
               Object var11 = this.entities[var10] = var6.get(var10);
               if (var11 == null || this.seen.put(var11, Boolean.TRUE) != null) {
                  return false;
               }

               if (!DualLaneGate.exact(var11, "com.fs.starfarer.combat.entities.Ship") && DualLaneGate.subclassShip(var11)) {
                  Object var12 = DualLaneGate.tryWing(var11);
                  if (var12 != null) {
                     this.badWings.put(var12, Boolean.TRUE);
                  }
               }

               try {
                  this.foreign.observe(var11);
               } catch (RuntimeException | LinkageError | ReflectiveOperationException var17) {
                  this.foreign.unknown = true;
               }
            }

            for (int var20 = 0; var20 < this.count; var20++) {
               Object var23 = this.entities[var20];
               if (DualLaneGate.exact(var23, "com.fs.starfarer.combat.entities.Ship")) {
                  Object var25 = null;

                  try {
                     var25 = DualLaneGate.get(var23, "wing");
                     Object var13 = DualLaneGate.get(var23, "ai");
                     if ((var25 == null || DualLaneGate.exact(var13, "com.fs.starfarer.combat.ai.FighterAI"))
                        && DualLaneGate.vanillaTime(var23)
                        && DualLaneGate.actor(var23, var13, var4, var5)
                        && this.foreign.permits(var23, var13)) {
                        this.fastAI.put(var23, var13);
                        continue;
                     }
                  } catch (RuntimeException | LinkageError | ReflectiveOperationException var19) {
                  }

                  if (var25 != null) {
                     this.badWings.put(var25, Boolean.TRUE);
                  }
               }
            }

            for (int var21 = 0; var21 < this.count; var21++) {
               Object var24 = this.entities[var21];
               Object var26 = this.fastAI.get(var24);
               if (var26 != null) {
                  Object var27 = DualLaneGate.get(var24, "wing");
                  if (DualLaneGate.exact(var26, "com.fs.starfarer.combat.ai.BasicShipAI")) {
                     if (var27 == null) {
                        this.lanes.put(var24, 1);
                     }
                  } else if (var27 != null && !this.badWings.containsKey(var27)) {
                     ParallelAiRuntime.WingVerdict var14 = this.wingVerdict(var27);
                     int var15 = 0;

                     try {
                        boolean var16 = DualLaneGate.isReturning(var27, var24);
                        if (var8 || var14.returningEmpty) {
                           var15 = DualLaneGate.fighterLane(
                              var14.carrierOk,
                              var14.shapeOk,
                              var14.leaderMatches,
                              var14.rawLeaderReturning,
                              var24 == var14.rawLeader,
                              DualLaneGate.inMembers(var27, var24),
                              var16
                           );
                        }
                     } catch (LinkageError | RuntimeException var18) {
                        var15 = 0;
                     }

                     if (var15 != 0) {
                        this.lanes.put(var24, var15);
                     }
                  }
               }
            }

            if (this.lanes.size() >= 8 && SharedStatePatches.prewarm(var1, this.entities, this.count)) {
               for (int var22 = 0; var22 < this.count; var22++) {
                  DualLaneGate.prewarmNonAiFlags(this.entities[var22]);
               }

               this.handle = ParallelAiRuntime.ADVANCE.get(var1.getClass());
               this.batch.begin();
               this.threatLoader = ThreatShipSnapshot.isEnabled(var7) ? var7 : null;
               if (FighterMissileSquadCachePatch.isApplied(var7)) {
                  MissileCandidateRegistry.beginBatch();
               }

               return true;
            } else {
               return false;
            }
         } else {
            return false;
         }
      }
   }

   static final class WingVerdict {
      final Object rawLeader;
      final boolean shapeOk;
      final boolean carrierOk;
      final boolean leaderMatches;
      final boolean rawLeaderReturning;
      final boolean returningEmpty;

      WingVerdict(Object var1, boolean var2, boolean var3, boolean var4, boolean var5, boolean var6) {
         this.rawLeader = var1;
         this.shapeOk = var2;
         this.carrierOk = var3;
         this.leaderMatches = var4;
         this.rawLeaderReturning = var5;
         this.returningEmpty = var6;
      }
   }
}
