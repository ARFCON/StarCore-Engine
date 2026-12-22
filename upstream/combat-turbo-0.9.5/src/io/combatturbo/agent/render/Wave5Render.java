package io.combatturbo.agent.render;

import io.combatturbo.agent.CombatPatch;
import io.combatturbo.agent.MatchPlan;
import io.combatturbo.shaded.org.objectweb.asm.tree.AbstractInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.AnnotationNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.ClassNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.InsnList;
import io.combatturbo.shaded.org.objectweb.asm.tree.InsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.JumpInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.LabelNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.TryCatchBlockNode;
import java.util.ArrayList;
import java.util.List;

public final class Wave5Render {
   private static final String CUSTOM = "com/fs/starfarer/combat/entities/CustomCombatEntity";
   private static final String EVERY = "com/fs/starfarer/title/Object/L$Oo";
   private static final String BATCH = "io/combatturbo/agent/render/RenderBatch";
   private static final String PLUG = "com/fs/starfarer/api/combat/CombatLayeredRenderingPlugin";
   private static final String EFP = "com/fs/starfarer/api/combat/EveryFrameCombatPlugin";

   private Wave5Render() {
   }

   public static List<CombatPatch> patches() {
      return List.of(new Wave5Render.Guarded(new SpriteBatchPatch()), new Wave5Render.Guarded(new EngineFlameBatchPatch()));
   }

   private static boolean adapter(String var0) {
      return "com/fs/starfarer/combat/entities/CustomCombatEntity".equals(var0) || "com/fs/starfarer/title/Object/L$Oo".equals(var0);
   }

   private static List<MethodNode> methods(ClassNode var0) {
      ArrayList var1 = new ArrayList();

      for (MethodNode var3 : var0.methods) {
         if ("com/fs/starfarer/combat/entities/CustomCombatEntity".equals(var0.name)
               && var3.name.equals("render")
               && var3.desc.equals("(Lcom/fs/starfarer/api/combat/CombatEngineLayers;Lcom/fs/starfarer/combat/CombatViewport;)V")
            || "com/fs/starfarer/title/Object/L$Oo".equals(var0.name)
               && var3.desc.equals("(Lcom/fs/starfarer/api/combat/ViewportAPI;)V")
               && (var3.name.equals("new") || var3.name.equals("o00000"))) {
            var1.add(var3);
         }
      }

      return var1;
   }

   private static boolean shape(ClassNode var0, boolean var1) {
      List<MethodNode> var2 = methods(var0);
      if (var2.size() != ("com/fs/starfarer/title/Object/L$Oo".equals(var0.name) ? 2 : 1)) {
         return false;
      } else {
         for (MethodNode var4 : var2) {
            ArrayList var5 = new ArrayList();
            int var6 = 0;
            int var7 = 0;
            int var8 = 0;

            for (AbstractInsnNode var10 : var4.instructions) {
               if (var10.getOpcode() == 177) {
                  var8++;
               }

               if (var10 instanceof MethodInsnNode var11) {
                  if (var11.owner.equals("io/combatturbo/agent/render/RenderBatch")) {
                     if (var11.name.equals("barrierBeforeOpaque") && var11.desc.equals("()V")) {
                        var6++;
                     } else {
                        if (!var11.name.equals("barrierAfterOpaque") || !var11.desc.equals("()V")) {
                           return false;
                        }

                        var7++;
                     }
                  } else if (var11.owner.equals("com/fs/starfarer/api/combat/CombatLayeredRenderingPlugin")
                     || var11.owner.equals("com/fs/starfarer/api/combat/EveryFrameCombatPlugin")) {
                     if (var11.getOpcode() != 185) {
                        return false;
                     }

                     var5.add(var11.name);
                  }
               }
            }

            List var12 = "com/fs/starfarer/combat/entities/CustomCombatEntity".equals(var0.name)
               ? List.of("getRenderRadius", "render")
               : List.of(var4.name.equals("new") ? "renderInWorldCoords" : "renderInUICoords");
            if (var8 == 0 || !var5.equals(var12) || var6 != (var1 ? 1 : 0) || var7 != (var1 ? 2 : 0) || var4.tryCatchBlocks.size() != (var1 ? 1 : 0)) {
               return false;
            }
         }

         return true;
      }
   }

   private static MethodInsnNode call(String var0) {
      return new MethodInsnNode(184, "io/combatturbo/agent/render/RenderBatch", var0, "()V", false);
   }

   private static void wrap(MethodNode var0) {
      LabelNode var1 = new LabelNode();
      LabelNode var2 = new LabelNode();
      LabelNode var3 = new LabelNode();
      LabelNode var4 = new LabelNode();

      for (AbstractInsnNode var8 : var0.instructions.toArray()) {
         if (var8.getOpcode() == 177) {
            var0.instructions.set(var8, new JumpInsnNode(167, var3));
         }
      }

      InsnList var9 = new InsnList();
      var9.add(call("barrierBeforeOpaque"));
      var9.add(var1);
      var0.instructions.insert(var9);
      var0.instructions.add(var2);
      var0.instructions.add(var3);
      var0.instructions.add(call("barrierAfterOpaque"));
      var0.instructions.add(new InsnNode(177));
      var0.instructions.add(var4);
      var0.instructions.add(call("barrierAfterOpaque"));
      var0.instructions.add(new InsnNode(191));
      var0.tryCatchBlocks.add(new TryCatchBlockNode(var1, var2, var4, null));
   }

   private static boolean previousRenderOwner(ClassNode var0) {
      if (var0.invisibleAnnotations != null) {
         for (AnnotationNode var3 : var0.invisibleAnnotations) {
            if (var3.desc.equals("Lio/combatturbo/agent/Ownership;")
               && var3.values != null
               && var3.values.size() == 2
               && var3.values.get(1) instanceof List var1
               && (var1.contains("render-sprite-batch") || var1.contains("render-engine-flame-batch"))) {
               return true;
            }
         }
      }

      return false;
   }

   private record Guarded(CombatPatch body) implements CombatPatch {
      @Override
      public String id() {
         return this.body.id();
      }

      @Override
      public String description() {
         return this.body.description();
      }

      @Override
      public boolean defaultEnabled() {
         return false;
      }

      @Override
      public boolean targetCandidateFilter(String var1) {
         return "com/fs/starfarer/combat/CombatEngine".equals(var1) || Wave5Render.adapter(var1) || this.body.targetCandidateFilter(var1);
      }

      @Override
      public MatchPlan inspect(ClassNode var1) {
         if ("com/fs/starfarer/combat/CombatEngine".equals(var1.name)) {
            return !CombatRenderPass.vanilla(var1) && (!Wave5Render.previousRenderOwner(var1) || !CombatRenderPass.wrapped(var1))
               ? MatchPlan.miss("RC8 CombatEngine.render drift")
               : MatchPlan.hit(this.id(), "RC8 authenticated particle corridors");
         } else if (!Wave5Render.adapter(var1.name)) {
            return this.body.inspect(var1);
         } else {
            return !Wave5Render.shape(var1, false) && !Wave5Render.shape(var1, true)
               ? MatchPlan.miss("callback adapter drift")
               : MatchPlan.hit(this.id(), "RC8 rendering callback boundary");
         }
      }

      @Override
      public MatchPlan inspectDependencies(ClassLoader var1, ClassNode var2, MatchPlan var3) {
         if (var1 != ClassLoader.getSystemClassLoader()) {
            return MatchPlan.miss("requires system loader bridge");
         } else {
            return !"com/fs/starfarer/combat/CombatEngine".equals(var2.name) && !Wave5Render.adapter(var2.name)
               ? this.body.inspectDependencies(var1, var2, var3)
               : var3;
         }
      }

      @Override
      public void apply(ClassNode var1, MatchPlan var2) {
         if ("com/fs/starfarer/combat/CombatEngine".equals(var1.name)) {
            if (!CombatRenderPass.wrapped(var1)) {
               CombatRenderPass.instrument(var1);
            }
         } else if (!Wave5Render.adapter(var1.name)) {
            this.body.apply(var1, var2);
         } else {
            if (!Wave5Render.shape(var1, true)) {
               for (MethodNode var4 : Wave5Render.methods(var1)) {
                  Wave5Render.wrap(var4);
               }
            }
         }
      }

      @Override
      public boolean postVerify(ClassNode var1) {
         return "com/fs/starfarer/combat/CombatEngine".equals(var1.name)
            ? CombatRenderPass.wrapped(var1)
            : (Wave5Render.adapter(var1.name) ? Wave5Render.shape(var1, true) : this.body.postVerify(var1));
      }
   }
}
