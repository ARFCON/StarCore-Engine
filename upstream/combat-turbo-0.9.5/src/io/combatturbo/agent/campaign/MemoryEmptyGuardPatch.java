package io.combatturbo.agent.campaign;

import io.combatturbo.agent.CombatPatch;
import io.combatturbo.agent.MatchPlan;
import io.combatturbo.agent.StructuralMatcher;
import io.combatturbo.agent.VersionProfile;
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
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

public final class MemoryEmptyGuardPatch implements CombatPatch {
   static final String TARGET = "com/fs/starfarer/campaign/rules/Memory";
   static final String MAP = "java/util/LinkedHashMap";
   static final String ARR = "java/util/ArrayList";
   static final String ITER = "()Ljava/util/Iterator;";

   @Override
   public String id() {
      return "campaign-memory-empty-guard";
   }

   @Override
   public String description() {
      return "Avoid iterators on empty exact expire/require stores in Memory.advance";
   }

   @Override
   public boolean defaultEnabled() {
      return true;
   }

   @Override
   public boolean targetCandidateFilter(String var1) {
      return "com/fs/starfarer/campaign/rules/Memory".equals(var1);
   }

   @Override
   public MatchPlan inspectDependencies(ClassLoader var1, ClassNode var2, MatchPlan var3) {
      return var1 == ClassLoader.getSystemClassLoader() ? var3 : MatchPlan.miss("system loader required");
   }

   @Override
   public MatchPlan inspect(ClassNode var1) {
      try {
         edit(var1, false);
         return MatchPlan.hit(this.id(), "two verified empty continuations");
      } catch (RuntimeException var3) {
         return MatchPlan.miss("unexpected Memory advance loops");
      }
   }

   @Override
   public void apply(ClassNode var1, MatchPlan var2) {
      edit(var1, true);
   }

   @Override
   public boolean postVerify(ClassNode var1) {
      MethodNode var2 = ReachCachePatch.method(var1, "advance", "(F)V");
      long var3 = StructuralMatcher.calls(var2, 185, "java/util/List", "iterator", "()Ljava/util/Iterator;");
      return StructuralMatcher.calls(var2, 182, "java/util/ArrayList", "isEmpty", "()Z") == 1L
         && StructuralMatcher.calls(var2, 182, "java/util/LinkedHashMap", "isEmpty", "()Z") == 1L
         && var3 == (VersionProfile.current().isRc10() ? 2 : 1)
         && StructuralMatcher.calls(var2, 182, "java/util/LinkedHashMap", "values", "()Ljava/util/Collection;") == 2L;
   }

   private static void edit(ClassNode var0, boolean var1) {
      MethodNode var2 = ReachCachePatch.method(var0, "advance", "(F)V");
      MarketFastpathPatch.check(var0.name.equals("com/fs/starfarer/campaign/rules/Memory") && var2.tryCatchBlocks.isEmpty());
      long var3 = StructuralMatcher.calls(var2, 185, "java/util/List", "iterator", "()Ljava/util/Iterator;");
      MarketFastpathPatch.check(var3 == (VersionProfile.current().isRc10() ? 2 : 1));
      int var5 = 0;
      AbstractInsnNode[] var6 = var2.instructions.toArray();
      int var7 = var6.length;

      for (int var8 = 0; var8 < var7; var8++) {
         if (var6[var8] instanceof FieldInsnNode var10 && var10.owner.equals("com/fs/starfarer/campaign/rules/Memory") && var10.getOpcode() == 180) {
            boolean var11 = var10.name.equals("expire");
            if ((var11 || var10.name.equals("require"))
               && (var11 || MarketFastpathPatch.call(MarketFastpathPatch.next(var10), 182, "java/util/LinkedHashMap", "values", "()Ljava/util/Collection;"))) {
               MarketFastpathPatch.check(
                  ReachCachePatch.load0(MarketFastpathPatch.prev(var10))
                     && var10.desc.equals(var11 ? "Ljava/util/List;" : "Ljava/util/LinkedHashMap;")
                     && var0.fields.stream().anyMatch(var1x -> var1x.access == 2 && var1x.name.equals(var10.name) && var1x.desc.equals(var10.desc))
               );
               AbstractInsnNode var12 = var11 ? MarketFastpathPatch.next(var10) : MarketFastpathPatch.next(MarketFastpathPatch.next(var10));
               MarketFastpathPatch.check(
                  MarketFastpathPatch.call(var12, 185, var11 ? "java/util/List" : "java/util/Collection", "iterator", "()Ljava/util/Iterator;")
               );
               AbstractInsnNode var13 = MarketFastpathPatch.next(var12);
               AbstractInsnNode var14 = MarketFastpathPatch.next(var13);
               boolean var15 = !var11 && var3 == 2L;
               if (var15) {
                  MarketFastpathPatch.check(var14.getOpcode() == 1 && local(MarketFastpathPatch.next(var14), 58, 5));
                  var14 = MarketFastpathPatch.next(MarketFastpathPatch.next(var14));
               }

               MarketFastpathPatch.check(
                  var13 instanceof VarInsnNode var17 && var17.getOpcode() == 58 && var14 instanceof JumpInsnNode var16 && var16.getOpcode() == 167
               );
               int var27 = ((VarInsnNode)var13).var;
               AbstractInsnNode var28 = MarketFastpathPatch.next(var14);
               AbstractInsnNode var18 = MarketFastpathPatch.next(((JumpInsnNode)var14).label);
               AbstractInsnNode var19 = MarketFastpathPatch.next(var18);
               AbstractInsnNode var20 = MarketFastpathPatch.next(var19);
               MarketFastpathPatch.check(
                  var28 instanceof VarInsnNode var23
                     && var23.getOpcode() == 25
                     && var23.var == var27
                     && MarketFastpathPatch.call(MarketFastpathPatch.next(var28), 185, "java/util/Iterator", "next", "()Ljava/lang/Object;")
                     && var18 instanceof VarInsnNode var22
                     && var22.getOpcode() == 25
                     && var22.var == var27
                     && MarketFastpathPatch.call(var19, 185, "java/util/Iterator", "hasNext", "()Z")
                     && var20 instanceof JumpInsnNode var21
                     && var21.getOpcode() == 154
                     && MarketFastpathPatch.next(var21.label) == var28
               );
               AbstractInsnNode var29 = MarketFastpathPatch.next(var20);
               MarketFastpathPatch.check(
                  var11
                     ? ReachCachePatch.load0(var29)
                        && ReachCachePatch.field(
                           MarketFastpathPatch.next(var29), 180, "com/fs/starfarer/campaign/rules/Memory", "require", "Ljava/util/LinkedHashMap;"
                        )
                     : (var15 ? deferredTail(var29) : var29.getOpcode() == 177)
               );
               Set var30 = Collections.newSetFromMap(new IdentityHashMap());

               for (AbstractInsnNode var31 = MarketFastpathPatch.next(var10); var31 != var28; var31 = MarketFastpathPatch.next(var31)) {
                  var30.add(var31);
               }

               for (AbstractInsnNode var24 : var2.instructions) {
                  if (var24 instanceof JumpInsnNode var25) {
                     MarketFastpathPatch.check(!var30.contains(MarketFastpathPatch.next(var25.label)));
                  }

                  if (var24 instanceof TableSwitchInsnNode || var24 instanceof LookupSwitchInsnNode) {
                     throw new IllegalStateException("unknown switch");
                  }
               }

               MarketFastpathPatch.check(var11 == (var5 == 0));
               var5++;
               if (var1) {
                  LabelNode var33 = new LabelNode();
                  LabelNode var34 = new LabelNode();
                  InsnList var35 = new InsnList();
                  String var26 = var11 ? "java/util/ArrayList" : "java/util/LinkedHashMap";
                  var35.add(new InsnNode(89));
                  var35.add(new JumpInsnNode(198, var34));
                  var35.add(new InsnNode(89));
                  var35.add(new MethodInsnNode(182, "java/lang/Object", "getClass", "()Ljava/lang/Class;", false));
                  var35.add(new LdcInsnNode(Type.getObjectType(var26)));
                  var35.add(new JumpInsnNode(166, var34));
                  var35.add(new InsnNode(89));
                  var35.add(new TypeInsnNode(192, var26));
                  var35.add(new MethodInsnNode(182, var26, "isEmpty", "()Z", false));
                  var35.add(new JumpInsnNode(153, var34));
                  if (!var11) {
                     var35.add(MarketFastpathPatch.next(var10).clone(null));
                  }

                  var35.add(new InsnNode(87));
                  if (var15) {
                     var35.add(new InsnNode(1));
                     var35.add(new VarInsnNode(58, 5));
                  }

                  var35.add(new JumpInsnNode(167, var33));
                  var35.add(var34);
                  var2.instructions.insert(var10, var35);
                  var2.instructions.insert(var20, var33);
               }
            }
         }
      }

      MarketFastpathPatch.check(var5 == 2);
   }

   private static boolean local(AbstractInsnNode var0, int var1, int var2) {
      return var0 instanceof VarInsnNode var3 && var3.getOpcode() == var1 && var3.var == var2;
   }

   private static boolean deferredTail(AbstractInsnNode var0) {
      AbstractInsnNode var1 = MarketFastpathPatch.next(var0);
      if (local(var0, 25, 5) && var1 instanceof JumpInsnNode var2 && var2.getOpcode() == 198) {
         AbstractInsnNode var3 = MarketFastpathPatch.next(var1);
         if (local(var3, 25, 5) && MarketFastpathPatch.call(MarketFastpathPatch.next(var3), 185, "java/util/List", "iterator", "()Ljava/util/Iterator;")) {
            AbstractInsnNode var4 = MarketFastpathPatch.next(var2.label);
            return var4 != null && var4.getOpcode() == 177 && MarketFastpathPatch.next(var4) == null;
         } else {
            return false;
         }
      } else {
         return false;
      }
   }
}
