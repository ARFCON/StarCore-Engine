package io.combatturbo.agent.campaign;

import io.combatturbo.agent.CombatPatch;
import io.combatturbo.agent.MatchPlan;
import io.combatturbo.agent.StructuralMatcher;
import io.combatturbo.shaded.org.objectweb.asm.Type;
import io.combatturbo.shaded.org.objectweb.asm.tree.AbstractInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.ClassNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.FieldInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.IincInsnNode;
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
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

public final class MarketFastpathPatch implements CombatPatch {
   static final String M = "com/fs/starfarer/campaign/econ/Market";
   static final String S = "com/fs/starfarer/api/combat/MutableStat";
   static final String H = "io/combatturbo/agent/campaign/MarketSnapshots";

   @Override
   public String id() {
      return "campaign-market-fastpath";
   }

   @Override
   public String description() {
      return "Private array snapshots for exact market lists and sparse MutableStat folds";
   }

   @Override
   public boolean defaultEnabled() {
      return true;
   }

   @Override
   public boolean targetCandidateFilter(String var1) {
      return "com/fs/starfarer/api/combat/MutableStat".equals(var1) || "com/fs/starfarer/campaign/econ/Market".equals(var1);
   }

   static AbstractInsnNode next(AbstractInsnNode var0) {
      do {
         var0 = var0.getNext();
      } while (var0 != null && var0.getOpcode() < 0);

      return var0;
   }

   static AbstractInsnNode prev(AbstractInsnNode var0) {
      do {
         var0 = var0.getPrevious();
      } while (var0 != null && var0.getOpcode() < 0);

      return var0;
   }

   static boolean call(AbstractInsnNode var0, int var1, String var2, String var3, String var4) {
      return var0 instanceof MethodInsnNode var5 && var5.getOpcode() == var1 && var5.owner.equals(var2) && var5.name.equals(var3) && var5.desc.equals(var4);
   }

   static MethodNode method(ClassNode var0) {
      return var0.methods
         .stream()
         .filter(
            var1 -> var1.name.equals(var0.name.equals("com/fs/starfarer/campaign/econ/Market") ? "advance" : "recompute")
               && var1.desc.equals(var0.name.equals("com/fs/starfarer/campaign/econ/Market") ? "(F)V" : "()V")
         )
         .findFirst()
         .orElseThrow();
   }

   @Override
   public MatchPlan inspect(ClassNode var1) {
      try {
         edit(var1, false);
         return MatchPlan.hit(this.id(), "RC8");
      } catch (RuntimeException var3) {
         return MatchPlan.miss("unexpected market/stat loop shape");
      }
   }

   @Override
   public MatchPlan inspectDependencies(ClassLoader var1, ClassNode var2, MatchPlan var3) {
      return var1 != ClassLoader.getSystemClassLoader() ? MatchPlan.miss("system loader required") : var3;
   }

   @Override
   public void apply(ClassNode var1, MatchPlan var2) {
      edit(var1, true);
   }

   @Override
   public boolean postVerify(ClassNode var1) {
      MethodNode var2 = method(var1);
      return var1.name.equals("com/fs/starfarer/campaign/econ/Market")
         ? StructuralMatcher.calls(var2, 184, "io/combatturbo/agent/campaign/MarketSnapshots", "iterator", "(Ljava/util/List;)Ljava/util/Iterator;") == 0L
            && StructuralMatcher.calls(var2, 182, "java/util/ArrayList", "toArray", "()[Ljava/lang/Object;") == 2L
            && StructuralMatcher.calls(var2, 183, "java/util/ArrayList", "<init>", "(Ljava/util/Collection;)V") == 2L
         : StructuralMatcher.calls(var2, 182, "java/util/LinkedHashMap", "size", "()I") == 3L
            && StructuralMatcher.calls(unmodify(var1), 182, "java/util/LinkedHashMap", "isEmpty", "()Z") == 1L;
   }

   static MethodNode unmodify(ClassNode var0) {
      return var0.methods.stream().filter(var0x -> var0x.name.equals("unmodifyFlat") && var0x.desc.equals("(Ljava/lang/String;)V")).findFirst().orElseThrow();
   }

   static void emptyRemoval(ClassNode var0, boolean var1) {
      MethodNode var2 = unmodify(var0);
      int var3 = 0;

      for (AbstractInsnNode var7 : var2.instructions.toArray()) {
         if (call(var7, 182, "com/fs/starfarer/api/combat/MutableStat", "getFlatMods", "()Ljava/util/HashMap;")) {
            AbstractInsnNode var8 = next(var7);
            AbstractInsnNode var9 = next(var8);
            AbstractInsnNode var10 = next(var9);
            AbstractInsnNode var11 = next(var10);
            AbstractInsnNode var12 = next(var11);
            AbstractInsnNode var13 = next(var12);
            check(
               var8 instanceof VarInsnNode var15
                  && var15.getOpcode() == 25
                  && var15.var == 1
                  && call(var9, 182, "java/util/HashMap", "remove", "(Ljava/lang/Object;)Ljava/lang/Object;")
                  && var10.getOpcode() == 192
                  && var11.getOpcode() == 58
                  && var12.getOpcode() == 25
                  && var13 instanceof JumpInsnNode var14
                  && var13.getOpcode() == 198
                  && next(var14.label).getOpcode() == 177
            );
            var3++;
            if (var1) {
               InsnList var16 = new InsnList();
               LabelNode var17 = new LabelNode();
               var16.add(new InsnNode(89));
               var16.add(new JumpInsnNode(198, var17));
               var16.add(new InsnNode(89));
               var16.add(new MethodInsnNode(182, "java/lang/Object", "getClass", "()Ljava/lang/Class;", false));
               var16.add(new LdcInsnNode(Type.getObjectType("java/util/LinkedHashMap")));
               var16.add(new JumpInsnNode(166, var17));
               var16.add(new InsnNode(89));
               var16.add(new TypeInsnNode(192, "java/util/LinkedHashMap"));
               var16.add(new MethodInsnNode(182, "java/util/LinkedHashMap", "isEmpty", "()Z", false));
               var16.add(new JumpInsnNode(153, var17));
               var16.add(new InsnNode(87));
               var16.add(new InsnNode(177));
               var16.add(var17);
               var2.instructions.insert(var7, var16);
            }
         }
      }

      check(var3 == 1);
   }

   static void marketLoop(MethodNode var0, AbstractInsnNode var1, AbstractInsnNode var2, AbstractInsnNode var3, AbstractInsnNode var4, int var5, boolean var6) {
      AbstractInsnNode var7 = next(var4);
      AbstractInsnNode var8 = next(var7);
      check(var7 instanceof VarInsnNode var9 && var9.getOpcode() == 58 && var8 instanceof JumpInsnNode && var8.getOpcode() == 167);
      int var34 = ((VarInsnNode)var7).var;
      AbstractInsnNode var10 = next(var8);
      AbstractInsnNode var11 = next(var10);
      AbstractInsnNode var12 = next(var11);
      AbstractInsnNode var13 = next(var12);
      AbstractInsnNode var14 = next(((JumpInsnNode)var8).label);
      check(
         var10 instanceof VarInsnNode var16
            && var16.getOpcode() == 25
            && var16.var == var34
            && call(var11, 185, "java/util/Iterator", "next", "()Ljava/lang/Object;")
            && var12 instanceof TypeInsnNode
            && var12.getOpcode() == 192
            && var13 instanceof VarInsnNode
            && var13.getOpcode() == 58
            && var14 instanceof VarInsnNode var15
            && var15.getOpcode() == 25
            && var15.var == var34
      );
      AbstractInsnNode var35 = next(var14);
      AbstractInsnNode var36 = next(var35);
      check(
         call(var35, 185, "java/util/Iterator", "hasNext", "()Z")
            && var36 instanceof JumpInsnNode var17
            && var17.getOpcode() == 154
            && next(var17.label) == var10
      );
      String var37 = "com/fs/starfarer/api/campaign/econ/";
      String var18 = var37 + (var5 == 0 ? "MarketConditionAPI" : "Industry");
      check(((TypeInsnNode)var12).desc.equals(var18) && var0.tryCatchBlocks.isEmpty());
      AbstractInsnNode var19 = next(var13);
      check(var19 instanceof VarInsnNode var20 && var20.getOpcode() == 25 && var20.var == ((VarInsnNode)var13).var);
      AbstractInsnNode var38 = next(var19);
      if (var5 == 0) {
         check(call(var38, 185, var18, "getPlugin", "()L" + var37 + "MarketConditionPlugin;"));
         var38 = next(var38);
      }

      check(
         var38 instanceof VarInsnNode var21
            && var21.getOpcode() == 23
            && var21.var == 1
            && call(next(var38), 185, var5 == 0 ? var37 + "MarketConditionPlugin" : var18, "advance", "(F)V")
            && next(next(var38)) == var14
      );
      Set var39 = Collections.newSetFromMap(new IdentityHashMap());

      for (AbstractInsnNode var22 = next(var1); var22 != next(var36); var22 = next(var22)) {
         var39.add(var22);
      }

      for (AbstractInsnNode var23 : var0.instructions) {
         if (var23 instanceof JumpInsnNode var24 && var39.contains(next(var24.label))) {
            check(var23 == var8 || var23 == var36);
         }

         if (var23 instanceof TableSwitchInsnNode || var23 instanceof LookupSwitchInsnNode) {
            throw new IllegalStateException("unexpected market switch");
         }
      }

      if (var6) {
         InsnList var41 = new InsnList();
         LabelNode var42 = new LabelNode();
         LabelNode var43 = new LabelNode();
         LabelNode var25 = new LabelNode();
         LabelNode var26 = new LabelNode();
         int var27 = var0.maxLocals++;
         int var28 = var0.maxLocals++;
         int var29 = var0.maxLocals++;
         var41.add(var2.clone(null));
         var41.add(var3.clone(null));
         var41.add(new VarInsnNode(58, var27));
         var41.add(new InsnNode(3));
         var41.add(new VarInsnNode(54, var29));
         var41.add(new InsnNode(1));
         var41.add(new VarInsnNode(58, var28));
         var41.add(new VarInsnNode(25, var27));
         var41.add(new JumpInsnNode(198, var42));
         var41.add(new VarInsnNode(25, var27));
         var41.add(new MethodInsnNode(182, "java/lang/Object", "getClass", "()Ljava/lang/Class;", false));
         var41.add(new LdcInsnNode(Type.getObjectType("java/util/ArrayList")));
         var41.add(new JumpInsnNode(166, var42));
         var41.add(new VarInsnNode(25, var27));
         var41.add(new TypeInsnNode(192, "java/util/ArrayList"));
         var41.add(new MethodInsnNode(182, "java/util/ArrayList", "isEmpty", "()Z", false));
         var41.add(new JumpInsnNode(154, var26));
         var41.add(new VarInsnNode(25, var27));
         var41.add(new TypeInsnNode(192, "java/util/ArrayList"));
         var41.add(new MethodInsnNode(182, "java/util/ArrayList", "toArray", "()[Ljava/lang/Object;", false));
         var41.add(new VarInsnNode(58, var28));
         var41.add(new InsnNode(1));
         var41.add(new VarInsnNode(58, var34));
         var41.add(new JumpInsnNode(167, var43));
         var41.add(var42);
         var0.instructions.insertBefore(var1, var41);
         var0.instructions.set(var2, new VarInsnNode(25, var27));
         var0.instructions.remove(var3);
         var0.instructions.insert(var36, var26);
         InsnList var30 = new InsnList();
         LabelNode var31 = new LabelNode();
         var30.add(new VarInsnNode(25, var28));
         var30.add(new JumpInsnNode(198, var31));
         var30.add(new VarInsnNode(25, var28));
         var30.add(new VarInsnNode(21, var29));
         var30.add(new InsnNode(50));
         var30.add(new IincInsnNode(var29, 1));
         var30.add(new JumpInsnNode(167, var25));
         var30.add(var31);
         var0.instructions.insertBefore(var10, var30);
         var0.instructions.insert(var11, var25);
         InsnList var32 = new InsnList();
         LabelNode var33 = new LabelNode();
         var32.add(var43);
         var32.add(new VarInsnNode(25, var28));
         var32.add(new JumpInsnNode(198, var33));
         var32.add(new VarInsnNode(21, var29));
         var32.add(new VarInsnNode(25, var28));
         var32.add(new InsnNode(190));
         var32.add(new JumpInsnNode(161, ((JumpInsnNode)var36).label));
         var32.add(new JumpInsnNode(167, var26));
         var32.add(var33);
         var0.instructions.insertBefore(var14, var32);
      }
   }

   static void check(boolean var0) {
      if (!var0) {
         throw new IllegalStateException();
      }
   }

   static void edit(ClassNode var0, boolean var1) {
      if (var0.name.equals("com/fs/starfarer/api/combat/MutableStat")) {
         emptyRemoval(var0, var1);
      }

      MethodNode var2 = method(var0);
      int var3 = 0;

      for (AbstractInsnNode var7 : var2.instructions.toArray()) {
         if (var0.name.equals("com/fs/starfarer/campaign/econ/Market") && call(var7, 183, "java/util/ArrayList", "<init>", "(Ljava/util/Collection;)V")) {
            AbstractInsnNode var26 = next(var7);
            AbstractInsnNode var27 = prev(var7);
            AbstractInsnNode var28 = prev(var27);
            AbstractInsnNode var29 = prev(var28);
            AbstractInsnNode var30 = prev(var29);
            check(
               call(var26, 182, "java/util/ArrayList", "iterator", "()Ljava/util/Iterator;")
                  && var28 instanceof VarInsnNode var33
                  && var33.var == 0
                  && var33.getOpcode() == 25
                  && var29.getOpcode() == 89
                  && var30 instanceof TypeInsnNode var31
                  && var31.getOpcode() == 187
                  && var31.desc.equals("java/util/ArrayList")
            );
            check(
               var3 == 0
                  ? call(var27, 182, "com/fs/starfarer/campaign/econ/Market", "getConditions", "()Ljava/util/List;")
                  : var27 instanceof FieldInsnNode var32
                     && var32.getOpcode() == 180
                     && var32.owner.equals("com/fs/starfarer/campaign/econ/Market")
                     && var32.name.equals("industries")
                     && var32.desc.equals("Ljava/util/List;")
            );
            marketLoop(var2, var30, var28, var27, var26, var3, var1);
            var3++;
         } else if (var0.name.equals("com/fs/starfarer/api/combat/MutableStat") && call(var7, 182, "java/util/HashMap", "values", "()Ljava/util/Collection;")) {
            AbstractInsnNode var8 = prev(var7);
            AbstractInsnNode var9 = prev(prev(var8));
            check(var9 instanceof JumpInsnNode && var9.getOpcode() == 198);
            LabelNode var10 = ((JumpInsnNode)var9).label;
            AbstractInsnNode var11 = next(var7);
            AbstractInsnNode var12 = next(var11);
            AbstractInsnNode var13 = next(var12);
            AbstractInsnNode var14 = next(var13);
            AbstractInsnNode var15 = next(var14);
            AbstractInsnNode var16 = next(var15);
            AbstractInsnNode var17 = next(var16);
            AbstractInsnNode var18 = next(var17);
            check(
               call(var11, 185, "java/util/Collection", "iterator", "()Ljava/util/Iterator;")
                  && var12.getOpcode() == 58
                  && var13.getOpcode() == 167
                  && var14.getOpcode() == 25
                  && call(var15, 185, "java/util/Iterator", "next", "()Ljava/lang/Object;")
                  && var16.getOpcode() == 192
                  && var17.getOpcode() == 58
            );
            String[] var19 = new String[]{"getPercentMods", "getFlatMods", "getMultMods"};
            check(call(var8, 182, "com/fs/starfarer/api/combat/MutableStat", var19[var3], "()Ljava/util/HashMap;"));
            if (var1) {
               InsnList var20 = new InsnList();
               LabelNode var21 = new LabelNode();
               LabelNode var22 = new LabelNode();
               LabelNode var23 = new LabelNode();
               var20.add(new InsnNode(89));
               var20.add(new JumpInsnNode(198, var21));
               var20.add(new InsnNode(89));
               var20.add(new MethodInsnNode(182, "java/lang/Object", "getClass", "()Ljava/lang/Class;", false));
               var20.add(new LdcInsnNode(Type.getObjectType("java/util/LinkedHashMap")));
               var20.add(new JumpInsnNode(166, var21));
               var20.add(new InsnNode(89));
               var20.add(new TypeInsnNode(192, "java/util/LinkedHashMap"));
               var20.add(new MethodInsnNode(182, "java/util/LinkedHashMap", "size", "()I", false));
               var20.add(new TableSwitchInsnNode(0, 1, var21, var22, var23));
               var20.add(var22);
               var20.add(new InsnNode(87));
               var20.add(new JumpInsnNode(167, var10));
               var20.add(var23);
               var20.add(var7.clone(null));
               var20.add(var11.clone(null));
               var20.add(var15.clone(null));
               var20.add(var16.clone(null));
               var20.add(var17.clone(null));
               AbstractInsnNode var24 = next(((JumpInsnNode)var13).label);

               for (AbstractInsnNode var25 = var18; var25 != var24; var25 = next(var25)) {
                  check(var25 != null && !(var25 instanceof JumpInsnNode));
                  var20.add(var25.clone(null));
               }

               var20.add(new JumpInsnNode(167, var10));
               var20.add(var21);
               var2.instructions.insertBefore(var7, var20);
            }

            var3++;
         }
      }

      check(var3 == (var0.name.equals("com/fs/starfarer/campaign/econ/Market") ? 2 : 3));
   }
}
