package io.combatturbo.agent.ai;

import io.combatturbo.agent.CombatPatch;
import io.combatturbo.agent.MatchPlan;
import io.combatturbo.agent.VersionProfile;
import io.combatturbo.shaded.org.objectweb.asm.Opcodes;
import io.combatturbo.shaded.org.objectweb.asm.tree.AbstractInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.ClassNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.FieldInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.TypeInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.VarInsnNode;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class CollectionGuardPatch implements CombatPatch, Opcodes {
   static final String ENGINE = "com/fs/starfarer/combat/CombatEngine";
   static final String TIMEOUT = "com/fs/starfarer/api/util/TimeoutTrackerMap";
   static final String DYNAMIC = "com/fs/starfarer/util/DynamicStats";
   static final String CUSTOM_GET = "()Ljava/util/Map;";
   private static final String MAP = "Ljava/util/Map;";
   private static final String OBJ = "Ljava/lang/Object;";
   private static final String KEY = "Ljava/lang/String;";
   private static final Set<String> TIMEOUT_METHODS = Set.of(
      "add(Ljava/lang/Object;Ljava/lang/Object;F)V",
      "add(Ljava/lang/Object;Ljava/lang/Object;FF)V",
      "set(Ljava/lang/Object;Ljava/lang/Object;F)V",
      "getRemaining(Ljava/lang/Object;)F",
      "getItem(Ljava/lang/Object;)Ljava/lang/Object;",
      "remove(Ljava/lang/Object;)V",
      "clear()V",
      "getData(Ljava/lang/Object;Ljava/lang/Object;)Lcom/fs/starfarer/api/util/TimeoutTrackerMap$ItemData;",
      "advance(F)V",
      "contains(Ljava/lang/Object;)Z"
   );
   private static final Set<String> DYNAMIC_METHODS = Set.of(
      "getStat(Ljava/lang/String;)Lcom/fs/starfarer/api/combat/MutableStat;",
      "getMod(Ljava/lang/String;)Lcom/fs/starfarer/api/combat/StatBonus;",
      "getValue(Ljava/lang/String;)F",
      "getValue(Ljava/lang/String;F)F",
      "removeUmodified()V",
      "isEmpty()Z",
      "getStats()Ljava/util/Map;",
      "getMods()Ljava/util/Map;"
   );
   private final String name;
   private final String target;

   CollectionGuardPatch(String var1, String var2) {
      this.name = var1;
      this.target = var2;
   }

   @Override
   public String id() {
      return "wave4-ai-guard-" + this.name;
   }

   @Override
   public String description() {
      return "Wave 4 stock shared collections: " + this.name;
   }

   @Override
   public boolean defaultEnabled() {
      return false;
   }

   @Override
   public boolean targetCandidateFilter(String var1) {
      return this.target.equals(var1);
   }

   private Set<String> methods() {
      return "com/fs/starfarer/api/util/TimeoutTrackerMap".equals(this.target) ? TIMEOUT_METHODS : DYNAMIC_METHODS;
   }

   private boolean methodShape(ClassNode var1, boolean var2) {
      HashSet var3 = new HashSet<>(this.methods());

      for (MethodNode var5 : var1.methods) {
         if (!var5.name.startsWith("<") && (!var3.remove(var5.name + var5.desc) || (var5.access & 1288) != 0 || (var5.access & 32) != 0 != var2)) {
            return false;
         }
      }

      for (String var6 : "com/fs/starfarer/api/util/TimeoutTrackerMap".equals(this.target) ? Set.of("items") : Set.of("stats", "mods")) {
         if (var1.fields.stream().filter(var1x -> var1x.name.equals(var6) && var1x.desc.equals("Ljava/util/Map;") && (var1x.access & 8) == 0).count() != 1L) {
            return false;
         }
      }

      return var3.isEmpty();
   }

   private static AbstractInsnNode skip(AbstractInsnNode var0, boolean var1) {
      if (var0 != null) {
         do {
            var0 = var1 ? var0.getPrevious() : var0.getNext();
         } while (var0 != null && var0.getOpcode() < 0);
      }

      return var0;
   }

   private static boolean call(AbstractInsnNode var0, String var1, String var2, String var3) {
      return var0 instanceof MethodInsnNode var4 && var4.owner.equals(var1) && var4.name.equals(var2) && var4.desc.equals(var3);
   }

   private static List<FieldInsnNode> engineStores(ClassNode var0, boolean var1) {
      String var2 = null;

      for (MethodNode var4 : var0.methods) {
         if (var4.name.equals("getCustomData") && var4.desc.equals("()Ljava/util/Map;")) {
            AbstractInsnNode var5 = var4.instructions.getFirst();

            while (var5 != null && var5.getOpcode() < 0) {
               var5 = var5.getNext();
            }

            if (!(var5 instanceof VarInsnNode var6)
               || var6.getOpcode() != 25
               || var6.var != 0
               || !(skip(var5, false) instanceof FieldInsnNode var7)
               || var7.getOpcode() != 180
               || !var7.owner.equals("com/fs/starfarer/combat/CombatEngine")
               || !var7.desc.equals("Ljava/util/Map;")
               || skip(var7, false) == null
               || skip(var7, false).getOpcode() != 176
               || skip(skip(var7, false), false) != null) {
               return List.of();
            }

            var2 = var7.name;
         }
      }

      if (var2 == null) {
         return List.of();
      } else {
         ArrayList<FieldInsnNode> var16 = new ArrayList<>();

         for (MethodNode var18 : var0.methods) {
            for (AbstractInsnNode var20 : var18.instructions) {
               if (var20 instanceof FieldInsnNode var21
                  && var21.getOpcode() == 181
                  && var21.owner.equals("com/fs/starfarer/combat/CombatEngine")
                  && var21.name.equals(var2)
                  && var21.desc.equals("Ljava/util/Map;")) {
                  AbstractInsnNode var9 = skip(var21, true);
                  if (var1) {
                     if (!call(var9, "java/util/Collections", "synchronizedMap", "(Ljava/util/Map;)Ljava/util/Map;")) {
                        return List.of();
                     }

                     var9 = skip(var9, true);
                  }

                  AbstractInsnNode var10 = skip(var9, true);
                  AbstractInsnNode var11 = skip(var10, true);
                  AbstractInsnNode var12 = skip(var11, true);
                  boolean var13 = var18.name.equals("<init>")
                     && var18.desc.equals("()V")
                     && var12 instanceof VarInsnNode var14
                     && var14.getOpcode() == 25
                     && var14.var == 0;
                  boolean var22 = var18.name.equals("destroyInstance")
                     && var18.desc.equals("()V")
                     && (var18.access & 8) != 0
                     && var12 instanceof FieldInsnNode var15
                     && var15.getOpcode() == 178
                     && var15.owner.equals("com/fs/starfarer/combat/CombatEngine")
                     && var15.desc.equals("Lcom/fs/starfarer/combat/CombatEngine;");
                  if (!var13 && !var22
                     || !call(var9, "java/util/HashMap", "<init>", "()V")
                     || var10 == null
                     || var10.getOpcode() != 89
                     || !(var11 instanceof TypeInsnNode var23)
                     || var23.getOpcode() != 187
                     || !var23.desc.equals("java/util/HashMap")) {
                     return List.of();
                  }

                  var16.add(var21);
               }
            }
         }

         return var16.size() == 2 ? var16 : List.of();
      }
   }

   @Override
   public MatchPlan inspect(ClassNode var1) {
      return !this.target.equals(var1.name)
            || VersionProfile.current() == VersionProfile.UNKNOWN
            || ("com/fs/starfarer/combat/CombatEngine".equals(this.target) ? engineStores(var1, false).isEmpty() : !this.methodShape(var1, false))
         ? MatchPlan.miss(this.id() + ": collection contract changed")
         : MatchPlan.hit(this.name, this.target);
   }

   @Override
   public void apply(ClassNode var1, MatchPlan var2) {
      if ("com/fs/starfarer/combat/CombatEngine".equals(this.target)) {
         for (FieldInsnNode var4 : engineStores(var1, false)) {
            for (MethodNode var6 : var1.methods) {
               if (var6.instructions.contains(var4)) {
                  var6.instructions
                     .insertBefore(var4, new MethodInsnNode(184, "java/util/Collections", "synchronizedMap", "(Ljava/util/Map;)Ljava/util/Map;", false));
                  break;
               }
            }
         }
      } else {
         for (MethodNode var8 : var1.methods) {
            if (this.methods().contains(var8.name + var8.desc)) {
               var8.access |= 32;
            }
         }
      }
   }

   @Override
   public boolean postVerify(ClassNode var1) {
      return this.target.equals(var1.name)
         && ("com/fs/starfarer/combat/CombatEngine".equals(this.target) ? engineStores(var1, true).size() == 2 : this.methodShape(var1, true));
   }
}
