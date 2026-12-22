package io.combatturbo.agent.render;

import io.combatturbo.shaded.org.objectweb.asm.Type;
import io.combatturbo.shaded.org.objectweb.asm.tree.AbstractInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.ClassNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.FieldInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.FrameNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.InsnList;
import io.combatturbo.shaded.org.objectweb.asm.tree.InsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.JumpInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.LabelNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.LdcInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.LineNumberNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.TryCatchBlockNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.VarInsnNode;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

final class SpriteScopePatch {
   static final String OWNER = "com/fs/starfarer/renderers/damage/I";
   static final String PULSE = "com/fs/starfarer/renderers/damage/ooOO";
   static final String GLOW = "com/fs/starfarer/renderers/if";
   static final String ENGINES = "com/fs/starfarer/combat/entities/G";
   static final String JITTER = "com/fs/starfarer/renderers/JitterRenderer";
   static final String OFFSETS = "com/fs/starfarer/renderers/O";
   private static final String JITTER_HASH = "5bed2ed592672b5425c39596d859f2bbfda3554c38b5ce20934f65f1e7e742fe";
   private static final String OFFSETS_HASH = "f728e3ca7adfeae53bcdb6a6aa76d7a4f8c65ac55b7ff1813859f8dc2802560e";

   static boolean loop(String var0) {
      return var0.equals("com/fs/starfarer/renderers/JitterRenderer") || var0.equals("com/fs/starfarer/renderers/O");
   }

   static boolean target(String var0) {
      return var0.equals("com/fs/starfarer/renderers/damage/I")
         || var0.equals("com/fs/starfarer/renderers/if")
         || var0.equals("com/fs/starfarer/combat/entities/G")
         || loop(var0);
   }

   private static MethodNode loopMethod(ClassNode var0) {
      return var0.name.equals("com/fs/starfarer/renderers/JitterRenderer")
         ? SpriteBatchPatch.method(var0, "renderWithJitter", "(Lcom/fs/graphics/Sprite;FFFI)V")
         : SpriteBatchPatch.method(var0, "o00000", "(Lcom/fs/graphics/Sprite;FFF)V");
   }

   static boolean loopVerified(ClassNode var0) {
      MethodNode var1 = loopMethod(var0);
      if (var1 == null) {
         return false;
      } else {
         ArrayList var2 = new ArrayList();

         for (AbstractInsnNode var4 : var1.instructions) {
            if (var4 instanceof MethodInsnNode var5 && var5.owner.equals("io/combatturbo/agent/render/SpriteHooks")) {
               var2.add(var5.name);
            }
         }

         return var2.equals(List.of("enterWorldScope", "guardedReceiver", "clear", "exitWorldScope", "exitWorldScope"));
      }
   }

   private static MethodNode find(ClassNode var0) {
      return SpriteBatchPatch.method(var0, "super", var0.name.equals("com/fs/starfarer/renderers/damage/I") ? "(F)V" : "(FFFZ)V");
   }

   private static List<SpriteScopePatch.Range> ranges(ClassNode var0) {
      if (!var0.name.equals("com/fs/starfarer/combat/entities/G")) {
         return ranges(var0, find(var0));
      } else {
         List<SpriteScopePatch.Range> var1 = ranges(var0, SpriteBatchPatch.method(var0, "o00000", "(F)V"));
         List<SpriteScopePatch.Range> var2 = ranges(var0, SpriteBatchPatch.method(var0, "class", "(F)V"));
         return var1.size() == 1 && var2.size() == 1 ? List.of((SpriteScopePatch.Range)var1.get(0), (SpriteScopePatch.Range)var2.get(0)) : List.of();
      }
   }

   private static List<SpriteScopePatch.Range> ranges(ClassNode var0, MethodNode var1) {
      if (var1 == null) {
         return List.of();
      } else {
         ArrayList var2 = new ArrayList();

         for (AbstractInsnNode var4 : var1.instructions) {
            if (var4 instanceof MethodInsnNode var5 && rendered(var5)) {
               var2.add(var5);
            }
         }

         List<SpriteScopePatch.Range> var11;
         if (var0.name.equals("com/fs/starfarer/renderers/damage/I") && var2.size() == 5) {
            var11 = List.of(new SpriteScopePatch.Range(var1, (MethodInsnNode)var2.get(0), (MethodInsnNode)var2.get(3)));
         } else if (var0.name.equals("com/fs/starfarer/renderers/if") && var2.size() == 4) {
            var11 = List.of(
               new SpriteScopePatch.Range(var1, (MethodInsnNode)var2.get(0), (MethodInsnNode)var2.get(1)),
               new SpriteScopePatch.Range(var1, (MethodInsnNode)var2.get(2), (MethodInsnNode)var2.get(3))
            );
         } else {
            if (!var0.name.equals("com/fs/starfarer/combat/entities/G") || var2.size() != 2) {
               return List.of();
            }

            var11 = List.of(new SpriteScopePatch.Range(var1, (MethodInsnNode)var2.get(0), (MethodInsnNode)var2.get(1)));
         }

         for (SpriteScopePatch.Range var13 : var11) {
            int var6 = var1.instructions.indexOf(var13.first);
            int var7 = var1.instructions.indexOf(var13.last);

            for (TryCatchBlockNode var9 : var1.tryCatchBlocks) {
               if (var1.instructions.indexOf(var9.start) <= var7 && var1.instructions.indexOf(var9.end) > var6) {
                  return List.of();
               }
            }

            for (Object var14 = var13.first; var14 != var13.last; var14 = ((AbstractInsnNode)var14).getNext()) {
               int var15 = ((AbstractInsnNode)var14).getOpcode();
               if (!(var14 instanceof MethodInsnNode var10 && guard(var10))
                  && !(
                     var14 instanceof FieldInsnNode var16
                        && (
                           var15 == 180
                              || var15 == 178 && var16.owner.equals("java/awt/Color") && var16.name.equals("white") && var16.desc.equals("Ljava/awt/Color;")
                        )
                  )
                  && !(var14 instanceof LineNumberNode)
                  && !(var14 instanceof FrameNode)
                  && (
                     !Set.of(25, 23, 1, 11, 12, 13, 118, 106, 98, 102, 110, 18).contains(var15)
                        || var14 instanceof LdcInsnNode var17 && !(var17.cst instanceof Float)
                  )) {
                  return List.of();
               }
            }
         }

         return var11;
      }
   }

   static boolean shape(ClassNode var0) {
      return loop(var0.name)
         ? SpriteBatchPatch.same(
            var0,
            var0.name.equals("com/fs/starfarer/renderers/JitterRenderer")
               ? "5bed2ed592672b5425c39596d859f2bbfda3554c38b5ce20934f65f1e7e742fe"
               : "f728e3ca7adfeae53bcdb6a6aa76d7a4f8c65ac55b7ff1813859f8dc2802560e"
         )
         : !ranges(var0).isEmpty();
   }

   private static boolean rendered(MethodInsnNode var0) {
      return var0.getOpcode() == 182
         && var0.owner.equals("com/fs/graphics/Sprite")
         && (var0.name.equals("renderAtCenter") || var0.name.equals("render"))
         && var0.desc.equals("(FF)V");
   }

   private static boolean guard(MethodInsnNode var0) {
      return rendered(var0)
         || var0.getOpcode() == 182
            && (
               var0.owner.equals("com/fs/graphics/Sprite")
                     && (
                        var0.desc.equals("(F)V") && Set.of("setAlphaMult", "setAngle").contains(var0.name)
                           || var0.desc.equals("(FF)V") && var0.name.equals("setSize")
                           || var0.desc.equals("(Ljava/awt/Color;)V") && var0.name.equals("setColor")
                     )
                  || var0.owner.equals("com/fs/starfarer/renderers/damage/ooOO") && var0.desc.equals("()F")
            );
   }

   static boolean dependencies(ClassLoader var0, ClassNode var1) {
      ClassNode var2 = SpriteBatchPatch.read(var0, "com/fs/graphics/Sprite");
      ClassNode var3 = var1.name.equals("com/fs/starfarer/renderers/damage/I") ? SpriteBatchPatch.read(var0, "com/fs/starfarer/renderers/damage/ooOO") : null;
      if (SpriteBatchPatch.same(var2, "66a9a78732daa717fc73d998cef3effa7dbe269f52d636d0c9a16db712de895c")
         && (!var1.name.equals("com/fs/starfarer/renderers/damage/I") || var3 != null)) {
         MethodNode var4 = SpriteBatchPatch.method(var2, "renderAtCenter", "(FF)V");
         if (var4 == null) {
            return false;
         } else {
            List<AbstractInsnNode> var5 = SpriteBatchPatch.ops(var4);
            if (var5.size() == 15
               && var5.get(13) instanceof MethodInsnNode var6
               && var6.getOpcode() == 182
               && var6.owner.equals("com/fs/graphics/Sprite")
               && var6.name.equals("render")
               && var6.desc.equals("(FF)V")) {
               for (AbstractInsnNode var8 : var5) {
                  if (var8 instanceof FieldInsnNode var9 && (!var9.owner.equals("com/fs/graphics/Sprite") || var9.getOpcode() != 180)) {
                     return false;
                  }
               }

               for (SpriteScopePatch.Range var18 : ranges(var1)) {
                  for (Object var10 = var18.first; var10 != var18.last; var10 = ((AbstractInsnNode)var10).getNext()) {
                     if (var10 instanceof MethodInsnNode var19 && guard(var19) && !rendered(var19)) {
                        MethodNode var11 = SpriteBatchPatch.method(var19.owner.equals("com/fs/graphics/Sprite") ? var2 : var3, var19.name, var19.desc);
                        if (var11 == null || !var11.tryCatchBlocks.isEmpty()) {
                           return false;
                        }

                        List var12 = SpriteBatchPatch.ops(var11);
                        String var14 = var19.desc;

                        int[] var13 = switch (var14) {
                           case "(F)V" -> new int[]{25, 23, 181, 177};
                           case "(FF)V" -> new int[]{25, 23, 181, 25, 23, 181, 177};
                           case "(Ljava/awt/Color;)V" -> new int[]{25, 25, 181, 177};
                           default -> new int[]{25, 180, 174};
                        };
                        if (var12.size() != var13.length) {
                           return false;
                        }

                        for (int var20 = 0; var20 < var13.length; var20++) {
                           if (((AbstractInsnNode)var12.get(var20)).getOpcode() != var13[var20]) {
                              return false;
                           }
                        }
                     }
                  }
               }

               return true;
            } else {
               return false;
            }
         }
      } else {
         return false;
      }
   }

   static void apply(ClassNode var0) {
      if (loop(var0.name)) {
         insertLoop(loopMethod(var0));
      } else {
         for (SpriteScopePatch.Range var2 : ranges(var0)) {
            insert(var2.method, var2.first, var2.last);
         }
      }
   }

   private static void insertLoop(MethodNode var0) {
      LabelNode var1 = new LabelNode();
      LabelNode var2 = new LabelNode();
      LabelNode var3 = new LabelNode();
      LabelNode var4 = new LabelNode();
      int var5 = var0.maxLocals;
      var0.maxLocals += 2;

      for (AbstractInsnNode var9 : var0.instructions.toArray()) {
         if (var9.getOpcode() == 177) {
            var0.instructions.set(var9, new JumpInsnNode(167, var3));
         }

         if (var9 instanceof MethodInsnNode var10 && rendered(var10)) {
            InsnList var11 = new InsnList();
            var11.add(new VarInsnNode(56, var5 + 1));
            var11.add(new VarInsnNode(56, var5));
            var11.add(new InsnNode(89));
            var11.add(new LdcInsnNode(Type.getObjectType("com/fs/graphics/Sprite")));
            var11.add(new InsnNode(4));
            var11.add(SpriteBatchPatch.call("io/combatturbo/agent/render/SpriteHooks", "guardedReceiver", "(Ljava/lang/Object;Ljava/lang/Class;Z)V"));
            var11.add(new VarInsnNode(23, var5));
            var11.add(new VarInsnNode(23, var5 + 1));
            var0.instructions.insertBefore(var10, var11);
            var0.instructions.insert(var10, SpriteBatchPatch.call("io/combatturbo/agent/render/SpriteHooks", "clear", "()V"));
         }
      }

      InsnList var12 = new InsnList();
      var12.add(SpriteBatchPatch.call("io/combatturbo/agent/render/SpriteHooks", "enterWorldScope", "()V"));
      var12.add(var1);
      var0.instructions.insert(var12);
      var0.instructions.add(var2);
      var0.instructions.add(var3);
      var0.instructions.add(SpriteBatchPatch.call("io/combatturbo/agent/render/SpriteHooks", "exitWorldScope", "()V"));
      var0.instructions.add(new InsnNode(177));
      var0.instructions.add(var4);
      var0.instructions.add(SpriteBatchPatch.call("io/combatturbo/agent/render/SpriteHooks", "exitWorldScope", "()V"));
      var0.instructions.add(new InsnNode(191));
      var0.tryCatchBlocks.add(new TryCatchBlockNode(var1, var2, var4, null));
   }

   private static void insert(MethodNode var0, MethodInsnNode var1, MethodInsnNode var2) {
      ArrayList<MethodInsnNode> var3 = new ArrayList<>();
      AbstractInsnNode var4 = var1;

      while (true) {
         if (var4 instanceof MethodInsnNode var5) {
            var3.add(var5);
         }

         if (var4 == var2) {
            LabelNode var20 = new LabelNode();
            LabelNode var17 = new LabelNode();
            LabelNode var6 = new LabelNode();
            LabelNode var7 = new LabelNode();
            InsnList var8 = new InsnList();
            var8.add(SpriteBatchPatch.call("io/combatturbo/agent/render/SpriteHooks", "enterScope", "()V"));
            var8.add(var20);
            var0.instructions.insertBefore(var1, var8);
            int var9 = var0.maxLocals;
            var0.maxLocals += 2;

            for (MethodInsnNode var11 : var3) {
               InsnList var12 = new InsnList();
               int var13 = Type.getArgumentTypes(var11.desc).length;
               Type[] var14 = Type.getArgumentTypes(var11.desc);

               for (int var15 = var13 - 1; var15 >= 0; var15--) {
                  var12.add(new VarInsnNode(var14[var15].getOpcode(54), var9 + var15));
               }

               var12.add(new InsnNode(89));
               var12.add(new LdcInsnNode(Type.getObjectType(var11.owner)));
               var12.add(new InsnNode(rendered(var11) ? 4 : 3));
               var12.add(SpriteBatchPatch.call("io/combatturbo/agent/render/SpriteHooks", "guardedReceiver", "(Ljava/lang/Object;Ljava/lang/Class;Z)V"));

               for (int var19 = 0; var19 < var13; var19++) {
                  var12.add(new VarInsnNode(var14[var19].getOpcode(21), var9 + var19));
               }

               var0.instructions.insertBefore(var11, var12);
               if (var11 != var2) {
                  var0.instructions.insert(var11, SpriteBatchPatch.call("io/combatturbo/agent/render/SpriteHooks", "clear", "()V"));
               }
            }

            InsnList var18 = new InsnList();
            var18.add(var17);
            var18.add(SpriteBatchPatch.call("io/combatturbo/agent/render/SpriteHooks", "clear", "()V"));
            var18.add(SpriteBatchPatch.call("io/combatturbo/agent/render/SpriteHooks", "exitScope", "()V"));
            var18.add(new JumpInsnNode(167, var7));
            var18.add(var6);
            var18.add(SpriteBatchPatch.call("io/combatturbo/agent/render/SpriteHooks", "clear", "()V"));
            var18.add(SpriteBatchPatch.call("io/combatturbo/agent/render/SpriteHooks", "exitScope", "()V"));
            var18.add(new InsnNode(191));
            var18.add(var7);
            var0.instructions.insert(var2, var18);
            var0.tryCatchBlocks.add(new TryCatchBlockNode(var20, var17, var6, null));
            return;
         }

         var4 = var4.getNext();
      }
   }

   private record Range(MethodNode method, MethodInsnNode first, MethodInsnNode last) {
   }
}
