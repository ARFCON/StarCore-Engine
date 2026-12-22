package io.combatturbo.agent;

import io.combatturbo.shaded.org.objectweb.asm.tree.ClassNode;
import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

final class Hierarchy {
   private final Map<String, Hierarchy.Info> cache = new HashMap<>();
   private final ClassLoader loader;

   Hierarchy(ClassLoader var1, ClassNode var2) {
      this.loader = var1;
      this.cache.put(var2.name, new Hierarchy.Info(var2.superName, var2.interfaces, (var2.access & 512) != 0));
   }

   private Hierarchy.Info info(String var1) {
      Hierarchy.Info var2 = this.cache.get(var1);
      if (var2 != null) {
         return var2;
      } else {
         try {
            Hierarchy.Info var5;
            try (InputStream var3 = this.loader == null
                  ? ClassLoader.getPlatformClassLoader().getResourceAsStream(var1 + ".class")
                  : this.loader.getResourceAsStream(var1 + ".class")) {
               if (var3 == null) {
                  throw new IllegalArgumentException("missing class header: " + var1);
               }

               Hierarchy.Info var4 = parseHeader(var3.readAllBytes(), var1);
               this.cache.put(var1, var4);
               var5 = var4;
            }

            return var5;
         } catch (IOException var8) {
            throw new UncheckedIOException(var8);
         }
      }
   }

   static Hierarchy.Info parseHeader(byte[] var0, String var1) {
      try {
         Hierarchy.Info var20;
         try (DataInputStream var2 = new DataInputStream(new ByteArrayInputStream(var0))) {
            if (var2.readInt() != -889275714) {
               throw new IllegalArgumentException("invalid class magic: " + var1);
            }

            var2.readUnsignedShort();
            var2.readUnsignedShort();
            int var3 = var2.readUnsignedShort();
            String[] var4 = new String[var3];
            int[] var5 = new int[var3];

            for (int var6 = 1; var6 < var3; var6++) {
               int var7 = var2.readUnsignedByte();
               switch (var7) {
                  case 1:
                     var4[var6] = var2.readUTF();
                     break;
                  case 2:
                  case 13:
                  case 14:
                  default:
                     throw new IllegalArgumentException("unsupported constant pool tag " + var7 + " in " + var1);
                  case 3:
                  case 4:
                  case 9:
                  case 10:
                  case 11:
                  case 12:
                  case 17:
                  case 18:
                     var2.readInt();
                     break;
                  case 5:
                  case 6:
                     var2.readLong();
                     var6++;
                     break;
                  case 7:
                     var5[var6] = var2.readUnsignedShort();
                     break;
                  case 8:
                  case 16:
                  case 19:
                  case 20:
                     var2.readUnsignedShort();
                     break;
                  case 15:
                     var2.readUnsignedByte();
                     var2.readUnsignedShort();
               }
            }

            int var18 = var2.readUnsignedShort();
            int var19 = var2.readUnsignedShort();
            int var8 = var2.readUnsignedShort();
            String var9 = resolveClass(var4, var5, var19, var1);
            if (!var1.equals(var9)) {
               throw new IllegalArgumentException("wrong header: " + var1);
            }

            String var10 = var8 == 0 ? null : resolveClass(var4, var5, var8, var1);
            int var11 = var2.readUnsignedShort();
            ArrayList var12 = new ArrayList(var11);

            for (int var13 = 0; var13 < var11; var13++) {
               var12.add(resolveClass(var4, var5, var2.readUnsignedShort(), var1));
            }

            var20 = new Hierarchy.Info(var10, List.copyOf(var12), (var18 & 512) != 0);
         }

         return var20;
      } catch (EOFException var16) {
         throw new IllegalArgumentException("truncated class header: " + var1, var16);
      } catch (IOException var17) {
         throw new UncheckedIOException(var17);
      }
   }

   private static String resolveClass(String[] var0, int[] var1, int var2, String var3) {
      if (var2 > 0 && var2 < var1.length) {
         int var4 = var1[var2];
         if (var4 > 0 && var4 < var0.length && var0[var4] != null) {
            return var0[var4];
         } else {
            throw new IllegalArgumentException("invalid class name index " + var4 + " in " + var3);
         }
      } else {
         throw new IllegalArgumentException("invalid class index " + var2 + " in " + var3);
      }
   }

   private static boolean array(String var0) {
      return var0.startsWith("[");
   }

   private static String component(String var0) {
      return var0.substring(1);
   }

   private static boolean primitive(String var0) {
      return var0.length() == 1;
   }

   private static String ref(String var0) {
      return var0.startsWith("L") ? var0.substring(1, var0.length() - 1) : var0;
   }

   private static String descriptor(String var0) {
      return array(var0) ? var0 : "L" + var0 + ";";
   }

   boolean isInterface(String var1) {
      return !array(var1) && this.info(var1).itf();
   }

   String parent(String var1) {
      return array(var1) ? "java/lang/Object" : this.info(var1).parent();
   }

   boolean assign(String var1, String var2) {
      if (!var1.equals(var2) && !var1.equals("java/lang/Object")) {
         if (!array(var2)) {
            if (array(var1)) {
               return false;
            } else {
               ArrayDeque var7 = new ArrayDeque();
               HashSet var8 = new HashSet();
               var7.add(var2);

               while (!var7.isEmpty()) {
                  String var5 = (String)var7.remove();
                  if (var5.equals(var1)) {
                     return true;
                  }

                  if (var8.add(var5)) {
                     Hierarchy.Info var6 = this.info(var5);
                     if (var6.parent() != null) {
                        var7.add(var6.parent());
                     }

                     var7.addAll(var6.interfaces());
                  }
               }

               return false;
            }
         } else if (!array(var1)) {
            return var1.equals("java/lang/Cloneable") || var1.equals("java/io/Serializable");
         } else {
            String var3 = component(var1);
            String var4 = component(var2);
            return !primitive(var3) && !primitive(var4) ? this.assign(ref(var3), ref(var4)) : var3.equals(var4);
         }
      } else {
         return true;
      }
   }

   String common(String var1, String var2) {
      if (this.assign(var1, var2)) {
         return var1;
      } else if (this.assign(var2, var1)) {
         return var2;
      } else {
         if (array(var1) && array(var2)) {
            String var3 = component(var1);
            String var4 = component(var2);
            if (!primitive(var3) && !primitive(var4)) {
               return "[" + descriptor(this.common(ref(var3), ref(var4)));
            }
         }

         if (!array(var1) && !array(var2) && !this.isInterface(var1) && !this.isInterface(var2)) {
            for (String var5 = this.parent(var1); var5 != null; var5 = this.parent(var5)) {
               if (this.assign(var5, var2)) {
                  return var5;
               }
            }

            throw new IllegalStateException("no common type: " + var1 + ", " + var2);
         } else {
            return "java/lang/Object";
         }
      }
   }

   record Info(String parent, List<String> interfaces, boolean itf) {
   }
}
