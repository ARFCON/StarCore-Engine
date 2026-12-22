package io.combatturbo.agent;

import java.util.ArrayList;
import java.util.List;

final class TessTemplate {
   private static boolean io$ct$ready;

   private static TessCapture io$ct$prepare(TessTemplate.Bounds var0, float var1, float var2, float var3) {
      if (io$ct$ready && var0 != null) {
         List var4 = var0.origSegments;
         if (var4 != null && var4.getClass() == ArrayList.class) {
            int var5 = var4.size();
            if (var5 != 0 && var5 <= 65536) {
               if (var0.io$ct$tessCache instanceof TessReplayEntry var7 && var7.matchesRgb(var1, var2, var3) && io$ct$matches(var4, var5, var7)) {
                  io$ct$replay(var7);
                  return TessCapture.HIT;
               } else {
                  float[] var12 = new float[2 * (var5 + 1)];

                  for (int var8 = -1; var8 < var5; var8++) {
                     if (!(var4.get(Math.max(0, var8)) instanceof TessTemplate.Seg var10)) {
                        return null;
                     }

                     TessTemplate.Vec var11 = var8 < 0 ? var10.p1 : var10.p2;
                     if (var11 == null || var11.getClass() != TessTemplate.Vec.class || !Float.isFinite(var11.x) || !Float.isFinite(var11.y)) {
                        return null;
                     }

                     var12[2 * (var8 + 1)] = var11.x;
                     var12[2 * (var8 + 1) + 1] = var11.y;
                  }

                  return new TessCapture(var12);
               }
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

   private static boolean io$ct$matches(List<TessTemplate.Seg> var0, int var1, TessReplayEntry var2) {
      if (!var2.matchesInputLen(var1)) {
         return false;
      } else {
         for (int var3 = -1; var3 < var1; var3++) {
            TessTemplate.Seg var5 = var0.get(Math.max(0, var3));
            if (var5 == null) {
               return false;
            }

            TessTemplate.Vec var6 = var3 < 0 ? var5.p1 : var5.p2;
            if (var6 == null || var6.getClass() != TessTemplate.Vec.class || !var2.matchesPoint(2 * (var3 + 1), var6.x, var6.y)) {
               return false;
            }
         }

         return true;
      }
   }

   private static void io$ct$publish(TessTemplate.Bounds var0, float var1, float var2, float var3, TessCapture var4) {
      TessReplayEntry var5 = var4.finish(var1, var2, var3);
      List var6 = var0.origSegments;
      if (var5 != null && var6 != null && var6.getClass() == ArrayList.class && io$ct$matches(var6, var6.size(), var5)) {
         var0.io$ct$tessCache = var5;
      }
   }

   private static void io$ct$replay(TessReplayEntry var0) {
      try {
         byte var1 = 0;

         for (int var2 = 0; var2 < var0.primitiveSize(); var2++) {
            TessTemplate.Gl.glBegin(var0.mode(var2));

            for (int var3 = 0; var3 < var0.count(var2); var3++) {
               TessTemplate.Gl.glVertex3d(var0.value(var1), var0.value(var1 + 1), var0.value(var1 + 2));
               TessTemplate.Gl.glColor3d(var0.value(var1 + 3), var0.value(var1 + 4), var0.value(var1 + 5));
               var1 += 6;
            }

            TessTemplate.Gl.glEnd();
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }

   static class Bounds {
      public List<TessTemplate.Seg> origSegments;
      public Object io$ct$tessCache;
   }

   static class Gl {
      static native void glBegin(int var0);

      static native void glVertex3d(double var0, double var2, double var4);

      static native void glColor3d(double var0, double var2, double var4);

      static native void glEnd();
   }

   static class Seg {
      public TessTemplate.Vec p1;
      public TessTemplate.Vec p2;
   }

   static class Vec {
      public float x;
      public float y;
   }
}
