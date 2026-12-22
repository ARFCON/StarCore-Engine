package io.combatturbo.agent.ai;

import io.combatturbo.agent.FastGridState;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

public final class MissileCandidateRegistry {
   public static final float CELL = 300.0F;
   public static final float BASE_HALF = 200.0F;
   public static final float REUSE_RANGE = 350.0F;
   public static final float EXPAND = 700.0F;
   private static final ConcurrentHashMap<MissileCandidateRegistry.IdentityKey, MissileCandidateRegistry.Snapshot> SLOTS = new ConcurrentHashMap<>();
   private static volatile long EPOCH;

   private MissileCandidateRegistry() {
   }

   public static void beginBatch() {
      EPOCH++;
      SLOTS.clear();
   }

   public static void unpublish() {
      SLOTS.clear();
   }

   public static long epoch() {
      return EPOCH;
   }

   public static void publish(MissileCandidateRegistry.Snapshot var0) {
      if (var0 != null && var0.wing != null) {
         SLOTS.put(new MissileCandidateRegistry.IdentityKey(var0.wing), var0);
      }
   }

   public static MissileCandidateRegistry.Snapshot find(Object var0) {
      return var0 == null ? null : SLOTS.get(new MissileCandidateRegistry.IdentityKey(var0));
   }

   public static int[] cellRect(float var0, float var1, float var2, float var3, float var4, float var5) {
      requireFinite(var0, "x");
      requireFinite(var1, "y");
      requireFinite(var2, "halfExtent");
      requireFinite(var3, "cell");
      requireFinite(var4, "offsetX");
      requireFinite(var5, "offsetY");
      if (var3 <= 0.0F) {
         throw new IllegalArgumentException("cell must be positive");
      } else {
         int var6 = (int)(var4 + (var0 - var2) / var3);
         int var7 = (int)(var4 + (var0 + var2) / var3);
         int var8 = (int)(var5 + (var1 - var2) / var3);
         int var9 = (int)(var5 + (var1 + var2) / var3);
         return new int[]{var6, var7, var8, var9};
      }
   }

   public static boolean cellRectsIntersect(int[] var0, int[] var1) {
      if (var0 == null || var1 == null || var0.length < 4 || var1.length < 4) {
         return false;
      } else {
         return var0[0] <= var0[1] && var0[2] <= var0[3] && var1[0] <= var1[1] && var1[2] <= var1[3]
            ? var0[0] <= var1[1] && var1[0] <= var0[1] && var0[2] <= var1[3] && var1[2] <= var0[3]
            : false;
      }
   }

   public static boolean wingmanReuseAllowed(float var0, float var1, float var2, float var3, float var4, float var5) {
      if (!Float.isFinite(var0) || !Float.isFinite(var1) || !Float.isFinite(var2) || !Float.isFinite(var3) || !Float.isFinite(var4) || !Float.isFinite(var5)) {
         return false;
      } else if (!(var3 > 0.0F) || !(var4 > 0.0F)) {
         return false;
      } else if (Float.compare(var4, var5) != 0) {
         return false;
      } else if (!(var2 < 350.0F)) {
         return false;
      } else {
         float var6 = 350.0F + var3 - var4;
         return Math.abs(var0) <= var6 && Math.abs(var1) <= var6;
      }
   }

   public static MissileCandidateRegistry.Snapshot buildForTest(
      Object var0,
      Object var1,
      Object var2,
      float var3,
      float var4,
      float var5,
      float var6,
      float var7,
      float var8,
      Object[] var9,
      float[] var10,
      float[] var11,
      float[] var12
   ) {
      return buildForTest(var0, var1, var2, var3, var4, var5, var6, var7, var8, var9, var10, var11, var12, 0, 0);
   }

   public static MissileCandidateRegistry.Snapshot buildForTest(
      Object var0,
      Object var1,
      Object var2,
      float var3,
      float var4,
      float var5,
      float var6,
      float var7,
      float var8,
      Object[] var9,
      float[] var10,
      float[] var11,
      float[] var12,
      int var13,
      int var14
   ) {
      if (var9 != null && var10 != null && var11 != null && var12 != null) {
         if (var10.length != var9.length || var11.length != var9.length || var12.length != var9.length) {
            throw new IllegalArgumentException("missile array length mismatch");
         } else if (var13 >= 0 && var14 >= 0 && var13 == 0 == (var14 == 0)) {
            float var15 = 200.0F + var8 + 350.0F;
            int[] var16 = cellRect(var6, var7, var15, var5, var3, var4);
            int[] var17 = clampRect(var16, var13, var14);
            int var18;
            int var19;
            int var20;
            int var21;
            Object[][] var22;
            MissileCandidateRegistry.Entry[] var23;
            if (var17 == null) {
               var18 = var16[0];
               var19 = var16[2];
               var20 = 0;
               var21 = 0;
               var22 = new Object[0][];
               var23 = new MissileCandidateRegistry.Entry[0];
            } else {
               var18 = var17[0];
               var19 = var17[2];
               var20 = var17[1] - var18 + 1;
               var21 = var17[3] - var19 + 1;
               ArrayList[] var24 = new ArrayList[var20 * var21];
               IdentityHashMap var25 = new IdentityHashMap();

               for (int var26 = 0; var26 < var9.length; var26++) {
                  int[] var27 = cellRect(var10[var26], var11[var26], var12[var26], var5, var3, var4);
                  int[] var28 = clampRect(var27, var13, var14);
                  if (var28 != null) {
                     int[] var29 = (int[])var25.get(var9[var26]);
                     if (var29 == null) {
                        var25.put(var9[var26], var28);
                     }

                     for (int var30 = var28[0]; var30 <= var28[1]; var30++) {
                        for (int var31 = var28[2]; var31 <= var28[3]; var31++) {
                           if (var30 >= var18 && var30 < var18 + var20 && var31 >= var19 && var31 < var19 + var21) {
                              int var32 = (var30 - var18) * var21 + (var31 - var19);
                              ArrayList var33 = var24[var32];
                              if (var33 == null) {
                                 var33 = new ArrayList();
                                 var24[var32] = var33;
                              }

                              var33.add(var9[var26]);
                           }
                        }
                     }
                  }
               }

               var22 = new Object[var20 * var21][];

               for (int var35 = 0; var35 < var22.length; var35++) {
                  var22[var35] = var24[var35] == null ? null : var24[var35].toArray();
               }

               LinkedHashSet var36 = new LinkedHashSet();

               for (int var37 = var18; var37 < var18 + var20; var37++) {
                  for (int var39 = var19; var39 < var19 + var21; var39++) {
                     Object[] var41 = var22[(var37 - var18) * var21 + (var39 - var19)];
                     if (var41 != null) {
                        for (Object var47 : var41) {
                           var36.add(var47);
                        }
                     }
                  }
               }

               var23 = new MissileCandidateRegistry.Entry[var36.size()];
               int var38 = 0;

               for (Object var42 : var36) {
                  int[] var44 = (int[])var25.get(var42);
                  var23[var38++] = new MissileCandidateRegistry.Entry(var42, var44 == null ? null : (int[])var44.clone());
               }
            }

            long var34 = EPOCH;
            return new MissileCandidateRegistry.Snapshot(
               var34, var0, var1, var2, var3, var4, var5, var13, var14, var18, var19, var20, var21, var6, var7, var8, var8, var23, var22
            );
         } else {
            throw new IllegalArgumentException("grid dimensions must both be 0 or both positive");
         }
      } else {
         throw new IllegalArgumentException("missile arrays required");
      }
   }

   public static List<Object> filterForTest(MissileCandidateRegistry.Snapshot var0, float var1, float var2, float var3) {
      if (var0 == null) {
         return null;
      } else if (Float.isFinite(var1) && Float.isFinite(var2) && Float.isFinite(var3) && var3 > 0.0F) {
         float var4 = var1 - var0.leaderX;
         float var5 = var2 - var0.leaderY;
         float var6 = (float)Math.sqrt((double)var4 * var4 + (double)var5 * var5);
         return !wingmanReuseAllowed(var4, var5, var6, var0.rLeader, var3, var0.rWing) ? null : orderedForQuery(var0, queryRect(var0, var1, var2, var3));
      } else {
         return null;
      }
   }

   public static void installForTest(MissileCandidateRegistry.Snapshot var0) {
      if (var0 != null) {
         publish(var0);
      }
   }

   public static void clearForTest() {
      SLOTS.clear();
   }

   public static int[] queryRect(MissileCandidateRegistry.Snapshot var0, float var1, float var2, float var3) {
      int[] var4 = cellRect(var1, var2, 200.0F + var3, var0.cell, var0.offsetX, var0.offsetY);
      if (var0.width > 0 && var0.height > 0) {
         var4[0] = Math.max(var4[0], 0);
         var4[1] = Math.min(var4[1], var0.width - 1);
         var4[2] = Math.max(var4[2], 0);
         var4[3] = Math.min(var4[3], var0.height - 1);
      }

      return var4;
   }

   public static List<Object> orderedForQuery(MissileCandidateRegistry.Snapshot var0, int[] var1) {
      if (var0 == null) {
         return null;
      } else if (var1 != null && var1.length >= 4) {
         int var2 = var1[0];
         int var3 = var1[1];
         int var4 = var1[2];
         int var5 = var1[3];
         if (var0.width > 0 && var0.height > 0) {
            var2 = Math.max(var2, 0);
            var3 = Math.min(var3, var0.width - 1);
            var4 = Math.max(var4, 0);
            var5 = Math.min(var5, var0.height - 1);
         }

         if (var2 > var3 || var4 > var5) {
            return Collections.emptyList();
         } else if (var0.nx > 0
            && var0.ny > 0
            && var0.cellCopies != null
            && (var0.cellCopies == FastGridState.EMPTY_RECT || var0.cellCopies.length == (long)var0.nx * var0.ny)) {
            if (var2 >= var0.lx0 && var3 <= var0.lx0 + var0.nx - 1 && var4 >= var0.ly0 && var5 <= var0.ly0 + var0.ny - 1) {
               if (var0.hasAny && var0.cellCopies != FastGridState.EMPTY_RECT) {
                  LinkedHashSet var6 = null;
                  Object var7 = null;
                  boolean var8 = false;
                  int var9 = 0;

                  for (int var10 = var2; var10 <= var3; var10++) {
                     int var11 = (var10 - var0.lx0) * var0.ny;

                     for (int var12 = var4; var12 <= var5; var12++) {
                        Object[] var13 = var0.cellCopies[var11 + (var12 - var0.ly0)];
                        if (var13 != null && var13.length != 0) {
                           var9++;
                           if (var6 == null) {
                              if (var9 == 1 && var13.length == 1) {
                                 var7 = var13[0];
                                 var8 = true;
                                 continue;
                              }

                              var6 = new LinkedHashSet();
                              if (var8) {
                                 var6.add(var7);
                              }
                           }

                           for (Object var17 : var13) {
                              var6.add(var17);
                           }
                        }
                     }
                  }

                  if (var6 == null) {
                     return var8 ? Collections.singletonList(var7) : Collections.emptyList();
                  } else {
                     return new ArrayList<>(var6);
                  }
               } else {
                  return Collections.emptyList();
               }
            } else {
               return null;
            }
         } else {
            return null;
         }
      } else {
         return Collections.emptyList();
      }
   }

   public static List<Object> filterEntries(MissileCandidateRegistry.Snapshot var0, int[] var1) {
      return orderedForQuery(var0, var1);
   }

   private static int[] clampRect(int[] var0, int var1, int var2) {
      if (var0 != null && var0.length >= 4) {
         int var3 = var0[0];
         int var4 = var0[1];
         int var5 = var0[2];
         int var6 = var0[3];
         if (var1 > 0 && var2 > 0) {
            var3 = Math.max(var3, 0);
            var4 = Math.min(var4, var1 - 1);
            var5 = Math.max(var5, 0);
            var6 = Math.min(var6, var2 - 1);
         }

         return var3 <= var4 && var5 <= var6 ? new int[]{var3, var4, var5, var6} : null;
      } else {
         return null;
      }
   }

   private static void requireFinite(float var0, String var1) {
      if (!Float.isFinite(var0)) {
         throw new IllegalArgumentException(var1 + " must be finite");
      }
   }

   public static final class Entry {
      public final Object missile;
      public final int[] cells;

      public Entry(Object var1, int[] var2) {
         this.missile = var1;
         this.cells = var2;
      }
   }

   private static final class IdentityKey {
      private final Object referent;
      private final int hash;

      IdentityKey(Object var1) {
         this.referent = var1;
         this.hash = System.identityHashCode(var1);
      }

      @Override
      public int hashCode() {
         return this.hash;
      }

      @Override
      public boolean equals(Object var1) {
         return var1 instanceof MissileCandidateRegistry.IdentityKey && ((MissileCandidateRegistry.IdentityKey)var1).referent == this.referent;
      }
   }

   public static final class Snapshot {
      public final long epoch;
      public final Object wing;
      public final Object leader;
      public final Object grid;
      public final float offsetX;
      public final float offsetY;
      public final float cell;
      public final float leaderX;
      public final float leaderY;
      public final float rLeader;
      public final float rWing;
      public final MissileCandidateRegistry.Entry[] entries;
      public final int lx0;
      public final int ly0;
      public final int nx;
      public final int ny;
      public final Object[][] cellCopies;
      public final boolean hasAny;
      final int width;
      final int height;

      Snapshot(
         long var1,
         Object var3,
         Object var4,
         Object var5,
         float var6,
         float var7,
         float var8,
         int var9,
         int var10,
         int var11,
         int var12,
         int var13,
         int var14,
         float var15,
         float var16,
         float var17,
         float var18,
         MissileCandidateRegistry.Entry[] var19,
         Object[][] var20
      ) {
         this(var1, var3, var4, var5, var6, var7, var8, var9, var10, var11, var12, var13, var14, var15, var16, var17, var18, var19, var20, anyCell(var20));
      }

      Snapshot(
         long var1,
         Object var3,
         Object var4,
         Object var5,
         float var6,
         float var7,
         float var8,
         int var9,
         int var10,
         int var11,
         int var12,
         int var13,
         int var14,
         float var15,
         float var16,
         float var17,
         float var18,
         MissileCandidateRegistry.Entry[] var19,
         Object[][] var20,
         boolean var21
      ) {
         this.epoch = var1;
         this.wing = var3;
         this.leader = var4;
         this.grid = var5;
         this.offsetX = var6;
         this.offsetY = var7;
         this.cell = var8;
         this.width = var9;
         this.height = var10;
         this.lx0 = var11;
         this.ly0 = var12;
         this.nx = var13;
         this.ny = var14;
         this.leaderX = var15;
         this.leaderY = var16;
         this.rLeader = var17;
         this.rWing = var18;
         this.entries = var19 == null ? new MissileCandidateRegistry.Entry[0] : var19;
         this.cellCopies = var20 == null ? new Object[0][] : var20;
         this.hasAny = var21;
      }

      private static boolean anyCell(Object[][] var0) {
         if (var0 == null) {
            return false;
         } else {
            for (Object[] var4 : var0) {
               if (var4 != null && var4.length > 0) {
                  return true;
               }
            }

            return false;
         }
      }
   }
}
