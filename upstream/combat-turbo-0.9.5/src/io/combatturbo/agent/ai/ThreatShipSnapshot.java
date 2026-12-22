package io.combatturbo.agent.ai;

import io.combatturbo.agent.CommittedLoaders;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.security.CodeSource;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;

public final class ThreatShipSnapshot {
   public static final float CELL = 2000.0F;
   public static final float INDEX_LIMIT = 1.0E7F;
   public static final float MAX_RADIUS = 100000.0F;
   public static final int MAX_CELLS = 16384;
   public static final int MAX_OWNER_SIDE = 256;
   static final int LINEAR_SCAN_SHIPS = 64;
   private static final String SHIP = "com.fs.starfarer.combat.entities.Ship";
   private static final String ENGINE = "com.fs.starfarer.combat.CombatEngine";
   private static final String REPO = "com.fs.util.container.repo.ObjectRepository";
   private static final Object EPOCH_LOCK = new Object();
   private static volatile long EPOCH;
   private static volatile ThreatShipSnapshot CURRENT;
   private static final CommittedLoaders ENABLED_LOADERS = new CommittedLoaders();
   private static final ClassValue<ThreatShipSnapshot.LocAccess> LOC_ACCESS = new ClassValue<ThreatShipSnapshot.LocAccess>() {
      protected ThreatShipSnapshot.LocAccess computeValue(Class<?> var1) {
         Field var2 = ThreatShipSnapshot.floatField(var1, "x");
         Field var3 = ThreatShipSnapshot.floatField(var1, "y");
         if (var2 != null && var3 != null) {
            return new ThreatShipSnapshot.LocAccess(var2, var3, null, null);
         } else {
            try {
               MethodHandle var4 = ThreatShipSnapshot.unreflect(var1.getMethod("getX"));
               MethodHandle var5 = ThreatShipSnapshot.unreflect(var1.getMethod("getY"));
               return new ThreatShipSnapshot.LocAccess(null, null, var4, var5);
            } catch (Throwable var6) {
               return null;
            }
         }
      }
   };
   private static final ClassValue<ThreatShipSnapshot.CenterAccess> CENTER_ACCESS = new ClassValue<ThreatShipSnapshot.CenterAccess>() {
      protected ThreatShipSnapshot.CenterAccess computeValue(Class<?> var1) {
         try {
            Method var2 = var1.getMethod("getLocation");
            return var2.getReturnType() == void.class ? null : new ThreatShipSnapshot.CenterAccess(ThreatShipSnapshot.unreflect(var2));
         } catch (Throwable var3) {
            return null;
         }
      }
   };
   private static final ClassValue<ThreatShipSnapshot.EngineAccess> ENGINE_ACCESS = new ClassValue<ThreatShipSnapshot.EngineAccess>() {
      protected ThreatShipSnapshot.EngineAccess computeValue(Class<?> var1) {
         try {
            return new ThreatShipSnapshot.EngineAccess(
               ThreatShipSnapshot.unreflect(var1.getMethod("getInstance")), ThreatShipSnapshot.unreflect(var1.getMethod("getObjects"))
            );
         } catch (Throwable var3) {
            return null;
         }
      }
   };
   private static final ClassValue<ThreatShipSnapshot.RepoAccess> REPO_ACCESS = new ClassValue<ThreatShipSnapshot.RepoAccess>() {
      protected ThreatShipSnapshot.RepoAccess computeValue(Class<?> var1) {
         try {
            ClassLoader var2 = var1.getClassLoader();
            if (var2 != null && "com.fs.util.container.repo.ObjectRepository".equals(var1.getName())) {
               Class var3 = Class.forName("com.fs.starfarer.combat.entities.Ship", false, var2);
               if (var3.getClassLoader() != var2) {
                  return null;
               } else {
                  MethodHandle var4 = ThreatShipSnapshot.unreflect(var1.getMethod("getList", Class.class));
                  ThreatShipSnapshot.ShipAccess var5 = null;

                  try {
                     Method var6 = var3.getMethod("getOwner");
                     Method var7 = var3.getMethod("getLocation");
                     ThreatShipSnapshot.LocAccess var8 = ThreatShipSnapshot.LOC_ACCESS.get(var7.getReturnType());
                     if (var8 != null) {
                        var5 = new ThreatShipSnapshot.ShipAccess(ThreatShipSnapshot.unreflect(var6), ThreatShipSnapshot.unreflect(var7), var8);
                     }
                  } catch (Throwable var9) {
                     var5 = null;
                  }

                  CodeSource var11 = var1.getProtectionDomain().getCodeSource();
                  return new ThreatShipSnapshot.RepoAccess(var3, var4, var2, var11, var5);
               }
            } else {
               return null;
            }
         } catch (Throwable var10) {
            return null;
         }
      }
   };
   final long epoch;
   final Object repo;
   final Class<?> repoClass;
   final Class<?> repoLoaderClass;
   final ClassLoader repoLoader;
   final CodeSource repoSource;
   final Object[] ships;
   final int[] owners;
   final float[] xs;
   final float[] ys;
   final int[] unplaced;
   final ThreatShipSnapshot.OwnerGrid[] grids;
   private static final ThreadLocal<ThreatShipSnapshot.Marks> MARKS = ThreadLocal.withInitial(ThreatShipSnapshot.Marks::new);

   private static MethodHandle unreflect(Method var0) throws IllegalAccessException {
      try {
         return MethodHandles.publicLookup().unreflect(var0);
      } catch (IllegalAccessException var4) {
         if (!var0.trySetAccessible()) {
            throw var4;
         } else {
            try {
               return MethodHandles.lookup().unreflect(var0);
            } catch (IllegalAccessException var3) {
               return MethodHandles.privateLookupIn(var0.getDeclaringClass(), MethodHandles.lookup()).unreflect(var0);
            }
         }
      }
   }

   private static Field floatField(Class<?> var0, String var1) {
      try {
         Field var2 = var0.getField(var1);
         return !Modifier.isStatic(var2.getModifiers()) && var2.getType() == float.class ? var2 : null;
      } catch (NoSuchFieldException var5) {
         try {
            Field var3 = var0.getDeclaredField(var1);
            if (Modifier.isStatic(var3.getModifiers()) || var3.getType() != float.class) {
               return null;
            } else {
               return !var3.trySetAccessible() ? null : var3;
            }
         } catch (NoSuchFieldException var4) {
            return null;
         }
      }
   }

   private ThreatShipSnapshot(long var1, Object var3, Class<?> var4, ClassLoader var5, CodeSource var6, Object[] var7, int[] var8, float[] var9, float[] var10) {
      this.epoch = var1;
      this.repo = var3;
      this.repoClass = var4;
      this.repoLoader = var5;
      this.repoSource = var6;
      this.repoLoaderClass = var4;
      this.ships = var7;
      this.owners = var8;
      this.xs = var9;
      this.ys = var10;
      int var11 = var7.length;
      int[] var12 = new int[var11];
      int var13 = 0;
      int[] var14 = new int[var11];
      Arrays.fill(var14, -1);
      HashMap var15 = new HashMap();
      ArrayList var16 = new ArrayList();

      for (int var17 = 0; var17 < var11; var17++) {
         int var18 = var8[var17];
         float var19 = var9[var17];
         float var20 = var10[var17];
         if (var7[var17] != null
            && var18 != Integer.MIN_VALUE
            && Float.isFinite(var19)
            && Float.isFinite(var20)
            && !(Math.abs(var19) > 1.0E7F)
            && !(Math.abs(var20) > 1.0E7F)) {
            Integer var21 = (Integer)var15.get(var18);
            ThreatShipSnapshot.OwnerBuild var22;
            if (var21 == null) {
               var21 = var16.size();
               var15.put(var18, var21);
               var22 = new ThreatShipSnapshot.OwnerBuild(var18);
               var16.add(var22);
            } else {
               var22 = (ThreatShipSnapshot.OwnerBuild)var16.get(var21);
            }

            var14[var17] = var21;
            var22.accept(cell(var19), cell(var20));
         } else {
            var12[var13++] = var17;
         }
      }

      int var41 = var16.size();
      int[] var42 = new int[var41 + 1];

      for (int var43 = 0; var43 < var41; var43++) {
         var42[var43 + 1] = var42[var43] + ((ThreatShipSnapshot.OwnerBuild)var16.get(var43)).count;
      }

      int[] var44 = new int[var42[var41]];
      int[] var45 = Arrays.copyOf(var42, var41);

      for (int var46 = 0; var46 < var11; var46++) {
         int var49 = var14[var46];
         if (var49 >= 0) {
            var44[var45[var49]++] = var46;
         }
      }

      for (int var47 = 0; var47 < var41; var47++) {
         ThreatShipSnapshot.OwnerBuild var50 = (ThreatShipSnapshot.OwnerBuild)var16.get(var47);
         int var23 = var50.maxCx - var50.minCx + 1;
         int var24 = var50.maxCy - var50.minCy + 1;
         if (var23 > 256 || var24 > 256) {
            int var25 = var42[var47];
            int var26 = var42[var47 + 1];
            int var27 = var26 - var25;
            int[] var28 = new int[var27];
            int[] var29 = new int[var27];

            for (int var30 = 0; var30 < var27; var30++) {
               int var31 = var44[var25 + var30];
               var28[var30] = cell(var9[var31]);
               var29[var30] = cell(var10[var31]);
            }

            int var59 = median(var28, var27);
            int var63 = median(var29, var27);
            short var32 = 128;
            int var33 = var59 - var32;
            int var34 = var33 + 256 - 1;
            int var35 = var63 - var32;
            int var36 = var35 + 256 - 1;
            var50.minCx = Integer.MAX_VALUE;
            var50.maxCx = Integer.MIN_VALUE;
            var50.minCy = Integer.MAX_VALUE;
            var50.maxCy = Integer.MIN_VALUE;
            var50.count = 0;

            for (int var37 = 0; var37 < var27; var37++) {
               int var38 = var44[var25 + var37];
               int var39 = var28[var37];
               int var40 = var29[var37];
               if (var39 >= var33 && var39 <= var34 && var40 >= var35 && var40 <= var36) {
                  var50.accept(var39, var40);
               } else {
                  var12[var13++] = var38;
                  var14[var38] = -1;
               }
            }
         }
      }

      ArrayList<ThreatShipSnapshot.OwnerGrid> var48 = new ArrayList<>(var41);

      for (int var51 = 0; var51 < var41; var51++) {
         ThreatShipSnapshot.OwnerBuild var52 = (ThreatShipSnapshot.OwnerBuild)var16.get(var51);
         if (var52.count != 0) {
            int var53 = var52.maxCx - var52.minCx + 1;
            int var54 = var52.maxCy - var52.minCy + 1;
            int var55 = var53 * var54;
            int[] var56 = new int[var55 + 1];
            int var57 = var42[var51];
            int var58 = var42[var51 + 1];

            for (int var60 = var57; var60 < var58; var60++) {
               int var64 = var44[var60];
               if (var14[var64] >= 0) {
                  int var66 = cell(var9[var64]);
                  int var68 = cell(var10[var64]);
                  var56[(var68 - var52.minCy) * var53 + (var66 - var52.minCx) + 1]++;
               }
            }

            for (int var61 = 0; var61 < var55; var61++) {
               var56[var61 + 1] = var56[var61 + 1] + var56[var61];
            }

            int[] var62 = new int[var56[var55]];
            int[] var65 = Arrays.copyOf(var56, var55);

            for (int var67 = var57; var67 < var58; var67++) {
               int var69 = var44[var67];
               if (var14[var69] >= 0) {
                  int var70 = cell(var9[var69]);
                  int var71 = cell(var10[var69]);
                  int var72 = (var71 - var52.minCy) * var53 + (var70 - var52.minCx);
                  var62[var65[var72]++] = var69;
               }
            }

            var48.add(new ThreatShipSnapshot.OwnerGrid(var52.owner, var52.minCx, var52.minCy, var53, var54, var56, var62));
         }
      }

      this.unplaced = Arrays.copyOf(var12, var13);
      this.grids = var48.toArray(new ThreatShipSnapshot.OwnerGrid[0]);
   }

   private static int median(int[] var0, int var1) {
      int[] var2 = Arrays.copyOf(var0, var1);
      Arrays.sort(var2);
      return var2[(var1 - 1) / 2];
   }

   private static int cell(double var0) {
      return (int)Math.floor(var0 / 2000.0);
   }

   public static void enable(ClassLoader var0) {
      enable(var0, "*");
   }

   public static void enable(ClassLoader var0, String var1) {
      ENABLED_LOADERS.add(var0, var1);
   }

   public static void disable(ClassLoader var0, String var1) {
      ENABLED_LOADERS.remove(var0, var1);
   }

   public static boolean isEnabled(ClassLoader var0) {
      return ENABLED_LOADERS.contains(var0);
   }

   public static void disableForTest() {
      ENABLED_LOADERS.clearForTest();
   }

   public static void resetForTest() {
      disableForTest();
      CURRENT = null;
   }

   public static void nextEpoch() {
      synchronized (EPOCH_LOCK) {
         EPOCH++;
      }
   }

   public static long currentEpoch() {
      synchronized (EPOCH_LOCK) {
         return EPOCH;
      }
   }

   public static boolean isActive() {
      return CURRENT != null;
   }

   public static void unpublish() {
      CURRENT = null;
   }

   public static void publish(ClassLoader var0) {
      try {
         CURRENT = null;
         if (isEnabled(var0)) {
            CURRENT = buildSnapshot(currentEpoch(), var0);
         }
      } catch (Throwable var2) {
         CURRENT = null;
      }
   }

   private static ThreatShipSnapshot buildSnapshot(long var0, ClassLoader var2) throws Throwable {
      Class var3 = Class.forName("com.fs.starfarer.combat.CombatEngine", false, var2);
      if (var3.getClassLoader() != var2) {
         return null;
      } else {
         ThreatShipSnapshot.EngineAccess var4 = ENGINE_ACCESS.get(var3);
         if (var4 == null) {
            return null;
         } else {
            Object var5 = (Object)var4.getInstance.invoke();
            if (var5 == null) {
               return null;
            } else {
               Object var6 = (Object)var4.getObjects.invoke((Object)var5);
               if (var6 == null) {
                  return null;
               } else {
                  Class var7 = var6.getClass();
                  if (!"com.fs.util.container.repo.ObjectRepository".equals(var7.getName())) {
                     return null;
                  } else {
                     ThreatShipSnapshot.RepoAccess var8 = REPO_ACCESS.get(var7);
                     if (var8 != null && var8.ship != null) {
                        ThreatShipSnapshot.ShipAccess var9 = var8.ship;
                        if ((Object)var8.getList.invoke((Object)var6, (Class)var8.shipClass) instanceof List var11) {
                           int var12 = var11.size();
                           Object[] var13 = new Object[var12];
                           int[] var14 = new int[var12];
                           float[] var15 = new float[var12];
                           float[] var16 = new float[var12];

                           for (int var17 = 0; var17 < var12; var17++) {
                              Object var18 = var11.get(var17);
                              var13[var17] = var18;
                              var14[var17] = Integer.MIN_VALUE;
                              if (var18 != null && var18.getClass() == var8.shipClass) {
                                 try {
                                    Object var19 = (Object)var9.getLocation.invoke((Object)var18);
                                    if (var19 != null) {
                                       var15[var17] = var9.location.x(var19);
                                       var16[var17] = var9.location.y(var19);
                                       var14[var17] = (int)var9.getOwner.invoke((Object)var18);
                                    }
                                 } catch (Throwable var20) {
                                    var14[var17] = Integer.MIN_VALUE;
                                 }
                              }
                           }

                           return new ThreatShipSnapshot(var0, var6, var7, var8.loader, var8.source, var13, var14, var15, var16);
                        } else {
                           return null;
                        }
                     } else {
                        return null;
                     }
                  }
               }
            }
         }
      }
   }

   private static boolean isStockRepo(ThreatShipSnapshot var0, Object var1) {
      if (var1 == null) {
         return false;
      } else {
         Class var2 = var1.getClass();
         if (!"com.fs.util.container.repo.ObjectRepository".equals(var2.getName())) {
            return false;
         } else if (var0.repoClass != null) {
            if (var2 != var0.repoClass) {
               return false;
            } else {
               return var2.getClassLoader() != var0.repoLoader ? false : Objects.equals(var2.getProtectionDomain().getCodeSource(), var0.repoSource);
            }
         } else {
            return true;
         }
      }
   }

   public static List<Object> tryQuery(Object var0, Object var1, float var2, int var3, boolean var4) {
      try {
         ThreatShipSnapshot var5 = CURRENT;
         return WaveContext.isWave1()
               && var5 != null
               && var0 != null
               && var0 == var5.repo
               && isEnabled(var0.getClass().getClassLoader())
               && isStockRepo(var5, var0)
               && var1 != null
               && !Float.isNaN(var2)
               && !(var2 < 0.0F)
               && !(var2 > 100000.0F)
            ? candidates(var5, var1, var2, var3, var4)
            : null;
      } catch (Throwable var6) {
         return null;
      }
   }

   public static void setStampForTest(int var0) {
      MARKS.get().stamp = var0;
   }

   private static List<Object> candidates(ThreatShipSnapshot var0, Object var1, float var2, int var3, boolean var4) {
      if (var0 != null && var1 != null && !Float.isNaN(var2) && !(var2 < 0.0F) && !(var2 > 100000.0F)) {
         float var5;
         float var6;
         try {
            ThreatShipSnapshot.CenterAccess var7 = CENTER_ACCESS.get(var1.getClass());
            if (var7 == null) {
               return null;
            }

            Object var8 = (Object)var7.getLocation.invoke((Object)var1);
            if (var8 == null) {
               return null;
            }

            ThreatShipSnapshot.LocAccess var9 = LOC_ACCESS.get(var8.getClass());
            if (var9 == null) {
               return null;
            }

            var5 = var9.x(var8);
            var6 = var9.y(var8);
         } catch (Throwable var37) {
            return null;
         }

         if (Float.isFinite(var5) && Float.isFinite(var6)) {
            int var38 = cell((double)var5 - var2) - 1;
            int var39 = cell((double)var5 + var2) + 1;
            int var40 = cell((double)var6 - var2) - 1;
            int var10 = cell((double)var6 + var2) + 1;
            long var11 = (long)var39 - var38 + 1L;
            long var13 = (long)var10 - var40 + 1L;
            if (var11 > 0L && var13 > 0L && var11 * var13 <= 16384L) {
               int var15 = var0.ships.length;
               ThreatShipSnapshot.Marks var16 = MARKS.get();
               int[] var17 = var16.marks;
               if (var17.length < var15) {
                  var17 = new int[var15];
                  var16.marks = var17;
                  var16.stamp = 0;
               }

               int var18 = var16.stamp + 1;
               if (var18 <= 0) {
                  Arrays.fill(var17, 0);
                  var18 = 1;
               }

               var16.stamp = var18;

               for (ThreatShipSnapshot.OwnerGrid var22 : var0.grids) {
                  if (var4 || var22.owner != var3) {
                     int var23 = Math.max(var38, var22.minCx);
                     int var24 = Math.min(var39, var22.minCx + var22.width - 1);
                     int var25 = Math.max(var40, var22.minCy);
                     int var26 = Math.min(var10, var22.minCy + var22.height - 1);
                     if (var23 <= var24 && var25 <= var26) {
                        long var27 = (long)(var24 - var23 + 1) * (var26 - var25 + 1);
                        long var29 = (long)var22.width * var22.height;
                        if (var22.ordinals.length > 64 && var27 * 2L < var29) {
                           for (int var47 = var25; var47 <= var26; var47++) {
                              int var48 = (var47 - var22.minCy) * var22.width;

                              for (int var49 = var23; var49 <= var24; var49++) {
                                 int var50 = var48 + (var49 - var22.minCx);
                                 int var51 = var22.offsets[var50];

                                 for (int var52 = var22.offsets[var50 + 1]; var51 < var52; var51++) {
                                    var17[var22.ordinals[var51]] = var18;
                                 }
                              }
                           }
                        } else {
                           for (int var34 : var22.ordinals) {
                              int var35 = cell(var0.xs[var34]);
                              int var36 = cell(var0.ys[var34]);
                              if (var35 >= var38 && var35 <= var39 && var36 >= var40 && var36 <= var10) {
                                 var17[var34] = var18;
                              }
                           }
                        }
                     }
                  }
               }

               for (int var46 : var0.unplaced) {
                  if (var4 || var0.owners[var46] != var3) {
                     var17[var46] = var18;
                  }
               }

               ArrayList var42 = new ArrayList();

               for (int var44 = 0; var44 < var15; var44++) {
                  if (var17[var44] == var18 && (var4 || var0.owners[var44] != var3)) {
                     var42.add(var0.ships[var44]);
                  }
               }

               return var42;
            } else {
               return null;
            }
         } else {
            return null;
         }
      } else {
         return null;
      }
   }

   public static ThreatShipSnapshot buildForTest(Object[] var0, int[] var1, float[] var2, float[] var3) {
      if (var0 != null && var1 != null && var2 != null && var3 != null) {
         if (var0.length == var1.length && var0.length == var2.length && var0.length == var3.length) {
            return new ThreatShipSnapshot(
               currentEpoch(), null, null, null, null, (Object[])var0.clone(), (int[])var1.clone(), (float[])var2.clone(), (float[])var3.clone()
            );
         } else {
            throw new IllegalArgumentException("snapshot array lengths");
         }
      } else {
         throw new IllegalArgumentException("snapshot arrays");
      }
   }

   public static void installForTest(ThreatShipSnapshot var0) {
      if (var0 != null && var0.repo != null) {
         enable(var0.repo.getClass().getClassLoader());
      }

      CURRENT = var0;
   }

   public static void clearForTest() {
      CURRENT = null;
   }

   public static List<Object> querySnapshot(ThreatShipSnapshot var0, Object var1, float var2, int var3, boolean var4) {
      try {
         List var5 = candidates(var0, var1, var2, var3, var4);
         return var5 == null ? Collections.emptyList() : var5;
      } catch (Throwable var6) {
         return Collections.emptyList();
      }
   }

   private static final class CenterAccess {
      final MethodHandle getLocation;

      CenterAccess(MethodHandle var1) {
         this.getLocation = var1;
      }
   }

   private static final class EngineAccess {
      final MethodHandle getInstance;
      final MethodHandle getObjects;

      EngineAccess(MethodHandle var1, MethodHandle var2) {
         this.getInstance = var1;
         this.getObjects = var2;
      }
   }

   private static final class LocAccess {
      final Field fx;
      final Field fy;
      final MethodHandle getX;
      final MethodHandle getY;

      LocAccess(Field var1, Field var2, MethodHandle var3, MethodHandle var4) {
         this.fx = var1;
         this.fy = var2;
         this.getX = var3;
         this.getY = var4;
      }

      float x(Object var1) throws Throwable {
         return this.fx != null ? this.fx.getFloat(var1) : (float)this.getX.invoke((Object)var1);
      }

      float y(Object var1) throws Throwable {
         return this.fy != null ? this.fy.getFloat(var1) : (float)this.getY.invoke((Object)var1);
      }
   }

   private static final class Marks {
      int[] marks = new int[0];
      int stamp;
   }

   private static final class OwnerBuild {
      final int owner;
      int minCx = Integer.MAX_VALUE;
      int maxCx = Integer.MIN_VALUE;
      int minCy = Integer.MAX_VALUE;
      int maxCy = Integer.MIN_VALUE;
      int count;

      OwnerBuild(int var1) {
         this.owner = var1;
      }

      void accept(int var1, int var2) {
         if (var1 < this.minCx) {
            this.minCx = var1;
         }

         if (var1 > this.maxCx) {
            this.maxCx = var1;
         }

         if (var2 < this.minCy) {
            this.minCy = var2;
         }

         if (var2 > this.maxCy) {
            this.maxCy = var2;
         }

         this.count++;
      }
   }

   static final class OwnerGrid {
      final int owner;
      final int minCx;
      final int minCy;
      final int width;
      final int height;
      final int[] offsets;
      final int[] ordinals;

      OwnerGrid(int var1, int var2, int var3, int var4, int var5, int[] var6, int[] var7) {
         this.owner = var1;
         this.minCx = var2;
         this.minCy = var3;
         this.width = var4;
         this.height = var5;
         this.offsets = var6;
         this.ordinals = var7;
      }
   }

   private static final class RepoAccess {
      final Class<?> shipClass;
      final MethodHandle getList;
      final ClassLoader loader;
      final CodeSource source;
      final ThreatShipSnapshot.ShipAccess ship;

      RepoAccess(Class<?> var1, MethodHandle var2, ClassLoader var3, CodeSource var4, ThreatShipSnapshot.ShipAccess var5) {
         this.shipClass = var1;
         this.getList = var2;
         this.loader = var3;
         this.source = var4;
         this.ship = var5;
      }
   }

   private static final class ShipAccess {
      final MethodHandle getOwner;
      final MethodHandle getLocation;
      final ThreatShipSnapshot.LocAccess location;

      ShipAccess(MethodHandle var1, MethodHandle var2, ThreatShipSnapshot.LocAccess var3) {
         this.getOwner = var1;
         this.getLocation = var2;
         this.location = var3;
      }
   }
}
