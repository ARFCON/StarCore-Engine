package io.combatturbo.agent.render;

import java.awt.Color;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.invoke.MethodHandles.Lookup;

public final class SpriteHooks {
   private static final ThreadLocal<SpriteHooks.Scope> scopes = ThreadLocal.withInitial(SpriteHooks.Scope::new);
   private static final SpriteHooks.Texture INVALID = new SpriteHooks.Texture(null, null);
   private static final ClassValue<SpriteHooks.Texture> textures = new ClassValue<SpriteHooks.Texture>() {
      protected SpriteHooks.Texture computeValue(Class<?> var1) {
         try {
            if (!var1.getName().equals("com.fs.graphics.Object")) {
               return SpriteHooks.INVALID;
            } else {
               Lookup var2 = MethodHandles.privateLookupIn(var1, MethodHandles.lookup());
               MethodType var3 = MethodType.methodType(int.class, Object.class);
               return new SpriteHooks.Texture(var2.findGetter(var1, "ô00000", int.class).asType(var3), var2.findGetter(var1, "ö00000", int.class).asType(var3));
            }
         } catch (RuntimeException | LinkageError | ReflectiveOperationException var4) {
            return SpriteHooks.INVALID;
         }
      }
   };

   public static void enterScope() {
      LegacyScopes.enterScope();
      scopes.get().depth++;
   }

   public static void exitScope() {
      SpriteHooks.Scope var0 = scopes.get();

      try {
         clear();
         LegacyScopes.exitScope();
      } finally {
         var0.depth--;
      }
   }

   public static void enterWorldScope() {
      enterScope();
   }

   public static void exitWorldScope() {
      exitScope();
   }

   private static void opaque(SpriteHooks.Scope var0) {
      if (!var0.opaque) {
         RenderBatch.barrierBeforeOpaque();
         var0.opaque = true;
      }
   }

   static int textureId(Object var0) {
      if (var0 == null) {
         return 0;
      } else {
         SpriteHooks.Texture var1 = textures.get(var0.getClass());

         try {
            return var1 != INVALID && (int)var1.target.invokeExact((Object)var0) == 3553 ? (int)var1.id.invokeExact((Object)var0) : 0;
         } catch (Throwable var4) {
            if (var4 instanceof Error var3) {
               throw var3;
            } else {
               return 0;
            }
         }
      }
   }

   public static void guardedReceiver(Object var0, Class<?> var1, boolean var2) {
      if (RenderBatch.active()) {
         SpriteHooks.Scope var3 = scopes.get();
         if (var3.depth == 1) {
            if (var0 != null && var0.getClass() == var1) {
               if (var2) {
                  var3.permit = var0;
               }
            } else {
               opaque(var3);
            }
         }
      }
   }

   public static void clear() {
      SpriteHooks.Scope var0 = scopes.get();
      if (var0.depth == 1) {
         var0.permit = null;
         if (var0.opaque) {
            var0.opaque = false;
            RenderBatch.barrierAfterOpaque();
         }
      }
   }

   public static boolean render(
      Object var0,
      Object var1,
      Color var2,
      float var3,
      int var4,
      int var5,
      boolean var6,
      float var7,
      float var8,
      int var9,
      int var10,
      float var11,
      float var12,
      float var13,
      float var14,
      float var15,
      float var16,
      float var17,
      float var18,
      float var19
   ) {
      return submit(
         var0,
         var1,
         var2,
         var3,
         var4,
         var5,
         var6,
         true,
         false,
         var7,
         var8,
         var9,
         var10,
         var11,
         var12,
         var13,
         var14,
         var15,
         var16,
         var17,
         var18,
         var19,
         0.0F,
         0.0F,
         1.0F,
         1.0F
      );
   }

   public static boolean region(
      Object var0,
      Object var1,
      Color var2,
      float var3,
      int var4,
      int var5,
      boolean var6,
      float var7,
      float var8,
      int var9,
      int var10,
      float var11,
      float var12,
      float var13,
      float var14,
      float var15,
      float var16,
      float var17,
      float var18,
      float var19,
      float var20,
      float var21
   ) {
      return submit(
         var0,
         var1,
         var2,
         var3,
         var4,
         var5,
         false,
         var6,
         true,
         var7,
         var8,
         var9,
         var10,
         var11,
         var12,
         var13,
         var14,
         var15,
         0.0F,
         0.0F,
         var16,
         var17,
         var18,
         var19,
         var20,
         var21
      );
   }

   private static boolean submit(
      Object var0,
      Object var1,
      Color var2,
      float var3,
      int var4,
      int var5,
      boolean var6,
      boolean var7,
      boolean var8,
      float var9,
      float var10,
      int var11,
      int var12,
      float var13,
      float var14,
      float var15,
      float var16,
      float var17,
      float var18,
      float var19,
      float var20,
      float var21,
      float var22,
      float var23,
      float var24,
      float var25
   ) {
      if (!RenderBatch.active()) {
         return false;
      } else {
         SpriteHooks.Scope var26 = scopes.get();
         Object var27 = var26.permit;
         var26.permit = null;
         if (var26.depth != 1 || var27 != var0 || !var7) {
            RenderBatch.flush();
            return false;
         } else if (var1 == null) {
            return true;
         } else if (var2 != null && var2.getClass() == Color.class) {
            SpriteHooks.Texture var28 = textures.get(var1.getClass());

            int var29;
            try {
               if (var28 == INVALID || (int)var28.target.invokeExact((Object)var1) != 3553) {
                  opaque(var26);
                  return false;
               }

               var29 = (int)var28.id.invokeExact((Object)var1);
            } catch (Throwable var31) {
               RenderBatch.flush();
               return false;
            }

            if (var29 <= 0
               || var4 != 770
               || var5 != 771 && var5 != 1
               || !Float.isFinite(var9 + var10 + var13 + var14 + var17 + var15 + var16 + var18 + var19 + var20 + var21 + var22 + var23 + var24 + var25)) {
               RenderBatch.flush();
               return false;
            } else if (!RenderBatch.sprite(var29, var4, var5, var6)) {
               RenderBatch.flush();
               return false;
            } else {
               int var30 = var2.getRGB() << 8 | (byte)(var2.getAlpha() * var3) & 255;
               quad(var9, var10, var11, var12, var13, var14, var15, var16, var17, var18, var19, var20, var21, var8, var22, var23, var24, var25, var30);
               return true;
            }
         } else {
            opaque(var26);
            return false;
         }
      }
   }

   static void quad(
      float var0,
      float var1,
      int var2,
      int var3,
      float var4,
      float var5,
      float var6,
      float var7,
      float var8,
      float var9,
      float var10,
      float var11,
      float var12,
      boolean var13,
      float var14,
      float var15,
      float var16,
      float var17,
      int var18
   ) {
      float var19 = var4 / 2.0F;
      float var20 = var5 / 2.0F;
      if (var6 == -1.0F || var7 == -1.0F) {
         var6 = var19;
         var7 = var20;
      }

      float var21 = var0 + var2 + var19;
      float var22 = var1 + var3 + var20;
      double var23 = Math.toRadians(var8);
      float var25 = (float)Math.cos(var23);
      float var26 = (float)Math.sin(var23);
      float var27 = var13 ? var14 * var4 : 0.0F;
      float var28 = var13 ? var15 * var5 : 0.0F;
      float var29 = var13 ? (var14 + var16) * var4 : var4;
      float var30 = var13 ? (var15 + var17) * var5 : var5;
      float var31 = var13 ? var14 * var11 + 0.001F : var9 + 0.0F;
      float var32 = var13 ? var15 * var12 + 0.001F : var10 + 0.0F;
      float var33 = var13 ? (var14 + var16) * var11 - 0.001F : var9 + var11 - 0.0F;
      float var34 = var13 ? (var15 + var17) * var12 - 0.001F : var10 + var12 - 0.0F;
      vertex(var27 - var6, var28 - var7, var21, var22, var25, var26, var31, var32, var18);
      vertex(var27 - var6, var30 - var7, var21, var22, var25, var26, var31, var34, var18);
      vertex(var29 - var6, var30 - var7, var21, var22, var25, var26, var33, var34, var18);
      vertex(var29 - var6, var28 - var7, var21, var22, var25, var26, var33, var32, var18);
      RenderBatch.post(var33, var32, var18);
   }

   private static void vertex(float var0, float var1, float var2, float var3, float var4, float var5, float var6, float var7, int var8) {
      RenderBatch.vertex(var2 + (var4 * var0 - var5 * var1), var3 + (var5 * var0 + var4 * var1), var6, var7, var8);
   }

   private static final class Scope {
      Object permit;
      int depth;
      boolean opaque;
   }

   private record Texture(MethodHandle id, MethodHandle target) {
   }
}
