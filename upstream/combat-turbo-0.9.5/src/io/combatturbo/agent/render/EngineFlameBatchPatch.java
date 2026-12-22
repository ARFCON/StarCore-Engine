package io.combatturbo.agent.render;

import io.combatturbo.agent.CombatPatch;
import io.combatturbo.agent.MatchPlan;
import io.combatturbo.shaded.org.objectweb.asm.ClassReader;
import io.combatturbo.shaded.org.objectweb.asm.ClassWriter;
import io.combatturbo.shaded.org.objectweb.asm.tree.AbstractInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.AnnotationNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.ClassNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.FrameNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.InsnList;
import io.combatturbo.shaded.org.objectweb.asm.tree.InsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.JumpInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.LabelNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.LineNumberNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.TryCatchBlockNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.VarInsnNode;
import java.io.InputStream;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

public final class EngineFlameBatchPatch implements CombatPatch {
   static final String TARGET = "com/fs/starfarer/combat/entities/G";
   static final String GL = "org/lwjgl/opengl/GL11";
   static final String COLOR = "com/fs/graphics/util/B";
   static final String HOOK = "io/combatturbo/agent/render/FlameHooks";
   static final String BATCH = "io/combatturbo/agent/render/LegacyScopes";
   static final String STRIP = "Lio/combatturbo/agent/render/FlameHooks$Strip;";
   static final Map<String, String> RC8 = Map.of(
      "o00000", "833d24787b652a6b1cb137e732b559fb3c10571cf925f929fdee1143265c2e52", "class", "f91074b840c951233e6ebe315a21465312aeeeaa5ed1643f3ef3e13ce4bf9026"
   );
   private static final String SPRITE_HOOK = "io/combatturbo/agent/render/SpriteHooks";
   private static final Map<String, String> AFTER_SPRITE = Map.of(
      "o00000", "86fddcc89341fe327ba556bf38a4196b681602b29e8d2e1a8df96fb1e26e086b", "class", "11ea85ddb3d9c343ff851772628992a8b20235d3096baef86985ca3dde9844d4"
   );

   private static boolean ownsSprite(ClassNode var0) {
      if (var0.invisibleAnnotations == null) {
         return false;
      } else {
         for (AnnotationNode var2 : var0.invisibleAnnotations) {
            if (var2.desc.equals("Lio/combatturbo/agent/Ownership;")
               && var2.values != null
               && var2.values.size() == 2
               && var2.values.get(1) instanceof List var3) {
               return var3.contains("render-sprite-batch");
            }
         }

         return false;
      }
   }

   @Override
   public String id() {
      return "render-engine-flame-batch";
   }

   @Override
   public String description() {
      return "Stream RC8 engine flame strips under their original texture and parent modelview";
   }

   @Override
   public boolean defaultEnabled() {
      return false;
   }

   @Override
   public boolean targetCandidateFilter(String var1) {
      return "com/fs/starfarer/combat/entities/G".equals(var1);
   }

   private static MethodNode method(ClassNode var0, String var1) {
      return var0.methods.stream().filter(var1x -> var1x.name.equals(var1) && var1x.desc.equals("(F)V")).findFirst().orElseThrow();
   }

   static String proof(MethodNode var0) throws Exception {
      ClassWriter var1 = new ClassWriter(0);
      var1.visit(61, 0, "FlameProof", null, "java/lang/Object", null);
      var0.accept(var1);
      var1.visitEnd();
      ClassNode var2 = new ClassNode();
      new ClassReader(var1.toByteArray()).accept(var2, 6);
      ClassWriter var3 = new ClassWriter(0);
      var2.accept(var3);
      return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(var3.toByteArray()));
   }

   @Override
   public MatchPlan inspect(ClassNode var1) {
      if (!this.targetCandidateFilter(var1.name)) {
         return MatchPlan.miss("not RC8 G");
      } else {
         try {
            for (Entry var3 : (ownsSprite(var1) ? AFTER_SPRITE : RC8).entrySet()) {
               if (!((String)var3.getValue()).equals(proof(method(var1, (String)var3.getKey())))) {
                  return MatchPlan.miss("RC8 flame loop drift: " + (String)var3.getKey());
               }
            }

            return MatchPlan.hit("o00000/class", "(F)V");
         } catch (Exception var4) {
            return MatchPlan.miss("no RC8 flame loop proof: " + var4.getMessage());
         }
      }
   }

   @Override
   public MatchPlan inspectDependencies(ClassLoader var1, ClassNode var2, MatchPlan var3) {
      if (var1 != ClassLoader.getSystemClassLoader()) {
         return MatchPlan.miss("flame requires system-loader bridge");
      } else if (!SpriteBatchPatch.textureBinding(var1)) {
         return MatchPlan.miss("flame texture bind drift");
      } else {
         try {
            MatchPlan var26;
            try (InputStream var4 = var1.getResourceAsStream("com/fs/graphics/util/B.class")) {
               if (var4 == null) {
                  return MatchPlan.miss("RC8 flame color helper absent");
               }

               ClassNode var5 = new ClassNode();
               new ClassReader(var4).accept(var5, 6);
               MethodNode var6 = var5.methods
                  .stream()
                  .filter(var0 -> var0.name.equals("o00000") && var0.desc.equals("(Ljava/awt/Color;I)V"))
                  .findFirst()
                  .orElseThrow();
               List var7 = Arrays.stream(var6.instructions.toArray()).filter(var0 -> var0.getOpcode() >= 0).toList();
               int[] var8 = new int[]{25, 182, 145, 25, 182, 145, 25, 182, 145, 21, 145, 184, 177};
               if (var7.size() != var8.length) {
                  return MatchPlan.miss("RC8 color helper size drift");
               }

               for (int var9 = 0; var9 < var8.length; var9++) {
                  if (((AbstractInsnNode)var7.get(var9)).getOpcode() != var8[var9]) {
                     return MatchPlan.miss("RC8 color helper opcode drift");
                  }
               }

               for (int var12 : new int[]{0, 3, 6}) {
                  if (((VarInsnNode)var7.get(var12)).var != 0) {
                     return MatchPlan.miss("RC8 color source drift");
                  }
               }

               if (((VarInsnNode)var7.get(9)).var != 1) {
                  return MatchPlan.miss("RC8 alpha source drift");
               }

               String[] var19 = new String[]{"getRed", "getGreen", "getBlue"};

               for (int var23 = 0; var23 < 3; var23++) {
                  MethodInsnNode var25 = (MethodInsnNode)var7.get(var23 * 3 + 1);
                  if (!var25.owner.equals("java/awt/Color") || !var25.name.equals(var19[var23]) || !var25.desc.equals("()I")) {
                     return MatchPlan.miss("RC8 color component drift");
                  }
               }

               MethodInsnNode var24 = (MethodInsnNode)var7.get(11);
               var26 = var24.owner.equals("org/lwjgl/opengl/GL11") && var24.name.equals("glColor4ub") && var24.desc.equals("(BBBB)V")
                  ? var3
                  : MatchPlan.miss("RC8 color upload drift");
            }

            return var26;
         } catch (Exception var16) {
            return MatchPlan.miss("RC8 color proof unavailable");
         }
      }
   }

   @Override
   public void apply(ClassNode var1, MatchPlan var2) {
      patch(method(var1, "o00000"), new EngineFlameBatchPatch.Scope(423, 428, 628, 646, 15), new EngineFlameBatchPatch.Scope(662, 665, 746, 754, 15));
      patch(method(var1, "class"), new EngineFlameBatchPatch.Scope(280, 283, 456, 470, 13));
   }

   private static MethodInsnNode call(String var0, String var1, String var2) {
      return new MethodInsnNode(184, var0, var1, var2, false);
   }

   private static void patch(MethodNode var0, EngineFlameBatchPatch.Scope... var1) {
      List var2 = Arrays.stream(var0.instructions.toArray()).filter(var0x -> var0x.getOpcode() >= 0).toList();
      int var3 = var0.maxLocals++;
      int var4 = var0.maxLocals++;
      InsnList var5 = new InsnList();
      var5.add(new InsnNode(2));
      var5.add(new VarInsnNode(54, var4));
      var0.instructions.insert(var5);
      boolean var6 = var1.length == 2;
      LabelNode var7 = new LabelNode();
      LabelNode var8 = new LabelNode();
      LabelNode var9 = new LabelNode();

      for (EngineFlameBatchPatch.Scope var13 : var1) {
         AbstractInsnNode var14 = (AbstractInsnNode)var2.get(var13.push);
         AbstractInsnNode var15 = (AbstractInsnNode)var2.get(var13.pop);
         LabelNode var16 = new LabelNode();
         LabelNode var17 = new LabelNode();
         if (var13 == var1[0]) {
            InsnList var18 = new InsnList();
            var18.add(new VarInsnNode(21, var4));
            var18.add(call("io/combatturbo/agent/render/LegacyScopes", "enterFlameScope", "(I)I"));
            var18.add(new VarInsnNode(54, var4));
            var18.add(var7);
            var0.instructions.insertBefore((AbstractInsnNode)var2.get(var13.entry), var18);
         } else {
            var0.instructions.insertBefore((AbstractInsnNode)var2.get(647), call("io/combatturbo/agent/render/FlameHooks", "flushBeforeTransform", "()V"));
            InsnList var24 = new InsnList();
            var24.add(new InsnNode(89));
            var24.add(call("io/combatturbo/agent/render/FlameHooks", "textureBarrier", "(Ljava/lang/Object;)V"));
            var0.instructions.insertBefore((AbstractInsnNode)var2.get(661), var24);
         }

         InsnList var25 = new InsnList();
         var25.add(new VarInsnNode(21, var4));
         var25.add(new InsnNode(5));
         var25.add(new JumpInsnNode(160, var16));
         var25.add(new VarInsnNode(25, var13.colorLocal));
         var25.add(call("io/combatturbo/agent/render/FlameHooks", "prepare", "(Ljava/awt/Color;)Lio/combatturbo/agent/render/FlameHooks$Strip;"));
         var25.add(new VarInsnNode(58, var3));
         var25.add(new VarInsnNode(25, var3));
         var25.add(new JumpInsnNode(198, var16));
         IdentityHashMap var19 = new IdentityHashMap();

         for (AbstractInsnNode var21 = var14; var21 != var15; var21 = var21.getNext()) {
            if (var21 instanceof LabelNode var20) {
               var19.put(var20, new LabelNode());
            }
         }

         for (AbstractInsnNode var26 = var14.getNext(); var26 != var15; var26 = var26.getNext()) {
            if (!(var26 instanceof LineNumberNode) && !(var26 instanceof FrameNode)) {
               if (var26 instanceof MethodInsnNode var28) {
                  if (var28.owner.equals("org/lwjgl/opengl/GL11")) {
                     String var22 = var28.name;
                     switch (var22) {
                        case "glBegin":
                           var25.add(new InsnNode(87));
                        case "glEnd":
                           continue;
                        case "glRotatef":
                        case "glTranslatef":
                        case "glScalef":
                        case "glTexCoord2f":
                        case "glVertex2f":
                           emit(var25, var28.name, var28.desc, var3);
                           continue;
                        default:
                           throw new IllegalStateException("unknown GL call in flame body " + var28.name);
                     }
                  }

                  if (var28.owner.equals("com/fs/graphics/util/B")) {
                     emit(var25, "color", var28.desc, var3);
                     continue;
                  }

                  if (!var28.owner.equals("java/awt/Color") || !var28.name.equals("getAlpha") || !var28.desc.equals("()I")) {
                     throw new IllegalStateException("opaque call inside flame body " + var28.owner + "." + var28.name);
                  }
               }

               var25.add(var26.clone(var19));
            }
         }

         emit(var25, "commit", "()Z", var3);
         var25.add(new JumpInsnNode(154, var17));
         var25.add(var16);
         var0.instructions.insertBefore(var14, var25);
         var0.instructions.insert(var15, var17);
         if (!var6 || var13 != var1[0]) {
            InsnList var27 = new InsnList();
            var27.add(var8);
            var27.add(call("io/combatturbo/agent/render/LegacyScopes", "exitFlameScope", "()V"));
            var0.instructions.insert((AbstractInsnNode)var2.get(var13.tail), var27);
            var0.instructions.add(var9);
            var0.instructions.add(call("io/combatturbo/agent/render/LegacyScopes", "exitFlameScope", "()V"));
            var0.instructions.add(new InsnNode(191));
            var0.tryCatchBlocks.add(new TryCatchBlockNode(var7, var8, var9, null));
         }
      }
   }

   private static void emit(InsnList var0, String var1, String var2, int var3) {
      var0.add(new VarInsnNode(25, var3));
      int var4 = var2.indexOf(41);
      var0.add(
         call("io/combatturbo/agent/render/FlameHooks", var1, var2.substring(0, var4) + "Lio/combatturbo/agent/render/FlameHooks$Strip;" + var2.substring(var4))
      );
   }

   private static long count(MethodNode var0, String var1, String var2) {
      return Arrays.stream(var0.instructions.toArray())
         .filter(var2x -> var2x instanceof MethodInsnNode var3 && var3.owner.equals(var1) && var2.equals(var3.name))
         .count();
   }

   @Override
   public boolean postVerify(ClassNode var1) {
      int var2 = ownsSprite(var1) ? 1 : 0;
      return check(method(var1, "o00000"), 1, 2, 10, var2) && check(method(var1, "class"), 1, 1, 6, var2);
   }

   private static boolean check(MethodNode var0, int var1, int var2, int var3, int var4) {
      return count(var0, "io/combatturbo/agent/render/LegacyScopes", "enterFlameScope") == var1
         && count(var0, "io/combatturbo/agent/render/LegacyScopes", "exitFlameScope") == 2 * var1
         && count(var0, "io/combatturbo/agent/render/FlameHooks", "commit") == var2
         && count(var0, "io/combatturbo/agent/render/FlameHooks", "textureBarrier") == var2 - var1
         && count(var0, "io/combatturbo/agent/render/FlameHooks", "flushBeforeTransform") == var2 - var1
         && count(var0, "io/combatturbo/agent/render/FlameHooks", "glVertex2f") == var3
         && count(var0, "org/lwjgl/opengl/GL11", "glVertex2f") == var3
         && count(var0, "io/combatturbo/agent/render/SpriteHooks", "enterScope") == var4
         && count(var0, "io/combatturbo/agent/render/SpriteHooks", "exitScope") == 2 * var4
         && var0.tryCatchBlocks.size() == var1 + var4;
   }

   private record Scope(int entry, int push, int pop, int tail, int colorLocal) {
   }
}
