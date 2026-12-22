package io.combatturbo.agent.ai;

import io.combatturbo.agent.CombatPatch;
import io.combatturbo.agent.MatchPlan;
import io.combatturbo.agent.VersionProfile;
import io.combatturbo.shaded.org.objectweb.asm.Opcodes;
import io.combatturbo.shaded.org.objectweb.asm.Type;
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
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

public final class SharedStatePatches implements Opcodes {
   private static final String ROOT = "com/fs/starfarer/";
   private static final String ATTACK = "com/fs/starfarer/combat/ai/attack/AttackAIModule";
   private static final String ENTITY = "com/fs/starfarer/combat/entities/BaseEntity";
   private static final String STATS = "com/fs/starfarer/api/combat/";
   private static final String PROFILER = "com/fs/profiler/Profiler";
   private static final String RT = "io/combatturbo/agent/ai/SharedStateRuntime";
   private static final String LIST = "Ljava/util/List;";
   static final String FLAGS = "com/fs/starfarer/api/combat/ShipwideAIFlags";
   static final String SHIP = "com/fs/starfarer/combat/entities/Ship";
   static final String SD = "Lcom/fs/starfarer/combat/entities/Ship;";
   static final String KEY = "Lcom/fs/starfarer/api/combat/ShipwideAIFlags$AIFlags;";
   static final Set<String> FLAG_OPS = Set.of(
      "unsetFlag(Lcom/fs/starfarer/api/combat/ShipwideAIFlags$AIFlags;)V",
      "setFlag(Lcom/fs/starfarer/api/combat/ShipwideAIFlags$AIFlags;)V",
      "setFlag(Lcom/fs/starfarer/api/combat/ShipwideAIFlags$AIFlags;F)V",
      "setFlag(Lcom/fs/starfarer/api/combat/ShipwideAIFlags$AIFlags;FLjava/lang/Object;)V",
      "getCustom(Lcom/fs/starfarer/api/combat/ShipwideAIFlags$AIFlags;)Ljava/lang/Object;",
      "removeFlag(Lcom/fs/starfarer/api/combat/ShipwideAIFlags$AIFlags;)V",
      "advance(F)V",
      "hasFlag(Lcom/fs/starfarer/api/combat/ShipwideAIFlags$AIFlags;)Z"
   );
   private static final ClassValue<SharedStatePatches.HulkAccess> HULKS = new ClassValue<SharedStatePatches.HulkAccess>() {
      protected SharedStatePatches.HulkAccess computeValue(Class<?> var1) {
         try {
            ClassLoader var2 = var1.getClassLoader();
            VersionProfile var3 = VersionProfile.detect(var2);
            if (var3 == VersionProfile.UNKNOWN) {
               throw new IllegalStateException("Unknown hulk-cache profile");
            } else {
               Field var4 = Arrays.stream(Class.forName(SharedStatePatches.helper(var3).replace('/', '.'), true, var2).getDeclaredFields())
                  .filter(
                     var1x -> var1x.getName().equals(SharedStatePatches.hulkCache(var3))
                        && var1x.getType() == List.class
                        && Modifier.isStatic(var1x.getModifiers())
                  )
                  .findFirst()
                  .orElseThrow();
               var4.setAccessible(true);
               Class var5 = Class.forName("com/fs/starfarer/combat/entities/Ship".replace('/', '.'), false, var2);
               Method var6 = var1.getMethod("getObjects");
               return new SharedStatePatches.HulkAccess(
                  var4,
                  var5,
                  var6,
                  var6.getReturnType().getMethod("getList", Class.class),
                  var5.getMethod("isFighter"),
                  var5.getMethod("isHulk"),
                  var5.getMethod("getStationSlot"),
                  var5.getMethod("isTargetable")
               );
            }
         } catch (ReflectiveOperationException var7) {
            throw new IllegalStateException(var7);
         }
      }
   };
   private static final String CANONICAL_DESC = "(Ljava/util/Map;Ljava/lang/String;Ljava/lang/Class;)Ljava/lang/Object;";

   static String helper(VersionProfile var0) {
      return "com/fs/starfarer/combat/ai/" + (var0.isRc10() ? "N" : "OO0O");
   }

   static String hulkCache(VersionProfile var0) {
      return var0.isRc10() ? "Ò00000" : "new";
   }

   private static String attackFlag(VersionProfile var0) {
      return var0.isRc10() ? "ô00000" : "null";
   }

   private static String bounds(VersionProfile var0) {
      return "com/fs/starfarer/combat/E/" + (var0.isRc10() ? "String" : "o0OO");
   }

   private SharedStatePatches() {
   }

   public static List<CombatPatch> patches() {
      return List.of(
         new SharedStatePatches.Guard("profiler", "com/fs/profiler/Profiler"),
         new SharedStatePatches.Guard("oo0o", null),
         new SharedStatePatches.Guard("attack-flag", "com/fs/starfarer/combat/ai/attack/AttackAIModule"),
         new SharedStatePatches.Guard("bounds", "com/fs/starfarer/combat/entities/BaseEntity"),
         new SharedStatePatches.Guard("mutable-stat", "com/fs/starfarer/api/combat/MutableStat"),
         new SharedStatePatches.Guard("stat-bonus", "com/fs/starfarer/api/combat/StatBonus"),
         new SharedStatePatches.Guard("ai-flags", "com/fs/starfarer/api/combat/ShipwideAIFlags"),
         new SharedStatePatches.Guard("ship-target", "com/fs/starfarer/combat/entities/Ship"),
         new CollectionGuardPatch("custom-data", "com/fs/starfarer/combat/CombatEngine"),
         new CollectionGuardPatch("timeout-map", "com/fs/starfarer/api/util/TimeoutTrackerMap"),
         new CollectionGuardPatch("dynamic-stats", "com/fs/starfarer/util/DynamicStats"),
         new BehaviorCommitPatch()
      );
   }

   public static boolean prewarm(Object var0, Object[] var1, int var2) {
      try {
         SharedStatePatches.HulkAccess var3 = HULKS.get(var0.getClass());
         if (var3.cache().get(null) != null) {
            return true;
         } else {
            List var4 = (List)var3.getList().invoke(var3.getObjects().invoke(var0), var3.ship());
            ArrayList var5 = new ArrayList();

            for (Object var7 : var4) {
               if (!(Boolean)var3.fighter().invoke(var7)
                  && ((Boolean)var3.hulk().invoke(var7) && var3.slot().invoke(var7) == null || !(Boolean)var3.targetable().invoke(var7))) {
                  var5.add(var7);
               }
            }

            var3.cache().set(null, var5);
            return true;
         }
      } catch (RuntimeException | LinkageError | ReflectiveOperationException var8) {
         return false;
      }
   }

   private static MethodNode flagshipFallback(ClassNode var0) {
      List var1 = var0.methods
         .stream()
         .filter(
            var0x -> (var0x.access & 8) != 0
               && var0x.desc.equals("(Lcom/fs/starfarer/combat/entities/Ship;)Lcom/fs/starfarer/api/combat/ShipwideAIFlags;")
               && Arrays.stream(var0x.instructions.toArray()).filter(var0xx -> var0xx instanceof LdcInsnNode var1x && "nonAI_SAIF_".equals(var1x.cst)).count()
                  == 1L
         )
         .toList();
      return var1.size() == 1 ? (MethodNode)var1.get(0) : null;
   }

   private static List<AbstractInsnNode> fallbackTail(MethodNode var0) {
      if (var0 == null) {
         return List.of();
      } else {
         List var1 = Arrays.stream(var0.instructions.toArray()).filter(var0x -> var0x.getOpcode() >= 0).toList();
         int var2 = -1;

         for (int var4 = 0; var4 < var1.size(); var4++) {
            if (var1.get(var4) instanceof LdcInsnNode var3 && "nonAI_SAIF_".equals(var3.cst)) {
               var2 = var4;
            }
         }

         if (var2 >= 0 && var1.size() - var2 == 31) {
            List var13 = var1.subList(var2 + 7, var1.size());
            int[] var14 = new int[]{184, 182, 25, 185, 58, 25, 193, 153, 25, 192, 176, 187, 89, 183, 58, 184, 182, 25, 25, 185, 87, 25, 192, 176};
            if (var13.size() != var14.length) {
               return List.of();
            } else {
               for (int var15 = 0; var15 < var14.length; var15++) {
                  if (((AbstractInsnNode)var13.get(var15)).getOpcode() != var14[var15]) {
                     return List.of();
                  }
               }

               for (int var9 : new int[]{0, 15}) {
                  if (!(var13.get(var9) instanceof MethodInsnNode var16)
                     || !var16.owner.equals("com/fs/starfarer/combat/CombatEngine")
                     || !var16.name.equals("getInstance")
                     || !var16.desc.equals("()Lcom/fs/starfarer/combat/CombatEngine;")) {
                     return List.of();
                  }
               }

               for (int var26 : new int[]{1, 16}) {
                  if (!(var13.get(var26) instanceof MethodInsnNode var17)
                     || !var17.owner.equals("com/fs/starfarer/combat/CombatEngine")
                     || !var17.name.equals("getCustomData")
                     || !var17.desc.equals("()Ljava/util/Map;")) {
                     return List.of();
                  }
               }

               for (int var30 : new int[]{6, 9, 11, 22}) {
                  if (!(var13.get(var30) instanceof TypeInsnNode var19) || !var19.desc.equals("com/fs/starfarer/api/combat/ShipwideAIFlags")) {
                     return List.of();
                  }
               }

               return var13.get(3) instanceof MethodInsnNode var22
                     && var22.owner.equals("java/util/Map")
                     && var22.name.equals("get")
                     && var13.get(19) instanceof MethodInsnNode var25
                     && var25.owner.equals("java/util/Map")
                     && var25.name.equals("put")
                  ? var13
                  : List.of();
            }
         } else {
            return List.of();
         }
      }
   }

   private static void patchFallback(MethodNode var0) {
      List<AbstractInsnNode> var1 = fallbackTail(var0);
      if (var1.isEmpty()) {
         throw new IllegalStateException("nonAI_SAIF fallback changed");
      } else {
         InsnList var2 = new InsnList();
         var2.add(((AbstractInsnNode)var1.get(0)).clone(null));
         var2.add(((AbstractInsnNode)var1.get(1)).clone(null));
         var2.add(((AbstractInsnNode)var1.get(2)).clone(null));
         var2.add(new LdcInsnNode(Type.getObjectType("com/fs/starfarer/api/combat/ShipwideAIFlags")));
         var2.add(call("canonicalNonAiFlags", "(Ljava/util/Map;Ljava/lang/String;Ljava/lang/Class;)Ljava/lang/Object;"));
         var2.add(new TypeInsnNode(192, "com/fs/starfarer/api/combat/ShipwideAIFlags"));
         var2.add(new InsnNode(176));
         var0.instructions.insertBefore((AbstractInsnNode)var1.get(0), var2);

         for (AbstractInsnNode var4 : var1) {
            var0.instructions.remove(var4);
         }
      }
   }

   private static boolean localModifier(MethodNode var0) {
      return (var0.access & 1288) == 0
         && var0.desc.endsWith(")V")
         && (var0.name.startsWith("modify") || var0.name.startsWith("unmodify") || var0.name.equals("setBaseValue"));
   }

   private static List<MethodNode> profileMethods(ClassNode var0) {
      return var0.methods
         .stream()
         .filter(
            var0x -> (var0x.access & 8) != 0
               && (
                  var0x.desc.equals("(Ljava/lang/String;)V") && hasCall(var0x, "java/util/List", "add", "(Ljava/lang/Object;)Z")
                     || var0x.desc.equals("()V") && hasCall(var0x, "java/util/List", "remove", "(I)Ljava/lang/Object;")
               )
         )
         .toList();
   }

   private static String[] scratchFields(ClassNode var0) {
      boolean var1 = VersionProfile.current().isRc10();
      String var2 = var1 ? "void" : "Ø00000";
      String var3 = var1 ? "String" : "Ô00000";
      String var4 = var1 ? "Õ00000" : "class";
      return scratch(var0, var2, 2, 5) && scratch(var0, var3, 1, 3) && scratch(var0, var4, 1, 1) ? new String[]{var2, var3} : null;
   }

   private static boolean scratch(ClassNode var0, String var1, int var2, int var3) {
      return var0.fields.stream().filter(var1x -> var1x.name.equals(var1) && var1x.desc.equals("F") && (var1x.access & 24) == 8).count() == 1L
         && total(var0, 178, var0.name, var1, "F") == var2
         && total(var0, 179, var0.name, var1, "F") == var3;
   }

   private static int fields(ClassNode var0, String var1, String var2) {
      return (int)var0.fields.stream().filter(var2x -> var2x.name.equals(var1) && var2x.desc.equals(var2)).count();
   }

   private static MethodNode method(ClassNode var0, String var1, String var2) {
      return var0.methods.stream().filter(var2x -> var2x.name.equals(var1) && var2x.desc.equals(var2)).findFirst().orElse(null);
   }

   private static int opCount(MethodNode var0, int var1) {
      int var2 = 0;

      for (AbstractInsnNode var4 : var0.instructions) {
         if (var4.getOpcode() == var1) {
            var2++;
         }
      }

      return var2;
   }

   private static int total(ClassNode var0, int var1, String var2, String var3, String var4) {
      return var0.methods.stream().mapToInt(var4x -> count(var4x, var1, var2, var3, var4)).sum();
   }

   private static int count(MethodNode var0, int var1, String var2, String var3, String var4) {
      int var5 = 0;

      for (AbstractInsnNode var7 : var0.instructions) {
         if (var7 instanceof FieldInsnNode var8 && var8.getOpcode() == var1 && var8.owner.equals(var2) && var8.name.equals(var3) && var8.desc.equals(var4)) {
            var5++;
         }
      }

      return var5;
   }

   private static int calls(ClassNode var0, String var1, String var2) {
      int var3 = 0;

      for (MethodNode var5 : var0.methods) {
         for (AbstractInsnNode var7 : var5.instructions) {
            if (var7 instanceof MethodInsnNode var8
               && "io/combatturbo/agent/ai/SharedStateRuntime".equals(var8.owner)
               && var8.name.equals(var1)
               && var8.desc.equals(var2)) {
               var3++;
            }
         }
      }

      return var3;
   }

   private static boolean hasCall(MethodNode var0, String var1, String var2, String var3) {
      for (AbstractInsnNode var5 : var0.instructions) {
         if (var5 instanceof MethodInsnNode var6 && var6.owner.equals(var1) && var6.name.equals(var2) && var6.desc.equals(var3)) {
            return true;
         }
      }

      return false;
   }

   private static MethodInsnNode call(String var0, String var1) {
      return new MethodInsnNode(184, "io/combatturbo/agent/ai/SharedStateRuntime", var0, var1, false);
   }

   private record Guard(String name, String owner) implements CombatPatch {
      @Override
      public String id() {
         return "wave4-ai-guard-" + this.name;
      }

      @Override
      public String description() {
         return "Wave 4 RC8 shared state: " + this.name;
      }

      @Override
      public boolean defaultEnabled() {
         return false;
      }

      private String target() {
         return this.owner == null ? SharedStatePatches.helper(VersionProfile.current()) : this.owner;
      }

      private boolean helperGuard() {
         return this.owner == null;
      }

      @Override
      public boolean targetCandidateFilter(String var1) {
         return this.target().equals(var1);
      }

      @Override
      public MatchPlan inspect(ClassNode var1) {
         VersionProfile var2 = VersionProfile.current();
         return !this.target().equals(var1.name)
               || (
                     this.helperGuard()
                        || "com/fs/starfarer/combat/ai/attack/AttackAIModule".equals(this.owner)
                        || "com/fs/starfarer/combat/entities/BaseEntity".equals(this.owner)
                  )
                  && var2 == VersionProfile.UNKNOWN
               || !this.shape(var1)
               || this.helperGuard() && SharedStatePatches.fallbackTail(SharedStatePatches.flagshipFallback(var1)).isEmpty()
            ? MatchPlan.miss(this.id() + ": " + var2 + " write/read contract changed")
            : MatchPlan.hit(this.name, this.target());
      }

      @Override
      public MatchPlan inspectDependencies(ClassLoader var1, ClassNode var2, MatchPlan var3) {
         if (var1 != ClassLoader.getSystemClassLoader()) {
            return MatchPlan.miss(this.id() + ": non-system guard carrier");
         } else {
            try {
               return Class.forName("io/combatturbo/agent/ai/SharedStateRuntime".replace('/', '.'), false, var1) == SharedStateRuntime.class
                  ? var3
                  : MatchPlan.miss(this.id() + ": wrong guard bridge");
            } catch (LinkageError | ClassNotFoundException var5) {
               return MatchPlan.miss(this.id() + ": guard bridge not visible");
            }
         }
      }

      private boolean shape(ClassNode var1) {
         VersionProfile var2 = VersionProfile.current();
         String var3 = SharedStatePatches.helper(var2);
         String var4 = SharedStatePatches.bounds(var2);
         String var5 = "()L" + var4 + ";";
         String var6 = SharedStatePatches.hulkCache(var2);
         String var7 = SharedStatePatches.attackFlag(var2);
         if ("com/fs/starfarer/api/combat/ShipwideAIFlags".equals(this.owner)) {
            return SharedStatePatches.fields(var1, "flags", "Ljava/util/Map;") == 1
               && var1.methods.stream().filter(var0 -> !var0.name.startsWith("<")).count() == SharedStatePatches.FLAG_OPS.size()
               && var1.methods
                  .stream()
                  .filter(var0 -> !var0.name.startsWith("<"))
                  .allMatch(var0 -> SharedStatePatches.FLAG_OPS.contains(var0.name + var0.desc) && (var0.access & 1288) == 0);
         } else if ("com/fs/starfarer/combat/entities/Ship".equals(this.owner)) {
            return var1.fields
                     .stream()
                     .filter(var0 -> var0.name.equals("shipTarget") && var0.desc.equals("Lcom/fs/starfarer/combat/entities/Ship;") && (var0.access & 24) == 0)
                     .count()
                  == 1L
               && SharedStatePatches.total(var1, 180, "com/fs/starfarer/combat/entities/Ship", "shipTarget", "Lcom/fs/starfarer/combat/entities/Ship;") > 0
               && SharedStatePatches.total(var1, 181, "com/fs/starfarer/combat/entities/Ship", "shipTarget", "Lcom/fs/starfarer/combat/entities/Ship;") > 0;
         } else if ("com/fs/profiler/Profiler".equals(this.owner)) {
            return SharedStatePatches.profileMethods(var1).size() == 2;
         } else if ("com/fs/starfarer/combat/entities/BaseEntity".equals(this.owner)) {
            MethodNode var12 = SharedStatePatches.method(var1, "getExactBounds", var5);
            return var12 != null
               && SharedStatePatches.count(var12, 180, "com/fs/starfarer/combat/entities/BaseEntity", "bounds", "L" + var4 + ";") == 1
               && SharedStatePatches.opCount(var12, 176) == 1;
         } else if ("com/fs/starfarer/combat/ai/attack/AttackAIModule".equals(this.owner)) {
            return SharedStatePatches.total(var1, 179, var3, var7, "Z") == 2 && SharedStatePatches.total(var1, 178, var3, var7, "Z") == 0;
         } else if (!this.helperGuard()) {
            MethodNode var11 = SharedStatePatches.method(var1, "recompute", "()V");
            if (var11 != null
               && (var11.access & 2) != 0
               && SharedStatePatches.fields(var1, "needsRecompute", "Z") == 1
               && SharedStatePatches.count(var11, 181, this.owner, "needsRecompute", "Z") == 1) {
               long var9 = var1.methods
                  .stream()
                  .filter(
                     var1x -> SharedStatePatches.count(var1x, 180, this.owner, "needsRecompute", "Z") == 1
                        && SharedStatePatches.hasCall(var1x, this.owner, "recompute", "()V")
                  )
                  .count();
               return var9 == 5L;
            } else {
               return false;
            }
         } else {
            String[] var8 = SharedStatePatches.scratchFields(var1);
            return var8 != null
               && SharedStatePatches.fields(var1, var6, "Ljava/util/List;") == 1
               && SharedStatePatches.total(var1, 178, var3, var6, "Ljava/util/List;") == 3
               && SharedStatePatches.total(var1, 179, var3, var6, "Ljava/util/List;") == 3
               && SharedStatePatches.fields(var1, var7, "Z") == 1
               && SharedStatePatches.total(var1, 178, var3, var7, "Z") == 1
               && SharedStatePatches.total(var1, 179, var3, var7, "Z") == 1
               && var1.methods
                     .stream()
                     .filter(var0 -> var0.name.equals("<clinit>"))
                     .mapToInt(var2x -> SharedStatePatches.count(var2x, 179, var3, var7, "Z"))
                     .sum()
                  == 1;
         }
      }

      @Override
      public void apply(ClassNode var1, MatchPlan var2) {
         VersionProfile var3 = VersionProfile.current();
         String var4 = SharedStatePatches.helper(var3);
         String var5 = SharedStatePatches.bounds(var3);
         String var6 = "()L" + var5 + ";";
         if (!this.shape(var1)) {
            throw new IllegalStateException(this.id());
         } else {
            if (this.helperGuard()) {
               SharedStatePatches.patchFallback(SharedStatePatches.flagshipFallback(var1));
            }

            if ("com/fs/starfarer/api/combat/ShipwideAIFlags".equals(this.owner)) {
               for (MethodNode var36 : var1.methods) {
                  String var41 = var36.name + var36.desc;
                  if (SharedStatePatches.FLAG_OPS.contains(var41)) {
                     var36.access |= 32;
                     if (var41.equals("hasFlag(Lcom/fs/starfarer/api/combat/ShipwideAIFlags$AIFlags;)Z")) {
                        LabelNode var45 = new LabelNode();
                        InsnList var50 = new InsnList();
                        var50.add(new VarInsnNode(25, 0));
                        var50.add(new VarInsnNode(25, 1));
                        var50.add(SharedStatePatches.call("foreignHasFlag", "(Ljava/lang/Object;Ljava/lang/Object;)I"));
                        var50.add(new InsnNode(89));
                        var50.add(new JumpInsnNode(155, var45));
                        var50.add(new InsnNode(172));
                        var50.add(var45);
                        var50.add(new InsnNode(87));
                        var36.instructions.insert(var50);
                     } else if (var41.equals("getCustom(Lcom/fs/starfarer/api/combat/ShipwideAIFlags$AIFlags;)Ljava/lang/Object;")) {
                        LabelNode var46 = new LabelNode();
                        InsnList var51 = new InsnList();
                        var51.add(new VarInsnNode(25, 0));
                        var51.add(new VarInsnNode(25, 1));
                        var51.add(SharedStatePatches.call("foreignGetCustom", "(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"));
                        var51.add(new InsnNode(89));
                        var51.add(new FieldInsnNode(178, "io/combatturbo/agent/ai/SharedStateRuntime", "NO_SNAPSHOT", "Ljava/lang/Object;"));
                        var51.add(new JumpInsnNode(165, var46));
                        var51.add(new InsnNode(176));
                        var51.add(var46);
                        var51.add(new InsnNode(87));
                        var36.instructions.insert(var51);
                     } else if (!var41.equals("setFlag(Lcom/fs/starfarer/api/combat/ShipwideAIFlags$AIFlags;F)V")) {
                        InsnList var47 = new InsnList();
                        var47.add(new VarInsnNode(25, 0));
                        var47.add(new VarInsnNode(25, 0));
                        var47.add(new FieldInsnNode(180, "com/fs/starfarer/api/combat/ShipwideAIFlags", "flags", "Ljava/util/Map;"));
                        var47.add(SharedStatePatches.call("beforeFlagsWrite", "(Ljava/lang/Object;Ljava/util/Map;)V"));
                        var36.instructions.insert(var47);
                     }
                  }
               }
            } else if ("com/fs/starfarer/combat/entities/Ship".equals(this.owner)) {
               var1.fields
                     .stream()
                     .filter(var0 -> var0.name.equals("shipTarget") && var0.desc.equals("Lcom/fs/starfarer/combat/entities/Ship;"))
                     .findFirst()
                     .orElseThrow()
                  .access |= 64;

               for (MethodNode var35 : var1.methods) {
                  if (!var35.name.equals("<init>") && !var35.name.equals("<clinit>")) {
                     for (AbstractInsnNode var53 : var35.instructions.toArray()) {
                        if (var53 instanceof FieldInsnNode var54
                           && "com/fs/starfarer/combat/entities/Ship".equals(var54.owner)
                           && "shipTarget".equals(var54.name)
                           && "Lcom/fs/starfarer/combat/entities/Ship;".equals(var54.desc)) {
                           if (var54.getOpcode() == 181) {
                              InsnList var55 = new InsnList();
                              var55.add(new InsnNode(92));
                              var55.add(new InsnNode(87));
                              var55.add(new InsnNode(89));
                              var55.add(
                                 new FieldInsnNode(180, "com/fs/starfarer/combat/entities/Ship", "shipTarget", "Lcom/fs/starfarer/combat/entities/Ship;")
                              );
                              var55.add(SharedStatePatches.call("beforeShipTargetWrite", "(Ljava/lang/Object;Ljava/lang/Object;)V"));
                              var35.instructions.insertBefore(var54, var55);
                           } else if (var54.getOpcode() == 180) {
                              var35.instructions.insertBefore(var54, new InsnNode(89));
                              InsnList var56 = new InsnList();
                              var56.add(SharedStatePatches.call("afterShipTargetRead", "(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"));
                              var56.add(new TypeInsnNode(192, "com/fs/starfarer/combat/entities/Ship"));
                              var35.instructions.insert(var54, var56);
                           }
                        }
                     }
                  }
               }
            } else {
               if ("com/fs/profiler/Profiler".equals(this.owner)) {
                  for (MethodNode var8 : SharedStatePatches.profileMethods(var1)) {
                     LabelNode var9 = new LabelNode();
                     InsnList var10 = new InsnList();
                     var10.add(SharedStatePatches.call("parallelCall", "()Z"));
                     var10.add(new JumpInsnNode(153, var9));
                     var10.add(new InsnNode(177));
                     var10.add(var9);
                     var8.instructions.insert(var10);
                  }
               } else if ("com/fs/starfarer/combat/entities/BaseEntity".equals(this.owner)) {
                  MethodNode var23 = SharedStatePatches.method(var1, "getExactBounds", var6);

                  for (AbstractInsnNode var11 : var23.instructions.toArray()) {
                     if (var11.getOpcode() == 176) {
                        InsnList var12 = new InsnList();
                        var12.add(SharedStatePatches.call("boundsView", "(Ljava/lang/Object;)Ljava/lang/Object;"));
                        var12.add(new TypeInsnNode(192, var5));
                        var23.instructions.insertBefore(var11, var12);
                     }
                  }
               } else if (!this.helperGuard() && !"com/fs/starfarer/combat/ai/attack/AttackAIModule".equals(this.owner)) {
                  for (FieldNode var32 : var1.fields) {
                     if (var32.name.equals("needsRecompute") && var32.desc.equals("Z")) {
                        var32.access |= 64;
                     }
                  }

                  for (MethodNode var33 : var1.methods) {
                     if (SharedStatePatches.localModifier(var33)) {
                        var33.access |= 32;
                     }
                  }

                  MethodNode var27 = SharedStatePatches.method(var1, "recompute", "()V");
                  var27.access |= 32;
                  LabelNode var34 = new LabelNode();
                  InsnList var39 = new InsnList();
                  var39.add(new VarInsnNode(25, 0));
                  var39.add(new FieldInsnNode(180, this.owner, "needsRecompute", "Z"));
                  var39.add(new JumpInsnNode(154, var34));
                  var39.add(new InsnNode(177));
                  var39.add(var34);
                  var27.instructions.insert(var39);
               } else {
                  String[] var24 = this.helperGuard() ? SharedStatePatches.scratchFields(var1) : null;

                  for (MethodNode var38 : var1.methods) {
                     if (!var38.name.equals("<clinit>")) {
                        for (AbstractInsnNode var13 : var38.instructions.toArray()) {
                           if (var13 instanceof FieldInsnNode var14 && var14.owner.equals(var4)) {
                              boolean var15 = var14.getOpcode() == 178;
                              boolean var16 = var14.name.equals(SharedStatePatches.attackFlag(var3)) && var14.desc.equals("Z");
                              boolean var17 = var24 != null && var14.desc.equals("F") && (var14.name.equals(var24[0]) || var14.name.equals(var24[1]));
                              if (var16 || var17) {
                                 String var18 = var16 ? "AttackFlag" : (var14.name.equals(var24[0]) ? "First" : "Second");
                                 String var19 = var16 ? "Z" : "F";
                                 LabelNode var20 = new LabelNode();
                                 LabelNode var21 = new LabelNode();
                                 InsnList var22 = new InsnList();
                                 var22.add(SharedStatePatches.call("parallelCall", "()Z"));
                                 var22.add(new JumpInsnNode(153, var20));
                                 var22.add(SharedStatePatches.call((var15 ? "get" : "set") + var18, var15 ? "()" + var19 : "(" + var19 + ")V"));
                                 var22.add(new JumpInsnNode(167, var21));
                                 var22.add(var20);
                                 var38.instructions.insertBefore(var14, var22);
                                 var38.instructions.insert(var14, var21);
                              }
                           }
                        }
                     }
                  }
               }
            }
         }
      }

      @Override
      public boolean postVerify(ClassNode var1) {
         String var2 = "()L" + SharedStatePatches.bounds(VersionProfile.current()) + ";";
         if (!this.shape(var1)) {
            return false;
         } else if ("com/fs/starfarer/api/combat/ShipwideAIFlags".equals(this.owner)) {
            return var1.methods.stream().filter(var0 -> SharedStatePatches.FLAG_OPS.contains(var0.name + var0.desc)).allMatch(var0 -> (var0.access & 32) != 0)
               && SharedStatePatches.calls(var1, "beforeFlagsWrite", "(Ljava/lang/Object;Ljava/util/Map;)V") == 5
               && SharedStatePatches.calls(var1, "foreignHasFlag", "(Ljava/lang/Object;Ljava/lang/Object;)I") == 1
               && SharedStatePatches.calls(var1, "foreignGetCustom", "(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;") == 1;
         } else if ("com/fs/starfarer/combat/entities/Ship".equals(this.owner)) {
            return var1.fields
                  .stream()
                  .anyMatch(var0 -> var0.name.equals("shipTarget") && var0.desc.equals("Lcom/fs/starfarer/combat/entities/Ship;") && (var0.access & 64) != 0)
               && SharedStatePatches.calls(var1, "beforeShipTargetWrite", "(Ljava/lang/Object;Ljava/lang/Object;)V") > 0
               && SharedStatePatches.calls(var1, "afterShipTargetRead", "(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;") > 0;
         } else if ("com/fs/profiler/Profiler".equals(this.owner)) {
            return SharedStatePatches.profileMethods(var1)
               .stream()
               .allMatch(var0 -> SharedStatePatches.hasCall(var0, "io/combatturbo/agent/ai/SharedStateRuntime", "parallelCall", "()Z"));
         } else if ("com/fs/starfarer/combat/entities/BaseEntity".equals(this.owner)) {
            return SharedStatePatches.hasCall(
               SharedStatePatches.method(var1, "getExactBounds", var2),
               "io/combatturbo/agent/ai/SharedStateRuntime",
               "boundsView",
               "(Ljava/lang/Object;)Ljava/lang/Object;"
            );
         } else if ("com/fs/starfarer/combat/ai/attack/AttackAIModule".equals(this.owner)) {
            return SharedStatePatches.calls(var1, "setAttackFlag", "(Z)V") == 2;
         } else {
            return this.helperGuard()
               ? SharedStatePatches.flagshipFallback(var1) != null
                  && SharedStatePatches.hasCall(
                     SharedStatePatches.flagshipFallback(var1),
                     "io/combatturbo/agent/ai/SharedStateRuntime",
                     "canonicalNonAiFlags",
                     "(Ljava/util/Map;Ljava/lang/String;Ljava/lang/Class;)Ljava/lang/Object;"
                  )
                  && SharedStatePatches.calls(var1, "canonicalNonAiFlags", "(Ljava/util/Map;Ljava/lang/String;Ljava/lang/Class;)Ljava/lang/Object;") == 1
                  && Arrays.stream(SharedStatePatches.flagshipFallback(var1).instructions.toArray())
                     .noneMatch(var0 -> var0 instanceof MethodInsnNode var1x && var1x.owner.equals("java/util/Map"))
                  && SharedStatePatches.calls(var1, "getAttackFlag", "()Z") == 1
                  && SharedStatePatches.calls(var1, "getFirst", "()F") == 2
                  && SharedStatePatches.calls(var1, "getSecond", "()F") == 1
                  && SharedStatePatches.calls(var1, "setFirst", "(F)V") == 4
                  && SharedStatePatches.calls(var1, "setSecond", "(F)V") == 2
               : var1.methods.stream().filter(SharedStatePatches::localModifier).allMatch(var0 -> (var0.access & 32) != 0)
                  && (SharedStatePatches.method(var1, "recompute", "()V").access & 32) != 0
                  && var1.fields.stream().anyMatch(var0 -> var0.name.equals("needsRecompute") && (var0.access & 64) != 0);
         }
      }
   }

   private record HulkAccess(Field cache, Class<?> ship, Method getObjects, Method getList, Method fighter, Method hulk, Method slot, Method targetable) {
   }
}
