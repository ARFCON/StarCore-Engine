package io.combatturbo.agent;

import io.combatturbo.shaded.org.objectweb.asm.commons.ClassRemapper;
import io.combatturbo.shaded.org.objectweb.asm.commons.Remapper;
import io.combatturbo.shaded.org.objectweb.asm.tree.AbstractInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.ClassNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.FieldInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.IincInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.InsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.IntInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.JumpInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.LabelNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.LdcInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.LookupSwitchInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MultiANewArrayInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.TableSwitchInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.TryCatchBlockNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.TypeInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.VarInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.util.Printer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class TessShape {
   static final String VA = "org/lwjgl/util/vector/ReadableVector2f";
   static final Set<String> OWNERS = Set.of(
      "com/fs/starfarer/util/Tesselator",
      "com/fs/starfarer/combat/E/o0OO",
      "com/fs/starfarer/util/oo0O",
      "com/fs/starfarer/combat/E/o0OO$o",
      "com/fs/starfarer/util/Object",
      "org/lwjgl/util/vector/Vector2f",
      "org/lwjgl/util/glu/tessellation/GLUtessellatorImpl"
   );
   static final String GEOM = "(Lcom/fs/starfarer/combat/E/o0OO;)Ljava/util/List;";
   static final Map<String, List<String>> METHODS = Map.of(
      "com/fs/starfarer/util/Tesselator",
      List.of("o00000(Lcom/fs/starfarer/combat/E/o0OO;)Ljava/util/List;", "o00000(Lcom/fs/starfarer/combat/E/o0OO;FFF)V"),
      "com/fs/starfarer/util/oo0O",
      List.of("<init>()V", "begin(I)V", "end()V", "vertex(Ljava/lang/Object;)V", "combine([D[Ljava/lang/Object;[F[Ljava/lang/Object;)V"),
      "org/lwjgl/util/vector/Vector2f",
      List.of(
         "<init>(Lorg/lwjgl/util/vector/ReadableVector2f;)V",
         "set(Lorg/lwjgl/util/vector/ReadableVector2f;)Lorg/lwjgl/util/vector/Vector2f;",
         "getX()F",
         "getY()F"
      ),
      "com/fs/starfarer/util/Object",
      List.of("<init>([D)V")
   );

   static Set<String> owners(boolean var0) {
      return var0
         ? Set.of(
            "com/fs/starfarer/util/Tesselator",
            "com/fs/starfarer/combat/E/String",
            "com/fs/starfarer/util/P",
            "com/fs/starfarer/combat/E/String$o",
            "com/fs/starfarer/util/Object",
            "org/lwjgl/util/vector/Vector2f",
            "org/lwjgl/util/glu/tessellation/GLUtessellatorImpl"
         )
         : OWNERS;
   }

   static String check(ClassNode var0, boolean var1) {
      if (!var1) {
         return check(var0);
      } else {
         ClassNode var2 = new ClassNode();
         final Map<String, String> var3 = Map.of(
            "com/fs/starfarer/combat/E/String",
            "com/fs/starfarer/combat/E/o0OO",
            "com/fs/starfarer/combat/E/String$o",
            "com/fs/starfarer/combat/E/o0OO$o",
            "com/fs/starfarer/util/P",
            "com/fs/starfarer/util/oo0O"
         );
         var0.accept(
            new ClassRemapper(
               var2,
               new Remapper() {
                  @Override
                  public String map(String var1) {
                     return var3.containsValue(var1) ? "io/combatturbo/unexpectedRc8/" + var1 : var3.getOrDefault(var1, var1);
                  }

                  @Override
                  public String mapMethodName(String var1, String var2x, String var3x) {
                     if ("com/fs/starfarer/util/Tesselator".equals(var1)
                        && (Wave3Tess.geomDesc(true).equals(var3x) || "(Lcom/fs/starfarer/combat/E/String;FFF)V".equals(var3x))) {
                        if (Wave3Tess.drawName(false).equals(var2x)) {
                           return "unexpectedRc8Method";
                        } else {
                           return Wave3Tess.drawName(true).equals(var2x) ? Wave3Tess.drawName(false) : var2x;
                        }
                     } else {
                        return var2x;
                     }
                  }

                  @Override
                  public String mapFieldName(String var1, String var2x, String var3x) {
                     if ("com/fs/starfarer/util/Object".equals(var1) && "[D".equals(var3x)) {
                        if (Wave3Tess.arrayField(false).equals(var2x)) {
                           return "unexpectedRc8Field";
                        } else {
                           return Wave3Tess.arrayField(true).equals(var2x) ? Wave3Tess.arrayField(false) : var2x;
                        }
                     } else {
                        return var2x;
                     }
                  }
               }
            )
         );
         return check(var2);
      }
   }

   static String check(ClassNode var0) {
      String var2 = var0.name;
      switch (var2) {
         case "com/fs/starfarer/combat/E/o0OO":
            if (!field(var0, "origSegments", "Ljava/util/List;")) {
               return "origSegments field";
            }

            MethodNode var4 = method(var0, "clone()Lcom/fs/starfarer/combat/E/o0OO;");
            if (var4 == null
               || (var4.access & 9) != 1
               || var4.tryCatchBlocks.size() != 1
               || !"java/lang/CloneNotSupportedException".equals(var4.tryCatchBlocks.get(0).type)) {
               return "bounds clone handler";
            }

            List<AbstractInsnNode> var5 = ops(var4);
            if (var5.size() < 8
               || ((AbstractInsnNode)var5.get(var5.size() - 1)).getOpcode() != 176
               || ((AbstractInsnNode)var5.get(var5.size() - 2)).getOpcode() != 1
               || ((AbstractInsnNode)var5.get(var5.size() - 4)).getOpcode() != 176
               || var5.stream().filter(var0x -> var0x.getOpcode() == 176).count() != 2L
               || !(var5.get(1) instanceof MethodInsnNode var1)
               || var1.getOpcode() != 183
               || !var1.owner.equals("java/lang/Object")
               || !var1.name.equals("clone")
               || !var1.desc.equals("()Ljava/lang/Object;")) {
               return "bounds clone return";
            }
            break;
         case "com/fs/starfarer/combat/E/o0OO$o":
            if (!field(var0, "p1", "Lorg/lwjgl/util/vector/Vector2f;") || !field(var0, "p2", "Lorg/lwjgl/util/vector/Vector2f;")) {
               return "segment vector fields";
            }
            break;
         case "com/fs/starfarer/util/Object":
            if (!field(var0, "super", "[D")) {
               return "GLU data array field";
            }
            break;
         case "org/lwjgl/util/vector/Vector2f":
            if (!field(var0, "x", "F") || !field(var0, "y", "F") || !var0.interfaces.contains("org/lwjgl/util/vector/ReadableVector2f")) {
               return "vector components";
            }
            break;
         case "com/fs/starfarer/util/oo0O":
            if (!"org/lwjgl/util/glu/GLUtessellatorCallbackAdapter".equals(var0.superName) || method(var0, "error(I)V") != null) {
               return "callback adapter/error method";
            }
            break;
         case "com/fs/starfarer/util/Tesselator":
            MethodNode var6 = method(var0, "<clinit>()V");
            if (var6 == null || ops(var6).stream().filter(var0x -> var0x.getOpcode() == 177).count() != 1L) {
               return "tesselator class initializer";
            }
            break;
         case "org/lwjgl/util/glu/tessellation/GLUtessellatorImpl":
            MethodNode var7 = method(var0, "gluTessEndPolygon()V");
            MethodNode var8 = method(var0, "gluTessCallback(ILorg/lwjgl/util/glu/GLUtessellatorCallback;)V");
            if (var8 == null
               || var7 == null
               || var7.tryCatchBlocks.stream().noneMatch(var0x -> "java/lang/Exception".equals(var0x.type))
               || ops(var7)
                  .stream()
                  .noneMatch(
                     var0x -> var0x instanceof MethodInsnNode var1x
                        && var1x.owner.equals("org/lwjgl/util/glu/tessellation/GLUtessellatorImpl")
                        && var1x.name.equals("callErrorOrErrorData")
                        && var1x.desc.equals("(I)V")
                  )) {
               return "GLU callback/error contract";
            }

            MethodNode var9 = method(var0, "callErrorOrErrorData(I)V");
            if (var9 == null
               || ops(var9)
                  .stream()
                  .noneMatch(
                     var0x -> var0x instanceof MethodInsnNode var1x
                        && var1x.owner.equals("org/lwjgl/util/glu/GLUtessellatorCallback")
                        && var1x.name.equals("error")
                        && var1x.desc.equals("(I)V")
                  )) {
               return "GLU error dispatch";
            }

            if (ops(var8)
               .stream()
               .noneMatch(
                  var0x -> var0x instanceof LookupSwitchInsnNode var2x && var2x.keys.contains(100103)
                     || var0x instanceof TableSwitchInsnNode var1x && var1x.min <= 100103 && var1x.max >= 100103
               )) {
               return "GLU error registration";
            }
            break;
         default:
            return "unknown owner";
      }

      for (String var11 : METHODS.getOrDefault(var0.name, List.of())) {
         MethodNode var12 = method(var0, var11);
         if (var12 == null || !signature(var12).equals(TessShapePatterns.expected(var0.name, var11))) {
            return var11 + " opcode/operand contract";
         }
      }

      return null;
   }

   static boolean field(ClassNode var0, String var1, String var2) {
      return var0.fields.stream().anyMatch(var2x -> var2x.name.equals(var1) && var2x.desc.equals(var2) && (var2x.access & 9) == 1);
   }

   static MethodNode method(ClassNode var0, String var1) {
      return var0.methods.stream().filter(var1x -> var1.equals(var1x.name + var1x.desc)).findFirst().orElse(null);
   }

   static List<AbstractInsnNode> ops(MethodNode var0) {
      return Arrays.stream(var0.instructions.toArray()).filter(var0x -> var0x.getOpcode() >= 0).toList();
   }

   static int dest(List<AbstractInsnNode> var0, LabelNode var1) {
      Object var2 = var1;

      while (var2 != null && ((AbstractInsnNode)var2).getOpcode() < 0) {
         var2 = ((AbstractInsnNode)var2).getNext();
      }

      return var2 == null ? var0.size() : var0.indexOf(var2);
   }

   static String signature(MethodNode var0) {
      List<AbstractInsnNode> var1 = ops(var0);
      ArrayList var2 = new ArrayList();
      var2.add("access " + var0.access);

      for (TryCatchBlockNode var4 : var0.tryCatchBlocks) {
         var2.add("catch " + var4.type + " " + dest(var1, var4.start) + ":" + dest(var1, var4.end) + ":" + dest(var1, var4.handler));
      }

      for (AbstractInsnNode var16 : var1) {
         String var5 = "";
         if (var16 instanceof FieldInsnNode var6) {
            var5 = var6.owner + " " + var6.name + " " + var6.desc;
         } else if (var16 instanceof MethodInsnNode var7) {
            var5 = var7.owner + " " + var7.name + " " + var7.desc + (var7.itf ? " interface" : "");
         } else if (var16 instanceof VarInsnNode var8) {
            var5 = var8.var + "";
         } else if (var16 instanceof TypeInsnNode var9) {
            var5 = var9.desc;
         } else if (var16 instanceof JumpInsnNode var10) {
            var5 = dest(var1, var10.label) + "";
         } else if (var16 instanceof IntInsnNode var11) {
            var5 = var11.operand + "";
         } else if (var16 instanceof MultiANewArrayInsnNode var12) {
            var5 = var12.desc + " " + var12.dims;
         } else if (var16 instanceof LdcInsnNode var13) {
            var5 = var13.cst.getClass().getSimpleName() + " " + var13.cst;
         } else if (var16 instanceof IincInsnNode var14) {
            var5 = var14.var + " " + var14.incr;
         } else if (!(var16 instanceof InsnNode)) {
            var5 = "<unexpected>";
         }

         var2.add(Printer.OPCODES[var16.getOpcode()] + (var5.isEmpty() ? "" : " " + var5));
      }

      return String.join("\n", var2);
   }
}
