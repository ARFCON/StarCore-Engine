package io.combatturbo.agent;

import io.combatturbo.shaded.org.objectweb.asm.tree.AnnotationNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.ClassNode;
import java.lang.instrument.ClassFileTransformer;
import java.security.ProtectionDomain;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

public final class PatchEngine implements ClassFileTransformer {
   private final List<CombatPatch> active;
   private final boolean testFixtures = Boolean.getBoolean("combatturbo.testFixtures");
   private final boolean strictCflhDottedNames;
   private static final String TAG = "Lio/combatturbo/agent/Ownership;";

   List<String> activeIds() {
      return this.active.stream().map(CombatPatch::id).toList();
   }

   PatchEngine(Config var1, List<CombatPatch> var2) {
      this(var1, var2, Boolean.getBoolean("combatturbo.test.strictCflh"));
   }

   PatchEngine(Config var1, List<CombatPatch> var2, boolean var3) {
      this.strictCflhDottedNames = var3;
      ArrayList var4 = new ArrayList();
      HashSet var5 = new HashSet();

      for (CombatPatch var7 : var2) {
         if (!var5.add(var7.id())) {
            throw new IllegalArgumentException("duplicate id " + var7.id());
         }

         boolean var8 = var1.enabled(var7);
         if (var8) {
            var4.add(var7);
         }

         TurboRuntime.report(
            var7.id(), var8 ? TurboRuntime.State.WAITING : TurboRuntime.State.DISABLED, var8 ? "awaiting candidate" : "disabled by configuration", "", 0L
         );
      }

      this.active = List.copyOf(var4);
   }

   private static AnnotationNode marker(ClassNode var0) {
      if (var0.invisibleAnnotations != null) {
         for (AnnotationNode var2 : var0.invisibleAnnotations) {
            if ("Lio/combatturbo/agent/Ownership;".equals(var2.desc)) {
               return var2;
            }
         }
      }

      return null;
   }

   private static boolean marked(ClassNode var0, String var1) {
      AnnotationNode var2 = marker(var0);
      return var2 != null && ((List)var2.values.get(1)).contains(var1);
   }

   private static void mark(ClassNode var0, String var1) {
      AnnotationNode var2 = marker(var0);
      if (var2 == null) {
         if (var0.invisibleAnnotations == null) {
            var0.invisibleAnnotations = new ArrayList<>();
         }

         var2 = new AnnotationNode("Lio/combatturbo/agent/Ownership;");
         var2.values = new ArrayList<>(List.of("value", new ArrayList()));
         var0.invisibleAnnotations.add(var2);
      }

      ((List)var2.values.get(1)).add(var1);
   }

   @Override
   public byte[] transform(ClassLoader var1, String var2, Class<?> var3, ProtectionDomain var4, byte[] var5) {
      if (var2 == null) {
         return null;
      } else if (var2.startsWith("com/fs/") || this.testFixtures && var2.startsWith("fixture/")) {
         VersionProfile var6 = VersionProfile.detect(var1);

         byte[] var32;
         try (VersionProfile.Scope var7 = var6.enter()) {
            byte[] var8 = var5;
            Boolean var9 = null;

            for (CombatPatch var11 : this.active) {
               long var12 = 0L;
               boolean var14 = false;
               boolean var15 = false;

               try {
                  if (var11.targetCandidateFilter(var2)) {
                     var14 = true;
                     if (var6 == VersionProfile.UNKNOWN && var2.startsWith("com/fs/") && VersionProfile.sensitive(var11.id())) {
                        TurboRuntime.report(var11.id(), TurboRuntime.State.SKIPPED_STRUCTURAL, "unknown or mixed core symbols", var2, 0L);
                     } else {
                        if (this.strictCflhDottedNames && var2.startsWith("com/fs/")) {
                           if (var9 == null) {
                              var9 = BytecodeChecks.hasDottedMemberName(var8);
                           }

                           if (var9) {
                              TurboRuntime.report(
                                 var11.id(),
                                 TurboRuntime.State.SKIPPED_STRUCTURAL,
                                 "JVM enforces strict ClassFileLoadHook name verification (Java "
                                    + Runtime.version().feature()
                                    + "); class has pre-existing dotted obfuscated member names",
                                 var2,
                                 0L
                              );
                              continue;
                           }
                        }

                        var12 = System.nanoTime();
                        ClassNode var16 = BytecodeChecks.read(var8);
                        if (!var2.equals(var16.name)) {
                           throw new IllegalArgumentException("candidate internal name mismatch");
                        }

                        if (var11 instanceof SystemBridgePatch && var1 != ClassLoader.getSystemClassLoader()) {
                           TurboRuntime.report(
                              var11.id(), TurboRuntime.State.SKIPPED_STRUCTURAL, "patch needs system-loader bridge visibility", var2, System.nanoTime() - var12
                           );
                        } else if (!var6.isRc10() || !var11.id().equals("render-sprite-batch") && !var11.id().equals("render-engine-flame-batch")) {
                           if (marked(var16, var11.id())) {
                              var11.onCommit(var1, var2);
                              var15 = true;
                              TurboRuntime.report(var11.id(), TurboRuntime.State.APPLIED, "ownership marker already present", var2, System.nanoTime() - var12);
                           } else {
                              MatchPlan var17 = var11.inspect(var16);
                              if (!var17.matched()) {
                                 TurboRuntime.report(var11.id(), TurboRuntime.State.SKIPPED_STRUCTURAL, var17.reason(), var2, System.nanoTime() - var12);
                              } else {
                                 var17 = var11.inspectDependencies(var1, var16, var17);
                                 if (!var17.matched()) {
                                    TurboRuntime.report(var11.id(), TurboRuntime.State.SKIPPED_STRUCTURAL, var17.reason(), var2, System.nanoTime() - var12);
                                 } else {
                                    ClassNode var18 = BytecodeChecks.read(var8);
                                    var11.apply(var18, var17);
                                    mark(var18, var11.id());
                                    Hierarchy var19 = new Hierarchy(var1, var18);
                                    NonLoadingClassWriter var20 = new NonLoadingClassWriter(var19);
                                    var18.accept(var20);
                                    byte[] var21 = var20.toByteArray();
                                    if (this.strictCflhDottedNames) {
                                       boolean var22 = BytecodeChecks.hasDottedMemberName(var21);
                                       if (!var22) {
                                          var22 = !BytecodeChecks.dottedNames(var21).isEmpty();
                                       }

                                       if (var22) {
                                          TurboRuntime.report(
                                             var11.id(),
                                             TurboRuntime.State.SKIPPED_STRUCTURAL,
                                             "post-transform dotted member name",
                                             var2,
                                             System.nanoTime() - var12
                                          );
                                          continue;
                                       }
                                    }

                                    ClassNode var34 = BytecodeChecks.verify(var8, var21, var19);
                                    if (!var11.postVerify(BytecodeChecks.read(var8), var34) || !marked(var34, var11.id())) {
                                       throw new IllegalStateException("patch postcondition");
                                    }

                                    var8 = var21;
                                    var11.onCommit(var1, var2);
                                    var15 = true;
                                    TurboRuntime.report(var11.id(), TurboRuntime.State.APPLIED, var17.reason(), var2, System.nanoTime() - var12);
                                 }
                              }
                           }
                        } else {
                           TurboRuntime.report(
                              var11.id(),
                              TurboRuntime.State.SKIPPED_STRUCTURAL,
                              "render opt-in has no certified RC10 contract",
                              var2,
                              System.nanoTime() - var12
                           );
                        }
                     }
                  }
               } catch (Throwable var29) {
                  TurboRuntime.report(
                     var11.id(),
                     TurboRuntime.State.FAILED_VERIFY,
                     var29.getClass().getSimpleName() + ": " + var29.getMessage(),
                     var2,
                     var12 == 0L ? 0L : System.nanoTime() - var12
                  );
               } finally {
                  if (var14 && !var15) {
                     safeReject(var11, var1, var2);
                  }
               }
            }

            var32 = var8 == var5 ? null : var8;
         }

         return var32;
      } else {
         return null;
      }
   }

   private static void safeReject(CombatPatch var0, ClassLoader var1, String var2) {
      try {
         var0.onReject(var1, var2);
      } catch (Throwable var4) {
      }
   }
}
