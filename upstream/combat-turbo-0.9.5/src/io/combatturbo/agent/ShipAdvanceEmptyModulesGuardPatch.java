package io.combatturbo.agent;

import io.combatturbo.shaded.org.objectweb.asm.tree.AbstractInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.ClassNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.FieldInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.InsnList;
import io.combatturbo.shaded.org.objectweb.asm.tree.JumpInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.LabelNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.VarInsnNode;
import java.util.HashSet;
import java.util.List;

public final class ShipAdvanceEmptyModulesGuardPatch extends ShipEpochPatch {
   static final String TARGET = "com/fs/starfarer/combat/entities/Ship";
   static final String WG = "com/fs/starfarer/combat/systems/WeaponGroup";
   static final String SET = "java/util/Set";
   static final String HS = "java/util/HashSet";
   static final String LIST = "java/util/List";
   static final String D = "Ljava/util/List;";
   static final String COLL = "(Ljava/util/Collection;)Z";

   public ShipAdvanceEmptyModulesGuardPatch() {
      super("ship-advance-empty-modules-guard", "Skip or reuse the temporary weapon set", "io$ct$weaponSet");
   }

   @Override
   void check(ClassNode var1, boolean var2) {
      if (var2) {
         this.checkPatched(var1, 2);
      } else {
         this.sites(var1, false);
      }
   }

   ShipAdvanceEmptyModulesGuardPatch.Sites sites(ClassNode var1, boolean var2) {
      MethodNode var3 = CollisionGridPatch.method(var1, "advance", "(F)V");
      CollisionGridPatch.need((var3.access & 1288) == 0, "advance flags");
      List var4 = CollisionGridPatch.ops(var3);
      int var5 = CollisionGridPatch.one(
         var4, var0 -> CollisionGridPatch.call(var0, 185, "java/util/Set", "addAll", "(Ljava/util/Collection;)Z"), "weapon union"
      );
      CollisionGridPatch.need(
         CollisionGridPatch.call((AbstractInsnNode)var4.get(var5 - 1), 182, "com/fs/starfarer/combat/systems/WeaponGroup", "getWeapons", "()Ljava/util/List;")
            && ((AbstractInsnNode)var4.get(var5 + 1)).getOpcode() == 87,
         "weapon group accumulation"
      );
      int var6 = slot((AbstractInsnNode)var4.get(var5 - 3), 25);
      CollisionGridPatch.need(var6 > 1 && slot((AbstractInsnNode)var4.get(var5 - 2), 25) != var6, "separate group and set slots");
      int var7 = -1;

      for (int var8 = 0; var8 < var5; var8++) {
         if (CollisionGridPatch.type((AbstractInsnNode)var4.get(var8), 187, "java/util/HashSet")
            && ((AbstractInsnNode)var4.get(var8 + 1)).getOpcode() == 89
            && CollisionGridPatch.call((AbstractInsnNode)var4.get(var8 + 2), 183, "java/util/HashSet", "<init>", "()V")
            && v((AbstractInsnNode)var4.get(var8 + 3), 58, var6)) {
            CollisionGridPatch.need(var7 < 0, "ambiguous set initialization");
            var7 = var8;
         }
      }

      CollisionGridPatch.need(var7 >= 0, "matching set initialization");
      int var16 = -1;

      for (int var9 = var5 + 2; var9 < var4.size(); var9++) {
         if (CollisionGridPatch.call((AbstractInsnNode)var4.get(var9), 185, "java/util/Set", "contains", "(Ljava/lang/Object;)Z")
            && v((AbstractInsnNode)var4.get(var9 - 2), 25, var6)
            && ((AbstractInsnNode)var4.get(var9 - 1)).getOpcode() == 25) {
            CollisionGridPatch.need(var16 < 0, "ambiguous set use");
            var16 = var9;
         }
      }

      CollisionGridPatch.need(
         var16 >= 0 && (((AbstractInsnNode)var4.get(var16 + 1)).getOpcode() == 153 || ((AbstractInsnNode)var4.get(var16 + 1)).getOpcode() == 154),
         "contains branch"
      );
      int var17 = -1;

      for (int var10 = var5 + 2; var10 < var16; var10++) {
         if (v((AbstractInsnNode)var4.get(var10), 25, 0)
            && f((AbstractInsnNode)var4.get(var10 + 1), 180, "com/fs/starfarer/combat/entities/Ship", null, "Ljava/util/List;")
            && CollisionGridPatch.call((AbstractInsnNode)var4.get(var10 + 2), 185, "java/util/List", "iterator", "()Ljava/util/Iterator;")) {
            CollisionGridPatch.need(var17 < 0, "ambiguous module iterator");
            var17 = var10;
         }
      }

      CollisionGridPatch.need(var17 >= 0, "missing module iterator");
      String var18 = ((FieldInsnNode)var4.get(var17 + 1)).name;
      CollisionGridPatch.need(
         var1.fields.stream().filter(var1x -> var1x.name.equals(var18) && var1x.desc.equals("Ljava/util/List;") && (var1x.access & 8) == 0).count() == 1L,
         "module list field"
      );
      int var11 = slot((AbstractInsnNode)var4.get(var17 + 3), 58);
      int var12 = -1;

      for (int var14 = var17 + 4; var14 < var4.size(); var14++) {
         if (v((AbstractInsnNode)var4.get(var14), 25, var11)
            && CollisionGridPatch.call((AbstractInsnNode)var4.get(var14 + 1), 185, "java/util/Iterator", "hasNext", "()Z")
            && var4.get(var14 + 2) instanceof JumpInsnNode var13) {
            int var23 = var4.indexOf(real(var13.label));
            if (var14 > var16 && var13.getOpcode() == 154 && var23 > var17 + 3 && var23 < var16) {
               var12 = var14 + 2;
            }

            if (var14 < var16 && var13.getOpcode() == 153 && var23 > var16) {
               var12 = var23 - 1;
            }
            break;
         }
      }

      CollisionGridPatch.need(var12 > var16, "module loop bounds");

      for (int var21 = var7 + 4; var21 <= var12; var21++) {
         if (var4.get(var21) instanceof VarInsnNode var19 && var19.var == var6) {
            CollisionGridPatch.need(var21 == var5 - 3 || var21 == var16 - 2 || var2 && (var21 == var5 - 5 || var21 == var16 - 4), "other set slot use");
         }
      }

      HashSet var20 = new HashSet();

      for (int var22 = var17 + 4; var22 <= var12; var22++) {
         if (jumps((AbstractInsnNode)var4.get(var22), 153, (AbstractInsnNode)var4.get(var12 + 1))
            && v((AbstractInsnNode)var4.get(var22 - 2), 25, var11)
            && CollisionGridPatch.call((AbstractInsnNode)var4.get(var22 - 1), 185, "java/util/Iterator", "hasNext", "()Z")) {
            var20.add((AbstractInsnNode)var4.get(var22));
         }
      }

      this.region(var1, var3, var4, var7 + 4, var12, var20);
      noReadAfter(var3, (AbstractInsnNode)var4.get(var7 + 3), (AbstractInsnNode)var4.get(var12), var6);
      return new ShipAdvanceEmptyModulesGuardPatch.Sites(var3, var4, var7, var5, var16, var12, var6, var18);
   }

   @Override
   public void apply(ClassNode var1, MatchPlan var2) {
      ShipAdvanceEmptyModulesGuardPatch.Sites var3 = this.sites(var1, false);
      List var4 = var3.a();
      InsnList var5 = var3.m().instructions;
      LabelNode var6 = new LabelNode();
      int var7 = var3.slot();
      this.replaceAllocation(var1, var3.m(), var4, var3.alloc(), var7, var3.field(), null, var6);
      LabelNode var8 = new LabelNode();
      var5.insert((AbstractInsnNode)var4.get(var3.add() + 1), var8);
      var5.insertBefore((AbstractInsnNode)var4.get(var3.add() - 3), seq(new AbstractInsnNode[]{ld(var7), new JumpInsnNode(198, var8)}));
      JumpInsnNode var9 = (JumpInsnNode)var4.get(var3.test() + 1);
      LabelNode var10 = var9.label;
      if (var9.getOpcode() == 154) {
         var10 = new LabelNode();
         var5.insert(var9, var10);
      }

      var5.insertBefore((AbstractInsnNode)var4.get(var3.test() - 2), seq(new AbstractInsnNode[]{ld(var7), new JumpInsnNode(198, var10)}));
      cleanup(var3.m(), (AbstractInsnNode)var4.get(var3.end()), var6, var7, List.of());

      for (int var11 = var3.test() - 1; var11 > var3.add(); var11--) {
         if (jumps((AbstractInsnNode)var4.get(var11), 153, (AbstractInsnNode)var4.get(var3.end() + 1))
            && CollisionGridPatch.call((AbstractInsnNode)var4.get(var11 - 1), 185, "java/util/Iterator", "hasNext", "()Z")) {
            ((JumpInsnNode)var4.get(var11)).label = var3.m().tryCatchBlocks.get(0).end;
         }
      }
   }

   record Sites(MethodNode m, List<AbstractInsnNode> a, int alloc, int add, int test, int end, int slot, String field) {
   }
}
