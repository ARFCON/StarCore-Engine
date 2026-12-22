package io.combatturbo.agent;

import io.combatturbo.shaded.org.objectweb.asm.tree.AbstractInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.ClassNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.FieldInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.FieldNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.InsnList;
import io.combatturbo.shaded.org.objectweb.asm.tree.InsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.JumpInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.LabelNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.LdcInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.LookupSwitchInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.TableSwitchInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.TryCatchBlockNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.VarInsnNode;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class AiThreatEvalFastloopPatch extends ShapePatch {
   static final String TARGET = "com/fs/starfarer/combat/ai/D";
   static final String SHIP = "com/fs/starfarer/combat/entities/Ship";
   static final String SD = "Lcom/fs/starfarer/combat/entities/Ship;";
   static final String DESC = "(Lcom/fs/starfarer/combat/entities/Ship;Lcom/fs/starfarer/combat/ai/D$Oo;)V";
   static final String GROUP = "com/fs/starfarer/combat/systems/WeaponGroup";
   static final String WEAPON = "com/fs/starfarer/combat/systems/o00O";
   static final String LIST = "java/util/List";
   static final String VEC = "org/lwjgl/util/vector/Vector2f";
   static final String VD = "Lorg/lwjgl/util/vector/Vector2f;";
   static final String UTILS = "com/fs/starfarer/prototype/Utils";

   static String weapon() {
      return VersionProfile.current().isRc10() ? "com/fs/starfarer/combat/systems/Q" : "com/fs/starfarer/combat/systems/o00O";
   }

   public AiThreatEvalFastloopPatch() {
      super("com/fs/starfarer/combat/ai/D", "ai-threat-eval-fastloop", "Index the random-access weapon list in threat evaluation");
   }

   static MethodNode target(ClassNode var0) {
      List var1 = var0.methods
         .stream()
         .filter(var0x -> var0x.desc.equals("(Lcom/fs/starfarer/combat/entities/Ship;Lcom/fs/starfarer/combat/ai/D$Oo;)V") && (var0x.access & 1290) == 2)
         .filter(var0x -> {
            List var1x = CollisionGridPatch.ops(var0x);
            return !var1x.isEmpty() && var1x.get(0) instanceof LdcInsnNode var2 && "Computing ship threat".equals(var2.cst);
         })
         .toList();
      CollisionGridPatch.need(var1.size() == 1, "unique private threat evaluator");
      return (MethodNode)var1.get(0);
   }

   private AiThreatEvalFastloopPatch.Sites sites(ClassNode var1, boolean var2) {
      MethodNode var3 = target(var1);
      List<AbstractInsnNode> var4 = CollisionGridPatch.ops(var3);
      CollisionGridPatch.need(
         v((AbstractInsnNode)var4.get(2), 25, 0)
            && f((AbstractInsnNode)var4.get(3), 180, "com/fs/starfarer/combat/ai/D", null, "Lcom/fs/starfarer/combat/entities/Ship;"),
         "owner ship in method prologue"
      );
      String var5 = ((FieldInsnNode)var4.get(3)).name;
      CollisionGridPatch.need(
         var1.fields
               .stream()
               .filter(var1x -> var1x.name.equals(var5) && var1x.desc.equals("Lcom/fs/starfarer/combat/entities/Ship;") && (var1x.access & 74) == 2)
               .count()
            == 1L,
         "private owner ship field"
      );
      int var6 = 0;

      for (MethodNode var8 : var1.methods) {
         for (AbstractInsnNode var10 : var8.instructions) {
            if (f(var10, 181, "com/fs/starfarer/combat/ai/D", var5, "Lcom/fs/starfarer/combat/entities/Ship;")) {
               CollisionGridPatch.need(var8.name.equals("<init>"), "owner ship reassignment outside constructor");
               var6++;
            }
         }
      }

      CollisionGridPatch.need(var6 == 1, "unique owner ship constructor write");
      int var19 = CollisionGridPatch.one(
         var4,
         var0 -> CollisionGridPatch.call(var0, 182, "com/fs/starfarer/combat/systems/WeaponGroup", "getWeapons", "()Ljava/util/List;"),
         "weapon list source"
      );
      AbstractInsnNode var20 = (AbstractInsnNode)var4.get(var19 + 1);
      ArrayList var21 = new ArrayList();

      for (int var22 = 0; var22 < var4.size(); var22++) {
         if (f((AbstractInsnNode)var4.get(var22), 180, "com/fs/starfarer/combat/ai/D", var5, "Lcom/fs/starfarer/combat/entities/Ship;")) {
            CollisionGridPatch.need(var22 > 0 && v((AbstractInsnNode)var4.get(var22 - 1), 25, 0), "owner ship receiver");
            var21.add((FieldInsnNode)var4.get(var22));
         }
      }

      CollisionGridPatch.need(var21.size() == (var2 ? 1 : 32), "owner ship read count");
      FieldInsnNode var23 = (FieldInsnNode)var21.get(0);
      int var11 = var4.indexOf(var23);
      if (var2) {
         CollisionGridPatch.need(
            ((AbstractInsnNode)var4.get(var11 + 1)).getOpcode() == 89 && ((AbstractInsnNode)var4.get(var11 + 2)).getOpcode() == 58, "owner ship cache store"
         );
         int var12 = slot((AbstractInsnNode)var4.get(var11 + 2), 58);
         CollisionGridPatch.need(
            count(var4, var1x -> v(var1x, 25, var12)) == 31L && count(var4, var1x -> v(var1x, 58, var12)) == 1L, "owner ship cache use count"
         );
         CollisionGridPatch.need(
            count(var4, var0 -> CollisionGridPatch.type(var0, 193, "java/util/RandomAccess")) == 1L
               && count(var4, var0 -> CollisionGridPatch.call(var0, 185, "java/util/List", "get", "(I)Ljava/lang/Object;")) == 1L
               && count(var4, var0 -> CollisionGridPatch.call(var0, 185, "java/util/List", "iterator", "()Ljava/util/Iterator;")) == 1L,
            "indexed and iterator paths"
         );
      } else {
         CollisionGridPatch.need(CollisionGridPatch.call(var20, 185, "java/util/List", "iterator", "()Ljava/util/Iterator;"), "weapon iterator source");
         CollisionGridPatch.need(
            CollisionGridPatch.call(
               (AbstractInsnNode)var4.get(var11 + 1), 182, "com/fs/starfarer/combat/entities/Ship", "getLocation", "()Lorg/lwjgl/util/vector/Vector2f;"
            ),
            "first owner ship use"
         );

         for (int var24 = 0; var24 <= var11; var24++) {
            CollisionGridPatch.need(!(var4.get(var24) instanceof JumpInsnNode), "owner cache initialization prologue");
         }

         for (AbstractInsnNode var13 : var3.instructions) {
            if (var13 instanceof JumpInsnNode var14) {
               after(var4, var11, var14.label);
            }

            if (var13 instanceof TableSwitchInsnNode var30) {
               after(var4, var11, var30.dflt);

               for (LabelNode var16 : var30.labels) {
                  after(var4, var11, var16);
               }
            }

            if (var13 instanceof LookupSwitchInsnNode var31) {
               after(var4, var11, var31.dflt);

               for (LabelNode var39 : var31.labels) {
                  after(var4, var11, var39);
               }
            }
         }

         for (TryCatchBlockNode var28 : var3.tryCatchBlocks) {
            CollisionGridPatch.need(var4.indexOf(real(var28.handler)) > var11, "handler into owner cache initialization");
         }

         RandomAccessLoop.inspect(var3, var20, weapon());
      }

      int var27 = CollisionGridPatch.one(var4, var0 -> CollisionGridPatch.type(var0, 187, "org/lwjgl/util/vector/Vector2f"), "dead vector allocation");
      CollisionGridPatch.need(
         ((AbstractInsnNode)var4.get(var27 + 1)).getOpcode() == 89
            && CollisionGridPatch.call((AbstractInsnNode)var4.get(var27 + 2), 183, "org/lwjgl/util/vector/Vector2f", "<init>", "()V")
            && CollisionGridPatch.call(
               (AbstractInsnNode)var4.get(var27 + 3),
               184,
               "org/lwjgl/util/vector/Vector2f",
               "sub",
               "(Lorg/lwjgl/util/vector/Vector2f;Lorg/lwjgl/util/vector/Vector2f;Lorg/lwjgl/util/vector/Vector2f;)Lorg/lwjgl/util/vector/Vector2f;"
            ),
         "dead vector producer"
      );
      int var29 = slot((AbstractInsnNode)var4.get(var27 + 4), 58);
      CollisionGridPatch.need(
         v((AbstractInsnNode)var4.get(var27 + 5), 25, var29)
            && normalizer((AbstractInsnNode)var4.get(var27 + 6))
            && ((AbstractInsnNode)var4.get(var27 + 7)).getOpcode() == 87,
         "dead normalization"
      );
      CollisionGridPatch.need(count(var4, var1x -> var1x instanceof VarInsnNode var2x && var2x.var == var29) == 2L, "dead vector has no other uses");
      if (var2) {
         int var32 = slot((AbstractInsnNode)var4.get(var27 - 8), 58);
         int var36 = slot((AbstractInsnNode)var4.get(var27 - 7), 58);
         CollisionGridPatch.need(
            v((AbstractInsnNode)var4.get(var27 - 6), 25, var36)
               && jumps((AbstractInsnNode)var4.get(var27 - 5), 198, (AbstractInsnNode)var4.get(var27 - 2))
               && v((AbstractInsnNode)var4.get(var27 - 4), 25, var32)
               && jumps((AbstractInsnNode)var4.get(var27 - 3), 199, (AbstractInsnNode)var4.get(var27 + 8))
               && v((AbstractInsnNode)var4.get(var27 - 2), 25, var36)
               && v((AbstractInsnNode)var4.get(var27 - 1), 25, var32)
               && f((AbstractInsnNode)var4.get(var27 + 8), 178, "com/fs/starfarer/prototype/Utils", null, "F")
               && ((AbstractInsnNode)var4.get(var27 + 9)).getOpcode() == 87,
            "dead vector null guard and link initialization"
         );
      } else {
         CollisionGridPatch.need(
            v((AbstractInsnNode)var4.get(var27 - 2), 25, 1)
               && CollisionGridPatch.call(
                  (AbstractInsnNode)var4.get(var27 - 1), 182, "com/fs/starfarer/combat/entities/Ship", "getLocation", "()Lorg/lwjgl/util/vector/Vector2f;"
               )
               && CollisionGridPatch.call(
                  (AbstractInsnNode)var4.get(var27 - 3), 182, "com/fs/starfarer/combat/entities/Ship", "getLocation", "()Lorg/lwjgl/util/vector/Vector2f;"
               ),
            "dead vector inputs"
         );

         for (AbstractInsnNode var37 : var4) {
            if (var37 instanceof JumpInsnNode var40) {
               outside(var4, var27, var40.label);
            }

            if (var37 instanceof TableSwitchInsnNode var41) {
               outside(var4, var27, var41.dflt);

               for (LabelNode var18 : var41.labels) {
                  outside(var4, var27, var18);
               }
            }

            if (var37 instanceof LookupSwitchInsnNode var42) {
               outside(var4, var27, var42.dflt);

               for (LabelNode var44 : var42.labels) {
                  outside(var4, var27, var44);
               }
            }
         }

         for (TryCatchBlockNode var38 : var3.tryCatchBlocks) {
            outside(var4, var27, var38.handler);
         }
      }

      return new AiThreatEvalFastloopPatch.Sites(var3, var20, var21, (AbstractInsnNode)var4.get(var27), (AbstractInsnNode)var4.get(var27 + 7));
   }

   private static boolean normalizer(AbstractInsnNode var0) {
      return var0 instanceof MethodInsnNode var1
         && var1.getOpcode() == 184
         && !var1.itf
         && var1.owner.equals("com/fs/starfarer/prototype/Utils")
         && var1.desc.equals("(Lorg/lwjgl/util/vector/Vector2f;)Lorg/lwjgl/util/vector/Vector2f;");
   }

   @Override
   public MatchPlan inspectDependencies(ClassLoader var1, ClassNode var2, MatchPlan var3) {
      try {
         CollisionGridPatch.need(var1 != null, "missing loader for threat helper resources");
         AiThreatEvalFastloopPatch.Sites var4 = this.sites(var2, false);
         List var5 = CollisionGridPatch.ops(var4.method);
         MethodInsnNode var6 = (MethodInsnNode)var5.get(var5.indexOf(var4.vectorEnd) - 1);
         ClassNode var7 = dependency(var1, "com/fs/starfarer/prototype/Utils");
         CollisionGridPatch.need((CollisionGridPatch.method(var7, var6.name, var6.desc).access & 9) == 9, "normalization callable static helper");
         List var8 = shape(var7, var6.name, var6.desc, 25, 182, 18, 149, 158, 25, 182, 192, 176, 25, 176);
         CollisionGridPatch.need(
            v((AbstractInsnNode)var8.get(0), 25, 0)
               && v((AbstractInsnNode)var8.get(5), 25, 0)
               && v((AbstractInsnNode)var8.get(9), 25, 0)
               && jumps((AbstractInsnNode)var8.get(4), 158, (AbstractInsnNode)var8.get(9))
               && var8.get(2) instanceof LdcInsnNode var9
               && Objects.equals(var9.cst, Float.MIN_VALUE)
               && CollisionGridPatch.call((AbstractInsnNode)var8.get(1), 182, "org/lwjgl/util/vector/Vector2f", "lengthSquared", "()F")
               && CollisionGridPatch.call((AbstractInsnNode)var8.get(6), 182, "org/lwjgl/util/vector/Vector2f", "normalise", "()Lorg/lwjgl/util/vector/Vector;")
               && CollisionGridPatch.type((AbstractInsnNode)var8.get(7), 192, "org/lwjgl/util/vector/Vector2f"),
            "audited normalization operands"
         );
         checkVectorHelpers(var1);
         Optional var12 = var7.fields.stream().filter(var0 -> var0.desc.equals("F") && var0.name.indexOf(46) < 0 && (var0.access & 73) == 9).findFirst();
         CollisionGridPatch.need(var12.isPresent(), "normalization class initialization anchor");
         return new MatchPlan(true, ((FieldNode)var12.get()).name, "F", "Threat helper structures verified");
      } catch (Exception var11) {
         return MatchPlan.miss(this.id + ": " + var11.getMessage());
      }
   }

   static ClassNode dependency(ClassLoader var0, String var1) throws Exception {
      ClassNode var4;
      try (InputStream var2 = var0.getResourceAsStream(var1 + ".class")) {
         CollisionGridPatch.need(var2 != null, "dependency missing: " + var1);
         ClassNode var3 = BytecodeChecks.read(var2.readAllBytes());
         CollisionGridPatch.need(var3.name.equals(var1), "dependency name: " + var1);
         var4 = var3;
      }

      return var4;
   }

   static List<AbstractInsnNode> shape(ClassNode var0, String var1, String var2, int... var3) {
      MethodNode var4 = CollisionGridPatch.method(var0, var1, var2);
      List<AbstractInsnNode> var5 = CollisionGridPatch.ops(var4);
      CollisionGridPatch.need((var4.access & 1312) == 0 && var4.tryCatchBlocks.isEmpty(), "pure helper flags/handlers: " + var0.name + "." + var1);
      CollisionGridPatch.need(
         Arrays.equals(var5.stream().mapToInt(AbstractInsnNode::getOpcode).toArray(), var3), "pure helper opcode drift: " + var0.name + "." + var1
      );
      return var5;
   }

   static void checkVectorHelpers(ClassLoader var0) throws Exception {
      String var1 = "org/lwjgl/util/vector/Vector";
      String var2 = "L" + var1 + ";";
      ClassNode var3 = dependency(var0, "org/lwjgl/util/vector/Vector2f");
      ClassNode var4 = dependency(var0, var1);
      CollisionGridPatch.need(var3.superName.equals(var1) && var4.superName.equals("java/lang/Object"), "vector hierarchy");
      CollisionGridPatch.need(
         (
               CollisionGridPatch.method(
                        var3,
                        "sub",
                        "(Lorg/lwjgl/util/vector/Vector2f;Lorg/lwjgl/util/vector/Vector2f;Lorg/lwjgl/util/vector/Vector2f;)Lorg/lwjgl/util/vector/Vector2f;"
                     )
                     .access
                  & 9
            )
            == 9,
         "vector subtraction callable static helper"
      );
      CollisionGridPatch.need(
         var3.methods.stream().noneMatch(var0x -> var0x.name.equals("finalize") && var0x.desc.equals("()V"))
            && var4.methods.stream().noneMatch(var0x -> var0x.name.equals("finalize") && var0x.desc.equals("()V")),
         "vector finalization"
      );

      for (String var6 : List.of("x", "y")) {
         CollisionGridPatch.need(
            var3.fields.stream().filter(var1x -> var1x.name.equals(var6) && var1x.desc.equals("F") && (var1x.access & 73) == 1).count() == 1L,
            "plain vector coordinates"
         );
      }

      List var16 = shape(var3, "<init>", "()V", 25, 183, 177);
      List var17 = shape(var4, "<init>", "()V", 25, 183, 177);
      CollisionGridPatch.need(
         v((AbstractInsnNode)var16.get(0), 25, 0)
            && CollisionGridPatch.call((AbstractInsnNode)var16.get(1), 183, var1, "<init>", "()V")
            && v((AbstractInsnNode)var17.get(0), 25, 0)
            && CollisionGridPatch.call((AbstractInsnNode)var17.get(1), 183, "java/lang/Object", "<init>", "()V"),
         "vector construction"
      );
      CollisionGridPatch.need(
         var3.methods.stream().noneMatch(var0x -> var0x.name.equals("<clinit>")) && var4.methods.stream().noneMatch(var0x -> var0x.name.equals("<clinit>")),
         "vector initialization"
      );
      List var7 = shape(
         var3,
         "sub",
         "(Lorg/lwjgl/util/vector/Vector2f;Lorg/lwjgl/util/vector/Vector2f;Lorg/lwjgl/util/vector/Vector2f;)Lorg/lwjgl/util/vector/Vector2f;",
         25,
         199,
         187,
         89,
         25,
         180,
         25,
         180,
         102,
         25,
         180,
         25,
         180,
         102,
         183,
         176,
         25,
         25,
         180,
         25,
         180,
         102,
         25,
         180,
         25,
         180,
         102,
         182,
         25,
         176
      );
      CollisionGridPatch.need(
         v((AbstractInsnNode)var7.get(0), 25, 2)
            && jumps((AbstractInsnNode)var7.get(1), 199, (AbstractInsnNode)var7.get(16))
            && v((AbstractInsnNode)var7.get(16), 25, 2)
            && v((AbstractInsnNode)var7.get(28), 25, 2)
            && CollisionGridPatch.call((AbstractInsnNode)var7.get(27), 182, "org/lwjgl/util/vector/Vector2f", "set", "(FF)V"),
         "vector subtraction nonnull destination"
      );

      for (int var8 = 0; var8 < 4; var8++) {
         int var9 = 17 + var8 * 2 + var8 / 2;
         CollisionGridPatch.need(
            v((AbstractInsnNode)var7.get(var9), 25, var8 % 2)
               && f((AbstractInsnNode)var7.get(var9 + 1), 180, "org/lwjgl/util/vector/Vector2f", var8 < 2 ? "x" : "y", "F"),
            "vector subtraction input"
         );
      }

      List var18 = shape(var3, "set", "(FF)V", 25, 23, 181, 25, 23, 181, 177);
      CollisionGridPatch.need(
         v((AbstractInsnNode)var18.get(0), 25, 0)
            && v((AbstractInsnNode)var18.get(1), 23, 1)
            && f((AbstractInsnNode)var18.get(2), 181, "org/lwjgl/util/vector/Vector2f", "x", "F")
            && v((AbstractInsnNode)var18.get(3), 25, 0)
            && v((AbstractInsnNode)var18.get(4), 23, 2)
            && f((AbstractInsnNode)var18.get(5), 181, "org/lwjgl/util/vector/Vector2f", "y", "F"),
         "vector destination stores"
      );
      List var19 = shape(var3, "lengthSquared", "()F", 25, 180, 25, 180, 106, 25, 180, 25, 180, 106, 98, 174);

      for (int var10 = 0; var10 < 4; var10++) {
         int var11 = var10 * 2 + var10 / 2;
         CollisionGridPatch.need(
            v((AbstractInsnNode)var19.get(var11), 25, 0)
               && f((AbstractInsnNode)var19.get(var11 + 1), 180, "org/lwjgl/util/vector/Vector2f", var10 < 2 ? "x" : "y", "F"),
            "vector squared length fields"
         );
      }

      List var20 = shape(var4, "length", "()F", 25, 182, 141, 184, 144, 174);
      CollisionGridPatch.need(
         v((AbstractInsnNode)var20.get(0), 25, 0)
            && CollisionGridPatch.call((AbstractInsnNode)var20.get(1), 182, var1, "lengthSquared", "()F")
            && CollisionGridPatch.call((AbstractInsnNode)var20.get(3), 184, "java/lang/Math", "sqrt", "(D)D"),
         "vector length sqrt"
      );
      CollisionGridPatch.need(
         var3.methods
            .stream()
            .noneMatch(var1x -> (var1x.name.equals("length") || var1x.name.equals("normalise")) && (var1x.desc.equals("()F") || var1x.desc.equals("()" + var2))),
         "vector length/helper dispatch"
      );
      List var21 = shape(var4, "normalise", "()" + var2, 25, 182, 56, 23, 11, 149, 153, 12, 23, 110, 56, 25, 23, 182, 176, 187, 89, 18, 183, 191);
      CollisionGridPatch.need(
         v((AbstractInsnNode)var21.get(0), 25, 0)
            && CollisionGridPatch.call((AbstractInsnNode)var21.get(1), 182, var1, "length", "()F")
            && v((AbstractInsnNode)var21.get(2), 56, 1)
            && v((AbstractInsnNode)var21.get(3), 23, 1)
            && jumps((AbstractInsnNode)var21.get(6), 153, (AbstractInsnNode)var21.get(15))
            && v((AbstractInsnNode)var21.get(8), 23, 1)
            && v((AbstractInsnNode)var21.get(10), 56, 2)
            && v((AbstractInsnNode)var21.get(11), 25, 0)
            && v((AbstractInsnNode)var21.get(12), 23, 2)
            && CollisionGridPatch.call((AbstractInsnNode)var21.get(13), 182, var1, "scale", "(F)" + var2),
         "vector divide and scale"
      );
      List var12 = shape(var3, "scale", "(F)" + var2, 25, 89, 180, 23, 106, 181, 25, 89, 180, 23, 106, 181, 25, 176);

      for (int var13 = 0; var13 < 2; var13++) {
         int var14 = var13 * 6;
         String var15 = var13 == 0 ? "x" : "y";
         CollisionGridPatch.need(
            v((AbstractInsnNode)var12.get(var14), 25, 0)
               && f((AbstractInsnNode)var12.get(var14 + 2), 180, "org/lwjgl/util/vector/Vector2f", var15, "F")
               && v((AbstractInsnNode)var12.get(var14 + 3), 23, 1)
               && f((AbstractInsnNode)var12.get(var14 + 5), 181, "org/lwjgl/util/vector/Vector2f", var15, "F"),
            "vector scales fresh destination"
         );
      }

      CollisionGridPatch.need(v((AbstractInsnNode)var12.get(12), 25, 0), "vector scale returns destination");
   }

   private static void after(List<AbstractInsnNode> var0, int var1, LabelNode var2) {
      CollisionGridPatch.need(var0.indexOf(real(var2)) > var1, "branch into owner cache initialization");
   }

   private static void outside(List<AbstractInsnNode> var0, int var1, LabelNode var2) {
      int var3 = var0.indexOf(real(var2));
      CollisionGridPatch.need(var3 < var1 || var3 > var1 + 7, "branch into dead vector expression");
   }

   @Override
   void check(ClassNode var1, boolean var2) {
      this.sites(var1, var2);
   }

   @Override
   public void apply(ClassNode var1, MatchPlan var2) {
      AiThreatEvalFastloopPatch.Sites var3 = this.sites(var1, false);
      int var4 = var3.method.maxLocals++;
      InsnList var5 = var3.method.instructions;

      for (int var6 = 1; var6 < var3.reads.size(); var6++) {
         FieldInsnNode var7 = var3.reads.get(var6);
         AbstractInsnNode var8 = var7.getPrevious();

         while (var8.getOpcode() < 0) {
            var8 = var8.getPrevious();
         }

         var5.set(var8, ld(var4));
         var5.remove(var7);
      }

      var5.insert(var3.reads.get(0), seq(new AbstractInsnNode[]{new InsnNode(89), new VarInsnNode(58, var4)}));
      RandomAccessLoop.inspect(var3.method, var3.iterator, weapon()).apply();
      int var10 = var3.method.maxLocals++;
      int var11 = var3.method.maxLocals++;
      LabelNode var12 = new LabelNode();
      LabelNode var9 = new LabelNode();
      var5.insertBefore(
         var3.vectorStart,
         seq(
            new AbstractInsnNode[]{
               new VarInsnNode(58, var11),
               new VarInsnNode(58, var10),
               ld(var10),
               new JumpInsnNode(198, var12),
               ld(var11),
               new JumpInsnNode(199, var9),
               var12,
               ld(var10),
               ld(var11)
            }
         )
      );
      var5.insert(var3.vectorEnd, seq(new AbstractInsnNode[]{var9, fld(178, "com/fs/starfarer/prototype/Utils", var2.method(), var2.desc()), new InsnNode(87)}));
   }

   record Sites(MethodNode method, AbstractInsnNode iterator, List<FieldInsnNode> reads, AbstractInsnNode vectorStart, AbstractInsnNode vectorEnd) {
   }
}
