package io.combatturbo.agent;

import io.combatturbo.shaded.org.objectweb.asm.tree.AbstractInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.ClassNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.FieldInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.IincInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.InsnList;
import io.combatturbo.shaded.org.objectweb.asm.tree.InsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.IntInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.JumpInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.LabelNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.LdcInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.TypeInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.VarInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.util.Printer;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

public final class EntitiesANoBoxingPatch extends ShapePatch {
   static final String TARGET = "com/fs/starfarer/combat/entities/A";
   static final String TARGET_RC10 = "com/fs/starfarer/combat/entities/oOOO";
   static final String UTILS = "com/fs/starfarer/prototype/Utils";
   static final String DESC = "(FF)Lcom/fs/starfarer/combat/entities/A$Oo;";
   static final String FIT = "(Ljava/util/List;Ljava/util/List;)[F";
   private static final String COLD = "io$ct$originalPairFit";
   private static final String ACC = "io/combatturbo/agent/FloatPairAccum";
   static final String ID = "entities-a-no-boxing";
   private static final String A_SHAPE = "NEW com/fs/starfarer/combat/entities/A$Oo\nDUP\nINVOKESPECIAL com/fs/starfarer/combat/entities/A$Oo.<init>()V\nASTORE 3\nNEW java/util/ArrayList\nDUP\nINVOKESPECIAL java/util/ArrayList.<init>()V\nASTORE 4\nFCONST_0\nFSTORE 5\nALOAD 0\nGETFIELD com/fs/starfarer/combat/entities/A #0 Ljava/util/List;\nINVOKEINTERFACE java/util/List.size()I interface\nICONST_1\nISUB\nISTORE 6\nGOTO 38\nALOAD 0\nGETFIELD com/fs/starfarer/combat/entities/A #0 Ljava/util/List;\nILOAD 6\nINVOKEINTERFACE java/util/List.get(I)Ljava/lang/Object; interface\nCHECKCAST com/fs/starfarer/combat/entities/A$o\nASTORE 7\nALOAD 4\nALOAD 7\nINVOKEINTERFACE java/util/List.add(Ljava/lang/Object;)Z interface\nPOP\nFLOAD 5\nALOAD 7\nGETFIELD com/fs/starfarer/combat/entities/A$o #1 F\nFADD\nFSTORE 5\nFLOAD 5\nFLOAD 2\nFCMPL\nIFLE 37\nGOTO 40\nIINC 6 -1\nILOAD 6\nIFGE 17\nALOAD 3\nLDC -0x1.fffffep125\nPUTFIELD com/fs/starfarer/combat/entities/A$Oo #2 F\nALOAD 3\nLDC 0x1.fffffep125\nPUTFIELD com/fs/starfarer/combat/entities/A$Oo #3 F\nALOAD 3\nFCONST_0\nPUTFIELD com/fs/starfarer/combat/entities/A$Oo #4 F\nALOAD 3\nFCONST_0\nPUTFIELD com/fs/starfarer/combat/entities/A$Oo #5 F\nNEW java/util/ArrayList\nDUP\nINVOKESPECIAL java/util/ArrayList.<init>()V\nASTORE 6\nNEW java/util/ArrayList\nDUP\nINVOKESPECIAL java/util/ArrayList.<init>()V\nASTORE 7\nFLOAD 1\nFSTORE 8\nALOAD 4\nINVOKEINTERFACE java/util/List.size()I interface\nICONST_1\nISUB\nISTORE 9\nGOTO 124\nALOAD 4\nILOAD 9\nINVOKEINTERFACE java/util/List.get(I)Ljava/lang/Object; interface\nCHECKCAST com/fs/starfarer/combat/entities/A$o\nASTORE 10\nALOAD 10\nGETFIELD com/fs/starfarer/combat/entities/A$o #6 F\nALOAD 3\nGETFIELD com/fs/starfarer/combat/entities/A$Oo #2 F\nFCMPL\nIFLE 83\nALOAD 3\nALOAD 10\nGETFIELD com/fs/starfarer/combat/entities/A$o #6 F\nPUTFIELD com/fs/starfarer/combat/entities/A$Oo #2 F\nALOAD 10\nGETFIELD com/fs/starfarer/combat/entities/A$o #6 F\nALOAD 3\nGETFIELD com/fs/starfarer/combat/entities/A$Oo #3 F\nFCMPG\nIFGE 93\nALOAD 3\nALOAD 10\nGETFIELD com/fs/starfarer/combat/entities/A$o #6 F\nPUTFIELD com/fs/starfarer/combat/entities/A$Oo #3 F\nALOAD 3\nDUP\nGETFIELD com/fs/starfarer/combat/entities/A$Oo #4 F\nALOAD 10\nGETFIELD com/fs/starfarer/combat/entities/A$o #6 F\nFADD\nPUTFIELD com/fs/starfarer/combat/entities/A$Oo #4 F\nALOAD 3\nDUP\nGETFIELD com/fs/starfarer/combat/entities/A$Oo #5 F\nALOAD 10\nGETFIELD com/fs/starfarer/combat/entities/A$o #6 F\nFADD\nPUTFIELD com/fs/starfarer/combat/entities/A$Oo #5 F\nALOAD 6\nFLOAD 8\nINVOKESTATIC java/lang/Float.valueOf(F)Ljava/lang/Float;\nINVOKEINTERFACE java/util/List.add(Ljava/lang/Object;)Z interface\nPOP\nALOAD 7\nALOAD 10\nGETFIELD com/fs/starfarer/combat/entities/A$o #6 F\nINVOKESTATIC java/lang/Float.valueOf(F)Ljava/lang/Float;\nINVOKEINTERFACE java/util/List.add(Ljava/lang/Object;)Z interface\nPOP\nFLOAD 8\nALOAD 10\nGETFIELD com/fs/starfarer/combat/entities/A$o #1 F\nFADD\nFSTORE 8\nIINC 9 -1\nILOAD 9\nIFGE 68\nFLOAD 5\nFCONST_0\nFCMPL\nIFLE 136\nALOAD 3\nDUP\nGETFIELD com/fs/starfarer/combat/entities/A$Oo #4 F\nFLOAD 5\nFDIV\nPUTFIELD com/fs/starfarer/combat/entities/A$Oo #4 F\nALOAD 6\nALOAD 7\nINVOKESTATIC com/fs/starfarer/prototype/Utils.o00000(Ljava/util/List;Ljava/util/List;)[F\nASTORE 9\nALOAD 3\nALOAD 9\nICONST_0\nFALOAD\nPUTFIELD com/fs/starfarer/combat/entities/A$Oo #7 F\nALOAD 3\nALOAD 9\nICONST_1\nFALOAD\nPUTFIELD com/fs/starfarer/combat/entities/A$Oo #8 F\nALOAD 3\nARETURN\n"
      .stripTrailing();
   private static final String UTILS_SHAPE = "FCONST_0\nFSTORE 2\nFCONST_0\nFSTORE 3\nALOAD 0\nINVOKEINTERFACE java/util/List.isEmpty()Z interface\nIFEQ 21\nALOAD 1\nINVOKEINTERFACE java/util/List.isEmpty()Z interface\nIFEQ 21\nICONST_2\nNEWARRAY 6\nDUP\nICONST_0\nFCONST_0\nFASTORE\nDUP\nICONST_1\nFCONST_0\nFASTORE\nARETURN\nALOAD 0\nINVOKEINTERFACE java/util/List.isEmpty()Z interface\nIFNE 32\nALOAD 1\nINVOKEINTERFACE java/util/List.isEmpty()Z interface\nIFNE 32\nALOAD 0\nINVOKEINTERFACE java/util/List.size()I interface\nALOAD 1\nINVOKEINTERFACE java/util/List.size()I interface\nIF_ICMPEQ 37\nNEW java/lang/RuntimeException\nDUP\nLDC Invalid parameters to computeBestFitLine()\nINVOKESPECIAL java/lang/RuntimeException.<init>(Ljava/lang/String;)V\nATHROW\nALOAD 0\nINVOKEINTERFACE java/util/List.iterator()Ljava/util/Iterator; interface\nASTORE 5\nGOTO 50\nALOAD 5\nINVOKEINTERFACE java/util/Iterator.next()Ljava/lang/Object; interface\nCHECKCAST java/lang/Float\nASTORE 4\nFLOAD 2\nALOAD 4\nINVOKEVIRTUAL java/lang/Float.floatValue()F\nFADD\nFSTORE 2\nALOAD 5\nINVOKEINTERFACE java/util/Iterator.hasNext()Z interface\nIFNE 41\nFLOAD 2\nALOAD 0\nINVOKEINTERFACE java/util/List.size()I interface\nI2F\nFDIV\nFSTORE 2\nALOAD 1\nINVOKEINTERFACE java/util/List.iterator()Ljava/util/Iterator; interface\nASTORE 5\nGOTO 72\nALOAD 5\nINVOKEINTERFACE java/util/Iterator.next()Ljava/lang/Object; interface\nCHECKCAST java/lang/Float\nASTORE 4\nFLOAD 3\nALOAD 4\nINVOKEVIRTUAL java/lang/Float.floatValue()F\nFADD\nFSTORE 3\nALOAD 5\nINVOKEINTERFACE java/util/Iterator.hasNext()Z interface\nIFNE 63\nFLOAD 3\nALOAD 1\nINVOKEINTERFACE java/util/List.size()I interface\nI2F\nFDIV\nFSTORE 3\nFCONST_0\nFSTORE 4\nFCONST_0\nFSTORE 5\nICONST_0\nISTORE 6\nGOTO 121\nALOAD 0\nILOAD 6\nINVOKEINTERFACE java/util/List.get(I)Ljava/lang/Object; interface\nCHECKCAST java/lang/Float\nINVOKEVIRTUAL java/lang/Float.floatValue()F\nFSTORE 7\nALOAD 1\nILOAD 6\nINVOKEINTERFACE java/util/List.get(I)Ljava/lang/Object; interface\nCHECKCAST java/lang/Float\nINVOKEVIRTUAL java/lang/Float.floatValue()F\nFSTORE 8\nFLOAD 4\nFLOAD 7\nFLOAD 2\nFSUB\nFLOAD 8\nFLOAD 3\nFSUB\nFMUL\nFADD\nFSTORE 4\nFLOAD 5\nFLOAD 7\nFLOAD 2\nFSUB\nFLOAD 7\nFLOAD 2\nFSUB\nFMUL\nFADD\nFSTORE 5\nIINC 6 1\nILOAD 6\nALOAD 0\nINVOKEINTERFACE java/util/List.size()I interface\nIF_ICMPLT 88\nFCONST_0\nFSTORE 6\nFLOAD 5\nFCONST_0\nFCMPL\nIFLE 135\nFLOAD 4\nFLOAD 5\nFDIV\nFSTORE 6\nFLOAD 3\nFLOAD 6\nFLOAD 2\nFMUL\nFSUB\nFSTORE 7\nICONST_2\nNEWARRAY 6\nDUP\nICONST_0\nFLOAD 6\nFASTORE\nDUP\nICONST_1\nFLOAD 7\nFASTORE\nARETURN\n"
      .stripTrailing();

   static String target(boolean var0) {
      return var0 ? "com/fs/starfarer/combat/entities/oOOO" : "com/fs/starfarer/combat/entities/A";
   }

   static String descriptor(String var0) {
      return "(FF)L" + var0 + "$Oo;";
   }

   public EntitiesANoBoxingPatch() {
      super(
         "com/fs/starfarer/combat/entities/A",
         "com/fs/starfarer/combat/entities/oOOO",
         "entities-a-no-boxing",
         "Use primitive pairs for rolling entity regression"
      );
   }

   private static MethodNode method(ClassNode var0, String var1, int var2) {
      List var3 = var0.methods.stream().filter(var1x -> var1x.name.equals("o00000") && var1x.desc.equals(var1)).toList();
      CollisionGridPatch.need(var3.size() == 1, "method " + var1);
      MethodNode var4 = (MethodNode)var3.get(0);
      CollisionGridPatch.need(var4.access == var2 && var4.tryCatchBlocks.isEmpty(), "method access/handlers " + var1);
      return var4;
   }

   @Override
   void check(ClassNode var1, boolean var2) {
      MethodNode var3 = method(var1, descriptor(var1.name), 1);
      if (!var2) {
         CollisionGridPatch.need(
            expectedShape(var1.name).equals(shape(var3)) && var1.methods.stream().noneMatch(var0 -> var0.name.equals("io$ct$originalPairFit")),
            "A selection/statistics/pair shape"
         );
      } else {
         List var4 = CollisionGridPatch.ops(var3);
         CollisionGridPatch.need(
            count(
                  var4,
                  var0 -> var0 instanceof MethodInsnNode var1x
                     && var1x.owner.equals("io/combatturbo/agent/FloatPairAccum")
                     && var1x.name.equals("add")
                     && var1x.desc.equals("(FF)V")
               )
               == 1L,
            "primitive append"
         );
         CollisionGridPatch.need(
            count(
                  var4,
                  var0 -> var0 instanceof MethodInsnNode var1x
                     && var1x.owner.equals("io/combatturbo/agent/FloatPairAccum")
                     && var1x.name.equals("fit")
                     && var1x.desc.equals("()[F")
               )
               == 1L,
            "primitive fit"
         );
         CollisionGridPatch.need(
            count(var4, var0 -> var0 instanceof MethodInsnNode var1x && var1x.owner.equals("java/lang/Float") && var1x.name.equals("valueOf")) == 0L,
            "no hot-path boxing"
         );
      }
   }

   @Override
   public MatchPlan inspectDependencies(ClassLoader var1, ClassNode var2, MatchPlan var3) {
      if (!var3.matched()) {
         return var3;
      } else {
         VersionProfile var4 = VersionProfile.detect(var1);
         if (var4 == VersionProfile.UNKNOWN || !var2.name.equals(target(var4.isRc10()))) {
            return MatchPlan.miss("entities-a-no-boxing: defining loader/profile mismatch");
         } else if (var1 == null) {
            return MatchPlan.miss("entities-a-no-boxing: no defining loader for Utils");
         } else {
            try {
               MatchPlan var16;
               try (InputStream var5 = var1.getResourceAsStream("com/fs/starfarer/prototype/Utils.class")) {
                  CollisionGridPatch.need(var5 != null, "Utils resource missing");
                  CollisionGridPatch.need(
                     Class.forName("io/combatturbo/agent/FloatPairAccum".replace('/', '.'), false, var1) == FloatPairAccum.class, "agent helper visibility"
                  );
                  ClassNode var6 = BytecodeChecks.read(var5.readAllBytes());
                  CollisionGridPatch.need(
                     "com/fs/starfarer/prototype/Utils".equals(var6.name) && UTILS_SHAPE.equals(shape(method(var6, "(Ljava/util/List;Ljava/util/List;)[F", 9))),
                     "Utils float regression shape"
                  );
                  MethodNode var7 = var6.methods.stream().filter(var0 -> var0.name.equals("<clinit>") && var0.desc.equals("()V")).findFirst().orElseThrow();
                  List var8 = CollisionGridPatch.ops(var7);
                  int var9 = CollisionGridPatch.one(
                     var8, var0 -> var0 instanceof LdcInsnNode var1x && Float.valueOf(57.295784F).equals(var1x.cst), "Utils init anchor"
                  );
                  CollisionGridPatch.need(
                     var8.get(var9 + 1) instanceof FieldInsnNode var10 && f(var10, 179, "com/fs/starfarer/prototype/Utils", null, "F"), "Utils init store"
                  );
                  String var15 = ((FieldInsnNode)var8.get(var9 + 1)).name;
                  CollisionGridPatch.need(
                     var6.fields.stream().filter(var1x -> var1x.name.equals(var15) && var1x.desc.equals("F") && (var1x.access & 25) == 9).count() == 1L,
                     "Utils public init field"
                  );
                  var16 = new MatchPlan(true, var15, "(Ljava/util/List;Ljava/util/List;)[F", var3.reason());
               }

               return var16;
            } catch (Exception var14) {
               return MatchPlan.miss("entities-a-no-boxing: Utils dependency: " + var14.getMessage());
            }
         }
      }
   }

   private static MethodInsnNode call(int var0, String var1, String var2) {
      return new MethodInsnNode(var0, "io/combatturbo/agent/FloatPairAccum", var1, var2, false);
   }

   private static void replace(MethodNode var0, List<AbstractInsnNode> var1, int var2, int var3, InsnList var4) {
      var0.instructions.insertBefore((AbstractInsnNode)var1.get(var2), var4);

      for (int var5 = var2; var5 <= var3; var5++) {
         var0.instructions.remove((AbstractInsnNode)var1.get(var5));
      }
   }

   @Override
   public void apply(ClassNode var1, MatchPlan var2) {
      rewrite(var1, var2.method());
   }

   private static void rewrite(ClassNode var0, String var1) {
      String var2 = descriptor(var0.name);
      MethodNode var3 = method(var0, var2, 1);
      List var4 = CollisionGridPatch.ops(var3);
      MethodNode var5 = new MethodNode(4098, "io$ct$originalPairFit", var2, null, null);
      var3.accept(var5);
      var0.methods.add(var5);
      replace(
         var3,
         var4,
         52,
         59,
         seq(
            new AbstractInsnNode[]{
               new TypeInsnNode(187, "io/combatturbo/agent/FloatPairAccum"),
               new InsnNode(89),
               ld(4),
               iface("java/util/List", "size", "()I"),
               call(183, "<init>", "(I)V"),
               new VarInsnNode(58, 6)
            }
         )
      );
      replace(
         var3,
         var4,
         107,
         117,
         seq(
            new AbstractInsnNode[]{
               ld(6),
               new VarInsnNode(23, 8),
               ld(10),
               fld(180, ((FieldInsnNode)var4.get(114)).owner, ((FieldInsnNode)var4.get(114)).name, "F"),
               call(182, "add", "(FF)V")
            }
         )
      );
      LabelNode var6 = new LabelNode();
      replace(
         var3,
         var4,
         136,
         138,
         seq(
            new AbstractInsnNode[]{
               fld(178, "com/fs/starfarer/prototype/Utils", var1, "F"),
               new InsnNode(87),
               ld(6),
               call(182, "fit", "()[F"),
               new InsnNode(89),
               new JumpInsnNode(199, var6),
               new InsnNode(87),
               ld(0),
               new VarInsnNode(23, 1),
               new VarInsnNode(23, 2),
               new MethodInsnNode(183, var0.name, "io$ct$originalPairFit", var2, false),
               new InsnNode(176),
               var6
            }
         )
      );
   }

   @Override
   public boolean postVerify(ClassNode var1, ClassNode var2) {
      String var3 = descriptor(var2.name);
      List var4 = var2.methods.stream().filter(var1x -> var1x.name.equals("io$ct$originalPairFit") && var1x.desc.equals(var3)).toList();
      if (var4.size() == 1 && ((MethodNode)var4.get(0)).access == 4098 && expectedShape(var2.name).equals(shape((MethodNode)var4.get(0)))) {
         var2.methods.remove(var4.get(0));
         if (!super.postVerify(var1, var2)) {
            return false;
         } else {
            List var5 = CollisionGridPatch.ops(method(var2, var3, 1))
               .stream()
               .filter(var0 -> f(var0, 178, "com/fs/starfarer/prototype/Utils", null, "F"))
               .toList();
            if (var5.size() != 1) {
               return false;
            } else {
               rewrite(var1, ((FieldInsnNode)var5.get(0)).name);
               MethodNode var6 = method(var1, var3, 1);
               MethodNode var7 = method(var2, var3, 1);
               if (!shape(var6).equals(shape(var7))) {
                  return false;
               } else {
                  List var8 = CollisionGridPatch.ops(var6);
                  List var9 = CollisionGridPatch.ops(var7);

                  for (int var12 = 0; var12 < var8.size(); var12++) {
                     if (var8.get(var12) instanceof FieldInsnNode var10
                        && (!(var9.get(var12) instanceof FieldInsnNode var11) || !var10.name.equals(var11.name))) {
                        return false;
                     }
                  }

                  return true;
               }
            }
         }
      } else {
         return false;
      }
   }

   static String shape(MethodNode var0) {
      ArrayList<AbstractInsnNode> var1 = new ArrayList<>();

      for (AbstractInsnNode var3 : var0.instructions) {
         if (var3.getOpcode() >= 0) {
            var1.add(var3);
         }
      }

      LinkedHashMap<String, Integer> var18 = new LinkedHashMap<>();
      ArrayList var19 = new ArrayList();

      for (AbstractInsnNode var5 : var1) {
         String var6 = Printer.OPCODES[var5.getOpcode()];
         if (var5 instanceof VarInsnNode var7) {
            var6 = var6 + " " + var7.var;
         } else if (var5 instanceof IincInsnNode var8) {
            var6 = var6 + " " + var8.var + " " + var8.incr;
         } else if (var5 instanceof IntInsnNode var9) {
            var6 = var6 + " " + var9.operand;
         } else if (var5 instanceof FieldInsnNode var10) {
            String var21 = var10.owner + "." + var10.name + ":" + var10.desc;
            int var17 = var18.computeIfAbsent(var21, var1x -> var18.size());
            var6 = var6 + " " + var10.owner + " #" + var17 + " " + var10.desc;
         } else if (var5 instanceof MethodInsnNode var11) {
            var6 = var6 + " " + var11.owner + "." + var11.name + var11.desc + (var11.itf ? " interface" : "");
         } else if (var5 instanceof TypeInsnNode var12) {
            var6 = var6 + " " + var12.desc;
         } else if (var5 instanceof LdcInsnNode var13) {
            var6 = var6 + " " + (var13.cst instanceof Float var14 ? Float.toHexString(var14) : var13.cst);
         } else if (!(var5 instanceof JumpInsnNode var15)) {
            if (!(var5 instanceof InsnNode)) {
               throw new IllegalArgumentException("Unhandled opcode");
            }
         } else {
            Object var16 = var15.label;

            while (var16 != null && ((AbstractInsnNode)var16).getOpcode() < 0) {
               var16 = ((AbstractInsnNode)var16).getNext();
            }

            var6 = var6 + " " + var1.indexOf(var16);
         }

         var19.add(var6);
      }

      return String.join("\n", var19);
   }

   private static String expectedShape(String var0) {
      return "com/fs/starfarer/combat/entities/A".equals(var0) ? A_SHAPE : A_SHAPE.replace("com/fs/starfarer/combat/entities/A", var0);
   }
}
