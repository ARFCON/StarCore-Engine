package io.combatturbo.agent.ai;

import io.combatturbo.agent.VersionProfile;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.security.CodeSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class DualLaneGate {
   static final String C = "com.fs.starfarer.combat.";
   static final String SHIP = "com.fs.starfarer.combat.entities.Ship";
   static final String BASIC = "com.fs.starfarer.combat.ai.BasicShipAI";
   static final String FIGHTER = "com.fs.starfarer.combat.ai.FighterAI";
   private static final ClassValue<VersionProfile> PROFILES = new ClassValue<VersionProfile>() {
      protected VersionProfile computeValue(Class<?> var1) {
         return VersionProfile.detect(var1.getClassLoader());
      }
   };
   private static final ClassValue<HashMap<String, Field>> FIELDS = new ClassValue<HashMap<String, Field>>() {
      protected HashMap<String, Field> computeValue(Class<?> var1) {
         HashMap var2 = new HashMap();

         for (Class var3 = var1; var3 != null && var3 != Object.class; var3 = var3.getSuperclass()) {
            for (Field var7 : var3.getDeclaredFields()) {
               if (!Modifier.isStatic(var7.getModifiers()) && var7.trySetAccessible()) {
                  var2.putIfAbsent(var7.getName(), var7);
               }
            }
         }

         return var2;
      }
   };
   private static final String API = "com.fs.starfarer.api.";
   private static final String REPO = "com.fs.util.container.repo.ObjectRepository";
   private static final Set<String> STOCK_RANGE_LISTENERS = Set.of(
      "com.fs.starfarer.api.impl.hullmods.BallisticRangefinder$RangefinderRangeModifier",
      "com.fs.starfarer.api.impl.hullmods.EnergyBoltCoherer$EnergyBoltCohererRangeModifier",
      "com.fs.starfarer.api.impl.hullmods.HighScatterAmp$HighScatterAmpRangeMod"
   );
   private static final String[] RANGE_LISTENER_IFACES = new String[]{
      "com.fs.starfarer.api.combat.listeners.WeaponRangeModifier",
      "com.fs.starfarer.api.combat.listeners.WeaponBaseRangeModifier",
      "com.fs.starfarer.api.combat.listeners.WeaponOPCostModifier",
      "com.fs.starfarer.api.combat.listeners.FighterOPCostModifier"
   };
   private static final ClassValue<Class<?>> FLAG_ANCHOR = new ClassValue<Class<?>>() {
      protected Class<?> computeValue(Class<?> var1) {
         try {
            return Class.forName("com.fs.starfarer.api.combat.ShipwideAIFlags", false, var1.getClassLoader());
         } catch (ClassNotFoundException var3) {
            throw new IllegalStateException(var3);
         }
      }
   };
   private static final ClassValue<Class<?>[]> AI_LISTENER_IFACES = new ClassValue<Class<?>[]>() {
      protected Class<?>[] computeValue(Class<?> var1) {
         ClassLoader var2 = var1.getClassLoader();
         Class[] var3 = new Class[DualLaneGate.RANGE_LISTENER_IFACES.length];

         for (int var4 = 0; var4 < DualLaneGate.RANGE_LISTENER_IFACES.length; var4++) {
            try {
               var3[var4] = Class.forName(DualLaneGate.RANGE_LISTENER_IFACES[var4], false, var2);
            } catch (ClassNotFoundException var6) {
               return null;
            }
         }

         return var3;
      }
   };
   private static final ClassValue<Map<String, Field>> TYPED = new ClassValue<Map<String, Field>>() {
      protected Map<String, Field> computeValue(Class<?> var1) {
         HashMap var2 = new HashMap();

         for (Class var3 = var1; var3 != null && var3 != Object.class; var3 = var3.getSuperclass()) {
            for (Field var7 : var3.getDeclaredFields()) {
               if (!Modifier.isStatic(var7.getModifiers()) && var7.trySetAccessible()) {
                  var2.put(var3.getName() + "#" + var7.getName() + ":" + var7.getType().getName(), var7);
               }
            }
         }

         return var2;
      }
   };
   private static final ClassValue<Method> FLAG_LOOKUP = new ClassValue<Method>() {
      protected Method computeValue(Class<?> var1) {
         try {
            return var1.getMethod("getAIFlags");
         } catch (NoSuchMethodException var3) {
            throw new IllegalStateException(var3);
         }
      }
   };
   private static final ClassValue<MethodHandle> IS_ALIVE = new ClassValue<MethodHandle>() {
      protected MethodHandle computeValue(Class<?> var1) {
         try {
            return MethodHandles.publicLookup()
               .findVirtual(var1, "isAlive", MethodType.methodType(boolean.class))
               .asType(MethodType.methodType(boolean.class, Object.class));
         } catch (RuntimeException | ReflectiveOperationException var3) {
            throw new IllegalStateException(var3);
         }
      }
   };
   private static final ClassValue<MethodHandle> BAY_GET_SHIP = new ClassValue<MethodHandle>() {
      protected MethodHandle computeValue(Class<?> var1) {
         try {
            return MethodHandles.publicLookup().unreflect(var1.getMethod("getShip")).asType(MethodType.methodType(Object.class, Object.class));
         } catch (RuntimeException | ReflectiveOperationException var3) {
            throw new IllegalStateException(var3);
         }
      }
   };

   static boolean rc10(Object var0) {
      return PROFILES.get(var0.getClass()).isRc10();
   }

   static String profile(Object var0, String var1, String var2) {
      return rc10(var0) ? var2 : var1;
   }

   private static String listener(Object var0) {
      return "com.fs.starfarer.combat." + profile(var0, "O", "while");
   }

   static Field field(Object var0, String var1) throws NoSuchFieldException {
      Field var2 = FIELDS.get(var0.getClass()).get(var1);
      if (var2 == null) {
         throw new NoSuchFieldException(var1);
      } else {
         return var2;
      }
   }

   static Object get(Object var0, String var1) throws ReflectiveOperationException {
      return field(var0, var1).get(var0);
   }

   static boolean exact(Object var0, String var1) {
      return var0 != null && var0.getClass().getClassLoader() == ClassLoader.getSystemClassLoader() && var1.equals(var0.getClass().getName());
   }

   private static boolean from(Object var0, Class<?> var1) {
      CodeSource var2 = var1.getProtectionDomain().getCodeSource();
      return var0 != null
         && var2 != null
         && var0.getClass().getClassLoader() == var1.getClassLoader()
         && var2.equals(var0.getClass().getProtectionDomain().getCodeSource());
   }

   static boolean safeListeners(Object var0, Object var1) throws ReflectiveOperationException {
      if (var1 == null) {
         return true;
      } else if (!exact(var1, listener(var0))) {
         return false;
      } else {
         Object var2 = get(var1, profile(var0, "super", "o00000"));
         if (var2 == null) {
            return true;
         } else if (!exact(var2, "com.fs.util.container.repo.ObjectRepository")) {
            return false;
         } else {
            Object var3 = get(var2, "forFastContains");
            if (var3 != null && var3.getClass() == HashSet.class) {
               HashSet var4 = (HashSet)var3;
               if (var4.isEmpty()) {
                  return true;
               } else {
                  Class[] var5 = AI_LISTENER_IFACES.get(var0.getClass());
                  if (var5 == null) {
                     return false;
                  } else {
                     Class var6 = FLAG_ANCHOR.get(var0.getClass());

                     for (Object var8 : var4) {
                        if (var8 != null) {
                           boolean var9 = false;

                           for (Class var13 : var5) {
                              if (var13.isInstance(var8)) {
                                 var9 = true;
                                 break;
                              }
                           }

                           if (var9 && (!STOCK_RANGE_LISTENERS.contains(var8.getClass().getName()) || !from(var8, var6))) {
                              return false;
                           }
                        }
                     }

                     return true;
                  }
               }
            } else {
               return false;
            }
         }
      }
   }

   static Object typed(Object var0, String var1, String var2, String var3) throws ReflectiveOperationException {
      Field var4 = TYPED.get(var0.getClass()).get(var1 + "#" + var2 + ":" + var3);
      if (var4 == null) {
         throw new NoSuchFieldException(var1 + "." + var2 + ":" + var3);
      } else {
         return var4.get(var0);
      }
   }

   static boolean stockScript(Object var0, Object var1) {
      return var0 == null
         || var0.getClass().getName().startsWith("com.fs.starfarer.")
            && !var0.getClass().getName().equals("com.fs.starfarer.api.impl.combat.MoteControlScript")
            && (from(var0, var1.getClass()) || from(var0, FLAG_ANCHOR.get(var1.getClass())));
   }

   static boolean vanillaSystemAI(Object var0, Object var1) throws ReflectiveOperationException {
      Object var2 = get(var1, "system");
      if (var2 != null) {
         if (!from(var2, var1.getClass()) || !var2.getClass().getName().startsWith("com.fs.starfarer.combat.systems.")) {
            return false;
         }

         if (!stockScript(typed(var2, "com.fs.starfarer.combat.systems.F", "ø00000", "com.fs.starfarer.api.plugins.ShipSystemStatsScript"), var1)) {
            return false;
         }
      }

      if (var0 == null) {
         return true;
      } else {
         String var3 = var0.getClass().getName();
         return from(var0, var1.getClass())
               && var3.startsWith("com.fs.starfarer.combat.ai.system.")
               && !var3.equals("com.fs.starfarer.combat.ai.system." + profile(var1, "b", "c"))
               && !var3.equals("com.fs.starfarer.combat.ai.system." + profile(var1, "X", "o0Oo"))
            ? !var3.equals("com.fs.starfarer.combat.ai.system." + profile(var1, "oO0o", "dosuper"))
               || stockScript(typed(var0, var3, "øôO000", "com.fs.starfarer.api.impl.combat.DroneStrikeStatsAIInfoProvider"), var1)
            : false;
      }
   }

   static boolean stockFlagsAI(Object var0) {
      return exact(var0, "com.fs.starfarer.combat.ai.BasicShipAI")
         || exact(var0, "com.fs.starfarer.combat.ai.FighterAI")
         || exact(var0, "com.fs.starfarer.combat.ai.system.drones.DroneAI");
   }

   private static String bayType(Object var0) {
      return "com.fs.starfarer.combat.entities.ship." + profile(var0, "A.C", "oOOO.C");
   }

   static boolean cleanCarrier(Object var0) throws ReflectiveOperationException {
      if (!exact(var0, "com.fs.starfarer.combat.ai.M")) {
         return false;
      } else {
         Object var1 = get(var0, profile(var0, "o00000", "super"));
         Object var2 = get(var0, profile(var0, "class", "Õ00000"));
         if (var2 != null) {
            String var3 = bayType(var0);
            if (!exact(var2, var3)) {
               return false;
            }

            if (var1 == null) {
               var1 = typed(var2, var3, profile(var0, "Oôôo00", "ö0õo00"), "com.fs.starfarer.combat.entities.Ship");
            }
         }

         if (var1 == null) {
            return true;
         } else if (!exact(var1, "com.fs.starfarer.combat.entities.Ship")) {
            return false;
         } else {
            Object var4 = get(var1, "ai");
            return var4 == null || exact(var4, "com.fs.starfarer.combat.ai.BasicShipAI") || exact(var4, "com.fs.starfarer.combat.ai.FighterAI");
         }
      }
   }

   static boolean noChildren(Object var0) throws ReflectiveOperationException {
      Object var1 = get(var0, "childModules");
      return !field(var0, "isShipWithModules").getBoolean(var0)
         && get(var0, "stationSlot") == null
         && (var1 == null || var1.getClass() == ArrayList.class && ((ArrayList)var1).isEmpty());
   }

   static void prewarmNonAiFlags(Object var0) throws ReflectiveOperationException {
      if (exact(var0, "com.fs.starfarer.combat.entities.Ship") && get(var0, "ai") == null && !field(var0, "isDrone").getBoolean(var0)) {
         FLAG_LOOKUP.get(var0.getClass()).invoke(var0);
      }
   }

   /** Frozen compat guard at the CT dual-lane admission point. */
   static boolean compatAdmits(Object var0, Object var1) {
      try {
         if (!perf.galaxy.compat.CompatRuntime.isFeatureEnabled(perf.galaxy.api.FeatureIds.COMBAT_AI_PARALLEL)) {
            return false;
         }
         if (var0 != null && !perf.galaxy.compat.CompatRuntime.isParallelItemAllowed("combat.ai", var0, var0.getClass().getName())) {
            return false;
         }
         if (var1 != null && !perf.galaxy.compat.CompatRuntime.isParallelItemAllowed("combat.ai", var1, var1.getClass().getName())) {
            return false;
         }
         return true;
      } catch (Throwable failure) {
         return true;
      }
   }

   static boolean actor(Object var0, Object var1, Object var2, Object var3) throws ReflectiveOperationException {
      if (!compatAdmits(var0, var1)) {
         return false;
      }
      if (var0 != var2
         && var0 != var3
         && exact(var0, "com.fs.starfarer.combat.entities.Ship")
         && (exact(var1, "com.fs.starfarer.combat.ai.BasicShipAI") || exact(var1, "com.fs.starfarer.combat.ai.FighterAI"))) {
         if (var1.getClass().getProtectionDomain().getCodeSource() == null
            || !var1.getClass().getProtectionDomain().getCodeSource().equals(var0.getClass().getProtectionDomain().getCodeSource())) {
            return false;
         } else if (!noChildren(var0)
            || get(var0, "ai") != var1
            || get(var1, "ship") != var0
            || !safeListeners(var0, get(var0, "listenerManager"))
            || get(var0, "station") != null
            || field(var0, "isStation").getBoolean(var0)
            || field(var0, "isHulk").getBoolean(var0)
            || field(var0, "phased").getBoolean(var0)
            || get(var0, "phaseCloak") != null) {
            return false;
         } else if (vanillaSystemAI(get(var1, "systemAI"), var0)
            && exact(get(var1, "attackAI"), "com.fs.starfarer.combat.ai.attack.AttackAIModule")
            && exact(get(var1, "threatEvalAI"), "com.fs.starfarer.combat.ai.D")) {
            if (!exact(var1, "com.fs.starfarer.combat.ai.FighterAI") || cleanCarrier(get(var0, "wing")) && wing(var1, var0) != null) {
               if (exact(var1, "com.fs.starfarer.combat.ai.BasicShipAI")
                  && !exact(get(var1, "eval"), "com.fs.starfarer.combat.ai." + profile(var0, "ooOO", "Object"))) {
                  return false;
               } else {
                  Object var4 = get(var0, "groups");
                  if (var4 != null && var4.getClass() == ArrayList.class) {
                     ArrayList var5 = (ArrayList)var4;

                     for (int var6 = 0; var6 < var5.size(); var6++) {
                        Object var7 = var5.get(var6);
                        if (!exact(var7, "com.fs.starfarer.combat.systems.WeaponGroup")) {
                           return false;
                        }

                        Object var8 = get(var7, "ais");
                        if (var8 == null || var8.getClass() != ArrayList.class) {
                           return false;
                        }

                        ArrayList var9 = (ArrayList)var8;

                        for (int var10 = 0; var10 < var9.size(); var10++) {
                           Object var11 = var9.get(var10);
                           if (var11 != null && !exact(var11, "com.fs.starfarer.combat.ai." + profile(var0, "private", "O00O"))) {
                              return false;
                           }
                        }
                     }

                     return true;
                  } else {
                     return false;
                  }
               }
            } else {
               return false;
            }
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   static boolean paused(Object var0) throws ReflectiveOperationException {
      return !exact(var0, "com.fs.starfarer.combat.CombatEngine") || field(var0, "õÔ0000").getBoolean(var0);
   }

   static boolean vanillaTime(Object var0) throws ReflectiveOperationException {
      Object var1 = get(var0, "stats");
      if (!exact(var1, "com.fs.starfarer.combat.entities.ship." + profile(var0, "o0OO", "E"))) {
         return false;
      } else {
         Object var2 = get(var1, "õo0000");
         return exact(var2, "com.fs.starfarer.api.combat.MutableStat")
            && !field(var2, "needsRecompute").getBoolean(var2)
            && Float.floatToRawIntBits(field(var2, "modified").getFloat(var2)) == Float.floatToRawIntBits(1.0F);
      }
   }

   static boolean subclassShip(Object var0) {
      for (Class var1 = var0.getClass().getSuperclass(); var1 != null; var1 = var1.getSuperclass()) {
         if ("com.fs.starfarer.combat.entities.Ship".equals(var1.getName())) {
            return true;
         }
      }

      return false;
   }

   static boolean knownList(List<?> var0) {
      return var0.getClass() == ArrayList.class;
   }

   static Object tryWing(Object var0) {
      try {
         return typed(var0, "com.fs.starfarer.combat.entities.Ship", "wing", "com.fs.starfarer.combat.ai.M");
      } catch (RuntimeException | LinkageError | ReflectiveOperationException var2) {
         return null;
      }
   }

   static Object wing(Object var0, Object var1) throws ReflectiveOperationException {
      Object var2 = get(var0, "wing");
      Object var3 = get(var1, "wing");
      return var2 == var3 ? var2 : null;
   }

   static Object leader(Object var0) throws ReflectiveOperationException {
      return get(var0, profile(var0, "Ø00000", "void"));
   }

   static boolean cleanWing(Object var0) throws ReflectiveOperationException {
      return cleanWingShape(var0);
   }

   static boolean cleanWingShape(Object var0) throws ReflectiveOperationException {
      if (!exact(var0, "com.fs.starfarer.combat.ai.M")) {
         return false;
      } else {
         Object var1 = get(var0, "ÓO0000");
         if (var1 != null && var1.getClass() == ArrayList.class) {
            ArrayList var2 = wingMembers(var0);
            if (var2 == null) {
               return false;
            } else {
               for (Object var4 : var2) {
                  if (!exact(var4, "com.fs.starfarer.combat.entities.Ship")) {
                     return false;
                  }
               }

               for (Object var8 : (ArrayList)var1) {
                  if (var8 == null) {
                     return false;
                  }

                  if (!exact(var8, "com.fs.starfarer.combat.entities.Ship")) {
                     Object var5 = fighterOf(var8);
                     if (!exact(var5, "com.fs.starfarer.combat.entities.Ship")) {
                        return false;
                     }
                  }
               }

               Object var7 = leader(var0);
               return var7 == null || exact(var7, "com.fs.starfarer.combat.entities.Ship");
            }
         } else {
            return false;
         }
      }
   }

   static ArrayList<?> wingMembers(Object var0) throws ReflectiveOperationException {
      Object var1 = get(var0, profile(var0, "new.super", "ôO0000"));
      return var1 != null && var1.getClass() == ArrayList.class ? (ArrayList)var1 : null;
   }

   private static Object fighterOf(Object var0) {
      try {
         return get(var0, "fighter");
      } catch (NoSuchFieldException var4) {
         try {
            return var0.getClass().getMethod("getFighter").invoke(var0);
         } catch (RuntimeException | LinkageError | ReflectiveOperationException var3) {
            return null;
         }
      } catch (RuntimeException | LinkageError | ReflectiveOperationException var5) {
         return null;
      }
   }

   public static int fighterLane(boolean var0, boolean var1, boolean var2, boolean var3, boolean var4, boolean var5, boolean var6) {
      if (!var1 || !var0 || !var2 || var3) {
         return 0;
      } else if (var4) {
         return 1;
      } else {
         return !var6 && var5 ? 2 : 0;
      }
   }

   private static boolean shipAlive(Object var0) {
      if (!exact(var0, "com.fs.starfarer.combat.entities.Ship")) {
         return false;
      } else {
         try {
            return (boolean)IS_ALIVE.get(var0.getClass()).invokeExact((Object)var0);
         } catch (Throwable var2) {
            return false;
         }
      }
   }

   static boolean returningEmpty(Object var0) {
      try {
         if (!exact(var0, "com.fs.starfarer.combat.ai.M")) {
            return false;
         } else {
            Object var1 = get(var0, "ÓO0000");
            return var1 != null && var1.getClass() == ArrayList.class && ((ArrayList)var1).isEmpty();
         }
      } catch (Throwable var2) {
         return false;
      }
   }

   static boolean standaloneOk(boolean var0, boolean var1, boolean var2, boolean var3) {
      return var0 && var1 && var2 && var3;
   }

   static boolean carrierSourceOk(boolean var0, boolean var1, boolean var2, boolean var3) {
      return var0 ? var1 : !var2;
   }

   public static boolean carrierOrStandaloneOk(Object var0, Object var1) {
      try {
         if (!exact(var0, "com.fs.starfarer.combat.ai.M")) {
            return false;
         } else {
            Object var2 = get(var0, profile(var0, "class", "Õ00000"));
            if (var2 != null) {
               if (!exact(var2, bayType(var0))) {
                  return false;
               } else {
                  Object var7 = (Object)BAY_GET_SHIP.get(var2.getClass()).invokeExact((Object)var2);
                  return standaloneOk(true, carrierSourceOk(true, shipAlive(var7), false, false), true, true);
               }
            } else {
               Object var3 = get(var0, profile(var0, "o00000", "super"));
               boolean var4 = returningEmpty(var0);
               boolean var5 = var1 != null && shipAlive(var1);
               return standaloneOk(true, carrierSourceOk(false, false, var3 != null, false), var4, var5);
            }
         }
      } catch (Throwable var6) {
         return false;
      }
   }

   public static boolean carrierAlive(Object var0) {
      try {
         if (!exact(var0, "com.fs.starfarer.combat.ai.M")) {
            return false;
         } else {
            Object var1 = get(var0, profile(var0, "class", "Õ00000"));
            if (!exact(var1, bayType(var0))) {
               return false;
            } else {
               Object var2 = (Object)BAY_GET_SHIP.get(var1.getClass()).invokeExact((Object)var1);
               return shipAlive(var2);
            }
         }
      } catch (Throwable var3) {
         return false;
      }
   }

   public static boolean isReturning(Object var0, Object var1) {
      try {
         if (!exact(var0, "com.fs.starfarer.combat.ai.M")) {
            return true;
         } else {
            Object var2 = get(var0, "ÓO0000");
            if (var2 != null && var2.getClass() == ArrayList.class) {
               for (Object var4 : (ArrayList)var2) {
                  if (var4 == null) {
                     return true;
                  }

                  if (var4 == var1) {
                     return true;
                  }

                  if (fighterOf(var4) == var1) {
                     return true;
                  }
               }

               return false;
            } else {
               return true;
            }
         }
      } catch (Throwable var5) {
         return true;
      }
   }

   public static boolean inMembers(Object var0, Object var1) {
      if (var1 == null) {
         return false;
      } else {
         try {
            if (!exact(var0, "com.fs.starfarer.combat.ai.M")) {
               return false;
            } else {
               Object var2 = get(var0, profile(var0, "new.super", "ôO0000"));
               if (var2 != null && var2.getClass() == ArrayList.class) {
                  for (Object var4 : (ArrayList)var2) {
                     if (var4 == var1) {
                        return true;
                     }
                  }

                  return false;
               } else {
                  return false;
               }
            }
         } catch (Throwable var5) {
            return false;
         }
      }
   }

   static final class ForeignFlags {
      final HashSet<Integer> foreignOwners = new HashSet<>();
      final HashSet<Integer> droneOwners = new HashSet<>();
      boolean unknown;
      boolean foreignRangeListener;

      void clear() {
         this.foreignOwners.clear();
         this.droneOwners.clear();
         this.unknown = false;
         this.foreignRangeListener = false;
      }

      void observe(Object var1) throws ReflectiveOperationException {
         boolean var2 = DualLaneGate.exact(var1, "com.fs.starfarer.combat.entities.Ship");
         if (var2 || DualLaneGate.subclassShip(var1)) {
            Object var3;
            if (var2) {
               var3 = DualLaneGate.get(var1, "listenerManager");
            } else if (inherited(var1, "getListenerManager") && inherited(var1, "getListeners") && inherited(var1, "hasListenerOfClass")) {
               var3 = DualLaneGate.typed(var1, "com.fs.starfarer.combat.entities.Ship", "listenerManager", DualLaneGate.listener(var1));
            } else {
               this.foreignRangeListener = true;
               var3 = null;
            }

            if (!this.foreignRangeListener && !DualLaneGate.safeListeners(var1, var3)) {
               this.foreignRangeListener = true;
            }

            Object var4;
            boolean var5;
            int var6;
            if (var2) {
               var4 = DualLaneGate.get(var1, "ai");
               if (DualLaneGate.stockFlagsAI(var4)) {
                  return;
               }

               var5 = DualLaneGate.field(var1, "isDrone").getBoolean(var1);
               var6 = DualLaneGate.field(var1, "owner").getInt(var1);
            } else {
               if (!inherited(var1, "isDrone") || !inherited(var1, "getOwner")) {
                  this.unknown = true;
                  return;
               }

               var4 = DualLaneGate.typed(var1, "com.fs.starfarer.combat.entities.BaseEntity", "ai", "com.fs.starfarer.combat.ai.AI");
               if (inherited(var1, "getAI") && inherited(var1, "getAIFlags") && DualLaneGate.stockFlagsAI(var4)) {
                  return;
               }

               var5 = (Boolean)DualLaneGate.typed(var1, "com.fs.starfarer.combat.entities.Ship", "isDrone", "boolean");
               var6 = (Integer)DualLaneGate.typed(var1, "com.fs.starfarer.combat.entities.BaseEntity", "owner", "int");
            }

            if (!var2 || var4 != null || var5) {
               this.foreignOwners.add(var6);
               if (var5) {
                  this.droneOwners.add(var6);
               }
            }
         }
      }

      private static boolean inherited(Object var0, String var1) throws NoSuchMethodException {
         Class var2 = var0.getClass().getMethod(var1).getDeclaringClass();
         return var2.getClassLoader() == ClassLoader.getSystemClassLoader()
            && (var2.getName().equals("com.fs.starfarer.combat.entities.Ship") || var2.getName().equals("com.fs.starfarer.combat.entities.BaseEntity"));
      }

      boolean permits(Object var1, Object var2) throws ReflectiveOperationException {
         if (this.foreignRangeListener) {
            return false;
         } else if (!this.unknown && this.foreignOwners.isEmpty()) {
            return true;
         } else {
            int var3 = DualLaneGate.field(var1, "owner").getInt(var1);
            if (!DualLaneGate.exact(var2, "com.fs.starfarer.combat.ai.BasicShipAI")
               || !this.unknown
                  && !this.foreignOwners.contains(var3)
                  && this.droneOwners.size() <= 1
                  && (this.droneOwners.size() != 1 || this.droneOwners.contains(var3))) {
               if (DualLaneGate.exact(DualLaneGate.get(var2, "shieldAI"), "com.fs.starfarer.combat.ai.null")) {
                  return false;
               } else {
                  Object var4 = DualLaneGate.get(var2, "systemAI");
                  if (var4 != null) {
                     String var5 = var4.getClass().getName().substring("com.fs.starfarer.combat.ai.system.".length());
                     if (var5.equals("C")
                        || (
                           DualLaneGate.rc10(var1)
                              ? var5.equals("supersuper") || var5.equals("U") || var5.equals("A") || var5.startsWith("A$")
                              : var5.equals("T") || var5.equals("ooOo") || var5.startsWith("oOOOOO")
                        )) {
                        return false;
                     }
                  }

                  return true;
               }
            } else {
               return false;
            }
         }
      }
   }
}
