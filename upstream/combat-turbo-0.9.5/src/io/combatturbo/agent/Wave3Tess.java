package io.combatturbo.agent;

import io.combatturbo.shaded.org.objectweb.asm.ClassReader;
import io.combatturbo.shaded.org.objectweb.asm.ClassVisitor;
import io.combatturbo.shaded.org.objectweb.asm.ClassWriter;
import io.combatturbo.shaded.org.objectweb.asm.MethodVisitor;
import io.combatturbo.shaded.org.objectweb.asm.Type;
import io.combatturbo.shaded.org.objectweb.asm.commons.MethodRemapper;
import io.combatturbo.shaded.org.objectweb.asm.commons.SimpleRemapper;
import io.combatturbo.shaded.org.objectweb.asm.tree.AbstractInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.ClassNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.FieldInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.FieldNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.InsnList;
import io.combatturbo.shaded.org.objectweb.asm.tree.InsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.JumpInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.LabelNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.LdcInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.TypeInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.VarInsnNode;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

final class Wave3Tess {
   static final String T = "com/fs/starfarer/util/Tesselator";
   static final String B = "com/fs/starfarer/combat/E/o0OO";
   static final String C = "com/fs/starfarer/util/oo0O";
   static final String D = "com/fs/starfarer/util/Object";
   static final String V = "org/lwjgl/util/vector/Vector2f";
   static final String GL = "org/lwjgl/opengl/GL11";
   static final String IMPL = "org/lwjgl/util/glu/tessellation/GLUtessellatorImpl";
   static final String CB = "org/lwjgl/util/glu/GLUtessellatorCallback";
   static final String CAP = "io/combatturbo/agent/TessCapture";
   static final String TMPL = "io/combatturbo/agent/TessTemplate";
   static final String CACHE = "io$ct$tessCache";
   static final String CAPTURE = "io$ct$capture";
   static final String OBJ = "Ljava/lang/Object;";
   static final String CAPD = "Lio/combatturbo/agent/TessCapture;";
   static final String ARG = "(Lcom/fs/starfarer/combat/E/o0OO;FFF";
   static final String DRAW = "(Lcom/fs/starfarer/combat/E/o0OO;FFF)V";
   static final String ID = "tesselator-bounds-cache";
   static final String B_RC10 = "com/fs/starfarer/combat/E/String";
   static final String C_RC10 = "com/fs/starfarer/util/P";
   static final int CARRIER = 4225;

   static String boundsOwner(boolean var0) {
      return var0 ? "com/fs/starfarer/combat/E/String" : "com/fs/starfarer/combat/E/o0OO";
   }

   static String callbackOwner(boolean var0) {
      return var0 ? "com/fs/starfarer/util/P" : "com/fs/starfarer/util/oo0O";
   }

   static String arrayField(boolean var0) {
      return var0 ? "o00000" : "super";
   }

   static String drawName(boolean var0) {
      return var0 ? "super" : "o00000";
   }

   static String geomDesc(boolean var0) {
      return "(L" + boundsOwner(var0) + ";)Ljava/util/List;";
   }

   static List<CombatPatch> patches() {
      return List.of(new Wave3Tess.TessPatch());
   }

   private static final class Emitter {
      private final String B;
      private final String C;
      private final String ARG;
      private final String DRAW;
      private final String vertexArray;
      private final String drawName;

      Emitter(boolean var1) {
         this.B = Wave3Tess.boundsOwner(var1);
         this.C = Wave3Tess.callbackOwner(var1);
         this.ARG = "(L" + this.B + ";FFF";
         this.DRAW = this.ARG + ")V";
         this.vertexArray = Wave3Tess.arrayField(var1);
         this.drawName = Wave3Tess.drawName(var1);
      }

      boolean verify(ClassNode var1) {
         if (this.B.equals(var1.name)) {
            return field(var1, "io$ct$tessCache", 4225, "Ljava/lang/Object;")
               && invokes(var1, "clone", "()L" + this.B + ";", this.B, "io$ct$tessCache", 181) == 1L;
         } else {
            return this.C.equals(var1.name)
               ? field(var1, "io$ct$capture", 4225, "Ljava/lang/Object;")
                  && invokes(var1, "begin", "(I)V", "io/combatturbo/agent/TessCapture", "onBegin", 182) == 1L
                  && invokes(var1, "vertex", "(Ljava/lang/Object;)V", "io/combatturbo/agent/TessCapture", "onVertex", 182) == 1L
                  && invokes(var1, "end", "()V", "io/combatturbo/agent/TessCapture", "onEnd", 182) == 1L
                  && invokes(var1, "error", "(I)V", "io/combatturbo/agent/TessCapture", "onError", 182) == 1L
               : "com/fs/starfarer/util/Tesselator".equals(var1.name)
                  && field(var1, "io$ct$ready", 4122, "Z")
                  && invokes(var1, this.drawName, this.DRAW, "com/fs/starfarer/util/Tesselator", "io$ct$prepare", 184) == 1L
                  && invokes(var1, this.drawName, this.DRAW, "com/fs/starfarer/util/Tesselator", "io$ct$publish", 184) == 1L
                  && invokes(var1, this.drawName, this.DRAW, this.C, "io$ct$capture", 181) == 1L
                  && invokes(var1, "io$ct$replay", "(Lio/combatturbo/agent/TessReplayEntry;)V", "org/lwjgl/opengl/GL11", "glVertex3d", 184) == 1L
                  && invokes(var1, "io$ct$replay", "(Lio/combatturbo/agent/TessReplayEntry;)V", "org/lwjgl/opengl/GL11", "glColor3d", 184) == 1L;
         }
      }

      private static byte[] serialized(ClassNode var0) {
         ClassWriter var1 = new ClassWriter(0);
         var0.accept(var1);
         return var1.toByteArray();
      }

      private static MethodNode method(ClassNode var0, String var1, String var2) {
         return var0.methods.stream().filter(var2x -> var2x.name.equals(var1) && var2x.desc.equals(var2)).findFirst().orElseThrow();
      }

      private static boolean field(ClassNode var0, String var1, int var2, String var3) {
         return var0.fields.stream().anyMatch(var3x -> var3x.name.equals(var1) && var3x.access == var2 && var3x.desc.equals(var3));
      }

      private static long invokes(ClassNode var0, String var1, String var2, String var3, String var4, int var5) {
         return Arrays.stream(method(var0, var1, var2).instructions.toArray())
            .filter(
               var3x -> var3x.getOpcode() == var5
                  && (
                     var3x instanceof MethodInsnNode var5x && var5x.owner.equals(var3) && var5x.name.equals(var4)
                        || var3x instanceof FieldInsnNode var4x && var4x.owner.equals(var3) && var4x.name.equals(var4)
                  )
            )
            .count();
      }

      private static AbstractInsnNode at(MethodNode var0, int var1) {
         return Arrays.stream(var0.instructions.toArray()).filter(var1x -> var1x.getOpcode() == var1).findFirst().orElseThrow();
      }

      private static InsnNode op(int var0) {
         return new InsnNode(var0);
      }

      private static VarInsnNode v(int var0, int var1) {
         return new VarInsnNode(var0, var1);
      }

      private static FieldInsnNode f(int var0, String var1, String var2, String var3) {
         return new FieldInsnNode(var0, var1, var2, var3);
      }

      private static MethodInsnNode c(int var0, String var1, String var2, String var3) {
         return new MethodInsnNode(var0, var1, var2, var3, false);
      }

      private void bounds(ClassNode var1) {
         var1.fields.add(new FieldNode(4225, "io$ct$tessCache", "Ljava/lang/Object;", null, null));
         MethodNode var2 = method(var1, "clone", "()L" + this.B + ";");
         var2.instructions.insertBefore(at(var2, 176), ShapePatch.seq(op(89), op(1), f(181, this.B, "io$ct$tessCache", "Ljava/lang/Object;")));
      }

      private void callback(ClassNode var1) {
         var1.fields.add(new FieldNode(4225, "io$ct$capture", "Ljava/lang/Object;", null, null));
         MethodNode var2 = new MethodNode(1, "error", "(I)V", null, null);
         var2.instructions.add(op(177));
         var1.methods.add(var2);
         this.hook(method(var1, "begin", "(I)V"), "onBegin", "(I)V", v(21, 1));
         this.hook(method(var1, "end", "()V"), "onEnd", "()V");
         this.hook(
            method(var1, "vertex", "(Ljava/lang/Object;)V"), "onVertex", "([D)V", v(25, 2), f(180, "com/fs/starfarer/util/Object", this.vertexArray, "[D")
         );
         this.hook(var2, "onError", "()V");
      }

      private void hook(MethodNode var1, String var2, String var3, AbstractInsnNode... var4) {
         LabelNode var5 = new LabelNode();
         LabelNode var6 = new LabelNode();
         InsnList var7 = ShapePatch.seq(
            v(25, 0),
            f(180, this.C, "io$ct$capture", "Ljava/lang/Object;"),
            op(89),
            new JumpInsnNode(198, var5),
            new TypeInsnNode(192, "io/combatturbo/agent/TessCapture")
         );

         for (AbstractInsnNode var11 : var4) {
            var7.add(var11);
         }

         var7.add(ShapePatch.seq(c(182, "io/combatturbo/agent/TessCapture", var2, var3), new JumpInsnNode(167, var6), var5, op(87), var6));
         var1.instructions.insertBefore(at(var1, 177), var7);
      }

      private static InsnList args() {
         return ShapePatch.seq(v(25, 0), v(23, 1), v(23, 2), v(23, 3));
      }

      private void tesselator(ClassNode var1) {
         var1.fields.add(new FieldNode(4122, "io$ct$ready", "Z", null, null));
         this.addTemplate(var1);
         MethodNode var2 = method(var1, "<clinit>", "()V");
         var2.instructions
            .insertBefore(
               at(var2, 177),
               ShapePatch.seq(
                  new LdcInsnNode(Type.getObjectType(this.B)),
                  new LdcInsnNode(Type.getObjectType(this.C)),
                  c(184, "io/combatturbo/agent/TessCapture", "carriersReady", "(Ljava/lang/Class;Ljava/lang/Class;)Z"),
                  f(179, "com/fs/starfarer/util/Tesselator", "io$ct$ready", "Z")
               )
            );
         MethodNode var3 = method(var1, this.drawName, this.DRAW);
         AbstractInsnNode var4 = Arrays.stream(var3.instructions.toArray())
            .filter(var0 -> var0 instanceof VarInsnNode var1x && var1x.getOpcode() == 58 && var1x.var == 5)
            .findFirst()
            .orElseThrow();
         AbstractInsnNode var5 = at(var3, 177);
         int var6 = var3.maxLocals++;
         LabelNode var7 = new LabelNode();
         InsnList var8 = args();
         var8.add(
            ShapePatch.seq(
               c(184, "com/fs/starfarer/util/Tesselator", "io$ct$prepare", this.ARG + ")Lio/combatturbo/agent/TessCapture;"),
               v(58, var6),
               v(25, var6),
               f(178, "io/combatturbo/agent/TessCapture", "HIT", "Lio/combatturbo/agent/TessCapture;"),
               new JumpInsnNode(166, var7),
               op(177),
               var7
            )
         );
         var3.instructions.insert(var8);
         LabelNode var9 = new LabelNode();
         var3.instructions
            .insert(
               var4,
               ShapePatch.seq(
                  v(25, var6),
                  new JumpInsnNode(198, var9),
                  v(25, 5),
                  v(25, var6),
                  f(181, this.C, "io$ct$capture", "Ljava/lang/Object;"),
                  v(25, 4),
                  new LdcInsnNode(100103),
                  v(25, 5),
                  c(182, "org/lwjgl/util/glu/tessellation/GLUtessellatorImpl", "gluTessCallback", "(ILorg/lwjgl/util/glu/GLUtessellatorCallback;)V"),
                  var9
               )
            );
         LabelNode var10 = new LabelNode();
         InsnList var11 = ShapePatch.seq(v(25, var6), new JumpInsnNode(198, var10));
         var11.add(args());
         var11.add(
            ShapePatch.seq(v(25, var6), c(184, "com/fs/starfarer/util/Tesselator", "io$ct$publish", this.ARG + "Lio/combatturbo/agent/TessCapture;)V"), var10)
         );
         var3.instructions.insertBefore(var5, var11);
      }

      private void addTemplate(final ClassNode var1) {
         final SimpleRemapper var2 = new SimpleRemapper(
            Map.of(
               "io/combatturbo/agent/TessTemplate",
               "com/fs/starfarer/util/Tesselator",
               "io/combatturbo/agent/TessTemplate$Bounds",
               this.B,
               "io/combatturbo/agent/TessTemplate$Seg",
               this.B + "$o",
               "io/combatturbo/agent/TessTemplate$Vec",
               "org/lwjgl/util/vector/Vector2f",
               "io/combatturbo/agent/TessTemplate$Gl",
               "org/lwjgl/opengl/GL11"
            )
         );

         try {
            try (InputStream var3 = Wave3Tess.class.getResourceAsStream("TessTemplate.class")) {
               ClassVisitor var4 = new ClassVisitor(589824) {
                  @Override
                  public MethodVisitor visitMethod(int var1x, String var2x, String var3x, String var4x, String[] var5) {
                     if (!var2x.startsWith("io$ct$")) {
                        return null;
                     } else {
                        MethodNode var6 = new MethodNode(var1x | 4096, var2x, var2.mapMethodDesc(var3x), null, var5);
                        var1.methods.add(var6);
                        return new MethodRemapper(var6, var2);
                     }
                  }
               };
               new ClassReader(Objects.requireNonNull(var3)).accept(var4, 6);
            }
         } catch (IOException var8) {
            throw new UncheckedIOException(var8);
         }
      }
   }

   static final class TessPatch implements CombatPatch {
      @Override
      public String id() {
         return "tesselator-bounds-cache";
      }

      @Override
      public String description() {
         return "Replay byte-exact hull bounds GLU primitives on unchanged geometry and color";
      }

      @Override
      public boolean defaultEnabled() {
         return true;
      }

      @Override
      public boolean targetCandidateFilter(String var1) {
         VersionProfile var2 = VersionProfile.current();
         return "com/fs/starfarer/util/Tesselator".equals(var1)
            || (
               var2 == VersionProfile.UNKNOWN
                  ? "com/fs/starfarer/combat/E/o0OO".equals(var1)
                     || "com/fs/starfarer/util/oo0O".equals(var1)
                     || "com/fs/starfarer/combat/E/String".equals(var1)
                     || "com/fs/starfarer/util/P".equals(var1)
                  : Wave3Tess.boundsOwner(var2.isRc10()).equals(var1) || Wave3Tess.callbackOwner(var2.isRc10()).equals(var1)
            );
      }

      @Override
      public MatchPlan inspect(ClassNode var1) {
         return this.targetCandidateFilter(var1.name)
               && var1.fields.stream().noneMatch(var0 -> var0.name.startsWith("io$ct$"))
               && var1.methods.stream().noneMatch(var0 -> var0.name.startsWith("io$ct$"))
            ? MatchPlan.hit("tesselator-bounds-cache", "Verified bounds/callback/GLU contract")
            : MatchPlan.miss("tesselator-bounds-cache: foreign owner or injected member");
      }

      @Override
      public MatchPlan inspectDependencies(ClassLoader var1, ClassNode var2, MatchPlan var3) {
         try {
            if (var1 != null && Class.forName("io/combatturbo/agent/TessCapture".replace('/', '.'), false, var1) == TessCapture.class) {
               VersionProfile var4 = VersionProfile.detect(var1);
               if (var4 == VersionProfile.UNKNOWN) {
                  return MatchPlan.miss("tesselator-bounds-cache: unknown core symbols");
               } else {
                  boolean var5 = var4.isRc10();
                  if (!Set.of("com/fs/starfarer/util/Tesselator", Wave3Tess.boundsOwner(var5), Wave3Tess.callbackOwner(var5)).contains(var2.name)) {
                     return MatchPlan.miss("tesselator-bounds-cache: defining loader/profile mismatch");
                  } else {
                     for (String var7 : TessShape.owners(var5)) {
                        try {
                           MatchPlan var17;
                           try (InputStream var8 = var1.getResourceAsStream(var7 + ".class")) {
                              if (var8 == null) {
                                 return MatchPlan.miss("tesselator-bounds-cache: absent " + var7);
                              }

                              ClassNode var9 = BytecodeChecks.read(var8.readAllBytes());
                              String var10 = TessShape.check(var9, var5);
                              if (var7.equals(var9.name) && var10 == null) {
                                 if (var7.equals(var2.name)
                                    && (
                                       !Arrays.equals(Wave3Tess.Emitter.serialized(var2), Wave3Tess.Emitter.serialized(var9))
                                          || TessShape.check(var2, var5) != null
                                    )) {
                                    return MatchPlan.miss("tesselator-bounds-cache: incoming transformation drift " + var7);
                                 }
                                 continue;
                              }

                              var17 = MatchPlan.miss("tesselator-bounds-cache: resource drift " + var7 + " " + var10);
                           }

                           return var17;
                        } catch (IndexOutOfBoundsException | IllegalArgumentException var14) {
                           return MatchPlan.miss("tesselator-bounds-cache: invalid resource " + var7);
                        }
                     }

                     return new MatchPlan(true, var5 ? "RC10" : "RC8", "", var3.reason());
                  }
               }
            } else {
               return MatchPlan.miss("tesselator-bounds-cache: runtime bridge invisible");
            }
         } catch (LinkageError | Exception var15) {
            return MatchPlan.miss("tesselator-bounds-cache: dependency guard " + var15);
         }
      }

      @Override
      public void apply(ClassNode var1, MatchPlan var2) {
         Wave3Tess.Emitter var3 = new Wave3Tess.Emitter("RC10".equals(var2.method()));
         if (var3.B.equals(var1.name)) {
            var3.bounds(var1);
         } else if (var3.C.equals(var1.name)) {
            var3.callback(var1);
         } else {
            if (!"com/fs/starfarer/util/Tesselator".equals(var1.name)) {
               throw new IllegalArgumentException(var1.name);
            }

            var3.tesselator(var1);
         }
      }

      @Override
      public boolean postVerify(ClassNode var1) {
         boolean var2 = "com/fs/starfarer/combat/E/String".equals(var1.name)
            || "com/fs/starfarer/util/P".equals(var1.name)
            || "com/fs/starfarer/util/Tesselator".equals(var1.name)
               && var1.methods
                  .stream()
                  .anyMatch(var0 -> var0.name.equals(Wave3Tess.drawName(true)) && var0.desc.equals("(Lcom/fs/starfarer/combat/E/String;FFF)V"));
         return new Wave3Tess.Emitter(var2).verify(var1);
      }
   }
}
