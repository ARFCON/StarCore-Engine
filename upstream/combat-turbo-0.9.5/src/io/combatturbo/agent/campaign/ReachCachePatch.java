package io.combatturbo.agent.campaign;

import io.combatturbo.agent.CombatPatch;
import io.combatturbo.agent.MatchPlan;
import io.combatturbo.agent.VersionProfile;
import io.combatturbo.shaded.org.objectweb.asm.tree.AbstractInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.ClassNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.FieldInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.FieldNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.FrameNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.InsnList;
import io.combatturbo.shaded.org.objectweb.asm.tree.InsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.JumpInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.LabelNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.TypeInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.VarInsnNode;
import java.io.InputStream;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

public final class ReachCachePatch implements CombatPatch {
   static final String C = "com/fs/starfarer/campaign/";
   static final String E = "com/fs/starfarer/campaign/econ/Economy";
   static final String M = "com/fs/starfarer/campaign/econ/Market";
   static final String R = "com/fs/starfarer/campaign/econ/reach/ReachEconomy";
   static final String H = "io/combatturbo/agent/campaign/ReachIndexState";
   static final String RD = "Lcom/fs/starfarer/campaign/econ/reach/ReachEconomy;";
   static final String P = "io$ct$reach";
   static final String EXP = "io$ct$reachExposed";
   static final String BUCKET = "io$ct$reachBucketExposed";
   static final String STATE = "io$ct$reachState";
   static final String EPOCH = "io$ct$reachEpoch";
   static final String LOOKUP = "io$ct$reachLookup";
   static final String LOOKUP_DESC = "(Ljava/lang/String;)Lcom/fs/starfarer/api/campaign/econ/MarketAPI;";
   static final String LOC = "Lcom/fs/starfarer/api/campaign/LocationAPI;";
   static final String ENT = "Lcom/fs/starfarer/api/campaign/SectorEntityToken;";
   static final Map<String, String> BASE = Map.of(
      "com/fs/starfarer/campaign/econ/Economy",
      "02F8678A9C1343537844BA08BB7E52297AD07275910564C880B7D6022A94D3ED",
      "com/fs/starfarer/campaign/econ/reach/ReachEconomy",
      "EFC65E20237C643186C89ABFF2434D0E6E96DEBD1A4E6030FF135D7A0DE6C7B5",
      "com/fs/starfarer/campaign/econ/Market",
      "E56481ADC08CDF13A6B0452DF270910FB094AC15292BFA44E4BDC119A067EF14",
      "com/fs/starfarer/campaign/BaseCampaignEntity",
      "EDE78D287EFCF5E7266F15EBF15F1C7FFE864B5DA1A11984755E46702D532ED1",
      "com/fs/starfarer/campaign/BaseLocation",
      "63EC74432468CE2725A6734047DD1F6BE5B29FE8231C2836156E772A8AE4FF47",
      "com/fs/starfarer/campaign/StarSystem",
      "DC0A1FE5B615DE0D70F25A50018B1BBB14FDC4F9E46723BF52F6D3C5BECB8829",
      "com/fs/starfarer/campaign/Hyperspace",
      "4998D6210B5DDB688FB9D287DFD43A254068A2BF99AC61C3950A799610F33BB4",
      "com/fs/starfarer/api/util/ListMap",
      "B668CC131BD4B8FF6365A9B6FE34B1F6217F254F8F6770D2BEC0E3FEF0EBA842"
   );

   @Override
   public String id() {
      return "campaign-reach-economy-cache";
   }

   @Override
   public String description() {
      return "Reuse unchanged ReachEconomy indexes; preserve original rebuild on mutation, exposure, or unknown input";
   }

   @Override
   public boolean defaultEnabled() {
      return false;
   }

   @Override
   public boolean targetCandidateFilter(String var1) {
      return "com/fs/starfarer/campaign/econ/Economy".equals(var1)
         || "com/fs/starfarer/campaign/econ/reach/ReachEconomy".equals(var1)
         || "com/fs/starfarer/campaign/econ/Market".equals(var1);
   }

   static MethodNode method(ClassNode var0, String var1, String var2) {
      return var0.methods.stream().filter(var2x -> var2x.name.equals(var1) && var2x.desc.equals(var2)).findFirst().orElseThrow();
   }

   static List<AbstractInsnNode> ops(MethodNode var0) {
      return Arrays.stream(var0.instructions.toArray()).filter(var0x -> var0x.getOpcode() >= 0).toList();
   }

   static boolean call(AbstractInsnNode var0, String var1, String var2, String var3) {
      return var0 instanceof MethodInsnNode var4 && var4.owner.equals(var1) && var4.name.equals(var2) && var4.desc.equals(var3);
   }

   static boolean field(AbstractInsnNode var0, int var1, String var2, String var3, String var4) {
      return var0 instanceof FieldInsnNode var5 && var5.getOpcode() == var1 && var5.owner.equals(var2) && var5.name.equals(var3) && var5.desc.equals(var4);
   }

   static boolean load0(AbstractInsnNode var0) {
      return var0 instanceof VarInsnNode var1 && var1.getOpcode() == 25 && var1.var == 0;
   }

   static void require(boolean var0) {
      if (!var0) {
         throw new IllegalArgumentException("Reach shape mismatch");
      }
   }

   static List<AbstractInsnNode> prefix(ClassNode var0) {
      MethodNode var1 = method(var0, "advance", "(F)V");
      List<AbstractInsnNode> var2 = ops(var1);
      int var3 = 0;

      while (var3 < var2.size() && ((AbstractInsnNode)var2.get(var3)).getOpcode() != 3) {
         AbstractInsnNode var4 = (AbstractInsnNode)var2.get(var3++);
         if (var4.getOpcode() != 0) {
            require(var4 instanceof MethodInsnNode && var4.getOpcode() == 184);
            MethodInsnNode var5 = (MethodInsnNode)var4;
            if (!var5.desc.equals("()V")) {
               require(call(var5, "java/lang/System", "nanoTime", "()J") && var3 < var2.size());
               AbstractInsnNode var6 = (AbstractInsnNode)var2.get(var3++);
               require(var6.getOpcode() == 88 || var6 instanceof VarInsnNode var7 && var7.getOpcode() == 55 && var7.var >= 2);
            }
         }
      }

      List<AbstractInsnNode> var8 = var2.subList(var3, var2.size());
      require(
         var1.tryCatchBlocks.isEmpty()
            && var8.size() >= 9
            && ((AbstractInsnNode)var8.get(0)).getOpcode() == 3
            && field((AbstractInsnNode)var8.get(1), 179, "com/fs/starfarer/campaign/econ/Economy", "DEBUG", "Z")
            && load0((AbstractInsnNode)var8.get(2))
            && field(
               (AbstractInsnNode)var8.get(3), 180, "com/fs/starfarer/campaign/econ/Economy", "econ", "Lcom/fs/starfarer/campaign/econ/reach/ReachEconomy;"
            )
            && ((AbstractInsnNode)var8.get(4)).getOpcode() == 4
            && ((AbstractInsnNode)var8.get(5)).getOpcode() == 182
            && call((AbstractInsnNode)var8.get(5), "com/fs/starfarer/campaign/econ/reach/ReachEconomy", "setLocationCacheNeedsUpdate", "(Z)V")
            && load0((AbstractInsnNode)var8.get(6))
            && field(
               (AbstractInsnNode)var8.get(7), 180, "com/fs/starfarer/campaign/econ/Economy", "econ", "Lcom/fs/starfarer/campaign/econ/reach/ReachEconomy;"
            )
            && ((AbstractInsnNode)var8.get(8)).getOpcode() == 182
            && call((AbstractInsnNode)var8.get(8), "com/fs/starfarer/campaign/econ/reach/ReachEconomy", "updateLocationMap", "()V")
      );

      for (AbstractInsnNode var9 = (AbstractInsnNode)var8.get(2); var9 != var8.get(8); var9 = var9.getNext()) {
         require(!(var9 instanceof FrameNode));
      }

      require(
         var8.stream().filter(var0x -> call(var0x, "com/fs/starfarer/campaign/econ/reach/ReachEconomy", "updateLocationMap", "()V")).count() == 1L
            && var8.stream().filter(var0x -> call(var0x, "com/fs/starfarer/campaign/econ/reach/ReachEconomy", "setLocationCacheNeedsUpdate", "(Z)V")).count()
               == 1L
      );
      return var8;
   }

   static AbstractInsnNode lookupShape(ClassNode var0) {
      MethodNode var1 = method(var0, "getMarket", "(Ljava/lang/String;)Lcom/fs/starfarer/api/campaign/econ/MarketAPI;");
      List<AbstractInsnNode> var2 = ops(var1);
      require(
         var1.tryCatchBlocks.isEmpty()
            && var2.size() == 7
            && load0((AbstractInsnNode)var2.get(0))
            && field(
               (AbstractInsnNode)var2.get(1), 180, "com/fs/starfarer/campaign/econ/Economy", "econ", "Lcom/fs/starfarer/campaign/econ/reach/ReachEconomy;"
            )
            && call((AbstractInsnNode)var2.get(2), "com/fs/starfarer/campaign/econ/reach/ReachEconomy", "getIdToMarket", "()Ljava/util/LinkedHashMap;")
            && var2.get(3) instanceof VarInsnNode var4
            && var4.getOpcode() == 25
            && var4.var == 1
            && call((AbstractInsnNode)var2.get(4), "java/util/LinkedHashMap", "get", "(Ljava/lang/Object;)Ljava/lang/Object;")
            && var2.get(5) instanceof TypeInsnNode var3
            && var3.getOpcode() == 192
            && var3.desc.equals("com/fs/starfarer/api/campaign/econ/MarketAPI")
            && ((AbstractInsnNode)var2.get(6)).getOpcode() == 176
      );
      return (AbstractInsnNode)var2.get(0);
   }

   static InsnList bump() {
      InsnList var0 = new InsnList();
      var0.add(new VarInsnNode(25, 0));
      var0.add(new InsnNode(89));
      var0.add(f(180, "io$ct$reachEpoch", "J"));
      var0.add(new InsnNode(10));
      var0.add(new InsnNode(97));
      var0.add(f(181, "io$ct$reachEpoch", "J"));
      return var0;
   }

   static AbstractInsnNode beforeClear(ClassNode var0) {
      List<AbstractInsnNode> var1 = ops(method(var0, "updateLocationMap", "()V"));
      List<AbstractInsnNode> var2 = var1.stream().filter(var0x -> call(var0x, "com/fs/starfarer/api/util/ListMap", "clear", "()V")).toList();
      require(var2.size() == 1);
      int var3 = var1.indexOf(var2.get(0));
      require(
         load0((AbstractInsnNode)var1.get(var3 - 2))
            && field(
               (AbstractInsnNode)var1.get(var3 - 1),
               180,
               "com/fs/starfarer/campaign/econ/reach/ReachEconomy",
               "locationToMarket",
               "Lcom/fs/starfarer/api/util/ListMap;"
            )
      );
      return (AbstractInsnNode)var1.get(var3 - 2);
   }

   static AbstractInsnNode ret(MethodNode var0) {
      List var1 = ops(var0).stream().filter(var0x -> var0x.getOpcode() == 176).toList();
      require(var1.size() == 1);
      return (AbstractInsnNode)var1.get(0);
   }

   static AbstractInsnNode bucketRet(MethodNode var0) {
      List<AbstractInsnNode> var1 = ops(var0);
      List<AbstractInsnNode> var2 = var1.stream().filter(var0x -> call(var0x, "com/fs/starfarer/api/util/ListMap", "getList", "(Ljava/lang/String;)Ljava/util/List;")).toList();
      require(var2.size() == 1);
      int var3 = var1.indexOf(var2.get(0));
      require(((AbstractInsnNode)var1.get(var3 + 1)).getOpcode() == 176);
      return (AbstractInsnNode)var1.get(var3 + 1);
   }

   @Override
   public MatchPlan inspect(ClassNode var1) {
      try {
         require(var1.fields.stream().noneMatch(var0 -> var0.name.startsWith("io$ct$reach")));
         String var2 = var1.name;
         switch (var2) {
            case "com/fs/starfarer/campaign/econ/Economy":
               prefix(var1);
               lookupShape(var1);
               break;
            case "com/fs/starfarer/campaign/econ/reach/ReachEconomy":
               beforeClear(var1);
               ret(method(var1, "getIdToMarket", "()Ljava/util/LinkedHashMap;"));
               bucketRet(method(var1, "getMarkets", "(Lcom/fs/starfarer/api/campaign/LocationAPI;)Ljava/util/List;"));
               break;
            case "com/fs/starfarer/campaign/econ/Market":
               for (String var5 : List.of("setId", "setPrimaryEntity")) {
                  List var6 = ops(method(var1, var5, var5.equals("setId") ? "(Ljava/lang/String;)V" : "(Lcom/fs/starfarer/api/campaign/SectorEntityToken;)V"));
                  String var7 = var5.equals("setId") ? "Ljava/lang/String;" : "Lcom/fs/starfarer/api/campaign/SectorEntityToken;";
                  require(
                     load0((AbstractInsnNode)var6.get(0))
                        && field(
                           (AbstractInsnNode)var6.get(2), 181, "com/fs/starfarer/campaign/econ/Market", var5.equals("setId") ? "id" : "primaryEntity", var7
                        )
                  );
               }
               break;
            default:
               throw new IllegalArgumentException();
         }

         return MatchPlan.hit(var1.name, "");
      } catch (RuntimeException var8) {
         return MatchPlan.miss("Reach: expected RC8 indexing shape not found");
      }
   }

   @Override
   public MatchPlan inspectDependencies(ClassLoader var1, ClassNode var2, MatchPlan var3) {
      if (VersionProfile.current().isRc10()) {
         return MatchPlan.miss("RC10 opt-in not ported");
      } else {
         try {
            require(
               var1 == ClassLoader.getSystemClassLoader()
                  && Class.forName("io/combatturbo/agent/campaign/ReachIndexState".replace('/', '.'), false, var1) == ReachIndexState.class
            );

            for (Entry var5 : BASE.entrySet()) {
               try (InputStream var6 = var1.getResourceAsStream((String)var5.getKey() + ".class")) {
                  require(
                     var6 != null
                        && HexFormat.of().withUpperCase().formatHex(MessageDigest.getInstance("SHA-256").digest(var6.readAllBytes())).equals(var5.getValue())
                  );
               }
            }

            return var3;
         } catch (LinkageError | Exception var11) {
            return MatchPlan.miss("Reach: unsupported RC8 resource set or bridge visibility");
         }
      }
   }

   static FieldInsnNode f(int var0, String var1, String var2) {
      return new FieldInsnNode(var0, "com/fs/starfarer/campaign/econ/reach/ReachEconomy", var1, var2);
   }

   static InsnList exposure(String var0) {
      InsnList var1 = new InsnList();
      if ("io$ct$reachExposed".equals(var0)) {
         LabelNode var2 = new LabelNode();
         var1.add(new VarInsnNode(25, 0));
         var1.add(f(180, "io$ct$reachExposed", "Z"));
         var1.add(new JumpInsnNode(154, var2));
         var1.add(new MethodInsnNode(184, "io/combatturbo/agent/campaign/ReachIndexState", "idMapExposed", "()V", false));
         var1.add(var2);
      }

      var1.add(new VarInsnNode(25, 0));
      var1.add(new InsnNode(4));
      var1.add(f(181, var0, "Z"));
      var1.add(new VarInsnNode(25, 0));
      var1.add(new InsnNode(1));
      var1.add(f(181, "io$ct$reachState", "Ljava/lang/Object;"));
      return var1;
   }

   static InsnList econRef() {
      InsnList var0 = new InsnList();
      var0.add(new VarInsnNode(25, 0));
      var0.add(new FieldInsnNode(180, "com/fs/starfarer/campaign/econ/Economy", "econ", "Lcom/fs/starfarer/campaign/econ/reach/ReachEconomy;"));
      return var0;
   }

   @Override
   public void apply(ClassNode var1, MatchPlan var2) {
      String var3 = var1.name;
      switch (var3) {
         case "com/fs/starfarer/campaign/econ/Economy":
            List var15 = prefix(var1);
            MethodNode var16 = method(var1, "advance", "(F)V");
            LabelNode var17 = new LabelNode();
            int var18 = var16.maxLocals++;
            InsnList var19 = econRef();
            var19.add(new InsnNode(89));
            var19.add(new VarInsnNode(58, var18));
            var19.add(new MethodInsnNode(184, "io/combatturbo/agent/campaign/ReachIndexState", "reuse", "(Ljava/lang/Object;)Z", false));
            var19.add(new JumpInsnNode(154, var17));
            var16.instructions.insertBefore((AbstractInsnNode)var15.get(2), var19);
            InsnList var20 = new InsnList();
            var20.add(new VarInsnNode(25, var18));
            var20.add(new MethodInsnNode(184, "io/combatturbo/agent/campaign/ReachIndexState", "capture", "(Ljava/lang/Object;)V", false));
            var20.add(var17);
            var16.instructions.insert((AbstractInsnNode)var15.get(8), var20);
            MethodNode var21 = method(var1, "getMarket", "(Ljava/lang/String;)Lcom/fs/starfarer/api/campaign/econ/MarketAPI;");
            AbstractInsnNode var22 = lookupShape(var1);
            LabelNode var13 = new LabelNode();
            InsnList var14 = econRef();
            var14.add(new MethodInsnNode(184, "io/combatturbo/agent/campaign/ReachIndexState", "hasValueLookup", "(Ljava/lang/Object;)Z", false));
            var14.add(new JumpInsnNode(153, var13));
            var14.add(econRef());
            var14.add(new VarInsnNode(25, 1));
            var14.add(
               new MethodInsnNode(
                  182,
                  "com/fs/starfarer/campaign/econ/reach/ReachEconomy",
                  "io$ct$reachLookup",
                  "(Ljava/lang/String;)Lcom/fs/starfarer/api/campaign/econ/MarketAPI;",
                  false
               )
            );
            var14.add(new InsnNode(176));
            var14.add(var13);
            var21.instructions.insertBefore(var22, var14);
            break;
         case "com/fs/starfarer/campaign/econ/reach/ReachEconomy":
            short var5 = 4226;
            var1.fields.add(new FieldNode(var5, "io$ct$reachExposed", "Z", null, null));
            var1.fields.add(new FieldNode(var5, "io$ct$reachState", "Ljava/lang/Object;", null, null));
            var1.fields.add(new FieldNode(var5, "io$ct$reachEpoch", "J", null, null));
            var1.fields.add(new FieldNode(var5, "io$ct$reachBucketExposed", "Z", null, null));
            MethodNode var6 = method(var1, "updateLocationMap", "()V");
            InsnList var7 = bump();
            var6.instructions.insertBefore(beforeClear(var1), var7);
            String var8 = "(Lcom/fs/starfarer/api/campaign/econ/MarketAPI;)V";
            method(var1, "addMarket", var8).instructions.insert(bump());
            method(var1, "removeMarket", var8).instructions.insert(bump());
            MethodNode var9 = new MethodNode(4097, "io$ct$reachLookup", "(Ljava/lang/String;)Lcom/fs/starfarer/api/campaign/econ/MarketAPI;", null, null);
            InsnList var10 = var9.instructions;
            var10.add(new VarInsnNode(25, 0));
            var10.add(new MethodInsnNode(182, "com/fs/starfarer/campaign/econ/reach/ReachEconomy", "updateLocationMap", "()V", false));
            var10.add(new VarInsnNode(25, 0));
            var10.add(f(180, "idToMarket", "Ljava/util/LinkedHashMap;"));
            var10.add(new VarInsnNode(25, 1));
            var10.add(new MethodInsnNode(182, "java/util/LinkedHashMap", "get", "(Ljava/lang/Object;)Ljava/lang/Object;", false));
            var10.add(new TypeInsnNode(192, "com/fs/starfarer/api/campaign/econ/MarketAPI"));
            var10.add(new InsnNode(176));
            var1.methods.add(var9);
            MethodNode var11 = method(var1, "getIdToMarket", "()Ljava/util/LinkedHashMap;");
            var11.instructions.insertBefore(ret(var11), exposure("io$ct$reachExposed"));
            MethodNode var12 = method(var1, "getMarkets", "(Lcom/fs/starfarer/api/campaign/LocationAPI;)Ljava/util/List;");
            var12.instructions.insertBefore(bucketRet(var12), exposure("io$ct$reachBucketExposed"));
            break;
         case "com/fs/starfarer/campaign/econ/Market":
            method(var1, "setId", "(Ljava/lang/String;)V")
               .instructions
               .insert(new MethodInsnNode(184, "io/combatturbo/agent/campaign/ReachIndexState", "mutation", "()V", false));
            method(var1, "setPrimaryEntity", "(Lcom/fs/starfarer/api/campaign/SectorEntityToken;)V")
               .instructions
               .insert(new MethodInsnNode(184, "io/combatturbo/agent/campaign/ReachIndexState", "mutation", "()V", false));
      }
   }

   @Override
   public boolean postVerify(ClassNode var1) {
      String var2 = var1.name;

      return switch (var2) {
         case "com/fs/starfarer/campaign/econ/Economy" -> {
            List<AbstractInsnNode> var4 = ops(method(var1, "advance", "(F)V"));
            yield var4.stream()
                     .filter(
                        var0 -> call(var0, "io/combatturbo/agent/campaign/ReachIndexState", "reuse", "(Ljava/lang/Object;)Z")
                           || call(var0, "io/combatturbo/agent/campaign/ReachIndexState", "capture", "(Ljava/lang/Object;)V")
                     )
                     .count()
                  == 2L
               && var4.stream()
                     .filter(
                        var0 -> call(var0, "com/fs/starfarer/campaign/econ/reach/ReachEconomy", "updateLocationMap", "()V")
                           || call(var0, "com/fs/starfarer/campaign/econ/reach/ReachEconomy", "setLocationCacheNeedsUpdate", "(Z)V")
                     )
                     .count()
                  == 2L;
         }
         case "com/fs/starfarer/campaign/econ/reach/ReachEconomy" -> var1.fields
                  .stream()
                  .filter(var0 -> var0.name.startsWith("io$ct$reach") && (var0.access & 130) == 130)
                  .count()
               == 4L
            && ops(method(var1, "updateLocationMap", "()V"))
               .stream()
               .noneMatch(
                  var0 -> field(var0, 181, "com/fs/starfarer/campaign/econ/reach/ReachEconomy", "io$ct$reachBucketExposed", "Z")
                     || field(var0, 181, "com/fs/starfarer/campaign/econ/reach/ReachEconomy", "io$ct$reachExposed", "Z")
               )
            && ops(method(var1, "getIdToMarket", "()Ljava/util/LinkedHashMap;"))
                  .stream()
                  .filter(var0 -> call(var0, "io/combatturbo/agent/campaign/ReachIndexState", "idMapExposed", "()V"))
                  .count()
               == 1L;
         case "com/fs/starfarer/campaign/econ/Market" -> var1.methods
               .stream()
               .filter(var0 -> var0.name.equals("setId") || var0.name.equals("setPrimaryEntity"))
               .filter(var0 -> call(ops(var0).get(0), "io/combatturbo/agent/campaign/ReachIndexState", "mutation", "()V"))
               .count()
            == 2L;
         default -> false;
      };
   }
}
