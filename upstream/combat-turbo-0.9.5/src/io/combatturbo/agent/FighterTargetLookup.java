package io.combatturbo.agent;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.net.URL;
import java.security.CodeSource;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.atomic.LongAdder;

public final class FighterTargetLookup {
   static final String REPO = "com.fs.util.container.repo.ObjectRepository";
   static final String CLASSIFIER = "com.fs.util.container.repo.FastIterationClassifier";
   static final String SHIP = "com.fs.starfarer.combat.entities.Ship";
   private static final String CONTAINS_DESC = "(Ljava/lang/Object;)Z";
   private static final String GET_LIST_DESC = "(Ljava/lang/Class;)Ljava/util/List;";
   private static final Map<Object, FighterTargetLookup.Meta> CACHE = Collections.synchronizedMap(new WeakHashMap<>());
   private static final ClassValue<FighterTargetLookup.RepoClass> REPO_CLASSES = new ClassValue<FighterTargetLookup.RepoClass>() {
      protected FighterTargetLookup.RepoClass computeValue(Class<?> var1) {
         return FighterTargetLookup.RepoClass.resolve(var1);
      }
   };
   private static volatile FighterTargetLookup.LastCache LAST;
   private static final LongAdder PRIMES = new LongAdder();
   private static final LongAdder STOCK_HITS = new LongAdder();
   private static final LongAdder FALLBACKS = new LongAdder();

   private FighterTargetLookup() {
   }

   public static boolean contains(Object var0, Object var1) {
      if (var0 != null && var1 != null) {
         try {
            FighterTargetLookup.Meta var2 = meta(var0);
            return var2.stock ? stockContains(var0, var1, var2) : fallback(var0, var1, var2);
         } catch (Throwable var3) {
            forget(var0);
            return fallback(var0, var1, null);
         }
      } else {
         return false;
      }
   }

   private static FighterTargetLookup.Meta meta(Object var0) {
      FighterTargetLookup.LastCache var1 = LAST;
      if (var1 != null && var1.matches(var0)) {
         return var1.meta;
      } else {
         synchronized (CACHE) {
            FighterTargetLookup.Meta var3 = null;

            try {
               var3 = CACHE.get(var0);
            } catch (Throwable var7) {
            }

            if (var3 != null) {
               LAST = new FighterTargetLookup.LastCache(var0, var3);
               return var3;
            } else {
               var3 = resolve(var0);

               try {
                  CACHE.put(var0, var3);
               } catch (Throwable var6) {
               }

               LAST = new FighterTargetLookup.LastCache(var0, var3);
               return var3;
            }
         }
      }
   }

   private static void forget(Object var0) {
      try {
         synchronized (CACHE) {
            CACHE.remove(var0);
         }

         FighterTargetLookup.LastCache var5 = LAST;
         if (var5 != null && var5.matches(var0)) {
            LAST = null;
         }
      } catch (Throwable var4) {
      }
   }

   public static void clearLastCache() {
      LAST = null;
   }

   public static long primeCount() {
      return PRIMES.sum();
   }

   public static long stockHitCount() {
      return STOCK_HITS.sum();
   }

   public static long fallbackCount() {
      return FALLBACKS.sum();
   }

   public static void resetCountersForTest() {
      PRIMES.reset();
      STOCK_HITS.reset();
      FALLBACKS.reset();
   }

   public static String statsLine() {
      return "FighterTargetLookup telemetry: primes=" + PRIMES.sum() + ", stockHits=" + STOCK_HITS.sum() + ", fallbacks=" + FALLBACKS.sum();
   }

   private static FighterTargetLookup.Meta resolve(Object var0) {
      try {
         Class var1 = var0.getClass();
         FighterTargetLookup.RepoClass var2 = REPO_CLASSES.get(var1);
         boolean var3 = var2.containsHandle != null && var2.getListHandle != null && var2.ship != null && stockClassifier(readClassifier(var1, var0), var1);
         return new FighterTargetLookup.Meta(var3, var2);
      } catch (Throwable var4) {
         return new FighterTargetLookup.Meta(false, FighterTargetLookup.RepoClass.EMPTY);
      }
   }

   private static boolean stockContains(Object var0, Object var1, FighterTargetLookup.Meta var2) throws Throwable {
      if (!var2.primed) {
         synchronized (var2) {
            if (!var2.primed) {
               Class var4 = var2.repoClass.ship;
               var2.repoClass.getListHandle.invokeExact((Object)var0, (Class)var4);
               PRIMES.increment();
               var2.primed = true;
            }
         }
      }

      boolean var3 = (boolean)var2.repoClass.containsHandle.invokeExact((Object)var0, (Object)var1);
      STOCK_HITS.increment();
      return var3;
   }

   private static boolean fallback(Object var0, Object var1, FighterTargetLookup.Meta var2) {
      FALLBACKS.increment();

      try {
         Class var3 = var0.getClass();
         FighterTargetLookup.RepoClass var4 = var2 != null ? var2.repoClass : null;
         Method var5 = var4 != null ? var4.getList : null;
         Class var6 = var4 != null ? var4.ship : null;
         if (var5 == null) {
            var5 = publicMethod(var3, "getList", Class.class, "(Ljava/lang/Class;)Ljava/util/List;");
         }

         if (var6 == null) {
            var6 = shipClass(var3);
         }

         if (var5 != null && var6 != null) {
            try {
               var5.trySetAccessible();
            } catch (Throwable var9) {
            }

            return var5.invoke(var0, var6) instanceof List var8 && var8.contains(var1);
         } else {
            return false;
         }
      } catch (Throwable var10) {
         return false;
      }
   }

   private static Object readClassifier(Class<?> var0, Object var1) throws Exception {
      Class var2 = var0;

      while (var2 != null && var2 != Object.class) {
         Field var3;
         try {
            var3 = var2.getDeclaredField("classifier");
         } catch (NoSuchFieldException var5) {
            var2 = var2.getSuperclass();
            continue;
         }

         if (!var3.trySetAccessible()) {
            return null;
         }

         return var3.get(var1);
      }

      return null;
   }

   private static boolean stockClassifier(Object var0, Class<?> var1) {
      if (var0 == null) {
         return false;
      } else {
         Class var2 = var0.getClass();
         return !"com.fs.util.container.repo.FastIterationClassifier".equals(var2.getName()) ? false : sameOrigin(var2, var1);
      }
   }

   private static boolean sameOrigin(Class<?> var0, Class<?> var1) {
      if (var0 == var1) {
         return true;
      } else if (var0.getClassLoader() != var1.getClassLoader()) {
         return false;
      } else {
         try {
            CodeSource var2 = var0.getProtectionDomain().getCodeSource();
            CodeSource var3 = var1.getProtectionDomain().getCodeSource();
            if (var2 != null && var3 != null) {
               URL var4 = var2.getLocation();
               URL var5 = var3.getLocation();
               return var4 == null ? var5 == null : var4.equals(var5);
            } else {
               return var2 == var3;
            }
         } catch (Throwable var6) {
            return false;
         }
      }
   }

   private static Class<?> shipClass(Class<?> var0) throws ClassNotFoundException {
      ClassLoader var1 = var0.getClassLoader();
      return var1 == null ? Class.forName("com.fs.starfarer.combat.entities.Ship") : Class.forName("com.fs.starfarer.combat.entities.Ship", false, var1);
   }

   private static Method publicMethod(Class<?> var0, String var1, Class<?> var2, String var3) {
      try {
         Method var4 = var0.getMethod(var1, var2);
         if (!MethodType.methodType(var4.getReturnType(), var4.getParameterTypes()).toMethodDescriptorString().equals(var3)) {
            return null;
         } else {
            return Modifier.isStatic(var4.getModifiers()) ? null : var4;
         }
      } catch (Throwable var5) {
         return null;
      }
   }

   private static final class LastCache {
      final WeakReference<Object> repo;
      final FighterTargetLookup.Meta meta;

      LastCache(Object var1, FighterTargetLookup.Meta var2) {
         this.repo = new WeakReference<>(var1);
         this.meta = var2;
      }

      boolean matches(Object var1) {
         return this.repo.get() == var1;
      }
   }

   private static final class Meta {
      final boolean stock;
      final FighterTargetLookup.RepoClass repoClass;
      volatile boolean primed;

      Meta(boolean var1, FighterTargetLookup.RepoClass var2) {
         this.stock = var1;
         this.repoClass = var2;
      }
   }

   private static final class RepoClass {
      static final FighterTargetLookup.RepoClass EMPTY = new FighterTargetLookup.RepoClass(null, null, null, null);
      final Method getList;
      final MethodHandle containsHandle;
      final MethodHandle getListHandle;
      final Class<?> ship;

      RepoClass(Method var1, MethodHandle var2, MethodHandle var3, Class<?> var4) {
         this.getList = var1;
         this.containsHandle = var2;
         this.getListHandle = var3;
         this.ship = var4;
      }

      static FighterTargetLookup.RepoClass resolve(Class<?> var0) {
         if (!"com.fs.util.container.repo.ObjectRepository".equals(var0.getName())) {
            return EMPTY;
         } else {
            try {
               Class var1 = FighterTargetLookup.shipClass(var0);
               Method var2 = FighterTargetLookup.publicMethod(var0, "getList", Class.class, "(Ljava/lang/Class;)Ljava/util/List;");
               Method var3 = FighterTargetLookup.publicMethod(var0, "contains", Object.class, "(Ljava/lang/Object;)Z");
               MethodHandle var4 = var2 == null ? null : handle(var2, MethodType.methodType(void.class, Object.class, Class.class));
               MethodHandle var5 = var3 == null ? null : handle(var3, MethodType.methodType(boolean.class, Object.class, Object.class));
               return new FighterTargetLookup.RepoClass(var2, var5, var4, var1);
            } catch (Throwable var6) {
               return EMPTY;
            }
         }
      }

      private static MethodHandle handle(Method var0, MethodType var1) {
         try {
            return MethodHandles.publicLookup().unreflect(var0).asType(var1);
         } catch (Throwable var3) {
            return null;
         }
      }
   }
}
