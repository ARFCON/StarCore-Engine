package io.combatturbo.agent;

import io.combatturbo.shaded.org.objectweb.asm.tree.AbstractInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.ClassNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.FieldInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.InsnList;
import io.combatturbo.shaded.org.objectweb.asm.tree.InsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.IntInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.JumpInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.LabelNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.LdcInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.LookupSwitchInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.TableSwitchInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.TryCatchBlockNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.TypeInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.VarInsnNode;
import java.util.Arrays;
import java.util.List;

final class DamageColorCachePatch implements SystemBridgePatch {
   static final String BURST = "com/fs/starfarer/renderers/damage/OOoO";
   static final String SPARK = "com/fs/starfarer/renderers/damage/E";
   static final String SPARK_RC10 = "com/fs/starfarer/renderers/damage/class";
   static final String TRAIL = "com/fs/starfarer/combat/entities/ContrailEmitter";
   static final String COLOR = "java/awt/Color";
   static final String CACHE = "io/combatturbo/agent/DamageColorCache";
   static final String FACTORY = "(IIII)Ljava/awt/Color;";

   @Override
   public String id() {
      return "damage-color-cache";
   }

   @Override
   public String description() {
      return "Cache exact damage and contrail colors";
   }

   @Override
   public boolean defaultEnabled() {
      return true;
   }

   @Override
   public boolean targetCandidateFilter(String var1) {
      return "com/fs/starfarer/renderers/damage/OOoO".equals(var1)
         || "com/fs/starfarer/combat/entities/ContrailEmitter".equals(var1)
         || (VersionProfile.current().isRc10() ? "com/fs/starfarer/renderers/damage/class" : "com/fs/starfarer/renderers/damage/E").equals(var1);
   }

   static List<AbstractInsnNode> code(MethodNode var0) {
      return Arrays.stream(var0.instructions.toArray()).filter(var0x -> var0x.getOpcode() >= 0).toList();
   }

   private static AbstractInsnNode destination(LabelNode var0) {
      Object var1 = var0;

      while (var1 != null && ((AbstractInsnNode)var1).getOpcode() < 0) {
         var1 = ((AbstractInsnNode)var1).getNext();
      }

      return (AbstractInsnNode)var1;
   }

   static DamageColorCachePatch.Site locate(ClassNode var0, boolean var1) {
      boolean var2 = "com/fs/starfarer/combat/entities/ContrailEmitter".equals(var0.name);
      boolean var3 = "com/fs/starfarer/renderers/damage/E".equals(var0.name) || "com/fs/starfarer/renderers/damage/class".equals(var0.name);
      if (!var2 && !var3 && !"com/fs/starfarer/renderers/damage/OOoO".equals(var0.name)) {
         return null;
      } else {
         DamageColorCachePatch.Site var4 = null;

         for (MethodNode var6 : var0.methods) {
            if ((var6.access & 8) == 0
               && (var2 ? "emit".equals(var6.name) && "(F)V".equals(var6.desc) : "(F)Ljava/awt/Color;".equals(var6.desc) && (var6.access & 2) != 0)) {
               List<AbstractInsnNode> var7 = code(var6);
               int var8 = 0;

               for (AbstractInsnNode var10 : var7) {
                  if (var10 instanceof MethodInsnNode var11
                     && (
                        "java/awt/Color".equals(var11.owner) && "<init>".equals(var11.name) && "(IIII)V".equals(var11.desc)
                           || "io/combatturbo/agent/DamageColorCache".equals(var11.owner) && "(IIII)Ljava/awt/Color;".equals(var11.desc)
                     )) {
                     var8++;
                  }
               }

               if (var8 == 1) {
                  for (int var16 = 0; var16 < (var2 ? var7.size() : Math.min(1, var7.size())); var16++) {
                     DamageColorCachePatch.Scan var17 = new DamageColorCachePatch.Scan(var7, var16);
                     int var18 = var2 ? 7 : 1;
                     boolean var12 = "com/fs/starfarer/renderers/damage/OOoO".equals(var0.name) && VersionProfile.current().isRc10();
                     if (var12) {
                        var17.variable(23, var18);
                        var17.op(11);
                        var17.op(150);
                        var17.jump(156, 3);
                        var17.op(11);
                        var17.variable(56, var18);
                     }

                     var17.variable(23, var18);
                     if (var2) {
                        var17.op(12);
                     } else {
                        var17.constant(255.0F);
                     }

                     var17.op(149);
                     var17.jump(158, 3);
                     if (var2) {
                        var17.op(12);
                     } else {
                        var17.constant(255.0F);
                     }

                     var17.variable(56, var18);
                     if (var3) {
                        var17.variable(23, var18);
                        var17.op(11);
                        var17.op(150);
                        var17.jump(156, 3);
                        var17.op(11);
                        var17.variable(56, var18);
                     }

                     int var13 = var17.at;
                     if (!var1) {
                        var17.newColor();
                     }

                     if (!var2) {
                        var17.red();
                        var17.variable(23, var18);
                        var17.constant(0.65F);
                        var17.op(106);
                        var17.op(139);
                        var17.variable(23, var18);
                        var17.constant(0.25F);
                        var17.op(106);
                        var17.op(139);
                        var17.variable(23, var18);
                        var17.op(139);
                     } else {
                        for (String var15 : List.of("getRed", "getGreen", "getBlue", "getAlpha")) {
                           var17.variable(25, 0);
                           var17.field(var0.name);
                           var17.call(182, "java/awt/Color", var15, "()I");
                        }

                        var17.op(134);
                        var17.variable(23, var18);
                        var17.op(106);
                        var17.op(139);
                     }

                     int var19 = var17.at;
                     if (var1) {
                        var17.call(184, "io/combatturbo/agent/DamageColorCache", var2 ? "cachedRgba" : "cachedColor", "(IIII)Ljava/awt/Color;");
                     } else {
                        var17.call(183, "java/awt/Color", "<init>", "(IIII)V");
                     }

                     var17.variable(58, var2 ? 8 : 2);
                     if (!var2) {
                        var17.variable(25, 2);
                        var17.op(176);
                        var17.expect(var17.at == var7.size());
                     }

                     if (var17.good
                        && noInteriorEntry(
                           var6,
                           var7.subList(var16 + 1, var17.at),
                           (AbstractInsnNode)var7.get(var16 + (var12 ? 9 : 3)),
                           var12 ? (AbstractInsnNode)var7.get(var16 + 3) : (var3 ? (AbstractInsnNode)var7.get(var16 + 9) : null)
                        )) {
                        if (var4 != null) {
                           return null;
                        }

                        var4 = new DamageColorCachePatch.Site(var6, var7, var16, var13, var19, var17.at);
                     }
                  }
               }
            }
         }

         return var4;
      }
   }

   private static boolean noInteriorEntry(MethodNode var0, List<AbstractInsnNode> var1, AbstractInsnNode var2, AbstractInsnNode var3) {
      for (AbstractInsnNode var5 : var0.instructions) {
         if (var5 instanceof JumpInsnNode var6) {
            AbstractInsnNode var9 = destination(var6.label);
            if (var1.contains(var9) && var5 != var2 && var5 != var3) {
               return false;
            }
         } else if (var5 instanceof TableSwitchInsnNode var7) {
            if (var1.contains(destination(var7.dflt)) || var7.labels.stream().anyMatch(var1x -> var1.contains(destination(var1x)))) {
               return false;
            }
         } else if (var5 instanceof LookupSwitchInsnNode var8
            && (var1.contains(destination(var8.dflt)) || var8.labels.stream().anyMatch(var1x -> var1.contains(destination(var1x))))) {
            return false;
         }
      }

      for (TryCatchBlockNode var11 : var0.tryCatchBlocks) {
         if (var1.contains(destination(var11.start)) || var1.contains(destination(var11.end)) || var1.contains(destination(var11.handler))) {
            return false;
         }
      }

      return true;
   }

   @Override
   public MatchPlan inspect(ClassNode var1) {
      DamageColorCachePatch.Site var2 = locate(var1, false);
      return var2 == null ? MatchPlan.miss("damage-color constructor/clamp contract drift") : MatchPlan.hit(var2.method.name, var2.method.desc);
   }

   @Override
   public void apply(ClassNode var1, MatchPlan var2) {
      DamageColorCachePatch.Site var3 = locate(var1, false);
      if (var3 != null && var3.method.name.equals(var2.method()) && var3.method.desc.equals(var2.desc())) {
         InsnList var4 = var3.method.instructions;
         var4.remove(var3.instructions.get(var3.allocation));
         var4.remove(var3.instructions.get(var3.allocation + 1));
         var4.set(
            var3.instructions.get(var3.constructor),
            new MethodInsnNode(
               184,
               "io/combatturbo/agent/DamageColorCache",
               "com/fs/starfarer/combat/entities/ContrailEmitter".equals(var1.name) ? "cachedRgba" : "cachedColor",
               "(IIII)Ljava/awt/Color;",
               false
            )
         );
      } else {
         throw new IllegalStateException("lost damage-color site");
      }
   }

   @Override
   public boolean postVerify(ClassNode var1) {
      return locate(var1, true) != null;
   }

   private static final class Scan {
      final List<AbstractInsnNode> code;
      int at;
      boolean good = true;

      Scan(List<AbstractInsnNode> var1, int var2) {
         this.code = var1;
         this.at = var2;
      }

      AbstractInsnNode take() {
         return this.at < this.code.size() ? this.code.get(this.at++) : null;
      }

      void expect(boolean var1) {
         this.good &= var1;
      }

      void op(int var1) {
         AbstractInsnNode var2 = this.take();
         this.expect(var2 instanceof InsnNode && var2.getOpcode() == var1);
      }

      void variable(int var1, int var2) {
         this.expect(this.take() instanceof VarInsnNode var3 && var3.getOpcode() == var1 && var3.var == var2);
      }

      void constant(float var1) {
         this.expect(this.take() instanceof LdcInsnNode var2 && Float.valueOf(var1).equals(var2.cst));
      }

      void red() {
         this.expect(this.take() instanceof IntInsnNode var1 && var1.getOpcode() == 17 && var1.operand == 255);
      }

      void jump(int var1, int var2) {
         int var3 = this.at + var2;
         this.expect(
            this.take() instanceof JumpInsnNode var4
               && var4.getOpcode() == var1
               && var3 < this.code.size()
               && DamageColorCachePatch.destination(var4.label) == this.code.get(var3)
         );
      }

      void newColor() {
         this.expect(this.take() instanceof TypeInsnNode var1 && var1.getOpcode() == 187 && "java/awt/Color".equals(var1.desc));
         this.op(89);
      }

      void field(String var1) {
         this.expect(
            this.take() instanceof FieldInsnNode var2
               && var2.getOpcode() == 180
               && var1.equals(var2.owner)
               && "color".equals(var2.name)
               && "Ljava/awt/Color;".equals(var2.desc)
         );
      }

      void call(int var1, String var2, String var3, String var4) {
         this.expect(
            this.take() instanceof MethodInsnNode var5
               && var5.getOpcode() == var1
               && var2.equals(var5.owner)
               && var3.equals(var5.name)
               && var4.equals(var5.desc)
               && !var5.itf
         );
      }
   }

   record Site(MethodNode method, List<AbstractInsnNode> instructions, int start, int allocation, int constructor, int end) {
   }
}
