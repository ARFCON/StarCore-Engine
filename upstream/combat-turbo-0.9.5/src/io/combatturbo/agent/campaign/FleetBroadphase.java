package io.combatturbo.agent.campaign;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class FleetBroadphase {
   private static final String ROOT = "com.fs.starfarer.campaign.";
   private static final String VISIBILITY = "$canOnlyBeEngagedWhenVisibleToPlayer";
   private static final ClassValue<FleetBroadphase.Fields> FIELDS = new ClassValue<FleetBroadphase.Fields>() {
      protected FleetBroadphase.Fields computeValue(Class<?> var1) {
         try {
            return new FleetBroadphase.Fields(var1);
         } catch (RuntimeException | LinkageError | ReflectiveOperationException var3) {
            return null;
         }
      }
   };
   private final Map<Long, BitSet> buckets = new HashMap<>();
   private final int n;
   private final int[] cx;
   private final int[] cy;
   private final int[] target;
   private final int[] nextIncoming;
   private final int[] incoming;
   private final boolean[] special;
   private final BitSet exceptional = new BitSet();
   private final BitSet row = new BitSet();
   private int last = -1;

   private static Field field(Class<?> var0, String var1) throws ReflectiveOperationException {
      Field var2 = var0.getDeclaredField(var1);
      if (!var2.trySetAccessible()) {
         throw new IllegalAccessException(var1);
      } else {
         return var2;
      }
   }

   public static FleetBroadphase build(List<?> var0) {
      try {
         if (var0 != null && var0.getClass() == ArrayList.class && var0.size() >= 16 && var0.size() <= 8192) {
            Object var1 = var0.get(0);
            if (var1 == null) {
               return null;
            } else {
               Class var2 = var1.getClass();
               FleetBroadphase.Fields var3 = FIELDS.get(var2);
               if (var3 == null) {
                  return null;
               } else {
                  Object var4 = var3.instance.get(null);
                  if (var4 != null && var4.getClass() == var3.instance.getType()) {
                     int var5 = var0.size();
                     float[] var6 = new float[var5];
                     float[] var7 = new float[var5];
                     float[] var8 = new float[var5];
                     boolean[] var9 = new boolean[var5];
                     int[] var10 = new int[var5];
                     IdentityHashMap<Object, Integer> var11 = new IdentityHashMap<>(var5);
                     int var12 = 0;
                     int var13 = 0;

                     while (var13 < var5) {
                        Object var14 = var0.get(var13);
                        if (var14 != null && var14.getClass() == var2 && var11.put(var14, var13) == null) {
                           Object var15 = var3.memory.get(var14);
                           Object var16 = var3.loc.get(var14);
                           if (var15 != null && var15.getClass() == var3.memory.getType() && var16 != null && var16.getClass() == var3.loc.getType()) {
                              Object var17 = var3.data.get(var15);
                              if (var17 != null && var17.getClass() == LinkedHashMap.class && !((Map)var17).containsKey("$canOnlyBeEngagedWhenVisibleToPlayer")
                                 )
                               {
                                 var6[var13] = var3.x.getFloat(var16);
                                 var7[var13] = var3.y.getFloat(var16);
                                 var8[var13] = (float)var3.size.invokeExact((Object)var14);
                                 if (var3.noCombat.get(var14) == null && var3.fade.get(var14) == null) {
                                    var12++;
                                 }

                                 var9[var13] = var3.battle.get(var14) != null || var3.station.get(var14) != null;
                                 var13++;
                                 continue;
                              }

                              return null;
                           }

                           return null;
                        }

                        return null;
                     }

                     if (var12 < 16) {
                        return null;
                     } else {
                        for (int var19 = 0; var19 < var5; var19++) {
                           var10[var19] = var11.getOrDefault(var3.target.get(var0.get(var19)), -1);
                        }

                        return make(var6, var7, var8, var10, var9, var3.fast.getBoolean(var4));
                     }
                  } else {
                     return null;
                  }
               }
            }
         } else {
            return null;
         }
      } catch (Throwable var18) {
         return null;
      }
   }

   static FleetBroadphase make(float[] var0, float[] var1, float[] var2, int[] var3, boolean[] var4, boolean var5) {
      float var6 = 0.0F;

      for (float var10 : var2) {
         if (!Float.isFinite(var10) || var10 < 0.0F) {
            return null;
         }

         var6 = Math.max(var10, var6);
      }

      float var11 = var6 + var6;
      if (var5) {
         var11 += 1000.0F;
      }

      if (!Float.isFinite(var11)) {
         return null;
      } else {
         double var12 = Math.max(1.0, var11 * 1.001);
         FleetBroadphase var13 = new FleetBroadphase(var0, var1, var3, var4, var12);
         return var13.cx != null ? var13 : null;
      }
   }

   private FleetBroadphase(float[] var1, float[] var2, int[] var3, boolean[] var4, double var5) {
      this.n = var1.length;
      this.target = var3;
      this.special = var4;
      this.cy = new int[this.n];
      this.incoming = new int[this.n];
      this.nextIncoming = new int[this.n];
      int[] var7 = new int[this.n];
      Arrays.fill(this.incoming, -1);

      for (int var8 = 0; var8 < this.n; var8++) {
         double var9 = Math.floor(var1[var8] / var5);
         double var11 = Math.floor(var2[var8] / var5);
         if (!(Math.abs(var9) <= 1.0E9) || !(Math.abs(var11) <= 1.0E9)) {
            this.cx = null;
            return;
         }

         var7[var8] = (int)var9;
         this.cy[var8] = (int)var11;
         this.buckets.computeIfAbsent(key(var7[var8], this.cy[var8]), var0 -> new BitSet()).set(var8);
         if (var4[var8]) {
            this.exceptional.set(var8);
         }

         if (var3[var8] >= 0) {
            this.nextIncoming[var8] = this.incoming[var3[var8]];
            this.incoming[var3[var8]] = var8;
         }
      }

      this.cx = var7;
   }

   private static long key(int var0, int var1) {
      return (long)var0 << 32 | var1 & 4294967295L;
   }

   public static int next(FleetBroadphase var0, int var1, int var2) {
      try {
         return nextCandidate(var0, var1, var2);
      } catch (LinkageError | RuntimeException var4) {
         return var2;
      }
   }

   private static int nextCandidate(FleetBroadphase var0, int var1, int var2) {
      if (var0 != null && var1 >= 0 && var1 < var0.n && var2 < var0.n && !var0.special[var1]) {
         if (var1 != var0.last) {
            var0.row.clear();
            var0.row.or(var0.exceptional);

            for (int var3 = -1; var3 <= 1; var3++) {
               for (int var4 = -1; var4 <= 1; var4++) {
                  BitSet var5 = var0.buckets.get(key(var0.cx[var1] + var3, var0.cy[var1] + var4));
                  if (var5 != null) {
                     var0.row.or(var5);
                  }
               }
            }

            if (var0.target[var1] >= 0) {
               var0.row.set(var0.target[var1]);
            }

            for (int var6 = var0.incoming[var1]; var6 >= 0; var6 = var0.nextIncoming[var6]) {
               var0.row.set(var6);
            }

            var0.last = var1;
         }

         int var7 = var0.row.nextSetBit(var2);
         return var7 < 0 ? var0.n : var7;
      } else {
         return var2;
      }
   }

   private static final class Fields {
      final Field loc;
      final Field x;
      final Field y;
      final Field memory;
      final Field data;
      final Field target;
      final Field battle;
      final Field station;
      final Field instance;
      final Field fast;
      final Field noCombat;
      final Field fade;
      final MethodHandle size;

      Fields(Class<?> var1) throws ReflectiveOperationException {
         if (!var1.getName().equals("com.fs.starfarer.campaign.fleet.CampaignFleet")) {
            throw new IllegalAccessException();
         } else {
            Class var2 = var1.getSuperclass();
            if (!var2.getName().equals("com.fs.starfarer.campaign.BaseCampaignEntity")) {
               throw new IllegalAccessException();
            } else {
               this.loc = FleetBroadphase.field(var2, "loc");
               this.x = this.loc.getType().getField("x");
               this.y = this.loc.getType().getField("y");
               this.memory = FleetBroadphase.field(var2, "memory");
               this.data = FleetBroadphase.field(this.memory.getType(), "data");
               this.target = FleetBroadphase.field(var1, "interactionTarget");
               this.battle = FleetBroadphase.field(var1, "battle");
               this.station = FleetBroadphase.field(var1, "stationMode");
               Class var3 = Class.forName("com.fs.starfarer.campaign.CampaignEngine", false, var1.getClassLoader());
               this.instance = FleetBroadphase.field(var3, "instance");
               this.fast = FleetBroadphase.field(var3, "isInFastAdvance");
               this.noCombat = FleetBroadphase.field(var1, "noCombat");
               this.fade = FleetBroadphase.field(var1, "fadeAndExpire");
               this.size = MethodHandles.publicLookup()
                  .unreflect(var1.getDeclaredMethod("getSelectionSize"))
                  .asType(MethodType.methodType(float.class, Object.class));
            }
         }
      }
   }
}
