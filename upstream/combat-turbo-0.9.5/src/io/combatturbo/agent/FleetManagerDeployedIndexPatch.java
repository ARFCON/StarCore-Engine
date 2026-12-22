package io.combatturbo.agent;

import io.combatturbo.shaded.org.objectweb.asm.Type;
import io.combatturbo.shaded.org.objectweb.asm.tree.AbstractInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.ClassNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.FieldInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.InsnList;
import io.combatturbo.shaded.org.objectweb.asm.tree.InsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.IntInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.JumpInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.LabelNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.LdcInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.TypeInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.VarInsnNode;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

public final class FleetManagerDeployedIndexPatch extends ShapePatch implements SystemBridgePatch {
   static final String TARGET = "com/fs/starfarer/combat/CombatFleetManager";
   static final String SHIP = "com/fs/starfarer/combat/entities/Ship";
   static final String SET = "java/util/Set";
   static final String LHS = "java/util/LinkedHashSet";
   static final String IT = "java/util/Iterator";
   static final String IDX = "io/combatturbo/agent/DeployedMemberIndexSet";
   static final String OBJECT = "Ljava/lang/Object;";
   static final String SD = "Ljava/util/Set;";
   private final boolean workerSafe;

   public FleetManagerDeployedIndexPatch() {
      this(false);
   }

   public FleetManagerDeployedIndexPatch(boolean var1) {
      super("com/fs/starfarer/combat/CombatFleetManager", "fleet-manager-deployed-index", "Cache deployed members by ship and wing identity");
      this.workerSafe = var1;
   }

   private static InsnNode op(int var0) {
      return new InsnNode(var0);
   }

   private static MethodInsnNode virtual(String var0, String var1, String var2) {
      return new MethodInsnNode(182, var0, var1, var2, false);
   }

   @Override
   void check(ClassNode var1, boolean var2) {
      this.sites(var1, var2);
   }

   private FleetManagerDeployedIndexPatch.Sites sites(ClassNode var1, boolean var2) {
      if (var2) {
         CollisionGridPatch.need(
            var1.methods
               .stream()
               .flatMap(var0 -> CollisionGridPatch.ops(var0).stream())
               .anyMatch(
                  var1x -> CollisionGridPatch.call(
                     var1x,
                     184,
                     "io/combatturbo/agent/DeployedMemberIndexSet",
                     "newSet",
                     this.workerSafe ? "(Ljava/lang/Object;)Ljava/util/Set;" : "()Ljava/util/Set;"
                  )
               ),
            "missing indexed constructor"
         );
         return null;
      } else {
         List var3 = var1.methods
            .stream()
            .filter(
               var0 -> var0.name.equals("getDeployedFleetMember")
                  && var0.desc.startsWith("(Lcom/fs/starfarer/combat/entities/Ship;)Lcom/fs/starfarer/combat/CombatFleetManager$")
            )
            .toList();
         CollisionGridPatch.need(var3.size() == 1, "ship overload");
         List var4 = CollisionGridPatch.ops((MethodNode)var3.get(0));
         String var5 = ((MethodNode)var3.get(0)).desc.substring(((MethodNode)var3.get(0)).desc.indexOf(41) + 1);
         String var6 = var5.substring(1, var5.length() - 1);
         String var7 = "(Lcom/fs/starfarer/combat/entities/Ship;Ljava/util/Set;)" + var5;
         CollisionGridPatch.need(
            var4.size() == 6
               && v((AbstractInsnNode)var4.get(0), 25, 0)
               && v((AbstractInsnNode)var4.get(1), 25, 1)
               && v((AbstractInsnNode)var4.get(2), 25, 0)
               && f((AbstractInsnNode)var4.get(3), 180, "com/fs/starfarer/combat/CombatFleetManager", null, "Ljava/util/Set;")
               && var4.get(4) instanceof MethodInsnNode var8
               && CollisionGridPatch.call(var8, 182, "com/fs/starfarer/combat/CombatFleetManager", var8.name, var7)
               && ((AbstractInsnNode)var4.get(5)).getOpcode() == 176,
            "ship delegation"
         );
         String var24 = ((FieldInsnNode)var4.get(3)).name;
         MethodNode var25 = CollisionGridPatch.method(var1, ((MethodInsnNode)var4.get(4)).name, var7);
         List var10 = CollisionGridPatch.ops(var25);
         CollisionGridPatch.need(var10.size() == 33 && var10.get(19) instanceof MethodInsnNode, "ship lookup structure");
         MethodInsnNode var11 = (MethodInsnNode)var10.get(19);
         CollisionGridPatch.need(
            var11.desc.startsWith("()L") && var11.desc.endsWith(";") && var11.desc.indexOf(59) == var11.desc.length() - 1, "wing descriptor"
         );
         String var12 = var11.desc.substring(3, var11.desc.length() - 1);
         MethodNode var13 = CollisionGridPatch.method(var1, "getDeployedFleetMember", "(L" + var12 + ";)" + var5);
         CollisionGridPatch.need(
            (var25.access & 10) == 2 && (var13.access & 8) == 0 && var25.tryCatchBlocks.isEmpty() && var13.tryCatchBlocks.isEmpty(),
            "lookup access and exception shape"
         );
         List var14 = CollisionGridPatch.ops(var13);
         CollisionGridPatch.need(var14.size() == 20, "wing lookup size");
         CollisionGridPatch.need(
            v((AbstractInsnNode)var10.get(0), 25, 1)
               && jumps((AbstractInsnNode)var10.get(1), 199, (AbstractInsnNode)var10.get(4))
               && endsNull(var10, 2)
               && v((AbstractInsnNode)var10.get(4), 25, 2)
               && v((AbstractInsnNode)var14.get(0), 25, 0)
               && f((AbstractInsnNode)var14.get(1), 180, "com/fs/starfarer/combat/CombatFleetManager", var24, "Ljava/util/Set;"),
            "lookup inputs"
         );
         int var15 = loop(var10, 5, var6, 28);
         int var16 = loop(var14, 2, var6, 15);
         CollisionGridPatch.need(
            v((AbstractInsnNode)var10.get(12), 25, var15)
               && f((AbstractInsnNode)var10.get(13), 180, var6, null, "Lcom/fs/starfarer/combat/entities/Ship;")
               && v((AbstractInsnNode)var10.get(14), 25, 1)
               && jumps((AbstractInsnNode)var10.get(15), 166, (AbstractInsnNode)var10.get(18))
               && returns(var10, 16, var15)
               && v((AbstractInsnNode)var10.get(18), 25, 1)
               && CollisionGridPatch.call((AbstractInsnNode)var10.get(19), 182, "com/fs/starfarer/combat/entities/Ship", "getWing", "()L" + var12 + ";")
               && jumps((AbstractInsnNode)var10.get(20), 198, (AbstractInsnNode)var10.get(28))
               && v((AbstractInsnNode)var10.get(21), 25, 1)
               && CollisionGridPatch.call((AbstractInsnNode)var10.get(22), 182, "com/fs/starfarer/combat/entities/Ship", "getWing", "()L" + var12 + ";"),
            "ship and wing identity branches"
         );
         CollisionGridPatch.need(
            v((AbstractInsnNode)var10.get(23), 25, var15)
               && f((AbstractInsnNode)var10.get(24), 180, var6, null, "L" + var12 + ";")
               && jumps((AbstractInsnNode)var10.get(25), 166, (AbstractInsnNode)var10.get(28))
               && returns(var10, 26, var15),
            "wing identity branch"
         );
         String var17 = ((FieldInsnNode)var10.get(13)).name;
         String var18 = ((FieldInsnNode)var10.get(24)).name;
         CollisionGridPatch.need(
            v((AbstractInsnNode)var14.get(9), 25, 1)
               && v((AbstractInsnNode)var14.get(10), 25, var16)
               && f((AbstractInsnNode)var14.get(11), 180, var6, var18, "L" + var12 + ";")
               && jumps((AbstractInsnNode)var14.get(12), 166, (AbstractInsnNode)var14.get(15))
               && returns(var14, 13, var16),
            "direct wing identity branch"
         );
         CollisionGridPatch.need(
            var1.fields.stream().filter(var1x -> var1x.name.equals(var24) && var1x.desc.equals("Ljava/util/Set;") && (var1x.access & 8) == 0).count() == 1L,
            "set field"
         );
         ArrayList var19 = new ArrayList();

         for (MethodNode var21 : var1.methods) {
            List var22 = CollisionGridPatch.ops(var21);

            for (int var23 = 0; var23 < var22.size(); var23++) {
               if (f((AbstractInsnNode)var22.get(var23), 181, "com/fs/starfarer/combat/CombatFleetManager", var24, "Ljava/util/Set;")) {
                  CollisionGridPatch.need(
                     var21.name.equals("<init>")
                        && var23 >= 4
                        && v((AbstractInsnNode)var22.get(var23 - 4), 25, 0)
                        && CollisionGridPatch.type((AbstractInsnNode)var22.get(var23 - 3), 187, "java/util/LinkedHashSet")
                        && ((AbstractInsnNode)var22.get(var23 - 2)).getOpcode() == 89
                        && CollisionGridPatch.call((AbstractInsnNode)var22.get(var23 - 1), 183, "java/util/LinkedHashSet", "<init>", "()V"),
                     "set initialization"
                  );
                  var19.add(new FleetManagerDeployedIndexPatch.Init(var21, (TypeInsnNode)var22.get(var23 - 3), (MethodInsnNode)var22.get(var23 - 1)));
               }
            }
         }

         CollisionGridPatch.need(!var19.isEmpty(), "no set initializations");
         return new FleetManagerDeployedIndexPatch.Sites(var25, var13, var6, var17, var18, var24, var12, var19);
      }
   }

   private static boolean returns(List<AbstractInsnNode> var0, int var1, int var2) {
      return v((AbstractInsnNode)var0.get(var1), 25, var2) && ((AbstractInsnNode)var0.get(var1 + 1)).getOpcode() == 176;
   }

   private static boolean endsNull(List<AbstractInsnNode> var0, int var1) {
      return ((AbstractInsnNode)var0.get(var1)).getOpcode() == 1 && ((AbstractInsnNode)var0.get(var1 + 1)).getOpcode() == 176;
   }

   private static int loop(List<AbstractInsnNode> var0, int var1, String var2, int var3) {
      CollisionGridPatch.need(CollisionGridPatch.call((AbstractInsnNode)var0.get(var1), 185, "java/util/Set", "iterator", "()Ljava/util/Iterator;"), "iterator");
      int var4 = slot((AbstractInsnNode)var0.get(var1 + 1), 58);
      CollisionGridPatch.need(
         jumps((AbstractInsnNode)var0.get(var1 + 2), 167, (AbstractInsnNode)var0.get(var3))
            && v((AbstractInsnNode)var0.get(var1 + 3), 25, var4)
            && CollisionGridPatch.call((AbstractInsnNode)var0.get(var1 + 4), 185, "java/util/Iterator", "next", "()Ljava/lang/Object;")
            && CollisionGridPatch.type((AbstractInsnNode)var0.get(var1 + 5), 192, var2)
            && v((AbstractInsnNode)var0.get(var3), 25, var4)
            && CollisionGridPatch.call((AbstractInsnNode)var0.get(var3 + 1), 185, "java/util/Iterator", "hasNext", "()Z")
            && jumps((AbstractInsnNode)var0.get(var3 + 2), 154, (AbstractInsnNode)var0.get(var1 + 3))
            && endsNull(var0, var3 + 3),
         "identity iterator loop"
      );
      return slot((AbstractInsnNode)var0.get(var1 + 6), 58);
   }

   @Override
   public MatchPlan inspectDependencies(ClassLoader var1, ClassNode var2, MatchPlan var3) {
      try {
         CollisionGridPatch.need(var1 != null, "missing loader for Ship.getWing dependency");
         FleetManagerDeployedIndexPatch.Sites var4 = this.sites(var2, false);
         ClassNode var5 = AiThreatEvalFastloopPatch.dependency(var1, "com/fs/starfarer/combat/entities/Ship");
         MethodNode var6 = CollisionGridPatch.method(var5, "getWing", "()L" + var4.wingType + ";");
         List var7 = CollisionGridPatch.ops(var6);
         CollisionGridPatch.need(
            (var6.access & 1320) == 0
               && var6.tryCatchBlocks.isEmpty()
               && var7.size() == 3
               && v((AbstractInsnNode)var7.get(0), 25, 0)
               && f((AbstractInsnNode)var7.get(1), 180, "com/fs/starfarer/combat/entities/Ship", null, "L" + var4.wingType + ";")
               && ((AbstractInsnNode)var7.get(2)).getOpcode() == 176,
            "Ship.getWing must be a pure field getter"
         );
         FieldInsnNode var8 = (FieldInsnNode)var7.get(1);
         CollisionGridPatch.need(
            var5.fields.stream().filter(var1x -> var1x.name.equals(var8.name) && var1x.desc.equals(var8.desc) && (var1x.access & 72) == 0).count() == 1L,
            "Ship.getWing field not plain instance state"
         );
         return var3;
      } catch (Exception var9) {
         return MatchPlan.miss(this.id + ": " + var9.getMessage());
      }
   }

   @Override
   public void apply(ClassNode var1, MatchPlan var2) {
      FleetManagerDeployedIndexPatch.Sites var3 = this.sites(var1, false);

      for (FleetManagerDeployedIndexPatch.Init var5 : var3.inits) {
         InsnList var6 = var5.method.instructions;
         var6.remove(real(var5.allocation.getNext()));
         var6.remove(var5.allocation);
         if (this.workerSafe) {
            var6.insertBefore(var5.ctor, ld(0));
         }

         var6.set(
            var5.ctor,
            new MethodInsnNode(
               184,
               "io/combatturbo/agent/DeployedMemberIndexSet",
               "newSet",
               this.workerSafe ? "(Ljava/lang/Object;)Ljava/util/Set;" : "()Ljava/util/Set;",
               false
            )
         );
      }

      if (this.workerSafe) {
         for (MethodNode var8 : var1.methods) {
            if (needsMonitor(var3, var8)) {
               var8.access |= 32;
            }
         }
      }

      this.prefix(var3, var3.ship, true);
      this.prefix(var3, var3.wing, false);
   }

   private void prefix(FleetManagerDeployedIndexPatch.Sites var1, MethodNode var2, boolean var3) {
      int var4 = var2.maxLocals;
      int var5 = var4 + 1;
      int var6 = var4 + 2;
      int var7 = var4 + 3;
      int var8 = var4 + 4;
      List var9 = var3 ? CollisionGridPatch.ops(var2) : List.of();
      LabelNode var10 = new LabelNode();
      LabelNode var11 = new LabelNode();
      LabelNode var12 = new LabelNode();
      LabelNode var13 = new LabelNode();
      InsnList var14 = new InsnList();
      if (var3) {
         var14.add(
            seq(
               new AbstractInsnNode[]{
                  ld(1),
                  new JumpInsnNode(198, var10),
                  ld(1),
                  virtual("java/lang/Object", "getClass", "()Ljava/lang/Class;"),
                  new LdcInsnNode(Type.getObjectType("com/fs/starfarer/combat/entities/Ship")),
                  new JumpInsnNode(166, var10),
                  ld(2)
               }
            )
         );
      } else {
         var14.add(seq(new AbstractInsnNode[]{ld(0), fld(180, "com/fs/starfarer/combat/CombatFleetManager", var1.field, "Ljava/util/Set;")}));
      }

      var14.add(
         seq(
            new AbstractInsnNode[]{
               new VarInsnNode(58, var4),
               ld(var4),
               new TypeInsnNode(193, "io/combatturbo/agent/DeployedMemberIndexSet"),
               new JumpInsnNode(153, var10),
               ld(var4),
               new TypeInsnNode(192, "io/combatturbo/agent/DeployedMemberIndexSet"),
               new VarInsnNode(58, var4),
               ld(var4),
               virtual("io/combatturbo/agent/DeployedMemberIndexSet", "needsRebuild", "()Z"),
               new JumpInsnNode(153, var11),
               ld(var4),
               virtual("io/combatturbo/agent/DeployedMemberIndexSet", "beginRebuild", "()V"),
               ld(var4),
               virtual("io/combatturbo/agent/DeployedMemberIndexSet", "iterator", "()Ljava/util/Iterator;"),
               new VarInsnNode(58, var5),
               var12,
               ld(var5),
               iface("java/util/Iterator", "hasNext", "()Z"),
               new JumpInsnNode(153, var13),
               ld(var5),
               iface("java/util/Iterator", "next", "()Ljava/lang/Object;"),
               new VarInsnNode(58, var6),
               ld(var6),
               new TypeInsnNode(193, var1.member),
               new JumpInsnNode(153, var10),
               ld(var6),
               new TypeInsnNode(192, var1.member),
               new VarInsnNode(58, var6),
               ld(var4),
               ld(var6),
               ld(var6),
               fld(180, var1.member, var1.shipKey, "Lcom/fs/starfarer/combat/entities/Ship;"),
               ld(var6),
               fld(180, var1.member, var1.wingKey, "L" + var1.wingType + ";"),
               virtual("io/combatturbo/agent/DeployedMemberIndexSet", "indexEntry", "(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)V"),
               new JumpInsnNode(167, var12),
               var13,
               ld(var4),
               virtual("io/combatturbo/agent/DeployedMemberIndexSet", "finishRebuild", "()V"),
               var11
            }
         )
      );
      if (var3) {
         LabelNode var15 = new LabelNode();
         LabelNode var16 = new LabelNode();
         LabelNode var17 = new LabelNode();
         var14.add(
            seq(
               new AbstractInsnNode[]{
                  ld(var4),
                  ld(1),
                  virtual("io/combatturbo/agent/DeployedMemberIndexSet", "lookupShip", "(Ljava/lang/Object;)Ljava/lang/Object;"),
                  new VarInsnNode(58, var7),
                  ld(1),
                  virtual("com/fs/starfarer/combat/entities/Ship", "getWing", "()L" + var1.wingType + ";"),
                  new VarInsnNode(58, var8),
                  ld(var8),
                  new JumpInsnNode(198, var15),
                  ld(var4),
                  ld(var8),
                  virtual("io/combatturbo/agent/DeployedMemberIndexSet", "lookupWing", "(Ljava/lang/Object;)Ljava/lang/Object;"),
                  new VarInsnNode(58, var8),
                  ld(var7),
                  new JumpInsnNode(198, var16),
                  ld(var8),
                  new JumpInsnNode(198, var15),
                  ld(var7),
                  ld(var8),
                  new JumpInsnNode(166, var10),
                  var15,
                  ld(var7),
                  new JumpInsnNode(167, var17),
                  var16,
                  ld(var8),
                  var17
               }
            )
         );
      } else {
         var14.add(
            seq(
               new AbstractInsnNode[]{
                  ld(var4), ld(1), virtual("io/combatturbo/agent/DeployedMemberIndexSet", "lookupWing", "(Ljava/lang/Object;)Ljava/lang/Object;")
               }
            )
         );
      }

      var14.add(seq(new AbstractInsnNode[]{new TypeInsnNode(192, var1.member), op(176), var10}));
      if (var3) {
         this.appendOrdinaryFallback(var1, var2, var14, var9, var4 + 5, var4 + 6);
      }

      var2.instructions.insert(var14);
   }

   private void appendOrdinaryFallback(
      FleetManagerDeployedIndexPatch.Sites var1, MethodNode var2, InsnList var3, List<AbstractInsnNode> var4, int var5, int var6
   ) {
      LabelNode var7 = new LabelNode();
      LabelNode var8 = new LabelNode();
      var3.add(
         seq(
            new AbstractInsnNode[]{
               op(3),
               new VarInsnNode(54, var5),
               op(1),
               new VarInsnNode(58, var6),
               ld(1),
               new JumpInsnNode(198, var7),
               ld(2),
               new JumpInsnNode(198, var7),
               ld(1),
               virtual("java/lang/Object", "getClass", "()Ljava/lang/Class;"),
               new LdcInsnNode(Type.getObjectType("com/fs/starfarer/combat/entities/Ship")),
               new JumpInsnNode(166, var7)
            }
         )
      );

      for (String var10 : List.of("java/util/LinkedHashSet", "java/util/HashSet", "io/combatturbo/agent/DeployedMemberIndexSet")) {
         var3.add(
            seq(
               new AbstractInsnNode[]{
                  ld(2),
                  virtual("java/lang/Object", "getClass", "()Ljava/lang/Class;"),
                  new LdcInsnNode(Type.getObjectType(var10)),
                  new JumpInsnNode(165, var8)
               }
            )
         );
      }

      var3.add(seq(new AbstractInsnNode[]{new JumpInsnNode(167, var7), var8, op(4), new VarInsnNode(54, var5), var7}));
      LabelNode var13 = new LabelNode();
      LabelNode var14 = new LabelNode();
      LabelNode var11 = new LabelNode();
      LabelNode var12 = ((JumpInsnNode)var4.get(20)).label;
      var2.instructions
         .insertBefore(
            (AbstractInsnNode)var4.get(18),
            seq(
               new AbstractInsnNode[]{
                  new VarInsnNode(21, var5),
                  new JumpInsnNode(153, var13),
                  new VarInsnNode(21, var5),
                  op(5),
                  new JumpInsnNode(159, var14),
                  ld(1),
                  virtual("com/fs/starfarer/combat/entities/Ship", "getWing", "()L" + var1.wingType + ";"),
                  new VarInsnNode(58, var6),
                  op(5),
                  new VarInsnNode(54, var5),
                  var14,
                  ld(var6),
                  new JumpInsnNode(198, var12),
                  ld(var6),
                  new JumpInsnNode(167, var11),
                  var13
               }
            )
         );
      var2.instructions.insertBefore((AbstractInsnNode)var4.get(23), var11);
   }

   static boolean needsMonitor(FleetManagerDeployedIndexPatch.Sites var0, MethodNode var1) {
      return var1 == var0.ship
         || var1 == var0.wing
         || !var1.name.startsWith("<")
            && (var1.access & 8) == 0
            && CollisionGridPatch.ops(var1)
               .stream()
               .anyMatch(var1x -> f(var1x, 180, "com/fs/starfarer/combat/CombatFleetManager", var0.field, "Ljava/util/Set;"));
   }

   @Override
   int expectedMethodAccess(ClassNode var1, MethodNode var2) {
      if (!this.workerSafe) {
         return var2.access;
      } else {
         FleetManagerDeployedIndexPatch.Sites var3 = this.sites(var1, false);
         return needsMonitor(var3, var2) ? var2.access | 32 : var2.access;
      }
   }

   @Override
   public boolean postVerify(ClassNode var1, ClassNode var2) {
      if (!super.postVerify(var1, var2)) {
         return false;
      } else {
         try {
            ClassNode var3 = new ClassNode();
            var1.accept(var3);
            FleetManagerDeployedIndexPatch.Sites var4 = this.sites(var3, false);
            this.apply(var3, MatchPlan.hit(this.id(), "verify"));
            HashSet var5 = new HashSet<>(List.of(var4.ship, var4.wing));

            for (FleetManagerDeployedIndexPatch.Init var7 : var4.inits) {
               var5.add(var7.method);
            }

            for (int var9 = 0; var9 < var3.methods.size(); var9++) {
               MethodNode var10 = var3.methods.get(var9);
               if (var5.contains(var10) && (var10.access != var2.methods.get(var9).access || !code(var10).equals(code(var2.methods.get(var9))))) {
                  return false;
               }
            }

            return true;
         } catch (IndexOutOfBoundsException | CollisionGridPatch.Drift var8) {
            return false;
         }
      }
   }

   private static List<String> code(MethodNode var0) {
      List<AbstractInsnNode> var1 = CollisionGridPatch.ops(var0);
      ArrayList var2 = new ArrayList();

      for (AbstractInsnNode var4 : var1) {
         String var5 = var4.getOpcode() + "";
         if (var4 instanceof VarInsnNode var6) {
            var5 = var5 + ":" + var6.var;
         } else if (var4 instanceof FieldInsnNode var7) {
            var5 = var5 + ":" + var7.owner + ":" + var7.name + ":" + var7.desc;
         } else if (var4 instanceof MethodInsnNode var8) {
            var5 = var5 + ":" + var8.owner + ":" + var8.name + ":" + var8.desc + ":" + var8.itf;
         } else if (var4 instanceof TypeInsnNode var9) {
            var5 = var5 + ":" + var9.desc;
         } else if (var4 instanceof JumpInsnNode var10) {
            var5 = var5 + ":" + var1.indexOf(real(var10.label));
         } else if (var4 instanceof LdcInsnNode var11) {
            var5 = var5 + ":" + var11.cst;
         } else if (var4 instanceof IntInsnNode var12) {
            var5 = var5 + ":" + var12.operand;
         }

         var2.add(var5);
      }

      return var2;
   }

   record Init(MethodNode method, TypeInsnNode allocation, MethodInsnNode ctor) {
   }

   record Sites(
      MethodNode ship,
      MethodNode wing,
      String member,
      String shipKey,
      String wingKey,
      String field,
      String wingType,
      List<FleetManagerDeployedIndexPatch.Init> inits
   ) {
   }
}
