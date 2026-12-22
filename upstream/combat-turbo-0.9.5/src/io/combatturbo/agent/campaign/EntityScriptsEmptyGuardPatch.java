package io.combatturbo.agent.campaign;

import io.combatturbo.agent.CombatPatch;
import io.combatturbo.agent.MatchPlan;
import io.combatturbo.agent.StructuralMatcher;
import io.combatturbo.shaded.org.objectweb.asm.Type;
import io.combatturbo.shaded.org.objectweb.asm.tree.AbstractInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.ClassNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.FieldInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.InsnList;
import io.combatturbo.shaded.org.objectweb.asm.tree.InsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.JumpInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.LabelNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.LdcInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.LookupSwitchInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.TableSwitchInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.TypeInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.VarInsnNode;
import java.util.Arrays;

public final class EntityScriptsEmptyGuardPatch implements CombatPatch {
   static final String TARGET = "com/fs/starfarer/campaign/BaseCampaignEntity";
   static final String LIST = "Ljava/util/List;";
   static final String ARRAY = "java/util/ArrayList";

   @Override
   public String id() {
      return "campaign-entity-scripts-empty-guard";
   }

   @Override
   public String description() {
      return "Skip empty vanilla entity-script snapshots";
   }

   @Override
   public boolean defaultEnabled() {
      return true;
   }

   @Override
   public boolean targetCandidateFilter(String var1) {
      return "com/fs/starfarer/campaign/BaseCampaignEntity".equals(var1);
   }

   @Override
   public MatchPlan inspectDependencies(ClassLoader var1, ClassNode var2, MatchPlan var3) {
      return var1 == ClassLoader.getSystemClassLoader() ? var3 : MatchPlan.miss("system loader required");
   }

   private static MethodNode method(ClassNode var0) {
      return var0.methods.stream().filter(var0x -> var0x.name.equals("runScripts") && var0x.desc.equals("(F)V")).findFirst().orElseThrow();
   }

   private static AbstractInsnNode[] shape(ClassNode var0) {
      MethodNode var1 = method(var0);
      AbstractInsnNode[] var2 = Arrays.stream(var1.instructions.toArray()).filter(var0x -> var0x.getOpcode() >= 0).toArray(AbstractInsnNode[]::new);
      if ("com/fs/starfarer/campaign/BaseCampaignEntity".equals(var0.name)
         && var1.access == 2
         && var1.tryCatchBlocks.isEmpty()
         && !var0.fields.stream().noneMatch(var0x -> var0x.name.equals("scripts") && var0x.desc.equals("Ljava/util/List;") && var0x.access == 2)
         && var2.length == 44
         && var2[0] instanceof TypeInsnNode var3
         && var3.getOpcode() == 187
         && var3.desc.equals("java/util/ArrayList")
         && var2[1].getOpcode() == 89
         && var2[2] instanceof VarInsnNode var4
         && var4.getOpcode() == 25
         && var4.var == 0
         && var2[3] instanceof FieldInsnNode var5
         && var5.getOpcode() == 180
         && var5.owner.equals("com/fs/starfarer/campaign/BaseCampaignEntity")
         && var5.name.equals("scripts")
         && var5.desc.equals("Ljava/util/List;")
         && MarketFastpathPatch.call(var2[4], 183, "java/util/ArrayList", "<init>", "(Ljava/util/Collection;)V")
         && var2[5] instanceof VarInsnNode var6
         && var6.getOpcode() == 58
         && var6.var == 2
         && var2[6] instanceof VarInsnNode var7
         && var7.getOpcode() == 25
         && var7.var == 2
         && MarketFastpathPatch.call(var2[7], 185, "java/util/List", "iterator", "()Ljava/util/Iterator;")
         && var2[8] instanceof VarInsnNode var8
         && var8.getOpcode() == 58
         && var8.var == 4
         && var2[var2.length - 1].getOpcode() == 177) {
         int var22 = 0;

         for (AbstractInsnNode var13 : var2) {
            if (MarketFastpathPatch.call(var13, 183, "java/util/ArrayList", "<init>", "(Ljava/util/Collection;)V")) {
               var22++;
            }

            if (var13 instanceof JumpInsnNode var14) {
               AbstractInsnNode var15 = MarketFastpathPatch.next(var14.label);

               for (int var16 = 0; var16 < 10; var16++) {
                  if (var15 == var2[var16]) {
                     throw new IllegalStateException("branch into snapshot prologue");
                  }
               }
            } else if (var13 instanceof LookupSwitchInsnNode || var13 instanceof TableSwitchInsnNode) {
               throw new IllegalStateException("unexpected script switch");
            }
         }

         if (var22 != 1) {
            throw new IllegalStateException("snapshot count");
         } else if (var2[9] instanceof JumpInsnNode var23
            && var23.getOpcode() == 167
            && MarketFastpathPatch.next(var23.label) == var2[var2.length - 4]
            && var2[var2.length - 4] instanceof VarInsnNode var24
            && var24.getOpcode() == 25
            && var24.var == 4
            && MarketFastpathPatch.call(var2[var2.length - 3], 185, "java/util/Iterator", "hasNext", "()Z")
            && var2[var2.length - 2] instanceof JumpInsnNode var25
            && var25.getOpcode() == 154
            && MarketFastpathPatch.next(var25.label) == var2[10]) {
            return var2;
         } else {
            throw new IllegalStateException("RC8 empty continuation changed");
         }
      } else {
         throw new IllegalStateException("RC8 snapshot shape changed");
      }
   }

   @Override
   public MatchPlan inspect(ClassNode var1) {
      try {
         shape(var1);
         return MatchPlan.hit(this.id(), "RC8 entity script snapshot");
      } catch (RuntimeException var3) {
         return MatchPlan.miss("unexpected entity script snapshot shape");
      }
   }

   @Override
   public void apply(ClassNode var1, MatchPlan var2) {
      AbstractInsnNode[] var3 = shape(var1);
      MethodNode var4 = method(var1);
      int var5 = var4.maxLocals++;
      InsnList var6 = new InsnList();
      LabelNode var7 = new LabelNode();
      var6.add(new VarInsnNode(25, 0));
      var6.add(var3[3].clone(null));
      var6.add(new VarInsnNode(58, var5));
      var6.add(new VarInsnNode(25, var5));
      var6.add(new JumpInsnNode(198, var7));
      var6.add(new VarInsnNode(25, var5));
      var6.add(new MethodInsnNode(182, "java/lang/Object", "getClass", "()Ljava/lang/Class;", false));
      var6.add(new LdcInsnNode(Type.getObjectType("java/util/ArrayList")));
      var6.add(new JumpInsnNode(166, var7));
      var6.add(new VarInsnNode(25, var5));
      var6.add(new TypeInsnNode(192, "java/util/ArrayList"));
      var6.add(new MethodInsnNode(182, "java/util/ArrayList", "isEmpty", "()Z", false));
      var6.add(new JumpInsnNode(153, var7));
      var6.add(new InsnNode(177));
      var6.add(var7);
      var4.instructions.insert(var6);
      var4.instructions.set(var3[2], new VarInsnNode(25, var5));
      var4.instructions.remove(var3[3]);
   }

   @Override
   public boolean postVerify(ClassNode var1) {
      return StructuralMatcher.calls(method(var1), 182, "java/util/ArrayList", "isEmpty", "()Z") == 1L
         && StructuralMatcher.calls(method(var1), 183, "java/util/ArrayList", "<init>", "(Ljava/util/Collection;)V") == 1L;
   }
}
