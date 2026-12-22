package io.combatturbo.agent;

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
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

public final class AttackAIFastpathPatch extends ShapePatch {
   static final String TARGET = "com/fs/starfarer/combat/ai/attack/AttackAIModule";
   static final String SHIP = "com/fs/starfarer/combat/entities/Ship";
   static final String SD = "Lcom/fs/starfarer/combat/entities/Ship;";
   static final String DESC = "(ILcom/fs/starfarer/combat/entities/Ship;)Lcom/fs/starfarer/combat/ai/attack/A;";
   static final String WG = "com/fs/starfarer/combat/systems/WeaponGroup";
   static final String V = "org/lwjgl/util/vector/Vector2f";
   static final String VD = "Lorg/lwjgl/util/vector/Vector2f;";
   static final String RV = "Lorg/lwjgl/util/vector/ReadableVector2f;";
   static final String UT = "com/fs/starfarer/prototype/Utils";
   static final String LIST = "java/util/List";
   static final String SCRATCH = "io/combatturbo/agent/AttackVectorScratch";
   static final String ARRAY = "[Ljava/lang/Object;";

   public AttackAIFastpathPatch() {
      super("com/fs/starfarer/combat/ai/attack/AttackAIModule", "attack-ai-fastpath", "Reuse attack vector scratch and bypass weapon iterators");
   }

   static boolean invoke(AbstractInsnNode var0, int var1, String var2, String var3, String var4) {
      return var0 instanceof MethodInsnNode var5
         && var5.getOpcode() == var1
         && var5.owner.equals(var2)
         && (var3 == null || var5.name.equals(var3))
         && var5.desc.equals(var4);
   }

   static boolean isLocal(AbstractInsnNode var0, int var1) {
      return var0 instanceof VarInsnNode var2 && var2.var == var1;
   }

   static AttackAIFastpathPatch.Plan scan(ClassNode var0) {
      MethodNode var1 = attackMethod(var0);
      CollisionGridPatch.need(var1.access == 2 && var1.tryCatchBlocks.isEmpty(), "private attack shape");
      List var2 = CollisionGridPatch.ops(var1);
      int var3 = CollisionGridPatch.one(
         var2,
         var0x -> invoke(var0x, 182, "com/fs/starfarer/combat/entities/Ship", "getWeaponGroup", "(I)Lcom/fs/starfarer/combat/systems/WeaponGroup;"),
         "group getter"
      );
      CollisionGridPatch.need(
         v((AbstractInsnNode)var2.get(var3 - 3), 25, 0)
            && var2.get(var3 - 2) instanceof FieldInsnNode var4
            && f(var4, 180, "com/fs/starfarer/combat/ai/attack/AttackAIModule", null, "Lcom/fs/starfarer/combat/entities/Ship;")
            && v((AbstractInsnNode)var2.get(var3 - 1), 21, 1),
         "own ship origin"
      );
      String var32 = ((FieldInsnNode)var2.get(var3 - 2)).name;
      int var33 = slot((AbstractInsnNode)var2.get(var3 + 1), 58);
      List var6 = var0.methods.stream().filter(var0x -> var0x.name.equals("<init>")).toList();
      CollisionGridPatch.need(var6.size() == 1, "one constructor");
      MethodNode var7 = (MethodNode)var6.get(0);
      List var8 = CollisionGridPatch.ops(var7);
      int var9 = CollisionGridPatch.one(var8, var0x -> var0x.getOpcode() == 177, "constructor exit");
      CollisionGridPatch.need(
         var9 == var8.size() - 1
            && count(var8, var1x -> f(var1x, 181, "com/fs/starfarer/combat/ai/attack/AttackAIModule", var32, "Lcom/fs/starfarer/combat/entities/Ship;")) == 1L,
         "constructor ownership"
      );
      CollisionGridPatch.need(
         var0.fields
               .stream()
               .filter(
                  var1x -> var1x.name.equals(var32)
                     && var1x.desc.equals("Lcom/fs/starfarer/combat/entities/Ship;")
                     && (var1x.access & 72) == 0
                     && (var1x.access & 2) != 0
               )
               .count()
            == 1L,
         "private own field"
      );

      for (MethodNode var11 : var0.methods) {
         if (var11 != var7) {
            CollisionGridPatch.need(
               count(
                     CollisionGridPatch.ops(var11),
                     var1x -> f(var1x, 181, "com/fs/starfarer/combat/ai/attack/AttackAIModule", var32, "Lcom/fs/starfarer/combat/entities/Ship;")
                  )
                  == 0L,
               "mutable own field"
            );
         }
      }

      ArrayList<Integer> var34 = new ArrayList<>();

      for (int var35 = 0; var35 < var2.size(); var35++) {
         if (CollisionGridPatch.type((AbstractInsnNode)var2.get(var35), 187, "org/lwjgl/util/vector/Vector2f")) {
            var34.add(var35);
         }
      }

      int var36 = -1;
      int var12 = -1;
      int var13 = -1;
      int var14 = -1;
      int var15 = -1;
      int var16 = -1;

      for (int var18 : var34) {
         if (var18 >= 5
            && var18 + 41 < var2.size()
            && getterPair(var2, var18 - 5, var32, "getLocation")
            && defaultNew(var2, var18)
            && sub((AbstractInsnNode)var2.get(var18 + 3))) {
            int var19 = slot((AbstractInsnNode)var2.get(var18 + 4), 58);
            int var20 = var18 + 13;
            int var21 = var20 + 5;
            CollisionGridPatch.need(
               v((AbstractInsnNode)var2.get(var18 + 5), 25, var19)
                  && normalise((AbstractInsnNode)var2.get(var18 + 6))
                  && ((AbstractInsnNode)var2.get(var18 + 7)).getOpcode() == 87
                  && getterPair(var2, var18 + 8, var32, "getVelocity")
                  && defaultNew(var2, var20)
                  && sub((AbstractInsnNode)var2.get(var20 + 3)),
               "location/velocity sequence"
            );
            int var22 = slot((AbstractInsnNode)var2.get(var20 + 4), 58);
            CollisionGridPatch.need(
               CollisionGridPatch.type((AbstractInsnNode)var2.get(var21), 187, "org/lwjgl/util/vector/Vector2f")
                  && ((AbstractInsnNode)var2.get(var21 + 1)).getOpcode() == 89
                  && v((AbstractInsnNode)var2.get(var21 + 2), 25, var22)
                  && invoke(
                     (AbstractInsnNode)var2.get(var21 + 3), 183, "org/lwjgl/util/vector/Vector2f", "<init>", "(Lorg/lwjgl/util/vector/ReadableVector2f;)V"
                  )
                  && normalise((AbstractInsnNode)var2.get(var21 + 4))
                  && ((MethodInsnNode)var2.get(var18 + 6)).name.equals(((MethodInsnNode)var2.get(var21 + 4)).name),
               "normalization copy"
            );
            int var23 = slot((AbstractInsnNode)var2.get(var21 + 5), 58);
            CollisionGridPatch.need(
               var19 != var22
                  && var19 != var23
                  && var22 != var23
                  && var19 > var33
                  && var22 > var33
                  && var23 > var33
                  && v((AbstractInsnNode)var2.get(var21 + 6), 25, var19)
                  && v((AbstractInsnNode)var2.get(var21 + 7), 25, var23)
                  && invoke(
                     (AbstractInsnNode)var2.get(var21 + 8),
                     184,
                     "org/lwjgl/util/vector/Vector2f",
                     "dot",
                     "(Lorg/lwjgl/util/vector/Vector2f;Lorg/lwjgl/util/vector/Vector2f;)F"
                  ),
               "vector dot"
            );
            int var24 = slot((AbstractInsnNode)var2.get(var21 + 9), 56);
            int var25 = slot((AbstractInsnNode)var2.get(var21 + 13), 56);
            CollisionGridPatch.need(
               v((AbstractInsnNode)var2.get(var21 + 10), 25, 2)
                  && invoke(
                     (AbstractInsnNode)var2.get(var21 + 11), 182, "com/fs/starfarer/combat/entities/Ship", "getVelocity", "()Lorg/lwjgl/util/vector/Vector2f;"
                  )
                  && invoke((AbstractInsnNode)var2.get(var21 + 12), 182, "org/lwjgl/util/vector/Vector2f", "length", "()F")
                  && ((AbstractInsnNode)var2.get(var21 + 14)).getOpcode() == 12
                  && v((AbstractInsnNode)var2.get(var21 + 15), 23, var24)
                  && invoke((AbstractInsnNode)var2.get(var21 + 16), 184, "java/lang/Math", "abs", "(F)F")
                  && ((AbstractInsnNode)var2.get(var21 + 17)).getOpcode() == 102
                  && v((AbstractInsnNode)var2.get(var21 + 18), 23, var25)
                  && ((AbstractInsnNode)var2.get(var21 + 19)).getOpcode() == 106
                  && ((AbstractInsnNode)var2.get(var21 + 20)).getOpcode() == 56
                  && v((AbstractInsnNode)var2.get(var21 + 21), 25, var19)
                  && invoke((AbstractInsnNode)var2.get(var21 + 22), 184, "com/fs/starfarer/prototype/Utils", null, "(Lorg/lwjgl/util/vector/Vector2f;)F")
                  && ((AbstractInsnNode)var2.get(var21 + 23)).getOpcode() == 56,
               "vector scalar tail"
            );

            for (int var26 = 0; var26 < var2.size(); var26++) {
               AbstractInsnNode var27 = (AbstractInsnNode)var2.get(var26);
               if (var27.getOpcode() == 25 && (isLocal(var27, var19) || isLocal(var27, var22) || isLocal(var27, var23))) {
                  CollisionGridPatch.need(
                     var26 == var18 + 5 || var26 == var21 + 2 || var26 == var21 + 6 || var26 == var21 + 7 || var26 == var21 + 21, "scratch escape"
                  );
               }

               if (var27 instanceof JumpInsnNode var28) {
                  CollisionGridPatch.need(!inside(var2, var28.label, var18 - 5, var21 + 23), "branch entering vector region");
               }

               if (var27 instanceof TableSwitchInsnNode var50) {
                  CollisionGridPatch.need(!inside(var2, var50.dflt, var18 - 5, var21 + 23), "switch default entering vector region");

                  for (LabelNode var30 : var50.labels) {
                     CollisionGridPatch.need(!inside(var2, var30, var18 - 5, var21 + 23), "switch entering vector region");
                  }
               }

               if (var27 instanceof LookupSwitchInsnNode var51) {
                  CollisionGridPatch.need(!inside(var2, var51.dflt, var18 - 5, var21 + 23), "switch default entering vector region");

                  for (LabelNode var55 : var51.labels) {
                     CollisionGridPatch.need(!inside(var2, var55, var18 - 5, var21 + 23), "switch entering vector region");
                  }
               }
            }

            CollisionGridPatch.need(var36 < 0, "multiple vector sequences");
            var36 = var18 - 5;
            var12 = var18;
            var13 = var20;
            var14 = var21;
            var15 = var21 + 23;
            var16 = var22;
         }
      }

      CollisionGridPatch.need(var36 >= 0, "vector scratch sequence");
      RandomAccessLoop var37 = null;
      String var38 = AiThreatEvalFastloopPatch.weapon();
      String var39 = VersionProfile.current().isRc10() ? "super" : "o00000";

      for (int var40 = var3 + 1; var40 + 1 < var2.size(); var40++) {
         if (v((AbstractInsnNode)var2.get(var40 - 1), 25, var33)
            && invoke((AbstractInsnNode)var2.get(var40), 182, "com/fs/starfarer/combat/systems/WeaponGroup", "getWeapons", "()Ljava/util/List;")
            && invoke((AbstractInsnNode)var2.get(var40 + 1), 185, "java/util/List", "iterator", "()Ljava/util/Iterator;")) {
            RandomAccessLoop var42;
            try {
               var42 = RandomAccessLoop.inspect(var1, (AbstractInsnNode)var2.get(var40 + 1), var38);
            } catch (CollisionGridPatch.Drift var31) {
               continue;
            }

            AbstractInsnNode var44 = real(var42.cast.getNext());
            int var45 = slot(var44, 58);
            AbstractInsnNode var46 = real(var44.getNext());
            AbstractInsnNode var47 = real(var46.getNext());
            AbstractInsnNode var48 = real(var47.getNext());
            AbstractInsnNode var49 = real(var48.getNext());
            AbstractInsnNode var52 = real(var49.getNext());
            AbstractInsnNode var54 = real(var52.getNext());
            AbstractInsnNode var56 = real(var54.getNext());
            if (v(var46, 25, 0)
               && v(var47, 25, var45)
               && invoke(var48, 182, "com/fs/starfarer/combat/ai/attack/AttackAIModule", var39, "(L" + var38 + ";)Z")
               && jumps(var49, 154, var56)
               && var52.getOpcode() == 1
               && var54.getOpcode() == 176
               && v(var56, 25, var45)) {
               CollisionGridPatch.need(var37 == null && var40 > var15, "ambiguous or premature eligible-weapon loop");
               var37 = var42;
            }
         }
      }

      CollisionGridPatch.need(var37 != null, "eligible-weapon loop anchor");
      ArrayList var41 = new ArrayList();

      for (int var43 = 0; var43 < var2.size(); var43++) {
         if (f((AbstractInsnNode)var2.get(var43), 180, "com/fs/starfarer/combat/ai/attack/AttackAIModule", var32, "Lcom/fs/starfarer/combat/entities/Ship;")) {
            CollisionGridPatch.need(var43 > 0 && v((AbstractInsnNode)var2.get(var43 - 1), 25, 0), "own receiver");
            var41.add((FieldInsnNode)var2.get(var43));
         }
      }

      CollisionGridPatch.need(var2.get(0) == var2.get(var3 - 3), "own cache dominates");
      return new AttackAIFastpathPatch.Plan(var1, var7, (AbstractInsnNode)var8.get(var9), var2, var36, var15, var12, var13, var14, var16, var41, var37);
   }

   static boolean inside(List<AbstractInsnNode> var0, LabelNode var1, int var2, int var3) {
      int var4 = var0.indexOf(real(var1));
      return var4 >= var2 && var4 <= var3;
   }

   static boolean getterPair(List<AbstractInsnNode> var0, int var1, String var2, String var3) {
      return v((AbstractInsnNode)var0.get(var1), 25, 2)
         && invoke((AbstractInsnNode)var0.get(var1 + 1), 182, "com/fs/starfarer/combat/entities/Ship", var3, "()Lorg/lwjgl/util/vector/Vector2f;")
         && v((AbstractInsnNode)var0.get(var1 + 2), 25, 0)
         && f((AbstractInsnNode)var0.get(var1 + 3), 180, "com/fs/starfarer/combat/ai/attack/AttackAIModule", var2, "Lcom/fs/starfarer/combat/entities/Ship;")
         && invoke((AbstractInsnNode)var0.get(var1 + 4), 182, "com/fs/starfarer/combat/entities/Ship", var3, "()Lorg/lwjgl/util/vector/Vector2f;");
   }

   static boolean defaultNew(List<AbstractInsnNode> var0, int var1) {
      return CollisionGridPatch.type((AbstractInsnNode)var0.get(var1), 187, "org/lwjgl/util/vector/Vector2f")
         && ((AbstractInsnNode)var0.get(var1 + 1)).getOpcode() == 89
         && invoke((AbstractInsnNode)var0.get(var1 + 2), 183, "org/lwjgl/util/vector/Vector2f", "<init>", "()V");
   }

   static boolean sub(AbstractInsnNode var0) {
      return invoke(
         var0,
         184,
         "org/lwjgl/util/vector/Vector2f",
         "sub",
         "(Lorg/lwjgl/util/vector/Vector2f;Lorg/lwjgl/util/vector/Vector2f;Lorg/lwjgl/util/vector/Vector2f;)Lorg/lwjgl/util/vector/Vector2f;"
      );
   }

   @Override
   public MatchPlan inspectDependencies(ClassLoader var1, ClassNode var2, MatchPlan var3) {
      try {
         CollisionGridPatch.need(
            var1 != null && Class.forName("io/combatturbo/agent/AttackVectorScratch".replace('/', '.'), false, var1) == AttackVectorScratch.class,
            "attack scratch helper not visible to game loader"
         );
         AttackAIFastpathPatch.Plan var4 = scan(var2);
         MethodInsnNode var5 = (MethodInsnNode)var4.a.get(var4.first + 6);
         MethodInsnNode var6 = (MethodInsnNode)var4.a.get(var4.finish - 1);

         try (InputStream var7 = var1 == null
               ? ClassLoader.getSystemResourceAsStream("com/fs/starfarer/prototype/Utils.class")
               : var1.getResourceAsStream("com/fs/starfarer/prototype/Utils.class")) {
            CollisionGridPatch.need(var7 != null, "missing Utils class resource");
            ClassNode var8 = BytecodeChecks.read(var7.readAllBytes());
            CollisionGridPatch.need(var8.name.equals("com/fs/starfarer/prototype/Utils"), "Utils resource owner");
            MethodNode var9 = CollisionGridPatch.method(var8, var5.name, var5.desc);
            List var10 = CollisionGridPatch.ops(var9);
            CollisionGridPatch.need(
               (var9.access & 9) == 9
                  && var10.size() == 11
                  && var9.tryCatchBlocks.isEmpty()
                  && v((AbstractInsnNode)var10.get(0), 25, 0)
                  && invoke((AbstractInsnNode)var10.get(1), 182, "org/lwjgl/util/vector/Vector2f", "lengthSquared", "()F")
                  && var10.get(2) instanceof LdcInsnNode var11
                  && Float.valueOf(Float.MIN_VALUE).equals(var11.cst)
                  && ((AbstractInsnNode)var10.get(3)).getOpcode() == 149
                  && jumps((AbstractInsnNode)var10.get(4), 158, (AbstractInsnNode)var10.get(9))
                  && v((AbstractInsnNode)var10.get(5), 25, 0)
                  && invoke((AbstractInsnNode)var10.get(6), 182, "org/lwjgl/util/vector/Vector2f", "normalise", "()Lorg/lwjgl/util/vector/Vector;")
                  && CollisionGridPatch.type((AbstractInsnNode)var10.get(7), 192, "org/lwjgl/util/vector/Vector2f")
                  && ((AbstractInsnNode)var10.get(8)).getOpcode() == 176
                  && v((AbstractInsnNode)var10.get(9), 25, 0)
                  && ((AbstractInsnNode)var10.get(10)).getOpcode() == 176,
               "Utils normalization retains or substitutes vector"
            );
            MethodNode var16 = CollisionGridPatch.method(var8, var6.name, var6.desc);
            List var17 = CollisionGridPatch.ops(var16);
            CollisionGridPatch.need(
               (var16.access & 9) == 9
                  && var17.size() == 8
                  && var16.tryCatchBlocks.isEmpty()
                  && v((AbstractInsnNode)var17.get(0), 25, 0)
                  && f((AbstractInsnNode)var17.get(1), 180, "org/lwjgl/util/vector/Vector2f", "y", "F")
                  && v((AbstractInsnNode)var17.get(2), 25, 0)
                  && f((AbstractInsnNode)var17.get(3), 180, "org/lwjgl/util/vector/Vector2f", "x", "F")
                  && invoke((AbstractInsnNode)var17.get(4), 184, "com/fs/starfarer/prototype/Utils", null, "(FF)F")
                  && f((AbstractInsnNode)var17.get(5), 178, "com/fs/starfarer/prototype/Utils", null, "F")
                  && ((AbstractInsnNode)var17.get(6)).getOpcode() == 106
                  && ((AbstractInsnNode)var17.get(7)).getOpcode() == 174,
               "Utils angle no longer consumes only scalars"
            );
         }

         return var3;
      } catch (IOException | ClassNotFoundException | RuntimeException var15) {
         return MatchPlan.miss(this.id + ": " + var15.getMessage());
      }
   }

   static MethodNode attackMethod(ClassNode var0) {
      List var1 = var0.methods
         .stream()
         .filter(var0x -> var0x.access == 2 && var0x.desc.equals("(ILcom/fs/starfarer/combat/entities/Ship;)Lcom/fs/starfarer/combat/ai/attack/A;"))
         .toList();
      CollisionGridPatch.need(var1.size() == 1, "unique private attack descriptor");
      return (MethodNode)var1.get(0);
   }

   static boolean normalise(AbstractInsnNode var0) {
      return invoke(var0, 184, "com/fs/starfarer/prototype/Utils", null, "(Lorg/lwjgl/util/vector/Vector2f;)Lorg/lwjgl/util/vector/Vector2f;");
   }

   static MethodInsnNode mi(int var0, String var1, String var2, String var3) {
      return new MethodInsnNode(var0, var1, var2, var3, false);
   }

   @Override
   void check(ClassNode var1, boolean var2) {
      if (!var2) {
         scan(var1);
      } else {
         MethodNode var3 = attackMethod(var1);
         List var4 = CollisionGridPatch.ops(var3);
         CollisionGridPatch.need(
            var3.tryCatchBlocks.size() == 1
               && var3.tryCatchBlocks.get(0).type == null
               && count(var4, var0 -> invoke(var0, 184, "io/combatturbo/agent/AttackVectorScratch", "acquire", "(Ljava/lang/Class;)[Ljava/lang/Object;")) == 1L
               && count(var4, var0 -> invoke(var0, 184, "io/combatturbo/agent/AttackVectorScratch", "release", "([Ljava/lang/Object;)V")) == 2L
               && count(var4, var0 -> var0.getOpcode() == 83) == 3L,
            "scratch acquisition and cleanup"
         );
         CollisionGridPatch.need(
            count(var4, var0 -> CollisionGridPatch.type(var0, 193, "java/util/RandomAccess")) == 1L
               && count(var4, var0 -> invoke(var0, 185, "java/util/List", "get", "(I)Ljava/lang/Object;")) >= 1L,
            "indexed loop"
         );
      }
   }

   @Override
   public boolean postVerify(ClassNode var1, ClassNode var2) {
      return this.postVerify(var2) && var1.fields.size() == var2.fields.size() && var1.methods.size() == var2.methods.size();
   }

   @Override
   public void apply(ClassNode var1, MatchPlan var2) {
      AttackAIFastpathPatch.Plan var3 = scan(var1);
      MethodNode var4 = var3.m;
      List var5 = var3.a;
      InsnList var6 = var4.instructions;
      var3.loop.apply();
      int var7 = var4.maxLocals++;
      int var8 = var4.maxLocals++;
      int var9 = var4.maxLocals++;
      AbstractInsnNode var10 = (AbstractInsnNode)var5.get(0);
      AbstractInsnNode var11 = (AbstractInsnNode)var5.get(var3.start);
      AbstractInsnNode var12 = (AbstractInsnNode)var5.get(var3.first);
      AbstractInsnNode var13 = (AbstractInsnNode)var5.get(var3.second);
      AbstractInsnNode var14 = (AbstractInsnNode)var5.get(var3.third);
      LabelNode var15 = new LabelNode();
      LabelNode var16 = new LabelNode();
      LabelNode var17 = new LabelNode();
      LabelNode var18 = new LabelNode();
      FieldInsnNode var19 = var3.ownReads.get(0);
      var6.insertBefore(
         var10,
         seq(
            new AbstractInsnNode[]{
               ld(0),
               fld(180, "com/fs/starfarer/combat/ai/attack/AttackAIModule", var19.name, "Lcom/fs/starfarer/combat/entities/Ship;"),
               new VarInsnNode(58, var7)
            }
         )
      );

      for (FieldInsnNode var21 : var3.ownReads) {
         AbstractInsnNode var22 = var21.getPrevious();

         while (var22.getOpcode() < 0) {
            var22 = var22.getPrevious();
         }

         var6.set(var22, ld(var7));
         var6.remove(var21);
      }

      var6.insertBefore(
         var11,
         seq(
            new AbstractInsnNode[]{
               new LdcInsnNode(Type.getObjectType("org/lwjgl/util/vector/Vector2f")),
               mi(184, "io/combatturbo/agent/AttackVectorScratch", "acquire", "(Ljava/lang/Class;)[Ljava/lang/Object;"),
               new VarInsnNode(58, var8),
               var16
            }
         )
      );
      injectVector(var6, var12, (AbstractInsnNode)var5.get(var3.first + 2), 0, var8, -1);
      injectVector(var6, var13, (AbstractInsnNode)var5.get(var3.second + 2), 1, var8, -1);
      injectVector(var6, var14, (AbstractInsnNode)var5.get(var3.third + 3), 2, var8, var3.copySlot);
      var6.insert(
         (AbstractInsnNode)var5.get(var3.finish),
         seq(
            new AbstractInsnNode[]{
               var15,
               ld(var8),
               mi(184, "io/combatturbo/agent/AttackVectorScratch", "release", "([Ljava/lang/Object;)V"),
               new JumpInsnNode(167, var18),
               var17,
               new VarInsnNode(58, var9),
               ld(var8),
               mi(184, "io/combatturbo/agent/AttackVectorScratch", "release", "([Ljava/lang/Object;)V"),
               ld(var9),
               new InsnNode(191),
               var18
            }
         )
      );
      var4.tryCatchBlocks.add(new TryCatchBlockNode(var16, var15, var17, null));
   }

   static void injectVector(InsnList var0, AbstractInsnNode var1, AbstractInsnNode var2, int var3, int var4, int var5) {
      LabelNode var6 = new LabelNode();
      LabelNode var7 = new LabelNode();
      LabelNode var8 = new LabelNode();
      InsnList var9 = seq(
         new AbstractInsnNode[]{
            ld(var4),
            new JumpInsnNode(198, var6),
            ld(var4),
            new InsnNode(3 + var3),
            new InsnNode(50),
            new TypeInsnNode(192, "org/lwjgl/util/vector/Vector2f"),
            new InsnNode(89),
            new JumpInsnNode(199, var7),
            new InsnNode(87),
            ld(var4),
            new InsnNode(3 + var3),
            new TypeInsnNode(187, "org/lwjgl/util/vector/Vector2f"),
            new InsnNode(89),
            mi(183, "org/lwjgl/util/vector/Vector2f", "<init>", "()V"),
            new InsnNode(91),
            new InsnNode(83),
            var7
         }
      );
      if (var5 >= 0) {
         var9.add(
            seq(
               new AbstractInsnNode[]{
                  ld(var5), mi(182, "org/lwjgl/util/vector/Vector2f", "set", "(Lorg/lwjgl/util/vector/ReadableVector2f;)Lorg/lwjgl/util/vector/Vector2f;")
               }
            )
         );
      }

      var9.add(new JumpInsnNode(167, var8));
      var9.add(var6);
      var0.insertBefore(var1, var9);
      var0.insert(var2, var8);
   }

   record Plan(
      MethodNode m,
      MethodNode ctor,
      AbstractInsnNode ctorEnd,
      List<AbstractInsnNode> a,
      int start,
      int finish,
      int first,
      int second,
      int third,
      int copySlot,
      List<FieldInsnNode> ownReads,
      RandomAccessLoop loop
   ) {
   }
}
