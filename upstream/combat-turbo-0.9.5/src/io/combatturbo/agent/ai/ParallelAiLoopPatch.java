package io.combatturbo.agent.ai;

import io.combatturbo.agent.CombatPatch;
import io.combatturbo.agent.GameSymbols;
import io.combatturbo.agent.MatchPlan;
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
import io.combatturbo.shaded.org.objectweb.asm.tree.TryCatchBlockNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.TypeInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.VarInsnNode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.function.Predicate;

public final class ParallelAiLoopPatch implements CombatPatch {
   static final String ENGINE = "com/fs/starfarer/combat/CombatEngine";
   private static final String SHIP = "Lcom/fs/starfarer/combat/entities/Ship;";
   private static final String REPO = "com/fs/util/container/repo/ObjectRepository";
   private static final String AI = "com/fs/starfarer/combat/ai/AI";
   private static final String AI_DESC = "()Lcom/fs/starfarer/combat/ai/AI;";
   private static final String PROF = "com/fs/profiler/Profiler";
   private static final String LIST = "java/util/List";
   private static final String ITER = "java/util/Iterator";
   private static final String BEGIN = "(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)V";
   private static final String RUN = "io/combatturbo/agent/ai/ParallelAiRuntime";
   private static final String QUEUE = "(Ljava/lang/Object;Ljava/lang/Object;F)Z";
   private static final String VOID = "()V";

   @Override
   public String id() {
      return "wave4-ai-parallel-loop";
   }

   @Override
   public String description() {
      return "Barrier-partition audited vanilla AI calls across owner and combat workers";
   }

   @Override
   public boolean defaultEnabled() {
      return false;
   }

   @Override
   public boolean targetCandidateFilter(String var1) {
      return "com/fs/starfarer/combat/CombatEngine".equals(var1);
   }

   @Override
   public MatchPlan inspectDependencies(ClassLoader var1, ClassNode var2, MatchPlan var3) {
      if (var1 != ClassLoader.getSystemClassLoader()) {
         return MatchPlan.miss("AI loop bridge requires system loader");
      } else {
         String var4 = GameSymbols.gateProblem(var1, VersionProfile.detect(var1));
         return var4.isEmpty() ? var3 : MatchPlan.miss(var4);
      }
   }

   static void need(boolean var0, String var1) {
      if (!var0) {
         throw new IllegalArgumentException(var1);
      }
   }

   static List<AbstractInsnNode> ops(MethodNode var0) {
      return Arrays.stream(var0.instructions.toArray()).filter(var0x -> var0x.getOpcode() >= 0).toList();
   }

   static AbstractInsnNode real(AbstractInsnNode var0) {
      while (var0 != null && var0.getOpcode() < 0) {
         var0 = var0.getNext();
      }

      return var0;
   }

   static boolean op(List<AbstractInsnNode> var0, int var1, int var2) {
      return ((AbstractInsnNode)var0.get(var1)).getOpcode() == var2;
   }

   static boolean var(List<AbstractInsnNode> var0, int var1, int var2, int var3) {
      return var0.get(var1) instanceof VarInsnNode var4 && var4.getOpcode() == var2 && var4.var == var3;
   }

   static int slot(List<AbstractInsnNode> var0, int var1, int var2) {
      need(var0.get(var1) instanceof VarInsnNode var3 && var3.getOpcode() == var2, "expected local operand");
      return ((VarInsnNode)var0.get(var1)).var;
   }

   static boolean method(AbstractInsnNode var0, int var1, String var2, String var3, String var4) {
      return var0 instanceof MethodInsnNode var5
         && var5.getOpcode() == var1
         && var5.owner.equals(var2)
         && (var3 == null || var3.equals(var5.name))
         && (var4 == null || var4.equals(var5.desc));
   }

   static boolean jump(List<AbstractInsnNode> var0, int var1, int var2, int var3) {
      return var0.get(var1) instanceof JumpInsnNode var4 && var4.getOpcode() == var2 && real(var4.label) == var0.get(var3);
   }

   static int one(List<AbstractInsnNode> var0, Predicate<AbstractInsnNode> var1, String var2) {
      int var3 = -1;

      for (int var4 = 0; var4 < var0.size(); var4++) {
         if (var1.test((AbstractInsnNode)var0.get(var4))) {
            need(var3 < 0, "ambiguous " + var2);
            var3 = var4;
         }
      }

      need(var3 >= 0, "missing " + var2);
      return var3;
   }

   static boolean constant(AbstractInsnNode var0, String var1) {
      return var0 instanceof LdcInsnNode var2 && var1.equals(var2.cst);
   }

   static FieldInsnNode field(AbstractInsnNode var0, String var1) {
      need(
         var0 instanceof FieldInsnNode var2 && var2.getOpcode() == 180 && var2.owner.equals("com/fs/starfarer/combat/CombatEngine") && var2.desc.equals(var1),
         "field owner/type"
      );
      return (FieldInsnNode)var0;
   }

   static ParallelAiLoopPatch.Site scan(ClassNode var0) {
      need("com/fs/starfarer/combat/CombatEngine".equals(var0.name), "candidate owner");
      List var1 = var0.methods
         .stream()
         .filter(var0x -> var0x.name.equals("advanceInner") && ops(var0x).stream().anyMatch(var0xx -> constant(var0xx, "Advancing entity AI")))
         .toList();
      need(var1.size() == 1, "unique engine advanceInner with AI section");
      MethodNode var2 = (MethodNode)var1.get(0);
      need((var2.access & 40) == 0 && var2.desc.startsWith("(F"), "advanceInner receiver and amount");
      List var3 = var0.methods
         .stream()
         .filter(var0x -> var0x.name.equals("getPlayerShip") && var0x.desc.equals("()Lcom/fs/starfarer/combat/entities/Ship;"))
         .toList();
      need(var3.size() == 1, "unique concrete player getter");
      List var4 = ops((MethodNode)var3.get(0));
      need(
         var4.size() == 11
            && ((MethodNode)var3.get(0)).tryCatchBlocks.isEmpty()
            && var(var4, 0, 25, 0)
            && jump(var4, 2, 199, 8)
            && var(var4, 3, 25, 0)
            && method((AbstractInsnNode)var4.get(4), 182, "com/fs/starfarer/combat/CombatEngine", null, "()V")
            && var(var4, 5, 25, 0)
            && op(var4, 7, 176)
            && var(var4, 8, 25, 0)
            && op(var4, 10, 176),
         "player getter fallback shape"
      );
      FieldInsnNode var5 = field((AbstractInsnNode)var4.get(1), "Lcom/fs/starfarer/combat/entities/Ship;");
      FieldInsnNode var6 = field((AbstractInsnNode)var4.get(6), "Lcom/fs/starfarer/combat/entities/Ship;");
      need(
         var5.name.equals(field((AbstractInsnNode)var4.get(9), "Lcom/fs/starfarer/combat/entities/Ship;").name)
            && !var5.name.equals(var6.name)
            && var0.fields
                  .stream()
                  .filter(
                     var2x -> (var2x.access & 8) == 0
                        && var2x.desc.equals("Lcom/fs/starfarer/combat/entities/Ship;")
                        && (var2x.name.equals(var5.name) || var2x.name.equals(var6.name))
                  )
                  .count()
               == 2L,
         "player/shuttle instance identities"
      );
      List var7 = ops(var2);
      int var8 = one(var7, var0x -> constant(var0x, "Binning collidables"), "grid section");
      int var9 = one(var7, var0x -> constant(var0x, "Advancing entity AI"), "AI section");
      int var10 = one(var7, var0x -> constant(var0x, "Advancing entities"), "post-AI section");
      need(var8 + 6 < var9 && var9 + 16 < var10, "section order");
      need(
         method((AbstractInsnNode)var7.get(var8 + 1), 184, "com/fs/profiler/Profiler", null, "(Ljava/lang/String;)V")
            && var(var7, var8 + 2, 25, 0)
            && method((AbstractInsnNode)var7.get(var8 + 3), 182, "com/fs/starfarer/combat/CombatEngine", "resetAiGrids", "()V")
            && var(var7, var8 + 4, 25, 0)
            && method((AbstractInsnNode)var7.get(var8 + 5), 182, "com/fs/starfarer/combat/CombatEngine", "getAiGrid", null)
            && op(var7, var8 + 6, 87),
         "AI grid result anchor"
      );
      MethodInsnNode var11 = (MethodInsnNode)var7.get(var8 + 5);
      need(Type.getArgumentTypes(var11.desc).length == 0 && Type.getReturnType(var11.desc).getSort() == 10, "AI grid descriptor");
      need(
         method((AbstractInsnNode)var7.get(var9 + 1), 184, "com/fs/profiler/Profiler", null, "(Ljava/lang/String;)V") && var(var7, var9 + 2, 25, 0),
         "AI section profiler/repository receiver"
      );
      field((AbstractInsnNode)var7.get(var9 + 3), "Lcom/fs/util/container/repo/ObjectRepository;");
      need(var7.get(var9 + 4) instanceof LdcInsnNode var13 && var13.cst instanceof Type var12 && var12.getSort() == 10, "entity list type");
      String var28 = ((Type)((LdcInsnNode)var7.get(var9 + 4)).cst).getInternalName();
      need(
         method((AbstractInsnNode)var7.get(var9 + 5), 182, "com/fs/util/container/repo/ObjectRepository", "getList", "(Ljava/lang/Class;)Ljava/util/List;"),
         "getList contract"
      );
      int var29 = slot(var7, var9 + 6, 58);
      need(
         var(var7, var9 + 7, 25, var29) && method((AbstractInsnNode)var7.get(var9 + 8), 185, "java/util/List", "iterator", "()Ljava/util/Iterator;"),
         "entity iterator entry"
      );
      int var31 = slot(var7, var9 + 9, 58);
      need(
         var(var7, var9 + 11, 25, var31)
            && method((AbstractInsnNode)var7.get(var9 + 12), 185, "java/util/Iterator", "next", "()Ljava/lang/Object;")
            && var7.get(var9 + 13) instanceof TypeInsnNode var15
            && var15.getOpcode() == 192
            && var15.desc.equals(var28),
         "iterator entity origin"
      );
      int var32 = slot(var7, var9 + 14, 58);
      int var33 = one(var7.subList(var9 + 15, var10), var1x -> method(var1x, 185, var28, "getAI", "()Lcom/fs/starfarer/combat/ai/AI;"), "loop AI getter")
         + var9
         + 15;
      int var17 = slot(var7, var33 + 1, 58);
      need(
         var(var7, var33 - 1, 25, var32)
            && var(var7, var33 + 2, 25, var17)
            && var(var7, var33 + 4, 25, var17)
            && var(var7, var33 + 5, 23, 1)
            && op(var7, var33 + 6, 23)
            && op(var7, var33 + 7, 106)
            && method((AbstractInsnNode)var7.get(var33 + 8), 185, "com/fs/starfarer/combat/ai/AI", "advance", "(F)V"),
         "AI advance receiver/amount"
      );
      need(
         var33 + 14 == var10
            && var(var7, var33 + 9, 25, var31)
            && method((AbstractInsnNode)var7.get(var33 + 10), 185, "java/util/Iterator", "hasNext", "()Z")
            && jump(var7, var33 + 11, 154, var9 + 11)
            && jump(var7, var9 + 10, 167, var33 + 9)
            && jump(var7, var33 + 3, 198, var33 + 9)
            && method((AbstractInsnNode)var7.get(var33 + 12), 184, "com/fs/profiler/Profiler", null, "()V")
            && method((AbstractInsnNode)var7.get(var33 + 13), 184, "com/fs/profiler/Profiler", null, "()V"),
         "normal loop backedge and exit"
      );
      IdentityHashMap<AbstractInsnNode, Integer> var18 = new IdentityHashMap<>();

      for (int var19 = 0; var19 < var7.size(); var19++) {
         var18.put((AbstractInsnNode)var7.get(var19), var19);
      }

      int var34 = var8 + 6;
      int var20 = var9 + 7;
      int var21 = var33 + 11;

      for (int var22 = 0; var22 < var7.size(); var22++) {
         AbstractInsnNode var23 = (AbstractInsnNode)var7.get(var22);
         ArrayList<LabelNode> var24 = new ArrayList<>();
         if (var23 instanceof JumpInsnNode var25) {
            var24.add(var25.label);
         }

         if (var23 instanceof TableSwitchInsnNode var38) {
            var24.add(var38.dflt);
            var24.addAll(var38.labels);
         }

         if (var23 instanceof LookupSwitchInsnNode var39) {
            var24.add(var39.dflt);
            var24.addAll(var39.labels);
         }

         if (var22 >= var20 && var22 <= var21) {
            need((var23.getOpcode() < 172 || var23.getOpcode() > 177) && var23.getOpcode() != 169 && var23.getOpcode() != 168, "early exit from active loop");
         }

         for (LabelNode var26 : var24) {
            int var27 = var18.getOrDefault(real(var26), var7.size());
            if (var27 >= var34 && var27 <= var21) {
               need(var22 >= var34 && var22 <= var21, "incoming control flow bypasses grid initialization");
            }

            if (var22 >= var20 && var22 <= var21) {
               need(var27 >= var20 && var27 <= var21, "loop branch bypasses cleanup");
            }

            if (var22 < var20) {
               need(var27 < var20 || var27 > var21, "branch bypasses begin");
            }

            need(var27 < var33 + 4 || var27 > var33 + 8, "branch bypasses actor provenance");
         }
      }

      for (TryCatchBlockNode var36 : var2.tryCatchBlocks) {
         int var37 = var18.getOrDefault(real(var36.start), var7.size());
         int var41 = var18.getOrDefault(real(var36.end), var7.size());
         int var42 = var18.getOrDefault(real(var36.handler), var7.size());
         need((var41 <= var34 || var37 > var21) && (var42 < var34 || var42 > var21), "existing exception range or handler intersects scope");
      }

      return new ParallelAiLoopPatch.Site(
         var2,
         (AbstractInsnNode)var7.get(var34),
         (VarInsnNode)var7.get(var9 + 6),
         (AbstractInsnNode)var7.get(var33 + 4),
         (AbstractInsnNode)var7.get(var21),
         var5,
         var6,
         var11
      );
   }

   @Override
   public MatchPlan inspect(ClassNode var1) {
      try {
         ParallelAiLoopPatch.Site var2 = scan(var1);
         return MatchPlan.hit(var2.method.name, var2.method.desc);
      } catch (RuntimeException var3) {
         return MatchPlan.miss("AI loop scope: " + var3.getMessage());
      }
   }

   private static MethodInsnNode call(String var0, String var1) {
      return new MethodInsnNode(184, "io/combatturbo/agent/ai/ParallelAiRuntime", var0, var1, false);
   }

   @Override
   public void apply(ClassNode var1, MatchPlan var2) {
      standalone(scan(var1), var2);
   }

   private static void guard(MethodNode var0, AbstractInsnNode var1, AbstractInsnNode var2, int var3, int var4, int var5) {
      InsnList var6 = new InsnList();
      LabelNode var7 = new LabelNode();
      var6.add(new VarInsnNode(25, var3));
      var6.add(new VarInsnNode(25, var4));
      var6.add(new VarInsnNode(23, 1));
      var6.add(new VarInsnNode(23, var5));
      var6.add(new InsnNode(106));
      var6.add(call("queue", "(Ljava/lang/Object;Ljava/lang/Object;F)Z"));
      var6.add(new JumpInsnNode(154, var7));
      var0.instructions.insertBefore(var1, var6);
      var0.instructions.insert(var2, var7);
   }

   private static void standalone(ParallelAiLoopPatch.Site var0, MatchPlan var1) {
      MethodNode var2 = var0.method();
      need(var2.name.equals(var1.method()) && var2.desc.equals(var1.desc()), "AI loop plan drift");
      List var3 = ops(var2);
      int var4 = var3.indexOf(var0.actor());
      int var5 = slot(var3, var4 - 5, 25);
      int var6 = slot(var3, var4, 25);
      int var7 = slot(var3, var4 + 2, 23);
      int var8 = var2.maxLocals++;
      int var9 = var2.maxLocals++;
      var2.instructions.set(var0.pop(), new VarInsnNode(58, var8));
      LabelNode var10 = new LabelNode();
      LabelNode var11 = new LabelNode();
      LabelNode var12 = new LabelNode();
      LabelNode var13 = new LabelNode();
      InsnList var14 = new InsnList();
      var14.add(var10);
      var14.add(new VarInsnNode(25, 0));
      var14.add(new VarInsnNode(25, var8));
      var14.add(new VarInsnNode(25, var0.list().var));

      for (FieldInsnNode var18 : new FieldInsnNode[]{var0.player(), var0.shuttle()}) {
         var14.add(new VarInsnNode(25, 0));
         var14.add(new FieldInsnNode(180, var18.owner, var18.name, var18.desc));
      }

      var14.add(call("begin", "(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)V"));
      var2.instructions.insert(var0.list(), var14);
      guard(var2, var0.actor(), (AbstractInsnNode)var3.get(var4 + 4), var5, var6, var7);
      InsnList var19 = new InsnList();
      var19.add(call("finish", "()V"));
      var19.add(var11);
      var19.add(new JumpInsnNode(167, var13));
      var19.add(var12);
      var19.add(new VarInsnNode(58, var9));
      var19.add(call("abort", "()V"));
      var19.add(new VarInsnNode(25, var9));
      var19.add(new InsnNode(191));
      var19.add(var13);
      var2.instructions.insert(var0.exit(), var19);
      var2.tryCatchBlocks.add(new TryCatchBlockNode(var10, var11, var12, null));
   }

   @Override
   public boolean postVerify(ClassNode var1) {
      if (!"com/fs/starfarer/combat/CombatEngine".equals(var1.name)) {
         return false;
      } else {
         for (MethodNode var3 : var1.methods) {
            if (var3.name.equals("advanceInner")) {
               List<AbstractInsnNode> var4 = ops(var3);
               if (!var4.stream()
                  .noneMatch(var0 -> method(var0, 184, "io/combatturbo/agent/ai/ParallelAiRuntime", "queue", "(Ljava/lang/Object;Ljava/lang/Object;F)Z"))) {
                  try {
                     int var5 = one(
                        var4,
                        var0 -> method(var0, 184, "io/combatturbo/agent/ai/ParallelAiRuntime", "queue", "(Ljava/lang/Object;Ljava/lang/Object;F)Z"),
                        "queue guard"
                     );
                     int var6 = one(
                        var4,
                        var0 -> method(
                           var0,
                           184,
                           "io/combatturbo/agent/ai/ParallelAiRuntime",
                           "begin",
                           "(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)V"
                        ),
                        "dispatcher begin"
                     );
                     int var7 = one(var4, var0 -> method(var0, 184, "io/combatturbo/agent/ai/ParallelAiRuntime", "finish", "()V"), "dispatcher finish");
                     int var8 = one(var4, var0 -> method(var0, 184, "io/combatturbo/agent/ai/ParallelAiRuntime", "abort", "()V"), "dispatcher abort");
                     TryCatchBlockNode var9 = var3.tryCatchBlocks.get(var3.tryCatchBlocks.size() - 1);
                     return var6 < var5
                        && var5 < var7
                        && var7 < var8
                        && var4.get(var7 + 1) == real(var9.end)
                        && var9.type == null
                        && method((AbstractInsnNode)var4.get(var5 + 6), 185, "com/fs/starfarer/combat/ai/AI", "advance", "(F)V")
                        && jump(var4, var5 + 1, 154, var5 + 7)
                        && ((AbstractInsnNode)var4.get(var8 + 2)).getOpcode() == 191;
                  } catch (RuntimeException var10) {
                     return false;
                  }
               }
            }
         }

         return false;
      }
   }

   @Override
   public boolean postVerify(ClassNode var1, ClassNode var2) {
      return var1.methods.size() == var2.methods.size() && var1.fields.size() == var2.fields.size() && this.postVerify(var2);
   }

   record Site(
      MethodNode method,
      AbstractInsnNode pop,
      VarInsnNode list,
      AbstractInsnNode actor,
      AbstractInsnNode exit,
      FieldInsnNode player,
      FieldInsnNode shuttle,
      MethodInsnNode grid
   ) {
   }
}
