package io.combatturbo.agent.ai;

import io.combatturbo.agent.CombatPatch;
import io.combatturbo.agent.MatchPlan;
import io.combatturbo.agent.VersionProfile;
import io.combatturbo.shaded.org.objectweb.asm.Opcodes;
import io.combatturbo.shaded.org.objectweb.asm.tree.AbstractInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.ClassNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.InsnList;
import io.combatturbo.shaded.org.objectweb.asm.tree.InsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.JumpInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.LabelNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.LdcInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.TryCatchBlockNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.VarInsnNode;
import java.util.Arrays;
import java.util.List;

final class BehaviorCommitPatch implements CombatPatch, Opcodes {
   private static final String E = "com/fs/starfarer/combat/CombatEngine";
   private static final String T = "com/fs/starfarer/api/util/TimeoutTrackerMap";
   private static final String GET_TIMEOUT = "()Lcom/fs/starfarer/api/util/TimeoutTrackerMap;";

   @Override
   public String id() {
      return "wave4-ai-guard-behavior-commit";
   }

   @Override
   public String description() {
      return "Wave 4 stock behavior cooldown decision and marker commit";
   }

   @Override
   public boolean defaultEnabled() {
      return false;
   }

   static String target() {
      return "com/fs/starfarer/combat/ai/" + (VersionProfile.current().isRc10() ? "L" : "N");
   }

   @Override
   public boolean targetCandidateFilter(String var1) {
      return target().equals(var1);
   }

   private static MethodNode method(ClassNode var0) {
      List var1 = var0.methods
         .stream()
         .filter(var0x -> var0x.name.equals("o00000") && var0x.desc.equals("()Ljava/util/List;") && (var0x.access & 8) == 0)
         .toList();
      return var1.size() == 1 ? (MethodNode)var1.get(0) : null;
   }

   private static boolean call(AbstractInsnNode var0, String var1, String var2, String var3) {
      return var0 instanceof MethodInsnNode var4 && var4.owner.equals(var1) && var4.name.equals(var2) && var4.desc.equals(var3);
   }

   private static AbstractInsnNode previous(AbstractInsnNode var0) {
      do {
         var0 = var0.getPrevious();
      } while (var0 != null && var0.getOpcode() < 0);

      return var0;
   }

   private static List<AbstractInsnNode> tail(MethodNode var0) {
      if (var0 != null && var0.tryCatchBlocks.isEmpty()) {
         List var1 = Arrays.stream(var0.instructions.toArray()).filter(var0x -> var0x.getOpcode() >= 0).toList();
         int var2 = -1;

         for (int var3 = 0; var3 < var1.size(); var3++) {
            if (call((AbstractInsnNode)var1.get(var3), "com/fs/starfarer/api/util/TimeoutTrackerMap", "contains", "(Ljava/lang/Object;)Z")) {
               if (var2 >= 0) {
                  return List.of();
               }

               var2 = var3;
            }
         }

         if (var2 >= 7
            && call((AbstractInsnNode)var1.get(var2 - 3), "com/fs/starfarer/combat/CombatEngine", "getInstance", "()Lcom/fs/starfarer/combat/CombatEngine;")
            && call(
               (AbstractInsnNode)var1.get(var2 - 2),
               "com/fs/starfarer/combat/CombatEngine",
               "getCustomDataWithTimeout",
               "()Lcom/fs/starfarer/api/util/TimeoutTrackerMap;"
            )
            && var1.get(var2 - 7) instanceof VarInsnNode var21
            && var21.getOpcode() == 23
            && var21.var == 8
            && var1.get(var2 - 6) instanceof LdcInsnNode var4
            && Float.valueOf(4.0F).equals(var4.cst)
            && ((AbstractInsnNode)var1.get(var2 - 5)).getOpcode() == 149
            && ((AbstractInsnNode)var1.get(var2 - 4)).getOpcode() == 155) {
            List<AbstractInsnNode> var23 = var1.subList(var2 - 7, var1.size());
            List var6 = var23.stream().filter(var0x -> var0x instanceof MethodInsnNode).map(var0x -> {
               MethodInsnNode var1x = (MethodInsnNode)var0x;
               return var1x.owner + "." + var1x.name + var1x.desc;
            }).toList();
            String var7 = "com/fs/starfarer/combat/CombatEngine.getInstance()Lcom/fs/starfarer/combat/CombatEngine;";
            String var8 = "com/fs/starfarer/combat/CombatEngine.getCustomDataWithTimeout()Lcom/fs/starfarer/api/util/TimeoutTrackerMap;";
            String var9 = "java/util/List.isEmpty()Z";
            String var10 = "java/lang/Boolean.valueOf(Z)Ljava/lang/Boolean;";
            String var11 = "com/fs/starfarer/api/util/TimeoutTrackerMap.set(Ljava/lang/Object;Ljava/lang/Object;F)V";
            if (!var6.equals(
               List.of(
                  var7,
                  var8,
                  "com/fs/starfarer/api/util/TimeoutTrackerMap.contains(Ljava/lang/Object;)Z",
                  var9,
                  var7,
                  var8,
                  var10,
                  "java/lang/Math.random()D",
                  var11,
                  var9,
                  var7,
                  "com/fs/starfarer/combat/CombatEngine.getCustomData()Ljava/util/Map;",
                  var10,
                  "java/util/Map.put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;",
                  var7,
                  var8,
                  var10,
                  var11
               )
            )) {
               return List.of();
            } else if (var23.stream().filter(var0x -> var0x.getOpcode() == 176).count() == 2L
               && ((AbstractInsnNode)var23.get(var23.size() - 1)).getOpcode() == 176) {
               AbstractInsnNode var12 = (AbstractInsnNode)var23.get(0);
               List<AbstractInsnNode> var13 = Arrays.asList(var0.instructions.toArray());

               for (AbstractInsnNode var15 : var13) {
                  if (var15 instanceof JumpInsnNode var16) {
                     int var17 = var13.indexOf(var15);
                     int var18 = var13.indexOf(var16.label);
                     int var19 = var13.indexOf(var12);
                     if (var17 < var19 && var18 >= var19) {
                        return List.of();
                     }

                     if (var17 >= var19 && var18 < var19) {
                        AbstractInsnNode var20 = var16.label.getNext();

                        while (var20 != null && var20.getOpcode() < 0) {
                           var20 = var20.getNext();
                        }

                        if (var20 != var12) {
                           return List.of();
                        }
                     }
                  }
               }

               return var23;
            } else {
               return List.of();
            }
         } else {
            return List.of();
         }
      } else {
         return List.of();
      }
   }

   @Override
   public MatchPlan inspect(ClassNode var1) {
      return this.targetCandidateFilter(var1.name) && VersionProfile.current() != VersionProfile.UNKNOWN && !tail(method(var1)).isEmpty()
         ? MatchPlan.hit(this.id(), var1.name)
         : MatchPlan.miss(this.id() + ": stock cooldown commit changed");
   }

   @Override
   public void apply(ClassNode var1, MatchPlan var2) {
      MethodNode var3 = method(var1);
      List<AbstractInsnNode> var4 = tail(var3);
      int var5 = var3.maxLocals++;
      LabelNode var6 = new LabelNode();
      LabelNode var7 = new LabelNode();
      LabelNode var8 = new LabelNode();
      LabelNode var9 = new LabelNode();
      InsnList var10 = new InsnList();
      var10.add(new MethodInsnNode(184, "com/fs/starfarer/combat/CombatEngine", "getInstance", "()Lcom/fs/starfarer/combat/CombatEngine;", false));
      var10.add(
         new MethodInsnNode(182, "com/fs/starfarer/combat/CombatEngine", "getCustomDataWithTimeout", "()Lcom/fs/starfarer/api/util/TimeoutTrackerMap;", false)
      );
      var10.add(new InsnNode(89));
      var10.add(new VarInsnNode(58, var5));
      var10.add(new InsnNode(194));
      var10.add(var6);
      var3.instructions.insertBefore((AbstractInsnNode)var4.get(0), var10);

      for (AbstractInsnNode var12 : var4) {
         if (var12.getOpcode() == 176) {
            var3.instructions.set(var12, new JumpInsnNode(167, var9));
         }
      }

      var3.instructions.add(var7);
      var3.instructions.add(var9);
      var3.instructions.add(new VarInsnNode(25, var5));
      var3.instructions.add(new InsnNode(195));
      var3.instructions.add(new InsnNode(176));
      var3.instructions.add(var8);
      var3.instructions.add(new VarInsnNode(25, var5));
      var3.instructions.add(new InsnNode(195));
      var3.instructions.add(new InsnNode(191));
      var3.tryCatchBlocks.add(new TryCatchBlockNode(var6, var7, var8, null));
   }

   @Override
   public boolean postVerify(ClassNode var1) {
      MethodNode var2 = method(var1);
      if (this.targetCandidateFilter(var1.name) && var2 != null && var2.tryCatchBlocks.size() == 1) {
         TryCatchBlockNode var3 = var2.tryCatchBlocks.get(0);
         if (var3.type == null && previous(var3.start).getOpcode() == 194) {
            AbstractInsnNode var4 = previous(previous(var3.start));
            if (var4 instanceof VarInsnNode var5
               && var5.getOpcode() == 58
               && call(
                  previous(previous(var4)),
                  "com/fs/starfarer/combat/CombatEngine",
                  "getCustomDataWithTimeout",
                  "()Lcom/fs/starfarer/api/util/TimeoutTrackerMap;"
               )) {
               int var6 = 0;
               int var7 = 0;
               int var8 = 0;
               int var9 = 0;
               List var10 = Arrays.asList(var2.instructions.toArray());
               int var11 = var10.indexOf(var3.start);
               int var12 = var10.indexOf(var3.end);
               int var13 = var10.indexOf(var3.handler);

               for (int var14 = 0; var14 < var10.size(); var14++) {
                  AbstractInsnNode var15 = (AbstractInsnNode)var10.get(var14);
                  switch (var15.getOpcode()) {
                     case 176:
                        if (var14 >= var11 && var14 < var12) {
                           return false;
                        }

                        if (var14 >= var12 && var14 < var13 && previous(var15).getOpcode() == 195) {
                           var8++;
                        }
                        break;
                     case 191:
                        if (var14 > var13 && previous(var15).getOpcode() == 195) {
                           var9++;
                        }
                        break;
                     case 194:
                        var6++;
                        break;
                     case 195:
                        if (!(previous(var15) instanceof VarInsnNode var16) || var16.getOpcode() != 25 || var16.var != var5.var || var14 < var12) {
                           return false;
                        }

                        var7++;
                  }
               }

               return var6 == 1 && var7 == 2 && var8 == 1 && var9 == 1;
            } else {
               return false;
            }
         } else {
            return false;
         }
      } else {
         return false;
      }
   }
}
