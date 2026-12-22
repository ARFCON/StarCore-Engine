package io.combatturbo.agent;

import io.combatturbo.shaded.org.objectweb.asm.tree.AbstractInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.IincInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.InsnList;
import io.combatturbo.shaded.org.objectweb.asm.tree.InsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.JumpInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.LabelNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.LookupSwitchInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.TableSwitchInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.TryCatchBlockNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.TypeInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.VarInsnNode;
import java.util.ArrayDeque;
import java.util.BitSet;
import java.util.List;

final class RandomAccessLoop {
   static final String LIST = "java/util/List";
   static final String ITER = "java/util/Iterator";
   static final String RA = "java/util/RandomAccess";
   final MethodNode method;
   final AbstractInsnNode iterator;
   final AbstractInsnNode entryGoto;
   final AbstractInsnNode nextLoad;
   final AbstractInsnNode cast;
   final AbstractInsnNode testLoad;
   final AbstractInsnNode testBranch;
   final int iteratorSlot;

   private RandomAccessLoop(
      MethodNode var1,
      AbstractInsnNode var2,
      AbstractInsnNode var3,
      AbstractInsnNode var4,
      AbstractInsnNode var5,
      AbstractInsnNode var6,
      AbstractInsnNode var7,
      int var8
   ) {
      this.method = var1;
      this.iterator = var2;
      this.entryGoto = var3;
      this.nextLoad = var4;
      this.cast = var5;
      this.testLoad = var6;
      this.testBranch = var7;
      this.iteratorSlot = var8;
   }

   static RandomAccessLoop inspect(MethodNode var0, AbstractInsnNode var1, String var2) {
      List<AbstractInsnNode> var3 = CollisionGridPatch.ops(var0);
      int var4 = var3.indexOf(var1);
      CollisionGridPatch.need(
         var4 >= 0 && var4 + 6 < var3.size() && CollisionGridPatch.call(var1, 185, "java/util/List", "iterator", "()Ljava/util/Iterator;"),
         "List.iterator anchor"
      );
      int var5 = ShapePatch.slot((AbstractInsnNode)var3.get(var4 + 1), 58);
      AbstractInsnNode var6 = (AbstractInsnNode)var3.get(var4 + 2);
      CollisionGridPatch.need(var6 instanceof JumpInsnNode && var6.getOpcode() == 167, "tail-checked iterator entry");
      int var7 = var3.indexOf(ShapePatch.real(((JumpInsnNode)var6).label));
      CollisionGridPatch.need(
         var7 > var4 + 6
            && var7 + 3 < var3.size()
            && ShapePatch.v((AbstractInsnNode)var3.get(var4 + 3), 25, var5)
            && CollisionGridPatch.call((AbstractInsnNode)var3.get(var4 + 4), 185, "java/util/Iterator", "next", "()Ljava/lang/Object;")
            && CollisionGridPatch.type((AbstractInsnNode)var3.get(var4 + 5), 192, var2)
            && ((AbstractInsnNode)var3.get(var4 + 6)).getOpcode() == 58
            && ShapePatch.v((AbstractInsnNode)var3.get(var7), 25, var5)
            && CollisionGridPatch.call((AbstractInsnNode)var3.get(var7 + 1), 185, "java/util/Iterator", "hasNext", "()Z")
            && ShapePatch.jumps((AbstractInsnNode)var3.get(var7 + 2), 154, (AbstractInsnNode)var3.get(var4 + 3)),
         "tail-checked iterator protocol"
      );

      for (int var9 = var4 + 2; var9 < var7 + 3; var9++) {
         CollisionGridPatch.need(var9 == var4 + 3 || var9 == var7 || !(var3.get(var9) instanceof VarInsnNode var8 && var8.var == var5), "iterator slot use");
      }

      for (AbstractInsnNode var17 : var3) {
         if (var17 instanceof JumpInsnNode var19) {
            checkTarget(var3, var4, var7, var19.label);
         } else if (var17 instanceof TableSwitchInsnNode var11) {
            checkTarget(var3, var4, var7, var11.dflt);

            for (LabelNode var21 : var11.labels) {
               checkTarget(var3, var4, var7, var21);
            }
         } else if (var17 instanceof LookupSwitchInsnNode var12) {
            checkTarget(var3, var4, var7, var12.dflt);

            for (LabelNode var14 : var12.labels) {
               checkTarget(var3, var4, var7, var14);
            }
         }
      }

      for (TryCatchBlockNode var18 : var0.tryCatchBlocks) {
         checkTarget(var3, var4, var7, var18.handler);
      }

      checkLiveUses(var0, var3, var4, var7, var5);
      return new RandomAccessLoop(
         var0,
         var1,
         var6,
         (AbstractInsnNode)var3.get(var4 + 3),
         (AbstractInsnNode)var3.get(var4 + 5),
         (AbstractInsnNode)var3.get(var7),
         (AbstractInsnNode)var3.get(var7 + 2),
         var5
      );
   }

   private static void checkLiveUses(MethodNode var0, List<AbstractInsnNode> var1, int var2, int var3, int var4) {
      ArrayDeque var5 = new ArrayDeque();
      BitSet var6 = new BitSet(var1.size());
      var5.add(var2 + 2);

      while (true) {
         int var7;
         AbstractInsnNode var8;
         int var9;
         while (true) {
            if (var5.isEmpty()) {
               return;
            }

            var7 = (Integer)var5.removeFirst();
            CollisionGridPatch.need(var7 >= 0 && var7 < var1.size(), "invalid iterator live edge");
            if (!var6.get(var7)) {
               var6.set(var7);
               var8 = (AbstractInsnNode)var1.get(var7);
               var9 = var8.getOpcode();
               if (!(var8 instanceof VarInsnNode var10) || var10.var != var4) {
                  break;
               }

               if (var9 < 54 || var9 > 58) {
                  CollisionGridPatch.need(var7 == var2 + 3 || var7 == var3, "iterator slot live outside protocol");
                  break;
               }
            }
         }

         CollisionGridPatch.need(!(var8 instanceof IincInsnNode var13 && var13.var == var4), "iterator slot increment");
         CollisionGridPatch.need(var9 != 168 && var9 != 169, "legacy iterator subroutine");

         for (LabelNode var11 : FogOfWarRevealPatch.targets(var8)) {
            var5.add(var1.indexOf(ShapePatch.real(var11)));
         }

         for (TryCatchBlockNode var16 : var0.tryCatchBlocks) {
            int var12 = var0.instructions.indexOf(var8);
            if (var12 >= var0.instructions.indexOf(var16.start) && var12 < var0.instructions.indexOf(var16.end)) {
               var5.add(var1.indexOf(ShapePatch.real(var16.handler)));
            }
         }

         if (var9 != 191 && var9 != 167 && var9 != 170 && var9 != 171 && (var9 < 172 || var9 > 177)) {
            var5.add(var7 + 1);
         }
      }
   }

   private static void checkTarget(List<AbstractInsnNode> var0, int var1, int var2, LabelNode var3) {
      int var4 = var0.indexOf(ShapePatch.real(var3));
      CollisionGridPatch.need(
         (var4 < var1 + 1 || var4 > var1 + 2) && (var4 < var1 + 4 || var4 > var1 + 5) && (var4 < var2 + 1 || var4 > var2 + 2), "branch into iterator protocol"
      );
   }

   void apply() {
      InsnList var1 = this.method.instructions;
      int var2 = this.method.maxLocals++;
      int var3 = this.method.maxLocals++;
      int var4 = this.method.maxLocals++;
      LabelNode var5 = new LabelNode();
      LabelNode var6 = new LabelNode();
      LabelNode var7 = new LabelNode();
      LabelNode var8 = new LabelNode();
      LabelNode var9 = new LabelNode();
      LabelNode var10 = ((JumpInsnNode)this.entryGoto).label;
      var1.insertBefore(
         this.iterator,
         ShapePatch.seq(
            new VarInsnNode(58, var2),
            ShapePatch.ld(var2),
            new TypeInsnNode(193, "java/util/RandomAccess"),
            new JumpInsnNode(153, var5),
            ShapePatch.ld(var2),
            new TypeInsnNode(193, "java/util/concurrent/CopyOnWriteArrayList"),
            new JumpInsnNode(154, var5),
            new InsnNode(1),
            new VarInsnNode(58, this.iteratorSlot),
            new InsnNode(3),
            new VarInsnNode(54, var3),
            ShapePatch.ld(var2),
            ShapePatch.iface("java/util/List", "size", "()I"),
            new VarInsnNode(54, var4),
            new JumpInsnNode(167, var10),
            var5,
            new InsnNode(2),
            new VarInsnNode(54, var3),
            new InsnNode(3),
            new VarInsnNode(54, var4),
            ShapePatch.ld(var2)
         )
      );
      var1.insertBefore(
         this.nextLoad,
         ShapePatch.seq(
            new VarInsnNode(21, var3),
            new JumpInsnNode(155, var6),
            ShapePatch.ld(var2),
            new VarInsnNode(21, var3),
            ShapePatch.iface("java/util/List", "get", "(I)Ljava/lang/Object;"),
            new IincInsnNode(var3, 1),
            new JumpInsnNode(167, var8),
            var6
         )
      );
      var1.insertBefore(this.cast, var8);
      LabelNode var11 = new LabelNode();
      var1.insert(this.testBranch, var11);
      var1.insertBefore(
         this.testLoad,
         ShapePatch.seq(
            new VarInsnNode(21, var3),
            new JumpInsnNode(155, var7),
            new VarInsnNode(21, var3),
            new VarInsnNode(21, var4),
            new JumpInsnNode(162, var11),
            new InsnNode(4),
            new JumpInsnNode(167, var9),
            var7
         )
      );
      var1.insertBefore(this.testBranch, var9);
   }
}
