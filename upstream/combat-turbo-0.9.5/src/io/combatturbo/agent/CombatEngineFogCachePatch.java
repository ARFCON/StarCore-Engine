package io.combatturbo.agent;

import io.combatturbo.shaded.org.objectweb.asm.tree.AbstractInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.ClassNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.FieldInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.FieldNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.InsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.JumpInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.LabelNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.VarInsnNode;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;

public final class CombatEngineFogCachePatch extends ShapePatch {
   static final String E = "com/fs/starfarer/combat/CombatEngine";
   static final String MD = "Ljava/util/Map;";
   static final String INT = "java/lang/Integer";
   static final String[] CACHE = new String[]{"io$ctFog0", "io$ctFog1"};

   static CombatEngineFogCachePatch.Symbols symbols(VersionProfile var0) {
      return var0.isRc10()
         ? new CombatEngineFogCachePatch.Symbols("com/fs/starfarer/combat/new/S", "com/fs/starfarer/combat/oOOO/B")
         : new CombatEngineFogCachePatch.Symbols("com/fs/starfarer/combat/new/T", "com/fs/starfarer/combat/A/B");
   }

   public CombatEngineFogCachePatch() {
      super("com/fs/starfarer/combat/CombatEngine", "fow-engine-cache", "Cache team 0/1 fog objects until the backing map is replaced");
   }

   private static boolean box(AbstractInsnNode var0) {
      return CollisionGridPatch.call(var0, 184, "java/lang/Integer", "valueOf", "(I)Ljava/lang/Integer;");
   }

   private static boolean read(AbstractInsnNode var0) {
      return CollisionGridPatch.call(var0, 185, "java/util/Map", "get", "(Ljava/lang/Object;)Ljava/lang/Object;");
   }

   private static InsnNode op(int var0) {
      return new InsnNode(var0);
   }

   private static FieldInsnNode cache(CombatEngineFogCachePatch.Symbols var0, int var1, int var2) {
      return fld(var1, "com/fs/starfarer/combat/CombatEngine", CACHE[var2], var0.td());
   }

   private static boolean cached(CombatEngineFogCachePatch.Symbols var0, AbstractInsnNode var1, int var2, int var3) {
      return f(var1, var2, "com/fs/starfarer/combat/CombatEngine", CACHE[var3], var0.td());
   }

   private static String getter(CombatEngineFogCachePatch.Symbols var0, MethodNode var1, boolean var2) {
      List var3 = CollisionGridPatch.ops(var1);
      int var4 = var2 ? 16 : 0;
      CollisionGridPatch.need(
         var1.tryCatchBlocks.isEmpty()
            && var3.size() == var4 + 7
            && v((AbstractInsnNode)var3.get(var4), 25, 0)
            && f((AbstractInsnNode)var3.get(var4 + 1), 180, "com/fs/starfarer/combat/CombatEngine", null, "Ljava/util/Map;")
            && v((AbstractInsnNode)var3.get(var4 + 2), 21, 1)
            && box((AbstractInsnNode)var3.get(var4 + 3))
            && read((AbstractInsnNode)var3.get(var4 + 4))
            && CollisionGridPatch.type((AbstractInsnNode)var3.get(var4 + 5), 192, var0.fog())
            && ((AbstractInsnNode)var3.get(var4 + 6)).getOpcode() == 176,
         "getter fallback"
      );
      if (var2) {
         CollisionGridPatch.need(
            v((AbstractInsnNode)var3.get(0), 21, 1)
               && jumps((AbstractInsnNode)var3.get(1), 154, (AbstractInsnNode)var3.get(7))
               && v((AbstractInsnNode)var3.get(7), 21, 1)
               && ((AbstractInsnNode)var3.get(8)).getOpcode() == 4
               && jumps((AbstractInsnNode)var3.get(9), 160, (AbstractInsnNode)var3.get(16))
               && ((AbstractInsnNode)var3.get(15)).getOpcode() == 87,
            "getter dispatch"
         );

         for (int var5 = 0; var5 < 2; var5++) {
            int var6 = var5 == 0 ? 2 : 10;
            CollisionGridPatch.need(
               v((AbstractInsnNode)var3.get(var6), 25, 0)
                  && cached(var0, (AbstractInsnNode)var3.get(var6 + 1), 180, var5)
                  && ((AbstractInsnNode)var3.get(var6 + 2)).getOpcode() == 89
                  && jumps((AbstractInsnNode)var3.get(var6 + 3), 198, (AbstractInsnNode)var3.get(15))
                  && ((AbstractInsnNode)var3.get(var6 + 4)).getOpcode() == 176,
               "getter hit"
            );
         }
      }

      return ((FieldInsnNode)var3.get(var4 + 1)).name;
   }

   private static void readOnly(CombatEngineFogCachePatch.Symbols var0, List<AbstractInsnNode> var1, int var2) {
      int var3 = var2 + 1;
      AbstractInsnNode var4 = (AbstractInsnNode)var1.get(var3);
      if (CollisionGridPatch.call(var4, 185, "java/util/Map", "values", "()Ljava/util/Collection;")) {
         CollisionGridPatch.need(
            CollisionGridPatch.call((AbstractInsnNode)var1.get(var3 + 1), 185, "java/util/Collection", "iterator", "()Ljava/util/Iterator;"),
            "values view escape"
         );
         int var14 = slot((AbstractInsnNode)var1.get(var3 + 2), 58);
         CollisionGridPatch.need(
            jumps((AbstractInsnNode)var1.get(var3 + 3), 167, (AbstractInsnNode)var1.get(var3 + 10))
               && v((AbstractInsnNode)var1.get(var3 + 4), 25, var14)
               && CollisionGridPatch.call((AbstractInsnNode)var1.get(var3 + 5), 185, "java/util/Iterator", "next", "()Ljava/lang/Object;")
               && CollisionGridPatch.type((AbstractInsnNode)var1.get(var3 + 6), 192, var0.fog())
               && v((AbstractInsnNode)var1.get(var3 + 8), 25, slot((AbstractInsnNode)var1.get(var3 + 7), 58))
               && CollisionGridPatch.call((AbstractInsnNode)var1.get(var3 + 9), 182, var0.fog(), "updateVisibility", "()V")
               && v((AbstractInsnNode)var1.get(var3 + 10), 25, var14)
               && CollisionGridPatch.call((AbstractInsnNode)var1.get(var3 + 11), 185, "java/util/Iterator", "hasNext", "()Z")
               && jumps((AbstractInsnNode)var1.get(var3 + 12), 154, (AbstractInsnNode)var1.get(var3 + 4)),
            "values read loop"
         );
         ArrayDeque var6 = new ArrayDeque();
         HashSet var7 = new HashSet();
         var6.add(var3 + 13);

         while (!var6.isEmpty()) {
            int var8 = (Integer)var6.removeFirst();
            if (var7.add(var8)) {
               AbstractInsnNode var9 = (AbstractInsnNode)var1.get(var8);
               if (!v(var9, 58, var14)) {
                  CollisionGridPatch.need(!v(var9, 25, var14), "values iterator escapes");
                  int var10 = var9.getOpcode();
                  CollisionGridPatch.need(var10 != 168 && var10 != 169, "legacy subroutine");

                  for (LabelNode var12 : FogOfWarRevealPatch.targets(var9)) {
                     var6.add(var1.indexOf(real(var12)));
                  }

                  if (var10 != 167 && var10 != 191 && var10 != 170 && var10 != 171 && (var10 < 172 || var10 > 177)) {
                     var6.add(var8 + 1);
                  }
               }
            }
         }
      } else {
         if (v(var4, 25, 0)) {
            String var5 = "com/fs/starfarer/combat/entities/Ship";
            CollisionGridPatch.need(
               CollisionGridPatch.call((AbstractInsnNode)var1.get(var3 + 1), 182, "com/fs/starfarer/combat/CombatEngine", "getPlayerShip", "()L" + var5 + ";")
                  && CollisionGridPatch.call((AbstractInsnNode)var1.get(var3 + 2), 182, var5, "getOwner", "()I"),
               "unknown fog key"
            );
            var3 += 3;
         } else {
            CollisionGridPatch.need(var4.getOpcode() == 3 || var4.getOpcode() == 4 || var4.getOpcode() == 21, "unrecognized fog map consumer");
            var3++;
         }

         CollisionGridPatch.need(box((AbstractInsnNode)var1.get(var3)) && read((AbstractInsnNode)var1.get(var3 + 1)), "fog map consumer is not get");
      }
   }

   @Override
   void check(ClassNode var1, boolean var2) {
      this.visit(var1, var2, false);
   }

   @Override
   public void apply(ClassNode var1, MatchPlan var2) {
      this.visit(var1, false, true);
   }

   private void visit(ClassNode var1, boolean var2, boolean var3) {
      CombatEngineFogCachePatch.Symbols var4 = symbols(VersionProfile.current());
      MethodNode var5 = CollisionGridPatch.method(var1, "getFogOfWar", var4.gd());
      MethodNode var6 = CollisionGridPatch.method(var1, "setCombatMap", var4.sd());
      CollisionGridPatch.hasFlags(var5, 1);
      CollisionGridPatch.hasFlags(var6, 1);
      String var7 = getter(var4, var5, var2);
      CollisionGridPatch.need(
         var1.fields.stream().anyMatch(var1x -> var7.equals(var1x.name) && "Ljava/util/Map;".equals(var1x.desc) && (var1x.access & 2) != 0),
         "private map declaration"
      );

      for (String var11 : CACHE) {
         List var12 = var1.fields.stream().filter(var1x -> var11.equals(var1x.name)).toList();
         CollisionGridPatch.need(
            var2 ? var12.size() == 1 && ((FieldNode)var12.get(0)).access == 194 && var4.td().equals(((FieldNode)var12.get(0)).desc) : var12.isEmpty(),
            "cache field conflict/flags"
         );
      }

      List<AbstractInsnNode> var15 = CollisionGridPatch.ops(var6);
      List<AbstractInsnNode> var16 = var15.stream().filter(var1x -> f(var1x, 180, "com/fs/starfarer/combat/CombatEngine", var7, "Ljava/util/Map;")).toList();
      CollisionGridPatch.need(
         var16.size() == 2
            && count(var15, var1x -> CollisionGridPatch.call(var1x, 183, var4.fog(), "<init>", var4.ct())) == 2L
            && count(var15, var0 -> CollisionGridPatch.call(var0, 185, "java/util/Map", "put", "(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
               == 2L,
         "setter counts"
      );

      for (int var17 = 0; var17 < 2; var17++) {
         int var21 = var15.indexOf(var16.get(var17));
         int var25 = 3 + var17;
         CollisionGridPatch.need(
            v((AbstractInsnNode)var15.get(var21 - 1), 25, 0)
               && ((AbstractInsnNode)var15.get(var21 + 1)).getOpcode() == var25
               && box((AbstractInsnNode)var15.get(var21 + 2))
               && CollisionGridPatch.type((AbstractInsnNode)var15.get(var21 + 3), 187, var4.fog())
               && ((AbstractInsnNode)var15.get(var21 + 4)).getOpcode() == 89
               && v((AbstractInsnNode)var15.get(var21 + 5), 25, 1)
               && ((AbstractInsnNode)var15.get(var21 + 6)).getOpcode() == var25
               && CollisionGridPatch.call((AbstractInsnNode)var15.get(var21 + 7), 183, var4.fog(), "<init>", var4.ct()),
            "key/constructor " + var17
         );
         int var13 = var21 + 8;
         int var14 = -1;
         if (var2) {
            CollisionGridPatch.need(((AbstractInsnNode)var15.get(var13)).getOpcode() == 89, "save candidate");
            var14 = slot((AbstractInsnNode)var15.get(var13 + 1), 58);
            var13 += 2;
         }

         CollisionGridPatch.need(
            CollisionGridPatch.call((AbstractInsnNode)var15.get(var13), 185, "java/util/Map", "put", "(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;")
               && ((AbstractInsnNode)var15.get(var13 + 1)).getOpcode() == 87,
            "insertion"
         );
         if (var2) {
            CollisionGridPatch.need(
               v((AbstractInsnNode)var15.get(var21 - 4), 25, 0)
                  && ((AbstractInsnNode)var15.get(var21 - 3)).getOpcode() == 1
                  && cached(var4, (AbstractInsnNode)var15.get(var21 - 2), 181, var17)
                  && v((AbstractInsnNode)var15.get(var13 + 2), 25, 0)
                  && v((AbstractInsnNode)var15.get(var13 + 3), 25, var14)
                  && cached(var4, (AbstractInsnNode)var15.get(var13 + 4), 181, var17),
               "cache publication order"
            );
         }

         if (var3) {
            var14 = var6.maxLocals++;
            var6.instructions.insertBefore((AbstractInsnNode)var15.get(var21 - 1), seq(new AbstractInsnNode[]{ld(0), op(1), cache(var4, 181, var17)}));
            var6.instructions.insert((AbstractInsnNode)var15.get(var21 + 7), seq(new AbstractInsnNode[]{op(89), new VarInsnNode(58, var14)}));
            var6.instructions.insert((AbstractInsnNode)var15.get(var13 + 1), seq(new AbstractInsnNode[]{ld(0), ld(var14), cache(var4, 181, var17)}));
         }
      }

      for (MethodNode var22 : var1.methods) {
         List var26 = CollisionGridPatch.ops(var22);

         for (int var29 = 0; var29 < var26.size(); var29++) {
            AbstractInsnNode var32 = (AbstractInsnNode)var26.get(var29);
            if (var22 != var6 && f(var32, 180, "com/fs/starfarer/combat/CombatEngine", var7, "Ljava/util/Map;")) {
               CollisionGridPatch.need(var22.tryCatchBlocks.isEmpty(), "map consumer handlers");
               readOnly(var4, var26, var29);
            }

            if (!var22.name.equals("<init>") && f(var32, 181, "com/fs/starfarer/combat/CombatEngine", var7, "Ljava/util/Map;")) {
               if (var2) {
                  CollisionGridPatch.need(
                     ((AbstractInsnNode)var26.get(var29 - 8)).getOpcode() == 95
                        && ((AbstractInsnNode)var26.get(var29 - 7)).getOpcode() == 89
                        && ((AbstractInsnNode)var26.get(var29 - 6)).getOpcode() == 1
                        && cached(var4, (AbstractInsnNode)var26.get(var29 - 5), 181, 0)
                        && ((AbstractInsnNode)var26.get(var29 - 4)).getOpcode() == 89
                        && ((AbstractInsnNode)var26.get(var29 - 3)).getOpcode() == 1
                        && cached(var4, (AbstractInsnNode)var26.get(var29 - 2), 181, 1)
                        && ((AbstractInsnNode)var26.get(var29 - 1)).getOpcode() == 95,
                     "cache invalidate"
                  );
               }

               if (var3) {
                  var22.instructions
                     .insertBefore(var32, seq(new AbstractInsnNode[]{op(95), op(89), op(1), cache(var4, 181, 0), op(89), op(1), cache(var4, 181, 1), op(95)}));
               }
            }
         }
      }

      if (var3) {
         for (String var30 : CACHE) {
            var1.fields.add(new FieldNode(194, var30, var4.td(), null, null));
         }

         LabelNode var20 = new LabelNode();
         LabelNode var24 = new LabelNode();
         LabelNode var28 = new LabelNode();
         var5.instructions
            .insert(
               seq(
                  new AbstractInsnNode[]{
                     new VarInsnNode(21, 1),
                     new JumpInsnNode(154, var20),
                     ld(0),
                     cache(var4, 180, 0),
                     op(89),
                     new JumpInsnNode(198, var24),
                     op(176),
                     var20,
                     new VarInsnNode(21, 1),
                     op(4),
                     new JumpInsnNode(160, var28),
                     ld(0),
                     cache(var4, 180, 1),
                     op(89),
                     new JumpInsnNode(198, var24),
                     op(176),
                     var24,
                     op(87),
                     var28
                  }
               )
            );
      }
   }

   record Symbols(String fog, String map) {
      String td() {
         return "L" + this.fog + ";";
      }

      String gd() {
         return "(I)" + this.td();
      }

      String sd() {
         return "(L" + this.map + ";)V";
      }

      String ct() {
         return "(L" + this.map + ";I)V";
      }
   }
}
