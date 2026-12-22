package io.combatturbo.agent;

import io.combatturbo.shaded.org.objectweb.asm.tree.AbstractInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.ClassNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.FieldInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.InsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.JumpInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.LabelNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.LdcInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.LookupSwitchInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.TableSwitchInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.VarInsnNode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

public final class FogOfWarRevealPatch extends ShapePatch implements SystemBridgePatch {
   static final String T = "com/fs/starfarer/combat/new/T";
   static final String T10 = "com/fs/starfarer/combat/new/S";
   static final String V = "org/lwjgl/util/vector/Vector2f";
   static final String U = "com/fs/starfarer/prototype/Utils";
   static final String DD = "(Lorg/lwjgl/util/vector/Vector2f;Lorg/lwjgl/util/vector/Vector2f;)F";
   static final String M = "java/util/Map";
   static final String GET = "(Ljava/lang/Object;)Ljava/lang/Object;";
   static final String PUT = "(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;";
   static final String RD = "(Ljava/lang/Object;FFF)V";
   static final String H = "io/combatturbo/agent/FogOfWarHelper";
   static final String HD = "([[ZIIFFF)V";

   public FogOfWarRevealPatch() {
      super(
         "com/fs/starfarer/combat/new/T",
         "com/fs/starfarer/combat/new/S",
         "fow-reveal-zero-alloc",
         "Preserve revealer tracking; scan grid without vector objects"
      );
   }

   static List<LabelNode> targets(AbstractInsnNode var0) {
      if (var0 instanceof JumpInsnNode var4) {
         return List.of(var4.label);
      } else if (var0 instanceof TableSwitchInsnNode var3) {
         ArrayList var5 = new ArrayList<>(var3.labels);
         var5.add(var3.dflt);
         return var5;
      } else if (var0 instanceof LookupSwitchInsnNode var1) {
         ArrayList var2 = new ArrayList<>(var1.labels);
         var2.add(var1.dflt);
         return var2;
      } else {
         return List.of();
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
      String var4 = var1.name;
      MethodNode var5 = CollisionGridPatch.method(var1, "revealAroundPoint", "(Ljava/lang/Object;FFF)V");
      CollisionGridPatch.hasFlags(var5, 1);
      CollisionGridPatch.need(var5.tryCatchBlocks.isEmpty(), "handlers");
      List<AbstractInsnNode> var6 = CollisionGridPatch.ops(var5);
      int var7 = var2 ? var6.size() - 11 : -1;
      if (!var2) {
         for (int var8 = 0; var8 < var6.size(); var8++) {
            if (CollisionGridPatch.type((AbstractInsnNode)var6.get(var8), 187, "org/lwjgl/util/vector/Vector2f")) {
               var7 = var8;
               break;
            }
         }
      }

      CollisionGridPatch.need(var7 > 0, "loop boundary");
      List<AbstractInsnNode> var14 = var6.subList(0, var7);
      CollisionGridPatch.need(
         count(var14, var0 -> CollisionGridPatch.call(var0, 185, "java/util/Map", "get", "(Ljava/lang/Object;)Ljava/lang/Object;")) == 1L
            && count(var14, var0 -> CollisionGridPatch.call(var0, 185, "java/util/Map", "put", "(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
               == 1L
            && count(var14, var0 -> CollisionGridPatch.call(var0, 184, "java/lang/Math", "abs", "(F)F")) == 2L,
         "tracking calls"
      );
      CollisionGridPatch.need(
         count(
               var14,
               var0 -> CollisionGridPatch.call(var0, 184, "java/lang/Math", "ceil", "(D)D")
                  || CollisionGridPatch.call(var0, 183, "org/lwjgl/util/vector/Vector2f", "<init>", "(FF)V")
                  || CollisionGridPatch.call(
                     var0, 184, "com/fs/starfarer/prototype/Utils", null, "(Lorg/lwjgl/util/vector/Vector2f;Lorg/lwjgl/util/vector/Vector2f;)F"
                  )
                  || CollisionGridPatch.call(var0, 184, "io/combatturbo/agent/FogOfWarHelper", "revealGrid", "([[ZIIFFF)V")
                  || var0.getOpcode() >= 172 && var0.getOpcode() <= 177
            )
            == 0L,
         "unexpected prefix"
      );
      AbstractInsnNode var9 = (AbstractInsnNode)var6.get(var7);

      for (AbstractInsnNode var11 : var14) {
         for (LabelNode var13 : targets(var11)) {
            CollisionGridPatch.need(var5.instructions.indexOf(var13) < var5.instructions.indexOf(var9), "cross-boundary branch");
         }
      }

      if (var2) {
         for (int var16 = 0; var16 < 3; var16++) {
            CollisionGridPatch.need(
               v((AbstractInsnNode)var6.get(var7 + 2 * var16), 25, 0)
                  && f((AbstractInsnNode)var6.get(var7 + 2 * var16 + 1), 180, var4, null, var16 == 0 ? "[[Z" : "I"),
               "helper fields"
            );
         }

         for (int var17 = 0; var17 < 3; var17++) {
            CollisionGridPatch.need(v((AbstractInsnNode)var6.get(var7 + 6 + var17), 23, 2 + var17), "helper floats");
         }

         CollisionGridPatch.need(
            CollisionGridPatch.call((AbstractInsnNode)var6.get(var7 + 9), 184, "io/combatturbo/agent/FogOfWarHelper", "revealGrid", "([[ZIIFFF)V")
               && ((AbstractInsnNode)var6.get(var7 + 10)).getOpcode() == 177,
            "helper return"
         );
      } else {
         FogOfWarRevealPatch.Loop var15 = new FogOfWarRevealPatch.Loop(var6, var7, var4);
         var15.run();

         for (Entry var20 : var15.names.entrySet()) {
            CollisionGridPatch.need(
               var1.fields
                  .stream()
                  .anyMatch(
                     var1x -> var1x.name.equals(var20.getValue())
                        && var1x.desc.equals(((String)var20.getKey()).equals("grid") ? "[[Z" : "I")
                        && (var1x.access & 8) == 0
                  ),
               "field declaration"
            );
         }

         if (var3) {
            AbstractInsnNode var19 = var9;

            while (var19 != null) {
               AbstractInsnNode var21 = var19.getNext();
               var5.instructions.remove(var19);
               var19 = var21;
            }

            if (var5.localVariables != null) {
               var5.localVariables.removeIf(var1x -> !var5.instructions.contains(var1x.start) || !var5.instructions.contains(var1x.end));
            }

            CollisionGridPatch.need(var5.visibleLocalVariableAnnotations == null && var5.invisibleLocalVariableAnnotations == null, "local annotations");
            var5.instructions
               .add(
                  seq(
                     new AbstractInsnNode[]{
                        ld(0),
                        fld(180, var4, var15.names.get("grid"), "[[Z"),
                        ld(0),
                        fld(180, var4, var15.names.get("ox"), "I"),
                        ld(0),
                        fld(180, var4, var15.names.get("oy"), "I"),
                        new VarInsnNode(23, 2),
                        new VarInsnNode(23, 3),
                        new VarInsnNode(23, 4),
                        new MethodInsnNode(184, "io/combatturbo/agent/FogOfWarHelper", "revealGrid", "([[ZIIFFF)V", false),
                        new InsnNode(177)
                     }
                  )
               );
         }
      }
   }

   private static class Loop {
      final List<AbstractInsnNode> a;
      int i;
      final String owner;
      final Map<String, String> names = new HashMap<>();
      final Map<String, AbstractInsnNode> labels = new HashMap<>();
      final Map<JumpInsnNode, String> edges = new HashMap<>();

      Loop(List<AbstractInsnNode> var1, int var2, String var3) {
         this.a = var1;
         this.i = var2;
         this.owner = var3;
      }

      AbstractInsnNode next() {
         return this.a.get(this.i++);
      }

      void op(int... var1) {
         for (int var5 : var1) {
            CollisionGridPatch.need(this.next().getOpcode() == var5, "loop opcode " + var5);
         }
      }

      void var(int var1, int var2) {
         CollisionGridPatch.need(ShapePatch.v(this.next(), var1, var2), "loop local " + var2);
      }

      void ldF(int var1) {
         this.var(23, var1);
      }

      void stF(int var1) {
         this.var(56, var1);
      }

      void c500() {
         CollisionGridPatch.need(this.next() instanceof LdcInsnNode var2 && Float.valueOf(500.0F).equals(var2.cst), "cell size");
      }

      void fn(int var1, String var2, String var3, String var4) {
         CollisionGridPatch.need(CollisionGridPatch.call(this.next(), var1, var2, var3, var4), "loop call " + var2);
      }

      void vec() {
         CollisionGridPatch.need(CollisionGridPatch.type(this.next(), 187, "org/lwjgl/util/vector/Vector2f"), "vector");
         this.op(89);
      }

      void coord(String var1, int var2, int var3) {
         this.var(25, 6);
         CollisionGridPatch.need(ShapePatch.f(this.next(), 180, "org/lwjgl/util/vector/Vector2f", var1, "F"), "vector axis");
         this.ldF(7);
         this.op(var2);
         this.stF(var3);
      }

      void member(String var1, String var2) {
         this.var(25, 0);
         AbstractInsnNode var3 = this.next();
         CollisionGridPatch.need(ShapePatch.f(var3, 180, this.owner, null, var2), "field " + var1);
         String var4 = ((FieldInsnNode)var3).name;
         CollisionGridPatch.need(this.names.computeIfAbsent(var1, var1x -> var4).equals(var4), "inconsistent " + var1);
      }

      void index(String var1, int var2, int var3) {
         this.member(var1, "I");
         this.ldF(var2);
         this.c500();
         this.op(110, 139, 96);
         this.var(54, var3);
      }

      void cell() {
         this.member("grid", "[[Z");
         this.var(21, 14);
         this.op(50);
         this.var(21, 15);
      }

      void step(int var1) {
         this.ldF(var1);
         this.c500();
         this.op(98);
         this.stF(var1);
      }

      void jump(int var1, String var2) {
         AbstractInsnNode var3 = this.next();
         CollisionGridPatch.need(var3 instanceof JumpInsnNode && var3.getOpcode() == var1, "loop edge");
         this.edges.put((JumpInsnNode)var3, var2);
      }

      void label(String var1) {
         this.labels.put(var1, this.a.get(this.i));
      }

      void run() {
         this.vec();
         this.ldF(2);
         this.ldF(3);
         this.fn(183, "org/lwjgl/util/vector/Vector2f", "<init>", "(FF)V");
         this.var(58, 6);
         this.ldF(4);
         this.c500();
         this.op(110, 141);
         this.fn(184, "java/lang/Math", "ceil", "(D)D");
         this.op(144);
         this.c500();
         this.op(106);
         this.stF(7);
         this.coord("x", 102, 8);
         this.coord("y", 102, 9);
         this.coord("x", 98, 10);
         this.coord("y", 98, 11);
         this.ldF(8);
         this.stF(12);
         this.jump(167, "testX");
         this.label("outer");
         this.ldF(9);
         this.stF(13);
         this.jump(167, "testY");
         this.label("inner");
         this.index("ox", 12, 14);
         this.index("oy", 13, 15);
         CollisionGridPatch.need(!this.names.get("ox").equals(this.names.get("oy")), "distinct origins");
         this.var(21, 14);
         this.jump(155, "stepY");
         this.var(21, 14);
         this.member("grid", "[[Z");
         this.op(190);
         this.jump(161, "yBound");
         this.jump(167, "stepY");
         this.label("yBound");
         this.var(21, 15);
         this.jump(155, "stepY");
         this.var(21, 15);
         this.member("grid", "[[Z");
         this.op(3, 50, 190);
         this.jump(161, "read");
         this.jump(167, "stepY");
         this.label("read");
         this.cell();
         this.op(51);
         this.jump(153, "distance");
         this.jump(167, "stepY");
         this.label("distance");
         this.vec();
         this.ldF(12);
         this.ldF(13);
         this.fn(183, "org/lwjgl/util/vector/Vector2f", "<init>", "(FF)V");
         this.var(25, 6);
         this.fn(184, "com/fs/starfarer/prototype/Utils", null, "(Lorg/lwjgl/util/vector/Vector2f;Lorg/lwjgl/util/vector/Vector2f;)F");
         this.stF(16);
         this.ldF(16);
         this.ldF(4);
         this.op(149);
         this.jump(158, "write");
         this.jump(167, "stepY");
         this.label("write");
         this.cell();
         this.op(4, 84);
         this.label("stepY");
         this.step(13);
         this.label("testY");
         this.ldF(13);
         this.ldF(11);
         this.op(150);
         this.jump(158, "inner");
         this.step(12);
         this.label("testX");
         this.ldF(12);
         this.ldF(10);
         this.op(150);
         this.jump(158, "outer");
         this.op(177);
         CollisionGridPatch.need(this.i == this.a.size(), "extra tail");
         this.edges.forEach((var1, var2) -> CollisionGridPatch.need(ShapePatch.real(var1.label) == this.labels.get(var2), "loop target " + var2));
      }
   }
}
