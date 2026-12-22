package io.combatturbo.agent;

import io.combatturbo.shaded.org.objectweb.asm.tree.AbstractInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.ClassNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.FieldInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.FieldNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.InsnList;
import io.combatturbo.shaded.org.objectweb.asm.tree.InsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.JumpInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.LabelNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodNode;
import java.util.List;

public final class ObjectRepositoryGetListCachePatch extends ShapePatch {
   static final String R = "com/fs/util/container/repo/ObjectRepository";
   static final String K = "io$ct$listKey";
   static final String V = "io$ct$listVal";
   static final String KD = "Ljava/lang/Class;";
   static final String VD = "Ljava/util/List;";
   static final String GD = "(Ljava/lang/Class;)Ljava/util/List;";
   static final int FLAGS = 4226;
   private final boolean workerSafe;
   static final int SLOTS = 4;
   static final int PROBE = 9;
   static final int INVALID = 24;

   public ObjectRepositoryGetListCachePatch() {
      this(false);
   }

   public ObjectRepositoryGetListCachePatch(boolean var1) {
      super("com/fs/util/container/repo/ObjectRepository", "repo-getlist-cache", "Four-slot class identity cache retaining live list identity");
      this.workerSafe = var1;
   }

   static FieldInsnNode cache(int var0, String var1) {
      return fld(var0, "com/fs/util/container/repo/ObjectRepository", var1, var1.startsWith("io$ct$listKey") ? "Ljava/lang/Class;" : "Ljava/util/List;");
   }

   static boolean cf(AbstractInsnNode var0, int var1, String var2) {
      return f(var0, var1, "com/fs/util/container/repo/ObjectRepository", var2, var2.startsWith("io$ct$listKey") ? "Ljava/lang/Class;" : "Ljava/util/List;");
   }

   static InsnList invalid() {
      InsnList var0 = new InsnList();

      for (int var1 = 0; var1 < 4; var1++) {
         for (String var3 : List.of("io$ct$listKey", "io$ct$listVal")) {
            var0.add(seq(new AbstractInsnNode[]{ld(0), new InsnNode(1), cache(181, var3 + var1)}));
         }
      }

      return var0;
   }

   static void cleared(List<AbstractInsnNode> var0, int var1) {
      for (int var2 = 0; var2 < 4; var2++) {
         for (String var4 : List.of("io$ct$listKey", "io$ct$listVal")) {
            CollisionGridPatch.need(
               v((AbstractInsnNode)var0.get(var1), 25, 0)
                  && ((AbstractInsnNode)var0.get(var1 + 1)).getOpcode() == 1
                  && cf((AbstractInsnNode)var0.get(var1 + 2), 181, var4 + var2),
               "invalidate " + var4 + var2
            );
            var1 += 3;
         }
      }
   }

   @Override
   void check(ClassNode var1, boolean var2) {
      for (int var3 = 0; var3 < 4; var3++) {
         for (String var5 : List.of("io$ct$listKey", "io$ct$listVal")) {
            String var6 = var5 + var3;
            List var7 = var1.fields.stream().filter(var1x -> var1x.name.equals(var6)).toList();
            CollisionGridPatch.need(
               var7.size() == (var2 ? 1 : 0)
                  && (
                     !var2
                        || ((FieldNode)var7.get(0)).access == 4226
                           && ((FieldNode)var7.get(0)).desc.equals(var5.equals("io$ct$listKey") ? "Ljava/lang/Class;" : "Ljava/util/List;")
                  ),
               "cache field " + var6
            );
         }
      }

      CollisionGridPatch.need(
         var1.fields.stream().filter(var0 -> var0.name.equals("lists") && var0.desc.equals("Ljava/util/Map;") && (var0.access & 8) == 0).count() == 1L,
         "lists map"
      );
      MethodNode var12 = CollisionGridPatch.method(var1, "getList", "(Ljava/lang/Class;)Ljava/util/List;");
      CollisionGridPatch.hasFlags(var12, 1);
      CollisionGridPatch.need(var12.tryCatchBlocks.isEmpty(), "getList handlers");
      CollisionGridPatch.need((var12.access & 32) != 0 == (var2 && this.workerSafe), "repository getList monitor");

      for (MethodNode var15 : List.of(CollisionGridPatch.method(var1, "clear", "()V"), CollisionGridPatch.method(var1, "readResolve", "()Ljava/lang/Object;"))) {
         CollisionGridPatch.need((var15.access & 32) != 0 == (var2 && this.workerSafe), "repository cache writer monitor");
      }

      List var14 = CollisionGridPatch.ops(var12);
      int var16 = var2 ? 36 : 0;
      int var17 = 20 + var16 + (var2 ? 31 : 0);
      CollisionGridPatch.need(var14.size() == var17, "getList size");
      if (var2) {
         for (int var18 = 0; var18 < 4; var18++) {
            int var8 = var18 * 9;
            CollisionGridPatch.need(
               v((AbstractInsnNode)var14.get(var8), 25, 0)
                  && cf((AbstractInsnNode)var14.get(var8 + 1), 180, "io$ct$listKey" + var18)
                  && v((AbstractInsnNode)var14.get(var8 + 2), 25, 1)
                  && jumps((AbstractInsnNode)var14.get(var8 + 3), 166, (AbstractInsnNode)var14.get(var8 + 9))
                  && v((AbstractInsnNode)var14.get(var8 + 4), 25, 0)
                  && cf((AbstractInsnNode)var14.get(var8 + 5), 180, "io$ct$listVal" + var18)
                  && ((AbstractInsnNode)var14.get(var8 + 6)).getOpcode() == 89
                  && jumps((AbstractInsnNode)var14.get(var8 + 7), 199, (AbstractInsnNode)var14.get(var17 - 1))
                  && ((AbstractInsnNode)var14.get(var8 + 8)).getOpcode() == 87
                  && ((AbstractInsnNode)var14.get(var17 - 1)).getOpcode() == 176,
               "hit path " + var18
            );
         }
      }

      CollisionGridPatch.need(
         v((AbstractInsnNode)var14.get(var16), 25, 0)
            && f((AbstractInsnNode)var14.get(var16 + 1), 180, "com/fs/util/container/repo/ObjectRepository", "lists", "Ljava/util/Map;")
            && v((AbstractInsnNode)var14.get(var16 + 2), 25, 1)
            && CollisionGridPatch.call((AbstractInsnNode)var14.get(var16 + 3), 185, "java/util/Map", "get", "(Ljava/lang/Object;)Ljava/lang/Object;")
            && CollisionGridPatch.type((AbstractInsnNode)var14.get(var16 + 4), 192, "java/util/List")
            && v((AbstractInsnNode)var14.get(var16 + 5), 58, 2)
            && v((AbstractInsnNode)var14.get(var16 + 6), 25, 2)
            && jumps((AbstractInsnNode)var14.get(var16 + 7), 199, (AbstractInsnNode)var14.get(var16 + 18))
            && CollisionGridPatch.type((AbstractInsnNode)var14.get(var16 + 8), 187, "java/util/ArrayList")
            && ((AbstractInsnNode)var14.get(var16 + 9)).getOpcode() == 89
            && CollisionGridPatch.call((AbstractInsnNode)var14.get(var16 + 10), 183, "java/util/ArrayList", "<init>", "()V")
            && v((AbstractInsnNode)var14.get(var16 + 11), 58, 2)
            && v((AbstractInsnNode)var14.get(var16 + 12), 25, 0)
            && f((AbstractInsnNode)var14.get(var16 + 13), 180, "com/fs/util/container/repo/ObjectRepository", "lists", "Ljava/util/Map;")
            && v((AbstractInsnNode)var14.get(var16 + 14), 25, 1)
            && v((AbstractInsnNode)var14.get(var16 + 15), 25, 2)
            && CollisionGridPatch.call(
               (AbstractInsnNode)var14.get(var16 + 16), 185, "java/util/Map", "put", "(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"
            )
            && ((AbstractInsnNode)var14.get(var16 + 17)).getOpcode() == 87,
         "vanilla lookup"
      );
      int var19 = var16 + 18;
      if (var2) {
         for (int var20 = 3; var20 > 0; var20--) {
            for (String var10 : List.of("io$ct$listKey", "io$ct$listVal")) {
               CollisionGridPatch.need(
                  v((AbstractInsnNode)var14.get(var19), 25, 0)
                     && v((AbstractInsnNode)var14.get(var19 + 1), 25, 0)
                     && cf((AbstractInsnNode)var14.get(var19 + 2), 180, var10 + (var20 - 1))
                     && cf((AbstractInsnNode)var14.get(var19 + 3), 181, var10 + var20),
                  "shift " + var10 + var20
               );
               var19 += 4;
            }
         }

         CollisionGridPatch.need(
            v((AbstractInsnNode)var14.get(var19), 25, 0)
               && v((AbstractInsnNode)var14.get(var19 + 1), 25, 1)
               && cf((AbstractInsnNode)var14.get(var19 + 2), 181, "io$ct$listKey0")
               && v((AbstractInsnNode)var14.get(var19 + 3), 25, 0)
               && v((AbstractInsnNode)var14.get(var19 + 4), 25, 2)
               && cf((AbstractInsnNode)var14.get(var19 + 5), 181, "io$ct$listVal0"),
            "slow cache write"
         );
         var19 += 6;
      }

      CollisionGridPatch.need(v((AbstractInsnNode)var14.get(var19), 25, 2) && ((AbstractInsnNode)var14.get(var19 + 1)).getOpcode() == 176, "return list");
      List var21 = CollisionGridPatch.ops(CollisionGridPatch.method(var1, "clear", "()V"));
      int var22 = CollisionGridPatch.one(var21, var0 -> f(var0, 180, "com/fs/util/container/repo/ObjectRepository", "lists", "Ljava/util/Map;"), "clear lists");
      CollisionGridPatch.need(
         v((AbstractInsnNode)var21.get(var22 - 1), 25, 0)
            && CollisionGridPatch.call((AbstractInsnNode)var21.get(var22 + 1), 185, "java/util/Map", "clear", "()V")
            && CollisionGridPatch.one(var21, var0 -> var0.getOpcode() == 177, "clear return") == var21.size() - 1,
         "clear layout"
      );
      List var23 = CollisionGridPatch.ops(CollisionGridPatch.method(var1, "readResolve", "()Ljava/lang/Object;"));
      int var11 = CollisionGridPatch.one(
         var23, var0 -> f(var0, 181, "com/fs/util/container/repo/ObjectRepository", "lists", "Ljava/util/Map;"), "rebuild lists"
      );
      CollisionGridPatch.need(CollisionGridPatch.one(var23, var0 -> var0.getOpcode() == 176, "resolve return") == var23.size() - 1, "resolve layout");
      if (var2) {
         cleared(var21, var21.size() - 1 - 24);
         cleared(var23, var11 + 1);
         cleared(var23, var23.size() - 1 - 24);
      }
   }

   @Override
   int expectedMethodAccess(ClassNode var1, MethodNode var2) {
      if (!this.workerSafe) {
         return var2.access;
      } else {
         String var3 = var2.name + var2.desc;

         return switch (var3) {
            case "getList(Ljava/lang/Class;)Ljava/util/List;", "getMap(Ljava/lang/Class;)Ljava/util/Map;", "clear()V", "readResolve()Ljava/lang/Object;", "writeReplace()Ljava/lang/Object;", "add(Ljava/lang/Object;)Z", "remove(Ljava/lang/Object;)Z", "addAll(Ljava/util/Collection;)Z", "removeAll(Ljava/util/Collection;)Z", "retainAll(Ljava/util/Collection;)Z", "contains(Ljava/lang/Object;)Z", "containsAll(Ljava/util/Collection;)Z", "isEmpty()Z", "size()I", "toArray()[Ljava/lang/Object;", "toArray([Ljava/lang/Object;)[Ljava/lang/Object;", "iterator()Ljava/util/Iterator;" -> var2.access
               | 32;
            default -> var2.access;
         };
      }
   }

   @Override
   public void apply(ClassNode var1, MatchPlan var2) {
      for (int var3 = 0; var3 < 4; var3++) {
         var1.fields.add(new FieldNode(4226, "io$ct$listKey" + var3, "Ljava/lang/Class;", null, null));
         var1.fields.add(new FieldNode(4226, "io$ct$listVal" + var3, "Ljava/util/List;", null, null));
      }

      MethodNode var11 = CollisionGridPatch.method(var1, "getList", "(Ljava/lang/Class;)Ljava/util/List;");
      if (this.workerSafe) {
         for (MethodNode var5 : var1.methods) {
            var5.access = this.expectedMethodAccess(var1, var5);
         }
      }

      List var12 = CollisionGridPatch.ops(var11);
      LabelNode var13 = new LabelNode();
      InsnList var6 = new InsnList();
      InsnList var7 = new InsnList();

      for (int var8 = 0; var8 < 4; var8++) {
         LabelNode var9 = new LabelNode();
         var6.add(
            seq(
               new AbstractInsnNode[]{
                  ld(0),
                  cache(180, "io$ct$listKey" + var8),
                  ld(1),
                  new JumpInsnNode(166, var9),
                  ld(0),
                  cache(180, "io$ct$listVal" + var8),
                  new InsnNode(89),
                  new JumpInsnNode(199, var13),
                  new InsnNode(87),
                  var9
               }
            )
         );
      }

      for (int var14 = 3; var14 > 0; var14--) {
         for (String var10 : List.of("io$ct$listKey", "io$ct$listVal")) {
            var7.add(seq(new AbstractInsnNode[]{ld(0), ld(0), cache(180, var10 + (var14 - 1)), cache(181, var10 + var14)}));
         }
      }

      var7.add(seq(new AbstractInsnNode[]{ld(0), ld(1), cache(181, "io$ct$listKey0"), ld(0), ld(2), cache(181, "io$ct$listVal0")}));
      var11.instructions.insertBefore((AbstractInsnNode)var12.get(0), var6);
      var11.instructions.insertBefore((AbstractInsnNode)var12.get(18), var7);
      var11.instructions.add(seq(new AbstractInsnNode[]{var13, new InsnNode(176)}));
      MethodNode var15 = CollisionGridPatch.method(var1, "clear", "()V");
      var15.instructions.insertBefore(CollisionGridPatch.ops(var15).get(CollisionGridPatch.ops(var15).size() - 1), invalid());
      MethodNode var17 = CollisionGridPatch.method(var1, "readResolve", "()Ljava/lang/Object;");
      List var18 = CollisionGridPatch.ops(var17);
      var17.instructions
         .insert(
            (AbstractInsnNode)var18.get(
               CollisionGridPatch.one(
                  var18, var0 -> f(var0, 181, "com/fs/util/container/repo/ObjectRepository", "lists", "Ljava/util/Map;"), "resolve map reset"
               )
            ),
            invalid()
         );
      var17.instructions.insertBefore((AbstractInsnNode)var18.get(var18.size() - 1), invalid());
   }
}
