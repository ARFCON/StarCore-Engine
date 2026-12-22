package io.combatturbo.agent;

import io.combatturbo.shaded.org.objectweb.asm.tree.AbstractInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.ClassNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.FieldInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.FieldNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.InsnList;
import io.combatturbo.shaded.org.objectweb.asm.tree.InsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.JumpInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MultiANewArrayInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.TypeInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.VarInsnNode;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Predicate;

public final class CollisionGridPatch implements SystemBridgePatch {
   static final String G = "com/fs/starfarer/combat/E/G";
   static final String INNER = "com/fs/starfarer/combat/E/G$o";
   static final String API = "com/fs/starfarer/api/combat/CollisionGridAPI";
   static final String VEC = "Lorg/lwjgl/util/vector/Vector2f;";
   static final String OBJECT = "Ljava/lang/Object;";
   static final String ITER = "Ljava/util/Iterator;";
   static final String CT = "(FFFFF)V";
   static final String CELL = "(IILjava/lang/Object;)V";
   static final String EDIT = "(Ljava/lang/Object;Lorg/lwjgl/util/vector/Vector2f;FF)V";
   static final String QUERY = "(Lorg/lwjgl/util/vector/Vector2f;FF)Ljava/util/Iterator;";
   static final String S = "io/combatturbo/agent/FastGridState";
   static final String STATE = "io$ct$state";
   static final String SD = "Lio/combatturbo/agent/FastGridState;";
   static final String SQ = "(IIII)Ljava/util/Iterator;";
   static final String ARRAY = "[[Ljava/util/List;";
   static final String MAP = "Ljava/util/Map;";
   static final String HM = "java/util/HashMap";
   static final String AL = "java/util/ArrayList";

   @Override
   public String id() {
      return "collision-grid";
   }

   @Override
   public String description() {
      return "Flat cell arena and stable ordered snapshot queries";
   }

   @Override
   public boolean defaultEnabled() {
      return true;
   }

   @Override
   public boolean targetCandidateFilter(String var1) {
      return "com/fs/starfarer/combat/E/G".equals(var1);
   }

   static void need(boolean var0, String var1) {
      if (!var0) {
         throw new CollisionGridPatch.Drift(var1);
      }
   }

   static MethodNode method(ClassNode var0, String var1, String var2) {
      List var3 = var0.methods.stream().filter(var2x -> var2x.name.equals(var1) && var2x.desc.equals(var2)).toList();
      need(var3.size() == 1, "method " + var1 + var2);
      return (MethodNode)var3.get(0);
   }

   static List<AbstractInsnNode> ops(MethodNode var0) {
      return Arrays.stream(var0.instructions.toArray()).filter(var0x -> var0x.getOpcode() >= 0).toList();
   }

   static int one(List<AbstractInsnNode> var0, Predicate<AbstractInsnNode> var1, String var2) {
      int var3 = -1;

      for (int var4 = 0; var4 < var0.size(); var4++) {
         if (var1.test((AbstractInsnNode)var0.get(var4))) {
            need(var3 < 0, "ambiguous " + var2);
            var3 = var4;
         }
      }

      need(var3 >= 0, "missing " + var2);
      return var3;
   }

   static boolean call(AbstractInsnNode var0, int var1, String var2, String var3, String var4) {
      return var0 instanceof MethodInsnNode var5
         && var5.getOpcode() == var1
         && var5.owner.equals(var2)
         && (var3 == null || var5.name.equals(var3))
         && var5.desc.equals(var4);
   }

   static boolean type(AbstractInsnNode var0, int var1, String var2) {
      return var0 instanceof TypeInsnNode var3 && var3.getOpcode() == var1 && var3.desc.equals(var2);
   }

   static boolean field(AbstractInsnNode var0, int var1, String var2) {
      return var0 instanceof FieldInsnNode var3 && var3.getOpcode() == var1 && var3.owner.equals("com/fs/starfarer/combat/E/G") && var3.desc.equals(var2);
   }

   static void aload0(AbstractInsnNode var0) {
      need(var0 instanceof VarInsnNode var1 && var1.getOpcode() == 25 && var1.var == 0, "expected this");
   }

   static void counts(List<AbstractInsnNode> var0, int... var1) {
      for (byte var2 = 0; var2 < var1.length; var2 += 2) {
         int var3 = var1[var2];
         need(var0.stream().filter(var1x -> var1x.getOpcode() == var3).count() == var1[var2 + 1], "opcode count " + var3);
      }
   }

   static void hasFlags(MethodNode var0, int var1) {
      need((var0.access & 15) == var1, "access flags " + var0.name);
   }

   static void checkCoord(List<AbstractInsnNode> var0) {
      counts(var0, 110, 8, 102, 2, 98, 6, 139, 4, 13, 4, 134, 4);
   }

   static String helper(ClassNode var0, String var1, boolean var2) {
      MethodNode var3 = method(var0, var1, "(Ljava/lang/Object;Lorg/lwjgl/util/vector/Vector2f;FF)V");
      hasFlags(var3, 1);
      List var4 = ops(var3);
      checkCoord(var4);
      counts(var4, 132, 2, 164, 2, 182, 1);
      MethodInsnNode var5 = (MethodInsnNode)var4.get(
         one(var4, var0x -> call(var0x, 182, "com/fs/starfarer/combat/E/G", null, "(IILjava/lang/Object;)V"), var1 + " cell call")
      );
      var3 = method(var0, var5.name, "(IILjava/lang/Object;)V");
      hasFlags(var3, 2);
      need(var3.tryCatchBlocks.isEmpty(), "cell exceptions");
      var4 = ops(var3);
      one(var4, var1x -> call(var1x, 185, "java/util/List", var2 ? "add" : "remove", "(Ljava/lang/Object;)Z"), "list mutation");
      counts(var4, 50, var2 ? 5 : 4, 83, var2 ? 1 : 0, 185, 1, 187, var2 ? 1 : 0, 183, var2 ? 1 : 0, 184, 0, 182, 0);
      if (var2) {
         one(var4, var0x -> type(var0x, 187, "java/util/ArrayList"), "new list");
         one(var4, var0x -> call(var0x, 183, "java/util/ArrayList", "<init>", "()V"), "list init");
      }

      return var5.name;
   }

   @Override
   public MatchPlan inspect(ClassNode var1) {
      try {
         return this.inspectChecked(var1);
      } catch (IndexOutOfBoundsException | CollisionGridPatch.Drift var3) {
         return MatchPlan.miss("grid shape: " + var3.getMessage());
      }
   }

   private MatchPlan inspectChecked(ClassNode var1) {
      need(
         "com/fs/starfarer/combat/E/G".equals(var1.name)
            && (var1.access & 512) == 0
            && "java/lang/Object".equals(var1.superName)
            && var1.interfaces.equals(List.of("com/fs/starfarer/api/combat/CollisionGridAPI")),
         "header"
      );
      HashMap<String, Integer> var2 = new HashMap<>();

      for (FieldNode var4 : var1.fields) {
         need(!"io$ct$state".equals(var4.name), "marker field");
         var2.merge(((var4.access & 8) != 0 ? "static " : "") + var4.desc, 1, Integer::sum);
      }

      need(var2.equals(Map.of("[[Ljava/util/List;", 1, "Ljava/util/Map;", 1, "F", 1, "I", 6, "static J", 1, "static F", 2)), "fields");
      need(var1.methods.size() == 11 && var1.methods.stream().noneMatch(var0 -> (var0.access & 1280) != 0), "methods");
      hasFlags(method(var1, "main", "([Ljava/lang/String;)V"), 9);
      hasFlags(method(var1, "getTime", "()D"), 9);
      hasFlags(method(var1, "<clinit>", "()V"), 8);
      List<MethodNode> var27 = var1.methods.stream().filter(var0 -> var0.desc.equals("([Lcom/fs/starfarer/combat/E/G$oo;)Ljava/util/Set;")).toList();
      need(var27.size() == 2, "benchmark descriptors");
      var27.forEach(var0 -> hasFlags(var0, 10));
      MethodNode var28 = method(var1, "<init>", "(FFFFF)V");
      hasFlags(var28, 1);
      need(var28.tryCatchBlocks.isEmpty(), "ctor handlers");
      List<AbstractInsnNode> var5 = ops(var28);
      counts(var5, 110, 4, 141, 4, 142, 4, 116, 2, 96, 2, 187, 1, 197, 1);

      for (String var7 : List.of("floor", "ceil")) {
         need(var5.stream().filter(var1x -> call(var1x, 184, "java/lang/Math", var7, "(D)D")).count() == 2L, var7);
      }

      int var29 = one(var5, var0 -> type(var0, 187, "java/util/HashMap"), "hashmap");
      aload0((AbstractInsnNode)var5.get(var29 - 1));
      int var30 = one(var5, var0 -> field(var0, 181, "Ljava/util/Map;"), "cache field");
      need(
         ((AbstractInsnNode)var5.get(var29 + 1)).getOpcode() == 89
            && call((AbstractInsnNode)var5.get(var29 + 2), 183, "java/util/HashMap", "<init>", "()V")
            && var30 == var29 + 3,
         "cache init sequence"
      );
      int var8 = one(var5, var0 -> var0 instanceof MultiANewArrayInsnNode var1x && var1x.dims == 2 && var1x.desc.equals("[[Ljava/util/List;"), "cells array");
      aload0((AbstractInsnNode)var5.get(var8 - 5));
      aload0((AbstractInsnNode)var5.get(var8 - 4));
      aload0((AbstractInsnNode)var5.get(var8 - 2));
      need(
         field((AbstractInsnNode)var5.get(var8 - 3), 180, "I")
            && field((AbstractInsnNode)var5.get(var8 - 1), 180, "I")
            && field((AbstractInsnNode)var5.get(var8 + 1), 181, "[[Ljava/util/List;")
            && var8 == var5.size() - 3
            && ((AbstractInsnNode)var5.get(var8 + 2)).getOpcode() == 177,
         "ctor tail"
      );
      String var9 = ((FieldInsnNode)var5.get(var8 - 3)).name;
      String var10 = ((FieldInsnNode)var5.get(var8 - 1)).name;
      String var11 = ((FieldInsnNode)var5.get(var8 + 1)).name;
      String var12 = ((FieldInsnNode)var5.get(var30)).name;
      need(!var9.equals(var10), "dimension roles");
      String var13 = helper(var1, "addObject", true);
      String var14 = helper(var1, "removeObject", false);
      need(!var13.equals(var14), "helper roles");
      MethodNode var15 = method(var1, "getCheckIterator", "(Lorg/lwjgl/util/vector/Vector2f;FF)Ljava/util/Iterator;");
      hasFlags(var15, 1);
      need(var15.tryCatchBlocks.isEmpty(), "query handlers");
      List<AbstractInsnNode> var16 = ops(var15);
      checkCoord(var16);
      counts(var16, 3, 1, 187, 1);
      need(var16.stream().filter(var0 -> field(var0, 180, "Ljava/util/Map;")).count() == 2L, "dead cache reads");
      one(var16, var0 -> call(var0, 185, "java/util/Map", "get", "(Ljava/lang/Object;)Ljava/lang/Object;"), "Map.get");
      one(var16, var0 -> call(var0, 185, "java/util/Map", "put", "(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"), "Map.put");

      for (AbstractInsnNode var18 : var16) {
         if (var18 instanceof MethodInsnNode var19) {
            boolean var20 = call(var18, 184, "java/lang/Long", "valueOf", "(J)Ljava/lang/Long;")
               || call(var18, 185, "java/util/Map", "get", "(Ljava/lang/Object;)Ljava/lang/Object;")
               || call(var18, 185, "java/util/Map", "put", "(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;")
               || call(var18, 183, "com/fs/starfarer/combat/E/G$o", "<init>", "(Lcom/fs/starfarer/combat/E/G;IIII)V")
               || call(var18, 182, "com/fs/starfarer/combat/E/G$o", null, "()Lcom/fs/starfarer/combat/E/G$o;");
            need(var20, "unexpected query method");
         }
      }

      int var31 = one(var16, var0 -> var0.getOpcode() == 3, "dead flag");
      need(
         var16.get(var31 + 1) instanceof VarInsnNode var34
            && var34.getOpcode() == 54
            && var16.get(var31 + 2) instanceof VarInsnNode var32
            && var32.getOpcode() == 21
            && var34.var == var32.var
            && ((AbstractInsnNode)var16.get(var31 + 3)).getOpcode() == 153,
         "dead flag window"
      );
      int var33 = one(var16, var0 -> type(var0, 187, "com/fs/starfarer/combat/E/G$o"), "snapshot allocation");
      int var35 = one(var16, var0 -> call(var0, 183, "com/fs/starfarer/combat/E/G$o", "<init>", "(Lcom/fs/starfarer/combat/E/G;IIII)V"), "snapshot constructor");
      one(var16, var0 -> call(var0, 182, "com/fs/starfarer/combat/E/G$o", null, "()Lcom/fs/starfarer/combat/E/G$o;"), "cache clone");
      AbstractInsnNode var38 = ((JumpInsnNode)var16.get(var31 + 3)).label.getNext();

      while (var38 != null && var38.getOpcode() < 0) {
         var38 = var38.getNext();
      }

      need(var33 > var31 && var38 == var16.get(var33) && var33 == var35 - 7 && ((AbstractInsnNode)var16.get(var33 + 1)).getOpcode() == 89, "live branch");
      aload0((AbstractInsnNode)var16.get(var33 + 2));
      int[] var21 = new int[4];

      for (int var22 = 0; var22 < 4; var22++) {
         AbstractInsnNode var23 = (AbstractInsnNode)var16.get(var35 - 4 + var22);
         need(var23 instanceof VarInsnNode && var23.getOpcode() == 21, "query bounds");
         var21[var22] = ((VarInsnNode)var23).var;
      }

      need(Arrays.stream(var21).distinct().count() == 4L, "distinct query slots");

      for (MethodNode var40 : var1.methods) {
         for (AbstractInsnNode var25 : var40.instructions) {
            if (var25 instanceof FieldInsnNode var26 && var26.owner.equals("com/fs/starfarer/combat/E/G")) {
               if (var26.desc.equals("[[Ljava/util/List;")) {
                  need(
                     var26.name.equals(var11)
                        && (
                           var40 == var28
                              || var40.name.equals(var13) && var40.desc.equals("(IILjava/lang/Object;)V")
                              || var40.name.equals(var14) && var40.desc.equals("(IILjava/lang/Object;)V")
                        ),
                     "other cells use"
                  );
               }

               if (var26.desc.equals("Ljava/util/Map;")) {
                  need(var26.name.equals(var12) && (var40 == var28 || var40 == var15), "other cache use");
               }
            }
         }
      }

      return new MatchPlan(
         true,
         "<init>",
         "(FFFFF)V",
         "RC8 collision-grid structural contract",
         new MatchPlan.Grid(var9, var10, var11, var12, var13, var14, var21[0], var21[1], var21[2], var21[3])
      );
   }

   private static void cut(MethodNode var0, AbstractInsnNode var1, AbstractInsnNode var2) {
      AbstractInsnNode var3 = var2.getNext();
      AbstractInsnNode var4 = var1;

      while (var4 != var3) {
         AbstractInsnNode var5 = var4.getNext();
         var0.instructions.remove(var4);
         var4 = var5;
      }

      var0.localVariables = null;
      var0.visibleLocalVariableAnnotations = null;
      var0.invisibleLocalVariableAnnotations = null;
   }

   static VarInsnNode self() {
      return new VarInsnNode(25, 0);
   }

   static FieldInsnNode state(int var0) {
      return new FieldInsnNode(var0, "com/fs/starfarer/combat/E/G", "io$ct$state", "Lio/combatturbo/agent/FastGridState;");
   }

   private static void bridge(MethodNode var0, String var1) {
      cut(var0, var0.instructions.getFirst(), var0.instructions.getLast());
      InsnList var2 = var0.instructions;
      var2.add(self());
      var2.add(state(180));
      var2.add(new VarInsnNode(21, 1));
      var2.add(new VarInsnNode(21, 2));
      var2.add(new VarInsnNode(25, 3));
      var2.add(new MethodInsnNode(182, "io/combatturbo/agent/FastGridState", var1, "(IILjava/lang/Object;)V", false));
      var2.add(new InsnNode(177));
   }

   @Override
   public void apply(ClassNode var1, MatchPlan var2) {
      MatchPlan.Grid var3 = Objects.requireNonNull(var2.grid());
      var1.fields.add(new FieldNode(4098, "io$ct$state", "Lio/combatturbo/agent/FastGridState;", null, null));
      MethodNode var4 = method(var1, "<init>", "(FFFFF)V");
      List var5 = ops(var4);
      int var6 = one(var5, var0 -> type(var0, 187, "java/util/HashMap"), "cache");
      cut(var4, (AbstractInsnNode)var5.get(var6 - 1), (AbstractInsnNode)var5.get(var6 + 3));
      int var7 = one(var5, var0 -> var0.getOpcode() == 197, "cells");
      InsnList var8 = new InsnList();
      var8.add(self());
      var8.add(new TypeInsnNode(187, "io/combatturbo/agent/FastGridState"));
      var8.add(new InsnNode(89));
      var8.add(self());
      var8.add(new FieldInsnNode(180, "com/fs/starfarer/combat/E/G", var3.width(), "I"));
      var8.add(self());
      var8.add(new FieldInsnNode(180, "com/fs/starfarer/combat/E/G", var3.height(), "I"));
      var8.add(new MethodInsnNode(183, "io/combatturbo/agent/FastGridState", "<init>", "(II)V", false));
      var8.add(state(181));
      var4.instructions.insertBefore((AbstractInsnNode)var5.get(var7 - 5), var8);
      cut(var4, (AbstractInsnNode)var5.get(var7 - 5), (AbstractInsnNode)var5.get(var7 + 1));
      bridge(method(var1, var3.add(), "(IILjava/lang/Object;)V"), "addCell");
      bridge(method(var1, var3.remove(), "(IILjava/lang/Object;)V"), "removeCell");
      MethodNode var9 = method(var1, "getCheckIterator", "(Lorg/lwjgl/util/vector/Vector2f;FF)Ljava/util/Iterator;");
      List var10 = ops(var9);
      int var11 = one(var10, var0 -> var0.getOpcode() == 3, "dead flag");
      cut(var9, (AbstractInsnNode)var10.get(var11), var9.instructions.getLast());
      var8 = var9.instructions;
      var8.add(self());
      var8.add(state(180));

      for (int var15 : new int[]{var3.sx(), var3.ex(), var3.sy(), var3.ey()}) {
         var8.add(new VarInsnNode(21, var15));
      }

      var8.add(new MethodInsnNode(182, "io/combatturbo/agent/FastGridState", "query", "(IIII)Ljava/util/Iterator;", false));
      var8.add(new InsnNode(176));
   }

   @Override
   public boolean postVerify(ClassNode var1) {
      if (var1.fields.stream().filter(var0 -> var0.name.equals("io$ct$state")).count() == 1L
         && !var1.fields
            .stream()
            .noneMatch(var0 -> var0.name.equals("io$ct$state") && var0.desc.equals("Lio/combatturbo/agent/FastGridState;") && var0.access == 4098)) {
         List<AbstractInsnNode> var2 = ops(method(var1, "<init>", "(FFFFF)V"));
         if (var2.stream().filter(var0 -> type(var0, 187, "io/combatturbo/agent/FastGridState")).count() == 1L
            && !var2.stream().anyMatch(var0 -> type(var0, 187, "java/util/HashMap") || var0.getOpcode() == 197)) {
            for (String var4 : List.of("addObject", "removeObject")) {
               List<AbstractInsnNode> var5 = ops(method(var1, var4, "(Ljava/lang/Object;Lorg/lwjgl/util/vector/Vector2f;FF)V"));
               MethodInsnNode var6 = (MethodInsnNode)var5.get(
                  one(var5, var0 -> call(var0, 182, "com/fs/starfarer/combat/E/G", null, "(IILjava/lang/Object;)V"), "helper")
               );
               List<AbstractInsnNode> var7 = ops(method(var1, var6.name, "(IILjava/lang/Object;)V"));
               if (var7.size() != 7
                  || !call(
                     (AbstractInsnNode)var7.get(5),
                     182,
                     "io/combatturbo/agent/FastGridState",
                     var4.equals("addObject") ? "addCell" : "removeCell",
                     "(IILjava/lang/Object;)V"
                  )) {
                  return false;
               }
            }

            List<AbstractInsnNode> var8 = ops(method(var1, "getCheckIterator", "(Lorg/lwjgl/util/vector/Vector2f;FF)Ljava/util/Iterator;"));
            return var8.stream()
                  .noneMatch(
                     var0 -> type(var0, 187, "com/fs/starfarer/combat/E/G$o") || var0 instanceof MethodInsnNode var1x && var1x.owner.equals("java/util/Map")
                  )
               && var8.stream().filter(var0 -> call(var0, 182, "io/combatturbo/agent/FastGridState", "query", "(IIII)Ljava/util/Iterator;")).count() == 1L;
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   static class Drift extends RuntimeException {
      Drift(String var1) {
         super(var1);
      }
   }
}
