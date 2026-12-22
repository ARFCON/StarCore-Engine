package io.combatturbo.agent;

import io.combatturbo.agent.ai.ThreatShipSnapshot;
import io.combatturbo.shaded.org.objectweb.asm.Type;
import io.combatturbo.shaded.org.objectweb.asm.tree.AbstractInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.ClassNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.FieldNode;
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
import io.combatturbo.shaded.org.objectweb.asm.tree.VarInsnNode;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;

public final class ThreatShipSnapshotPatch implements CombatPatch {
   static final String ID = "fighter-ai-leader-threat-snapshot";
   static final String D = "com/fs/starfarer/combat/ai/D";
   static final String OO8 = "com/fs/starfarer/combat/ai/ooOO";
   static final String OO10 = "com/fs/starfarer/combat/ai/Object";
   static final String ENGINE = "com/fs/starfarer/combat/CombatEngine";
   static final String SHIP = "com/fs/starfarer/combat/entities/Ship";
   static final String SD = "Lcom/fs/starfarer/combat/entities/Ship;";
   static final String REPO = "com/fs/util/container/repo/ObjectRepository";
   static final String RLIST = "(Ljava/lang/Class;)Ljava/util/List;";
   static final String GET_OBJECTS = "()Lcom/fs/util/container/repo/ObjectRepository;";
   static final String LD = "Lcom/fs/starfarer/combat/ai/D;";
   static final String D_STATIC_DESC = "(Lcom/fs/starfarer/combat/entities/Ship;FLcom/fs/starfarer/combat/ai/D;)F";
   static final String OO8_DESC = "(FFFLcom/fs/starfarer/combat/ai/ooOO$o;)V";
   static final String OO10_DESC = "(FFFLcom/fs/starfarer/combat/ai/Object$o;)V";
   static final String SNAPSHOT = "io/combatturbo/agent/ai/ThreatShipSnapshot";
   static final String QUERY = "(Ljava/lang/Object;Ljava/lang/Object;FIZ)Ljava/util/List;";
   static final String D_OWN = "o00000";
   static final String OO_OWN_RC10 = "Ò00000";
   static final String OO_OWN_RC8 = "new";
   static final float PREFIX_RADIUS = 10000.0F;

   @Override
   public String id() {
      return "fighter-ai-leader-threat-snapshot";
   }

   @Override
   public String description() {
      return "Index stock ship threat scans in an owner-published per-frame snapshot";
   }

   @Override
   public boolean defaultEnabled() {
      return true;
   }

   @Override
   public boolean targetCandidateFilter(String var1) {
      VersionProfile var2 = VersionProfile.current();
      return var2 == VersionProfile.UNKNOWN
         ? false
         : "com/fs/starfarer/combat/ai/D".equals(var1)
            || (var2.isRc10() ? "com/fs/starfarer/combat/ai/Object" : "com/fs/starfarer/combat/ai/ooOO").equals(var1);
   }

   private static long countAll(ClassNode var0, Predicate<AbstractInsnNode> var1) {
      return var0.methods.stream().mapToLong(var1x -> ShapePatch.count(CollisionGridPatch.ops(var1x), var1)).sum();
   }

   private static boolean hasPrefixSite(MethodNode var0, boolean var1) {
      List var2 = CollisionGridPatch.ops(var0);
      long var3 = ShapePatch.count(
         var2,
         var0x -> CollisionGridPatch.call(var0x, 182, "com/fs/starfarer/combat/CombatEngine", "getObjects", "()Lcom/fs/util/container/repo/ObjectRepository;")
      );
      if (var3 != 1L) {
         return false;
      } else {
         int var5 = CollisionGridPatch.one(
            var2,
            var0x -> CollisionGridPatch.call(
               var0x, 182, "com/fs/starfarer/combat/CombatEngine", "getObjects", "()Lcom/fs/util/container/repo/ObjectRepository;"
            ),
            "getObjects"
         );
         long var6 = ShapePatch.count(
            var2,
            var0x -> CollisionGridPatch.call(
               var0x, 184, "io/combatturbo/agent/ai/ThreatShipSnapshot", "tryQuery", "(Ljava/lang/Object;Ljava/lang/Object;FIZ)Ljava/util/List;"
            )
         );
         if (var1) {
            return var6 == 1L;
         } else {
            return var6 != 0L
               ? false
               : var5 + 3 < var2.size()
                  && var2.get(var5 + 1) instanceof LdcInsnNode var10
                  && var10.cst instanceof Type var9
                  && "Lcom/fs/starfarer/combat/entities/Ship;".equals(var9.getDescriptor())
                  && CollisionGridPatch.call(
                     (AbstractInsnNode)var2.get(var5 + 2), 182, "com/fs/util/container/repo/ObjectRepository", "getList", "(Ljava/lang/Class;)Ljava/util/List;"
                  )
                  && var2.get(var5 + 3) instanceof VarInsnNode var8
                  && var8.getOpcode() == 58;
         }
      }
   }

   private static int engineSlot(List<AbstractInsnNode> var0) {
      int var1 = CollisionGridPatch.one(
         var0,
         var0x -> CollisionGridPatch.call(var0x, 184, "com/fs/starfarer/combat/CombatEngine", "getInstance", "()Lcom/fs/starfarer/combat/CombatEngine;"),
         "CombatEngine.getInstance"
      );
      CollisionGridPatch.need(var1 + 1 < var0.size(), "engine local store");
      return ShapePatch.slot((AbstractInsnNode)var0.get(var1 + 1), 58);
   }

   private static boolean readsOwner(AbstractInsnNode var0) {
      return CollisionGridPatch.call(var0, 182, "com/fs/starfarer/combat/entities/Ship", "getOwner", "()I") && !((MethodInsnNode)var0).itf;
   }

   private static String ownField(ThreatShipSnapshotPatch.Scan var0) {
      return var0 == ThreatShipSnapshotPatch.Scan.D_INSTANCE ? "o00000" : (VersionProfile.current().isRc10() ? "Ò00000" : "new");
   }

   private static int ownerSlot(MethodNode var0, List<AbstractInsnNode> var1, int var2, ClassNode var3, ThreatShipSnapshotPatch.Scan var4) {
      int var5 = CollisionGridPatch.one(var1.subList(0, var2), ThreatShipSnapshotPatch::readsOwner, "entry Ship.getOwner");
      CollisionGridPatch.need(var5 + 1 < var2, "owner store before getObjects");
      if (var4 == ThreatShipSnapshotPatch.Scan.D_STATIC) {
         CollisionGridPatch.need(var5 >= 1 && ShapePatch.v((AbstractInsnNode)var1.get(var5 - 1), 25, 0), "owner comes from ship parameter");
      } else {
         CollisionGridPatch.need(
            var5 >= 2
               && ShapePatch.v((AbstractInsnNode)var1.get(var5 - 2), 25, 0)
               && ShapePatch.f((AbstractInsnNode)var1.get(var5 - 1), 180, var3.name, ownField(var4), "Lcom/fs/starfarer/combat/entities/Ship;"),
            "owner comes from this ship field"
         );
      }

      int var6 = ShapePatch.slot((AbstractInsnNode)var1.get(var5 + 1), 54);
      CollisionGridPatch.need(var6 >= 0, "owner local");
      int var7 = var0.instructions.indexOf((AbstractInsnNode)var1.get(var5 + 1));
      int var8 = var0.instructions.indexOf((AbstractInsnNode)var1.get(var2));
      if (var2 + 1 < var1.size() && ((AbstractInsnNode)var1.get(var2 + 1)).getOpcode() == 89) {
         int var9 = CollisionGridPatch.one(
            var1,
            var0x -> CollisionGridPatch.call(
               var0x, 184, "io/combatturbo/agent/ai/ThreatShipSnapshot", "tryQuery", "(Ljava/lang/Object;Ljava/lang/Object;FIZ)Ljava/util/List;"
            ),
            "guarded query"
         );
         CollisionGridPatch.need(var9 > var2, "query after getObjects");
         var8 = var0.instructions.indexOf((AbstractInsnNode)var1.get(var9));
      }

      CollisionGridPatch.need(var0.tryCatchBlocks.isEmpty(), "owner prefix must not be handler-covered");

      for (int var16 = 0; var16 < var1.size(); var16++) {
         AbstractInsnNode var10 = (AbstractInsnNode)var1.get(var16);
         int var11 = var10.getOpcode();
         int var12 = var0.instructions.indexOf(var10);
         if (var12 <= var7) {
            CollisionGridPatch.need(
               !(var10 instanceof JumpInsnNode)
                  && !(var10 instanceof TableSwitchInsnNode)
                  && !(var10 instanceof LookupSwitchInsnNode)
                  && var11 != 191
                  && var11 != 169
                  && (var11 < 172 || var11 > 177),
               "nonlinear entry before owner store"
            );
         }

         CollisionGridPatch.need(var11 != 168 && var11 != 169, "unproven subroutine return into owner prefix");
         if (var12 > var7 && var12 <= var8) {
            if (var10 instanceof IincInsnNode var13) {
               CollisionGridPatch.need(var13.var != var6, "owner incremented");
            }

            if (var10 instanceof VarInsnNode var17 && var11 >= 54 && var11 <= 58) {
               CollisionGridPatch.need(var17.var != var6 && (var11 != 55 && var11 != 57 || var17.var + 1 != var6), "owner local overwritten");
            }
         }

         if (var10 instanceof JumpInsnNode var18) {
            checkOwnerEdge(var0, var12, var18.label, var7, var8);
         }

         if (var10 instanceof TableSwitchInsnNode var19) {
            checkOwnerEdge(var0, var12, var19.dflt, var7, var8);

            for (LabelNode var15 : var19.labels) {
               checkOwnerEdge(var0, var12, var15, var7, var8);
            }
         }

         if (var10 instanceof LookupSwitchInsnNode var20) {
            checkOwnerEdge(var0, var12, var20.dflt, var7, var8);

            for (LabelNode var22 : var20.labels) {
               checkOwnerEdge(var0, var12, var22, var7, var8);
            }
         }
      }

      return var6;
   }

   private static void checkOwnerEdge(MethodNode var0, int var1, LabelNode var2, int var3, int var4) {
      Object var5 = var2;

      while (var5 != null && ((AbstractInsnNode)var5).getOpcode() < 0) {
         var5 = ((AbstractInsnNode)var5).getNext();
      }

      int var6 = var5 == null ? -1 : var0.instructions.indexOf((AbstractInsnNode)var5);
      CollisionGridPatch.need(var6 >= 0, "missing branch target");
      CollisionGridPatch.need(var6 > var4 || var6 > var3 && var1 > var3 && var1 <= var4, "external entry or jump into owner definition");
   }

   private static void verifyPrefix(MethodNode var0, ClassNode var1, boolean var2, ThreatShipSnapshotPatch.Scan var3) {
      List var4 = CollisionGridPatch.ops(var0);
      int var5 = CollisionGridPatch.one(
         var4,
         var0x -> CollisionGridPatch.call(var0x, 182, "com/fs/starfarer/combat/CombatEngine", "getObjects", "()Lcom/fs/util/container/repo/ObjectRepository;"),
         "getObjects"
      );
      int var6 = engineSlot(var4);
      int var7 = ownerSlot(var0, var4, var5, var1, var3);
      CollisionGridPatch.need(ShapePatch.v((AbstractInsnNode)var4.get(var5 - 1), 25, var6), "getObjects engine receiver");
      CollisionGridPatch.need(
         ShapePatch.count(
               var4,
               var0x -> CollisionGridPatch.call(
                  var0x, 184, "io/combatturbo/agent/ai/ThreatShipSnapshot", "tryQuery", "(Ljava/lang/Object;Ljava/lang/Object;FIZ)Ljava/util/List;"
               )
            )
            == (var2 ? 1 : 0),
         "snapshot call count"
      );
      if (!var2) {
         CollisionGridPatch.need(
            var5 + 3 < var4.size()
               && var4.get(var5 + 1) instanceof LdcInsnNode var24
               && var24.cst instanceof Type var21
               && "Lcom/fs/starfarer/combat/entities/Ship;".equals(var21.getDescriptor()),
            "ship class literal"
         );
         CollisionGridPatch.need(
            CollisionGridPatch.call(
               (AbstractInsnNode)var4.get(var5 + 2), 182, "com/fs/util/container/repo/ObjectRepository", "getList", "(Ljava/lang/Class;)Ljava/util/List;"
            ),
            "repository getList"
         );
         CollisionGridPatch.need(var4.get(var5 + 3) instanceof VarInsnNode var22 && var22.getOpcode() == 58, "list store");
      } else {
         CollisionGridPatch.need(((AbstractInsnNode)var4.get(var5 + 1)).getOpcode() == 89, "preserve original repository receiver");
         int var8 = var5 + 2;
         if (var3 == ThreatShipSnapshotPatch.Scan.D_STATIC) {
            CollisionGridPatch.need(
               ShapePatch.v((AbstractInsnNode)var4.get(var8++), 25, 0) && ShapePatch.v((AbstractInsnNode)var4.get(var8++), 23, 1), "D static center/radius"
            );
         } else {
            CollisionGridPatch.need(
               ShapePatch.v((AbstractInsnNode)var4.get(var8++), 25, 0)
                  && ShapePatch.f((AbstractInsnNode)var4.get(var8++), 180, var1.name, ownField(var3), "Lcom/fs/starfarer/combat/entities/Ship;"),
               "instance center"
            );
            AbstractInsnNode var9 = (AbstractInsnNode)var4.get(var8++);
            CollisionGridPatch.need(
               var3 == ThreatShipSnapshotPatch.Scan.D_INSTANCE
                  ? var9 instanceof LdcInsnNode var10 && Float.valueOf(10000.0F).equals(var10.cst)
                  : ShapePatch.v(var9, 23, 3),
               "instance radius"
            );
         }

         CollisionGridPatch.need(
            ShapePatch.v((AbstractInsnNode)var4.get(var8++), 21, var7)
               && ((AbstractInsnNode)var4.get(var8++)).getOpcode() == (var3 == ThreatShipSnapshotPatch.Scan.D_STATIC ? 4 : 3)
               && CollisionGridPatch.call(
                  (AbstractInsnNode)var4.get(var8++),
                  184,
                  "io/combatturbo/agent/ai/ThreatShipSnapshot",
                  "tryQuery",
                  "(Ljava/lang/Object;Ljava/lang/Object;FIZ)Ljava/util/List;"
               ),
            "tryQuery arguments and descriptor"
         );
         CollisionGridPatch.need(((AbstractInsnNode)var4.get(var8++)).getOpcode() == 89, "duplicate nullable hit");
         AbstractInsnNode var23 = (AbstractInsnNode)var4.get(var8++);
         CollisionGridPatch.need(var23 instanceof JumpInsnNode && var23.getOpcode() == 199, "branch to hit");
         CollisionGridPatch.need(((AbstractInsnNode)var4.get(var8++)).getOpcode() == 87, "discard null on miss");
         CollisionGridPatch.need(
            var4.get(var8++) instanceof LdcInsnNode var26
               && Type.getType("Lcom/fs/starfarer/combat/entities/Ship;").equals(var26.cst)
               && CollisionGridPatch.call(
                  (AbstractInsnNode)var4.get(var8++), 182, "com/fs/util/container/repo/ObjectRepository", "getList", "(Ljava/lang/Class;)Ljava/util/List;"
               ),
            "original caller literal and virtual call"
         );
         AbstractInsnNode var27 = (AbstractInsnNode)var4.get(var8++);
         CollisionGridPatch.need(var27 instanceof JumpInsnNode && var27.getOpcode() == 167, "miss jumps to merge");
         CollisionGridPatch.need(
            target((JumpInsnNode)var23) == var4.get(var8)
               && ((AbstractInsnNode)var4.get(var8++)).getOpcode() == 95
               && ((AbstractInsnNode)var4.get(var8++)).getOpcode() == 87,
            "hit drops original receiver"
         );
         CollisionGridPatch.need(
            target((JumpInsnNode)var27) == var4.get(var8) && var4.get(var8) instanceof VarInsnNode var30 && var30.getOpcode() == 58,
            "both paths merge at original list store"
         );
      }
   }

   private static AbstractInsnNode target(JumpInsnNode var0) {
      Object var1 = var0.label;

      while (var1 != null && ((AbstractInsnNode)var1).getOpcode() < 0) {
         var1 = ((AbstractInsnNode)var1).getNext();
      }

      return (AbstractInsnNode)var1;
   }

   private static void verifyD(ClassNode var0, boolean var1) {
      CollisionGridPatch.need("com/fs/starfarer/combat/ai/D".equals(var0.name), "D class");
      CollisionGridPatch.need(
         countAll(
               var0,
               var0x -> CollisionGridPatch.call(var0x, 182, "com/fs/util/container/repo/ObjectRepository", "getList", "(Ljava/lang/Class;)Ljava/util/List;")
            )
            == 2L,
         "D getList(Ship) count"
      );
      List var2 = var0.methods.stream().filter(var1x -> var1x.desc.equals("(F)V") && (var1x.access & 8) == 0 && hasPrefixSite(var1x, var1)).toList();
      CollisionGridPatch.need(var2.size() == 1, "unique D prefix scan");
      MethodNode var3 = (MethodNode)var2.get(0);
      CollisionGridPatch.hasFlags(var3, 2);
      CollisionGridPatch.need(var3.tryCatchBlocks.isEmpty(), "D prefix scan handlers");
      verifyPrefix(var3, var0, var1, ThreatShipSnapshotPatch.Scan.D_INSTANCE);
      List var4 = var0.methods
         .stream()
         .filter(
            var1x -> var1x.desc.equals("(Lcom/fs/starfarer/combat/entities/Ship;FLcom/fs/starfarer/combat/ai/D;)F")
               && (var1x.access & 8) != 0
               && hasPrefixSite(var1x, var1)
         )
         .toList();
      CollisionGridPatch.need(var4.size() == 1, "unique D static prefix scan");
      MethodNode var5 = (MethodNode)var4.get(0);
      CollisionGridPatch.hasFlags(var5, 9);
      CollisionGridPatch.need(var5.tryCatchBlocks.isEmpty(), "D static prefix scan handlers");
      verifyPrefix(var5, var0, var1, ThreatShipSnapshotPatch.Scan.D_STATIC);
   }

   private static void verifyOo(ClassNode var0, boolean var1) {
      VersionProfile var2 = VersionProfile.current();
      CollisionGridPatch.need(var2 != VersionProfile.UNKNOWN, "known profile for incoming scan");
      boolean var3 = var2.isRc10();
      CollisionGridPatch.need(var0.name.equals(var3 ? "com/fs/starfarer/combat/ai/Object" : "com/fs/starfarer/combat/ai/ooOO"), "incoming class for profile");
      CollisionGridPatch.need(
         countAll(
               var0,
               var0x -> CollisionGridPatch.call(var0x, 182, "com/fs/util/container/repo/ObjectRepository", "getList", "(Ljava/lang/Class;)Ljava/util/List;")
            )
            == 1L,
         "incoming getList(Ship) count"
      );
      String var4 = var3 ? "(FFFLcom/fs/starfarer/combat/ai/Object$o;)V" : "(FFFLcom/fs/starfarer/combat/ai/ooOO$o;)V";
      List var5 = var0.methods.stream().filter(var2x -> var2x.desc.equals(var4) && (var2x.access & 8) == 0 && hasPrefixSite(var2x, var1)).toList();
      CollisionGridPatch.need(var5.size() == 1, "unique incoming prefix scan");
      MethodNode var6 = (MethodNode)var5.get(0);
      CollisionGridPatch.need((var6.access & 7) == 1, "incoming scan access");
      CollisionGridPatch.need(var6.tryCatchBlocks.isEmpty(), "incoming scan handlers");
      verifyPrefix(var6, var0, var1, ThreatShipSnapshotPatch.Scan.OO_INSTANCE);
   }

   private void verify(ClassNode var1, boolean var2) {
      CollisionGridPatch.need(this.targetCandidateFilter(var1.name), "target class for profile");
      if ("com/fs/starfarer/combat/ai/D".equals(var1.name)) {
         verifyD(var1, var2);
      } else {
         verifyOo(var1, var2);
      }
   }

   @Override
   public MatchPlan inspect(ClassNode var1) {
      try {
         this.verify(var1, false);
         return MatchPlan.hit("fighter-ai-leader-threat-snapshot", VersionProfile.current().name());
      } catch (IndexOutOfBoundsException | CollisionGridPatch.Drift var3) {
         return MatchPlan.miss("fighter-ai-leader-threat-snapshot: " + var3.getMessage());
      }
   }

   @Override
   public void apply(ClassNode var1, MatchPlan var2) {
      CollisionGridPatch.need(this.targetCandidateFilter(var1.name), "target class for profile");
      if ("com/fs/starfarer/combat/ai/D".equals(var1.name)) {
         verifyD(var1, false);

         for (MethodNode var4 : var1.methods) {
            if (hasPrefixSite(var4, false)) {
               if (var4.desc.equals("(F)V") && (var4.access & 8) == 0) {
                  replace(var4, ThreatShipSnapshotPatch.Scan.D_INSTANCE, var1);
               } else {
                  if (!var4.desc.equals("(Lcom/fs/starfarer/combat/entities/Ship;FLcom/fs/starfarer/combat/ai/D;)F") || (var4.access & 8) == 0) {
                     throw new CollisionGridPatch.Drift("unexpected D prefix method " + var4.name + var4.desc);
                  }

                  replace(var4, ThreatShipSnapshotPatch.Scan.D_STATIC, var1);
               }
            }
         }

         verifyD(var1, true);
      } else {
         verifyOo(var1, false);
         boolean var7 = VersionProfile.current().isRc10();
         String var8 = var7 ? "(FFFLcom/fs/starfarer/combat/ai/Object$o;)V" : "(FFFLcom/fs/starfarer/combat/ai/ooOO$o;)V";

         for (MethodNode var6 : var1.methods) {
            if (hasPrefixSite(var6, false)) {
               CollisionGridPatch.need(var6.desc.equals(var8) && (var6.access & 8) == 0, "incoming prefix method");
               replace(var6, ThreatShipSnapshotPatch.Scan.OO_INSTANCE, var1);
            }
         }

         verifyOo(var1, true);
      }
   }

   @Override
   public void onCommit(ClassLoader var1, String var2) {
      ThreatShipSnapshot.enable(var1, var2);
   }

   @Override
   public void onReject(ClassLoader var1, String var2) {
      ThreatShipSnapshot.disable(var1, var2);
   }

   private static InsnList replacement(ThreatShipSnapshotPatch.Scan var0, ClassNode var1, int var2) {
      InsnList var3 = var0 == ThreatShipSnapshotPatch.Scan.D_STATIC
         ? ShapePatch.seq(ShapePatch.ld(0), new VarInsnNode(23, 1))
         : ShapePatch.seq(
            ShapePatch.ld(0),
            ShapePatch.fld(180, var1.name, ownField(var0), "Lcom/fs/starfarer/combat/entities/Ship;"),
            (AbstractInsnNode)(var0 == ThreatShipSnapshotPatch.Scan.D_INSTANCE ? new LdcInsnNode(10000.0F) : new VarInsnNode(23, 3))
         );
      var3.add(new VarInsnNode(21, var2));
      var3.add(new InsnNode(var0 == ThreatShipSnapshotPatch.Scan.D_STATIC ? 4 : 3));
      var3.add(
         new MethodInsnNode(184, "io/combatturbo/agent/ai/ThreatShipSnapshot", "tryQuery", "(Ljava/lang/Object;Ljava/lang/Object;FIZ)Ljava/util/List;", false)
      );
      return var3;
   }

   private static void replace(MethodNode var0, ThreatShipSnapshotPatch.Scan var1, ClassNode var2) {
      List var3 = CollisionGridPatch.ops(var0);
      int var4 = CollisionGridPatch.one(
         var3,
         var0x -> CollisionGridPatch.call(var0x, 182, "com/fs/starfarer/combat/CombatEngine", "getObjects", "()Lcom/fs/util/container/repo/ObjectRepository;"),
         "getObjects"
      );
      AbstractInsnNode var5 = (AbstractInsnNode)var3.get(var4 + 1);
      AbstractInsnNode var6 = (AbstractInsnNode)var3.get(var4 + 2);
      CollisionGridPatch.need(var5 instanceof LdcInsnNode && var6 instanceof MethodInsnNode, "repository site nodes");
      guardVanillaSite(var0, var5, var6, replacement(var1, var2, ownerSlot(var0, var3, var4, var2, var1)));
   }

   static void guardVanillaSite(MethodNode var0, AbstractInsnNode var1, AbstractInsnNode var2, InsnList var3) {
      LabelNode var4 = new LabelNode();
      LabelNode var5 = new LabelNode();
      InsnList var6 = new InsnList();
      var6.add(new InsnNode(89));
      var6.add(var3);
      var6.add(new InsnNode(89));
      var6.add(new JumpInsnNode(199, var4));
      var6.add(new InsnNode(87));
      var0.instructions.insertBefore(var1, var6);
      var0.instructions.insert(var2, ShapePatch.seq(new JumpInsnNode(167, var5), var4, new InsnNode(95), new InsnNode(87), var5));
   }

   @Override
   public boolean postVerify(ClassNode var1) {
      try {
         this.verify(var1, true);
         return true;
      } catch (RuntimeException var3) {
         return false;
      }
   }

   @Override
   public boolean postVerify(ClassNode var1, ClassNode var2) {
      if (!this.postVerify(var2)) {
         return false;
      } else {
         try {
            CollisionGridPatch.need(var1.name.equals(var2.name), "class name");
            CollisionGridPatch.need(var1.fields.size() == var2.fields.size() && var1.methods.size() == var2.methods.size(), "member count");

            for (int var3 = 0; var3 < var1.fields.size(); var3++) {
               FieldNode var4 = var1.fields.get(var3);
               FieldNode var5 = var2.fields.get(var3);
               CollisionGridPatch.need(
                  var4.access == var5.access
                     && var4.name.equals(var5.name)
                     && var4.desc.equals(var5.desc)
                     && Objects.equals(var4.signature, var5.signature)
                     && Objects.equals(var4.value, var5.value),
                  "field unchanged " + var4.name
               );
            }

            for (int var8 = 0; var8 < var1.methods.size(); var8++) {
               MethodNode var9 = var1.methods.get(var8);
               MethodNode var10 = var2.methods.get(var8);
               CollisionGridPatch.need(
                  var9.name.equals(var10.name) && var9.desc.equals(var10.desc) && var9.access == var10.access, "method unchanged " + var9.name + var9.desc
               );
               if (hasPrefixSite(var10, true)) {
                  CollisionGridPatch.need(
                     ShapePatch.count(CollisionGridPatch.ops(var9), ThreatShipSnapshotPatch::readsOwner)
                        == ShapePatch.count(CollisionGridPatch.ops(var10), ThreatShipSnapshotPatch::readsOwner),
                     "Ship.getOwner invocation count changed " + var9.name + var9.desc
                  );
               }

               CollisionGridPatch.need(var9.tryCatchBlocks.size() == var10.tryCatchBlocks.size(), "handler count " + var9.name + var9.desc);

               for (int var6 = 0; var6 < var9.tryCatchBlocks.size(); var6++) {
                  CollisionGridPatch.need(
                     Objects.equals(var9.tryCatchBlocks.get(var6).type, var10.tryCatchBlocks.get(var6).type), "handler type " + var9.name + var9.desc
                  );
               }
            }

            return true;
         } catch (RuntimeException var7) {
            return false;
         }
      }
   }

   private static enum Scan {
      D_INSTANCE,
      D_STATIC,
      OO_INSTANCE;
   }
}
