package io.combatturbo.agent.ai;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;

public final class SharedStateRuntime {
   private static final ClassValue<Constructor<?>> FLAG_CONSTRUCTOR = new ClassValue<Constructor<?>>() {
      protected Constructor<?> computeValue(Class<?> var1) {
         try {
            return var1.getConstructor();
         } catch (ReflectiveOperationException var3) {
            throw new IllegalStateException(var3);
         }
      }
   };
   public static final Object NO_SNAPSHOT = new Object();
   private static final Object PRESENT_NULL = new Object();
   private static final Object[] EMPTY_FLAGS = new Object[0];
   private static final ConcurrentHashMap<Object, Object[]> FLAG_SNAPSHOTS = new ConcurrentHashMap<>();
   private static final ConcurrentHashMap<Object, Object> TARGET_SNAPSHOTS = new ConcurrentHashMap<>();
   private static volatile Field flagDataCustom;
   private static volatile int aiFlagsEnumCount;
   private static final ThreadLocal<SharedStateRuntime.State> STATE = ThreadLocal.withInitial(SharedStateRuntime.State::new);
   private static final ClassValue<Method> CLONE = new ClassValue<Method>() {
      protected Method computeValue(Class<?> var1) {
         try {
            return var1.getMethod("clone");
         } catch (ReflectiveOperationException var3) {
            throw new IllegalStateException(var3);
         }
      }
   };

   public static Object canonicalNonAiFlags(Map<String, Object> var0, String var1, Class<?> var2) {
      synchronized (var0) {
         Object var4 = var0.get(var1);
         if (var2.isInstance(var4)) {
            return var4;
         } else {
            try {
               var4 = FLAG_CONSTRUCTOR.get(var2).newInstance();
            } catch (ReflectiveOperationException var7) {
               throw new IllegalStateException(var7);
            }

            var0.put(var1, var4);
            return var4;
         }
      }
   }

   private SharedStateRuntime() {
   }

   public static void beginWave() {
      FLAG_SNAPSHOTS.clear();
      TARGET_SNAPSHOTS.clear();
   }

   public static void endWave() {
      FLAG_SNAPSHOTS.clear();
      TARGET_SNAPSHOTS.clear();
   }

   public static void setCurrentOwner(Object var0, Object var1) {
      SharedStateRuntime.State var2 = STATE.get();
      var2.ownShip = var0;
      var2.ownFlags = var1;
   }

   public static void clearCurrentOwner() {
      SharedStateRuntime.State var0 = STATE.get();
      var0.ownShip = null;
      var0.ownFlags = null;
   }

   public static void enterParallelCall() {
      SharedStateRuntime.State var0 = STATE.get();
      if (var0.active) {
         throw new IllegalStateException("nested vanilla AI scope");
      } else {
         var0.a = var0.b = 0.0F;
         var0.attackFlag = false;
         var0.active = true;
      }
   }

   public static void exitParallelCall() {
      SharedStateRuntime.State var0 = STATE.get();
      var0.active = false;
      var0.bounds.clear();
   }

   public static boolean parallelCall() {
      return STATE.get().active;
   }

   public static void setFirst(float var0) {
      STATE.get().a = var0;
   }

   public static void setSecond(float var0) {
      STATE.get().b = var0;
   }

   public static float getFirst() {
      return STATE.get().a;
   }

   public static float getSecond() {
      return STATE.get().b;
   }

   public static boolean getAttackFlag() {
      return STATE.get().attackFlag;
   }

   public static void setAttackFlag(boolean var0) {
      STATE.get().attackFlag = var0;
   }

   private static int enumCount(Enum<?> var0) {
      int var1 = aiFlagsEnumCount;
      if (var1 > 0) {
         return var1;
      } else {
         Object[] var2 = var0.getDeclaringClass().getEnumConstants();
         var1 = var2 == null ? 0 : var2.length;
         aiFlagsEnumCount = var1;
         return var1;
      }
   }

   private static Field customField(Object var0) throws ReflectiveOperationException {
      Field var1 = flagDataCustom;
      if (var1 != null && var1.getDeclaringClass() == var0.getClass()) {
         return var1;
      } else {
         var1 = var0.getClass().getDeclaredField("custom");
         var1.setAccessible(true);
         flagDataCustom = var1;
         return var1;
      }
   }

   public static void beforeFlagsWrite(Object var0, Map<?, ?> var1) {
      if (var0 != null && STATE.get().active) {
         if (!FLAG_SNAPSHOTS.containsKey(var0)) {
            if (var1 != null && !var1.isEmpty()) {
               Object[] var2 = null;

               try {
                  for (Entry var4 : var1.entrySet()) {
                     if (var4.getKey() instanceof Enum var6) {
                        if (var2 == null) {
                           int var7 = enumCount(var6);
                           var2 = var7 > 0 ? new Object[var7] : EMPTY_FLAGS;
                        }

                        int var11 = var6.ordinal();
                        if (var11 >= 0 && var11 < var2.length) {
                           Object var8 = var4.getValue();
                           Object var9 = var8 == null ? null : customField(var8).get(var8);
                           var2[var11] = var9 == null ? PRESENT_NULL : var9;
                        }
                     }
                  }
               } catch (ReflectiveOperationException var10) {
                  throw new IllegalStateException("Failed to snapshot ShipwideAIFlags", var10);
               }

               FLAG_SNAPSHOTS.putIfAbsent(var0, var2 == null ? EMPTY_FLAGS : var2);
            } else {
               FLAG_SNAPSHOTS.putIfAbsent(var0, EMPTY_FLAGS);
            }
         }
      }
   }

   public static int foreignHasFlag(Object var0, Object var1) {
      SharedStateRuntime.State var2 = STATE.get();
      if (var2.active && var0 != null && var0 != var2.ownFlags && var1 instanceof Enum var3) {
         Object[] var4 = FLAG_SNAPSHOTS.get(var0);
         if (var4 == null) {
            return -1;
         } else {
            int var5 = var3.ordinal();
            return var5 >= 0 && var5 < var4.length && var4[var5] != null ? 1 : 0;
         }
      } else {
         return -1;
      }
   }

   public static Object foreignGetCustom(Object var0, Object var1) {
      SharedStateRuntime.State var2 = STATE.get();
      if (var2.active && var0 != null && var0 != var2.ownFlags && var1 instanceof Enum var3) {
         Object[] var4 = FLAG_SNAPSHOTS.get(var0);
         if (var4 == null) {
            return NO_SNAPSHOT;
         } else {
            int var5 = var3.ordinal();
            if (var5 >= 0 && var5 < var4.length) {
               Object var6 = var4[var5];
               return var6 != null && var6 != PRESENT_NULL ? var6 : null;
            } else {
               return null;
            }
         }
      } else {
         return NO_SNAPSHOT;
      }
   }

   public static void beforeShipTargetWrite(Object var0, Object var1) {
      if (var0 != null && STATE.get().active) {
         if (!TARGET_SNAPSHOTS.containsKey(var0)) {
            TARGET_SNAPSHOTS.putIfAbsent(var0, var1 == null ? PRESENT_NULL : var1);
         }
      }
   }

   public static Object afterShipTargetRead(Object var0, Object var1) {
      SharedStateRuntime.State var2 = STATE.get();
      if (var2.active && var0 != null && var0 != var2.ownShip) {
         Object var3 = TARGET_SNAPSHOTS.get(var0);
         if (var3 == null) {
            return var1;
         } else {
            return var3 == PRESENT_NULL ? null : var3;
         }
      } else {
         return var1;
      }
   }

   public static Object boundsView(Object var0) {
      if (var0 == null) {
         return null;
      } else {
         SharedStateRuntime.State var1 = STATE.get();
         if (!var1.active) {
            return var0;
         } else {
            Object var2 = var1.bounds.get(var0);
            if (var2 != null) {
               return var2;
            } else {
               try {
                  var2 = CLONE.get(var0.getClass()).invoke(var0);
                  var1.bounds.put(var0, var2);
                  return var2;
               } catch (ReflectiveOperationException var4) {
                  throw new IllegalStateException(var4);
               }
            }
         }
      }
   }

   private static final class State {
      boolean active;
      boolean attackFlag;
      float a;
      float b;
      Object ownShip;
      Object ownFlags;
      final IdentityHashMap<Object, Object> bounds = new IdentityHashMap<>();
   }
}
