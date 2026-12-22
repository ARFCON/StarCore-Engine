package io.combatturbo.agent.render;

import io.combatturbo.shaded.org.objectweb.asm.Type;
import io.combatturbo.shaded.org.objectweb.asm.tree.AbstractInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.ClassNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.FieldInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.FieldNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.InsnList;
import io.combatturbo.shaded.org.objectweb.asm.tree.InsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.IntInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.JumpInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.LabelNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.LdcInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.TryCatchBlockNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.VarInsnNode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;

final class ParticlePatch {
   static final String BASE = "com/fs/graphics/particle/BaseParticle";
   static final String GROUP = "com/fs/graphics/particle/DynamicParticleGroup";
   static final String GENERIC = "com/fs/graphics/particle/GenericTextureParticle";
   static final String SMOKE = "com/fs/starfarer/renderers/fx/DetailedSmokeParticle";
   static final String DEBRIS = "com/fs/starfarer/renderers/damage/DebrisParticleSystem";
   static final String EXPLOSIONS = "com/fs/starfarer/renderers/damage/ExplosionParticleSystem";
   private static final String HOOKS = "io/combatturbo/agent/render/ParticleHooks";
   private static final Map<String, String> HASHES = Map.of(
      "com/fs/starfarer/renderers/damage/DebrisParticleSystem",
      "990ccf76d3ea1f6e0f8c42fdebf5a140a5e7b99d1ae9c420d7b0f56a95c4a242",
      "com/fs/starfarer/renderers/damage/ExplosionParticleSystem",
      "3122ed80c7f448cd49ff4f9872ac464824cfbe4c98f5fc0a832eb8b127961f7c",
      "com/fs/graphics/particle/DynamicParticleGroup",
      "5d6749099e0d87a0048a3214e58d515bde983341279085f0de22437af2f5a16d",
      "com/fs/graphics/particle/GenericTextureParticle",
      "6442ee36a4003d1ec73f652e25c8a067a8107f43d4a5a8d4b7012b1dba4ee870",
      "com/fs/graphics/particle/BaseParticle",
      "252f9d230432fa41f0dde6206210c1bbb715c8ff5a52926ae8aaa97eb95ac934",
      "com/fs/starfarer/renderers/fx/DetailedSmokeParticle",
      "57263beb5931c2f0dfa71b62fc1918c2540cddb27a3f0c4a7fd71dbf42e41a47"
   );

   static boolean target(String var0) {
      return var0.equals("com/fs/graphics/particle/DynamicParticleGroup")
         || var0.equals("com/fs/graphics/particle/GenericTextureParticle")
         || var0.equals("com/fs/starfarer/renderers/fx/DetailedSmokeParticle")
         || var0.equals("com/fs/starfarer/renderers/damage/ExplosionParticleSystem")
         || var0.equals("com/fs/starfarer/renderers/damage/DebrisParticleSystem");
   }

   static boolean shape(ClassNode var0) {
      return target(var0.name) && SpriteBatchPatch.same(var0, HASHES.get(var0.name));
   }

   static boolean dependencies(ClassLoader var0) {
      return SpriteBatchPatch.same(SpriteBatchPatch.read(var0, "com/fs/graphics/particle/BaseParticle"), HASHES.get("com/fs/graphics/particle/BaseParticle"))
         && SpriteBatchPatch.same(
            SpriteBatchPatch.read(var0, "com/fs/graphics/particle/GenericTextureParticle"), HASHES.get("com/fs/graphics/particle/GenericTextureParticle")
         )
         && SpriteBatchPatch.same(
            SpriteBatchPatch.read(var0, "com/fs/starfarer/renderers/fx/DetailedSmokeParticle"),
            HASHES.get("com/fs/starfarer/renderers/fx/DetailedSmokeParticle")
         )
         && SpriteBatchPatch.same(
            SpriteBatchPatch.read(var0, "com/fs/graphics/particle/DynamicParticleGroup"), HASHES.get("com/fs/graphics/particle/DynamicParticleGroup")
         )
         && SpriteBatchPatch.textureBinding(var0);
   }

   static void apply(ClassNode var0) {
      var0.fields.add(new FieldNode(4122, "combatTurbo$particle16", "Z", null, 1));
      if (!var0.name.equals("com/fs/starfarer/renderers/damage/ExplosionParticleSystem")
         && !var0.name.equals("com/fs/starfarer/renderers/damage/DebrisParticleSystem")) {
         if (var0.name.equals("com/fs/graphics/particle/DynamicParticleGroup")) {
            group(SpriteBatchPatch.method(var0, "render", "(FF)V"));
         } else {
            particle(var0, SpriteBatchPatch.method(var0, "render", "()V"));
            MethodNode var1 = SpriteBatchPatch.method(var0, "preBatch", "()V");

            for (AbstractInsnNode var5 : var1.instructions.toArray()) {
               if (var5.getOpcode() == 177) {
                  InsnList var6 = new InsnList();
                  var6.add(new VarInsnNode(25, 0));
                  var6.add(SpriteBatchPatch.call("io/combatturbo/agent/render/ParticleHooks", "preWitness", "(Ljava/lang/Object;)V"));
                  var1.instructions.insertBefore(var5, var6);
               }
            }
         }
      } else {
         explosions(SpriteBatchPatch.method(var0, "render", "(FF)V"));
      }
   }

   private static InsnList withFlag(int var0, String var1, String var2) {
      InsnList var3 = new InsnList();
      var3.add(new VarInsnNode(21, var0));
      var3.add(SpriteBatchPatch.call("io/combatturbo/agent/render/ParticleHooks", var1, var2));
      return var3;
   }

   private static void explosions(MethodNode var0) {
      for (AbstractInsnNode var4 : var0.instructions.toArray()) {
         if (var4 instanceof MethodInsnNode var5
            && var5.owner.equals("com/fs/graphics/particle/DynamicParticleGroup")
            && var5.name.equals("render")
            && var5.desc.equals("(FF)V")) {
            LabelNode var6 = new LabelNode();
            LabelNode var7 = new LabelNode();
            LabelNode var8 = new LabelNode();
            LabelNode var9 = new LabelNode();
            int var10 = var0.maxLocals;
            var0.maxLocals += 3;
            InsnList var11 = new InsnList();
            var11.add(new VarInsnNode(56, var10 + 1));
            var11.add(new VarInsnNode(56, var10));
            var11.add(new InsnNode(89));
            var11.add(new LdcInsnNode(Type.getObjectType("com/fs/graphics/particle/DynamicParticleGroup")));
            var11.add(SpriteBatchPatch.call("io/combatturbo/agent/render/ParticleHooks", "authorizeSubgroup", "(Ljava/lang/Object;Ljava/lang/Class;)I"));
            var11.add(new VarInsnNode(54, var10 + 2));
            var11.add(var6);
            var11.add(new VarInsnNode(23, var10));
            var11.add(new VarInsnNode(23, var10 + 1));
            var0.instructions.insertBefore(var5, var11);
            InsnList var12 = new InsnList();
            var12.add(var7);
            var12.add(withFlag(var10 + 2, "revokeSubgroup", "(I)V"));
            var12.add(new JumpInsnNode(167, var9));
            var12.add(var8);
            var12.add(withFlag(var10 + 2, "revokeSubgroup", "(I)V"));
            var12.add(new InsnNode(191));
            var12.add(var9);
            var0.instructions.insert(var5, var12);
            var0.tryCatchBlocks.add(new TryCatchBlockNode(var6, var7, var8, null));
         }
      }
   }

   private static void group(MethodNode var0) {
      int var1 = var0.maxLocals++;
      LabelNode var2 = new LabelNode();
      LabelNode var3 = new LabelNode();
      LabelNode var4 = new LabelNode();
      LabelNode var5 = new LabelNode();

      for (AbstractInsnNode var9 : var0.instructions.toArray()) {
         if (var9.getOpcode() == 177) {
            var0.instructions.set(var9, new JumpInsnNode(167, var4));
         }

         if (var9 instanceof MethodInsnNode var10 && var10.owner.equals("com/fs/graphics/particle/BaseParticle")) {
            String var11 = var10.name;
            switch (var11) {
               case "preBatch":
               case "render":
                  InsnList var13 = new InsnList();
                  var13.add(new InsnNode(89));
                  var13.add(withFlag(var1, var10.name.equals("preBatch") ? "beforePre" : "beforeDraw", "(Ljava/lang/Object;Z)V"));
                  var0.instructions.insertBefore(var10, var13);
                  if (var10.name.equals("preBatch")) {
                     var0.instructions.insert(var10, withFlag(var1, "afterPre", "(Z)V"));
                  }
                  break;
               case "postBatch":
                  var0.instructions.insertBefore(var10, withFlag(var1, "beforePost", "(Z)V"));
                  break;
               default:
                  throw new IllegalStateException("unexpected particle call " + var10.name);
            }
         }
      }

      InsnList var14 = new InsnList();
      var14.add(new VarInsnNode(25, 0));
      field(var14, "com/fs/graphics/particle/DynamicParticleGroup", "particles", "Ljava/util/LinkedList;");
      var14.add(SpriteBatchPatch.call("io/combatturbo/agent/render/ParticleHooks", "enter", "(Ljava/lang/Object;Ljava/lang/Object;)Z"));
      var14.add(new VarInsnNode(54, var1));
      var14.add(var2);
      var0.instructions.insert(var14);
      var0.instructions.add(var3);
      var0.instructions.add(var4);
      var0.instructions.add(withFlag(var1, "exit", "(Z)V"));
      var0.instructions.add(new InsnNode(177));
      var0.instructions.add(var5);
      var0.instructions.add(withFlag(var1, "exit", "(Z)V"));
      var0.instructions.add(new InsnNode(191));
      var0.tryCatchBlocks.add(new TryCatchBlockNode(var2, var3, var5, null));
   }

   private static void field(InsnList var0, String var1, String var2, String var3) {
      var0.add(new VarInsnNode(25, 0));
      var0.add(new FieldInsnNode(180, var1, var2, var3));
   }

   private static void particle(ClassNode var0, MethodNode var1) {
      boolean var2 = var0.name.equals("com/fs/starfarer/renderers/fx/DetailedSmokeParticle");
      List var3 = SpriteBatchPatch.ops(var1);
      int var4 = 0;

      while (!(var3.get(var4) instanceof MethodInsnNode var5 && var5.owner.equals("org/lwjgl/opengl/GL11"))) {
         var4++;
      }

      AbstractInsnNode var11 = (AbstractInsnNode)var3.get(var2 ? 3 : var4 - 4);
      InsnList var7 = new InsnList();
      LabelNode var8 = new LabelNode();
      var7.add(new VarInsnNode(25, 0));
      var7.add(SpriteBatchPatch.call("io/combatturbo/agent/render/ParticleHooks", "armed", "(Ljava/lang/Object;)Z"));
      var7.add(new JumpInsnNode(153, var8));
      field(var7, var0.name, "color", "Ljava/awt/Color;");
      var7.add(new VarInsnNode(23, 1));
      if (var2) {
         var7.add(new IntInsnNode(17, 770));
         var7.add(new IntInsnNode(17, 771));
         var7.add(new InsnNode(4));
      } else {
         for (String var10 : List.of("src", "dst", "renderCount")) {
            field(var7, var0.name, var10, "I");
         }
      }

      for (String var15 : List.of("getX", "getY", "getAngle")) {
         var7.add(new VarInsnNode(25, 0));
         var7.add(new MethodInsnNode(182, var0.name, var15, "()F", false));
      }

      for (String var16 : List.of("offsetX", "offsetY")) {
         field(var7, var0.name, var16, "F");
      }

      if (var2) {
         field(var7, var0.name, "size", "F");
         var7.add(new InsnNode(89));
         var7.add(new InsnNode(12));
         var7.add(new InsnNode(12));
      } else {
         for (String var17 : List.of("width", "height", "tw", "th")) {
            field(var7, var0.name, var17, "F");
         }
      }

      var7.add(SpriteBatchPatch.call("io/combatturbo/agent/render/ParticleHooks", "submit", "(Ljava/awt/Color;FIIIFFFFFFFFF)Z"));
      var7.add(new JumpInsnNode(153, var8));
      var7.add(new InsnNode(177));
      var7.add(var8);
      var1.instructions.insertBefore(var11, var7);
   }

   static boolean postVerify(ClassNode var0) {
      if (var0.fields
            .stream()
            .filter(var0x -> var0x.name.equals("combatTurbo$particle16") && var0x.desc.equals("Z") && Objects.equals(var0x.value, 1) && var0x.access == 4122)
            .count()
         != 1L) {
         return false;
      } else {
         ArrayList var1 = new ArrayList();
         MethodNode var2 = SpriteBatchPatch.method(
            var0,
            "render",
            !var0.name.equals("com/fs/graphics/particle/DynamicParticleGroup")
                  && !var0.name.equals("com/fs/starfarer/renderers/damage/ExplosionParticleSystem")
                  && !var0.name.equals("com/fs/starfarer/renderers/damage/DebrisParticleSystem")
               ? "()V"
               : "(FF)V"
         );
         if (var2 == null) {
            return false;
         } else {
            for (AbstractInsnNode var4 : var2.instructions) {
               if (var4 instanceof MethodInsnNode var5 && var5.owner.equals("io/combatturbo/agent/render/ParticleHooks")) {
                  var1.add(var5.name);
               }
            }

            if (!var0.name.equals("com/fs/starfarer/renderers/damage/ExplosionParticleSystem")
               && !var0.name.equals("com/fs/starfarer/renderers/damage/DebrisParticleSystem")) {
               if (!var0.name.equals("com/fs/graphics/particle/DynamicParticleGroup")) {
                  MethodNode var6 = SpriteBatchPatch.method(var0, "preBatch", "()V");
                  if (var6 == null
                     || Arrays.stream(var6.instructions.toArray())
                           .filter(
                              var0x -> var0x instanceof MethodInsnNode var1x
                                 && var1x.owner.equals("io/combatturbo/agent/render/ParticleHooks")
                                 && var1x.name.equals("preWitness")
                           )
                           .count()
                        != 1L) {
                     return false;
                  }
               }

               return var1.equals(
                  var0.name.equals("com/fs/graphics/particle/DynamicParticleGroup")
                     ? List.of("enter", "beforePre", "afterPre", "beforeDraw", "beforePost", "exit", "exit")
                     : List.of("armed", "submit")
               );
            } else {
               return var1.equals(List.of("authorizeSubgroup", "revokeSubgroup", "revokeSubgroup"));
            }
         }
      }
   }
}
