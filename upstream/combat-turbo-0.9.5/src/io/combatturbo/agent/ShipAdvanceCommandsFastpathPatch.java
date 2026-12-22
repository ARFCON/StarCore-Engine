package io.combatturbo.agent;

import io.combatturbo.shaded.org.objectweb.asm.tree.AbstractInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.ClassNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.FieldInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.InsnList;
import io.combatturbo.shaded.org.objectweb.asm.tree.JumpInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.LabelNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.VarInsnNode;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

public final class ShipAdvanceCommandsFastpathPatch extends ShipEpochPatch {
   static final String HS = "java/util/HashSet";
   static final String AL = "java/util/ArrayList";
   static final String SET = "java/util/Set";

   public ShipAdvanceCommandsFastpathPatch() {
      super("ship-advance-commands-fastpath", "Reuse command deduplication and skip an empty command snapshot", "io$ct$cmdSet");
   }

   @Override
   void check(ClassNode var1, boolean var2) {
      if (var2) {
         this.checkPatched(var1, 3);
      } else {
         this.sites(var1);
      }
   }

   private ShipAdvanceCommandsFastpathPatch.Sites sites(ClassNode var1) {
      MethodNode var2 = CollisionGridPatch.method(var1, "advance", "(F)V");
      List var3 = CollisionGridPatch.ops(var2);
      int var4 = -1;

      for (int var5 = 0; var5 + 7 < var3.size(); var5++) {
         if (CollisionGridPatch.type((AbstractInsnNode)var3.get(var5), 187, "java/util/HashSet")
            && ((AbstractInsnNode)var3.get(var5 + 1)).getOpcode() == 89
            && CollisionGridPatch.call((AbstractInsnNode)var3.get(var5 + 2), 183, "java/util/HashSet", "<init>", "()V")
            && ((AbstractInsnNode)var3.get(var5 + 3)).getOpcode() == 58
            && v((AbstractInsnNode)var3.get(var5 + 4), 25, 0)
            && f((AbstractInsnNode)var3.get(var5 + 5), 180, "com/fs/starfarer/combat/entities/Ship", null, "Ljava/util/List;")
            && CollisionGridPatch.call((AbstractInsnNode)var3.get(var5 + 6), 185, "java/util/List", "iterator", "()Ljava/util/Iterator;")
            && ((AbstractInsnNode)var3.get(var5 + 7)).getOpcode() == 58) {
            FieldInsnNode var6 = (FieldInsnNode)var3.get(var5 + 5);
            boolean var7 = false;

            for (int var8 = var5 + 8; var8 + 4 < var3.size(); var8++) {
               if (CollisionGridPatch.type((AbstractInsnNode)var3.get(var8), 187, "java/util/ArrayList")
                  && ((AbstractInsnNode)var3.get(var8 + 1)).getOpcode() == 89
                  && v((AbstractInsnNode)var3.get(var8 + 2), 25, 0)
                  && f((AbstractInsnNode)var3.get(var8 + 3), 180, "com/fs/starfarer/combat/entities/Ship", var6.name, "Ljava/util/List;")
                  && CollisionGridPatch.call((AbstractInsnNode)var3.get(var8 + 4), 183, "java/util/ArrayList", "<init>", "(Ljava/util/Collection;)V")) {
                  var7 = true;
                  break;
               }
            }

            if (var7) {
               CollisionGridPatch.need(var4 < 0, "ambiguous command set allocation");
               var4 = var5;
            }
         }
      }

      CollisionGridPatch.need(var4 >= 0, "command set allocation");
      int var19 = slot((AbstractInsnNode)var3.get(var4 + 3), 58);
      String var20 = ((FieldInsnNode)var3.get(var4 + 5)).name;
      CollisionGridPatch.need(
         var1.fields.stream().filter(var1x -> var1x.desc.equals("Ljava/util/List;") && var1x.name.equals(var20) && (var1x.access & 8) == 0).count() == 1L,
         "commands field"
      );
      int var21 = slot((AbstractInsnNode)var3.get(var4 + 7), 58);
      int var22 = -1;

      for (int var10 = var4 + 8; var10 + 2 < var3.size(); var10++) {
         if (v((AbstractInsnNode)var3.get(var10), 25, var21)
            && CollisionGridPatch.call((AbstractInsnNode)var3.get(var10 + 1), 185, "java/util/Iterator", "hasNext", "()Z")
            && var3.get(var10 + 2) instanceof JumpInsnNode var9) {
            int var25 = var3.indexOf(target(var9.label));
            if (var9.getOpcode() == 154 && var25 >= var4 + 8 && var25 < var10) {
               var22 = var10 + 2;
            }

            if (var9.getOpcode() == 153 && var25 > var10 + 2) {
               var22 = var25 - 1;
            }
            break;
         }
      }

      CollisionGridPatch.need(var22 > var4 + 8, "command iterator bounds");
      int var23 = -1;
      int var24 = -1;
      ArrayList var26 = new ArrayList();

      for (int var12 = var22 + 1; var12 + 3 < var3.size(); var12++) {
         if (v((AbstractInsnNode)var3.get(var12), 25, var19)
            && var3.get(var12 + 1) instanceof FieldInsnNode var13
            && var13.getOpcode() == 178
            && CollisionGridPatch.call((AbstractInsnNode)var3.get(var12 + 2), 185, "java/util/Set", "contains", "(Ljava/lang/Object;)Z")
            && var3.get(var12 + 3) instanceof JumpInsnNode var14
            && var14.getOpcode() == 154) {
            if (var23 < 0) {
               var24 = var12;
            } else {
               CollisionGridPatch.need(var12 == var23 + 1 && target(var14.label) == target(((JumpInsnNode)var26.get(0)).label), "post-loop membership chain");
            }

            var26.add(var14);
            var23 = var12 + 3;
            if (var26.size() == 5) {
               break;
            }
         }
      }

      CollisionGridPatch.need(
         var23 >= 0 && var26.size() == 5 && var3.indexOf(target(((JumpInsnNode)var26.get(0)).label)) > var23 + 1, "five post-loop contains checks"
      );
      int var27 = 0;

      for (int var30 = var4 + 4; var30 <= var23; var30++) {
         if (var3.get(var30) instanceof VarInsnNode var28 && var28.var == var19) {
            CollisionGridPatch.need(var28.getOpcode() == 25, "set slot overwritten");
            if (var30 >= var24) {
               CollisionGridPatch.need((var30 - var24) % 4 == 0, "set slot escapes");
            } else {
               int var35 = var30 + 1;
               if (var3.get(var35) instanceof FieldInsnNode var17 && var17.getOpcode() == 178) {
                  var35++;
               } else {
                  if (((AbstractInsnNode)var3.get(var35)).getOpcode() != 25
                     || !(var3.get(var35 + 1) instanceof FieldInsnNode var16)
                     || var16.getOpcode() != 180) {
                     throw new CollisionGridPatch.Drift("unexpected command set argument");
                  }

                  var35 += 2;
               }

               if (CollisionGridPatch.call((AbstractInsnNode)var3.get(var35), 185, "java/util/Set", "add", "(Ljava/lang/Object;)Z")) {
                  var27++;
               } else {
                  CollisionGridPatch.need(
                     CollisionGridPatch.call((AbstractInsnNode)var3.get(var35), 185, "java/util/Set", "contains", "(Ljava/lang/Object;)Z"),
                     "command set escapes"
                  );
               }
            }
         }
      }

      CollisionGridPatch.need(var27 == 1, "unique command add");
      int var29 = -1;

      for (int var31 = var23 + 1; var31 + 6 < var3.size(); var31++) {
         if (CollisionGridPatch.type((AbstractInsnNode)var3.get(var31), 187, "java/util/ArrayList")
            && ((AbstractInsnNode)var3.get(var31 + 1)).getOpcode() == 89
            && v((AbstractInsnNode)var3.get(var31 + 2), 25, 0)
            && f((AbstractInsnNode)var3.get(var31 + 3), 180, "com/fs/starfarer/combat/entities/Ship", var20, "Ljava/util/List;")
            && CollisionGridPatch.call((AbstractInsnNode)var3.get(var31 + 4), 183, "java/util/ArrayList", "<init>", "(Ljava/util/Collection;)V")
            && CollisionGridPatch.call((AbstractInsnNode)var3.get(var31 + 5), 182, "java/util/ArrayList", "iterator", "()Ljava/util/Iterator;")
            && ((AbstractInsnNode)var3.get(var31 + 6)).getOpcode() == 58) {
            CollisionGridPatch.need(var29 < 0, "ambiguous snapshot");
            var29 = var31;
         }
      }

      CollisionGridPatch.need(var29 >= 0, "command snapshot");
      int var32 = slot((AbstractInsnNode)var3.get(var29 + 6), 58);
      LabelNode var37 = null;

      for (int var39 = var29 + 7; var39 + 2 < var3.size(); var39++) {
         if (v((AbstractInsnNode)var3.get(var39), 25, var32)
            && CollisionGridPatch.call((AbstractInsnNode)var3.get(var39 + 1), 185, "java/util/Iterator", "hasNext", "()Z")
            && var3.get(var39 + 2) instanceof JumpInsnNode var38) {
            int var42 = var3.indexOf(target(var38.label));
            if (var38.getOpcode() == 153 && var42 > var39 + 2) {
               var37 = var38.label;
            }

            if (var38.getOpcode() == 154 && var42 >= var29 + 7 && var42 < var39) {
               var37 = new LabelNode();
               CollisionGridPatch.need(real(((AbstractInsnNode)var3.get(var39 + 2)).getNext()) == var3.get(var39 + 3), "snapshot loop fallthrough");
            }
            break;
         }
      }

      CollisionGridPatch.need(var37 != null, "command snapshot loop exit");
      this.region(var1, var2, var3, var4 + 4, var23, new HashSet<>(var26));
      noReadAfter(var2, (AbstractInsnNode)var3.get(var4 + 3), (AbstractInsnNode)var3.get(var23), var19);
      return new ShipAdvanceCommandsFastpathPatch.Sites(var2, var3, var4, var22, var23, var19, var20, List.copyOf(var26), var29, var37);
   }

   @Override
   public void apply(ClassNode var1, MatchPlan var2) {
      ShipAdvanceCommandsFastpathPatch.Sites var3 = this.sites(var1);
      List var4 = var3.a();
      InsnList var5 = var3.m().instructions;
      LabelNode var6 = new LabelNode();
      int var7 = var3.slot();
      this.replaceAllocation(var1, var3.m(), var4, var3.alloc(), var7, var3.field(), markAfter(var5, (AbstractInsnNode)var4.get(var3.loop())), var6);
      cleanup(var3.m(), (AbstractInsnNode)var4.get(var3.post()), var6, var7, var3.taken());
      LabelNode var8 = var3.snapshotExit();
      if (var8.getPrevious() == null && var8.getNext() == null) {
         int var9 = slot((AbstractInsnNode)var4.get(var3.snapshot() + 6), 58);

         for (int var10 = var3.snapshot() + 7; var10 + 2 < var4.size(); var10++) {
            if (v((AbstractInsnNode)var4.get(var10), 25, var9)
               && CollisionGridPatch.call((AbstractInsnNode)var4.get(var10 + 1), 185, "java/util/Iterator", "hasNext", "()Z")) {
               var5.insert((AbstractInsnNode)var4.get(var10 + 2), var8);
               break;
            }
         }
      }

      var5.insertBefore(
         (AbstractInsnNode)var4.get(var3.snapshot()),
         seq(
            new AbstractInsnNode[]{
               ld(0),
               fld(180, "com/fs/starfarer/combat/entities/Ship", var3.field(), "Ljava/util/List;"),
               iface("java/util/List", "isEmpty", "()Z"),
               new JumpInsnNode(154, var8)
            }
         )
      );
   }

   private static LabelNode markAfter(InsnList var0, AbstractInsnNode var1) {
      LabelNode var2 = new LabelNode();
      var0.insert(var1, var2);
      return var2;
   }

   record Sites(
      MethodNode m,
      List<AbstractInsnNode> a,
      int alloc,
      int loop,
      int post,
      int slot,
      String field,
      List<JumpInsnNode> taken,
      int snapshot,
      LabelNode snapshotExit
   ) {
   }
}
