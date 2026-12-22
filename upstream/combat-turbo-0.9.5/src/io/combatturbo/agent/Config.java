package io.combatturbo.agent;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PushbackReader;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

class Config {
   static final String TESSELATOR_BOUNDS = "tesselator-bounds-cache";
   static final String DAMAGE_COLOR = "damage-color-cache";
   static final String ENTITIES_NO_BOXING = "entities-a-no-boxing";
   static final String TASK_READONLY = "task-manager-readonly-view";
   private static final Set<String> CAMPAIGN = Set.of("mod-profiler", "campaign-reach-economy-cache", "campaign-market-fastpath", "campaign-fleet-broadphase");
   static final Set<String> WAVE5_RENDER = Set.of("render-sprite-batch", "render-engine-flame-batch");
   static final Set<String> WAVE5_CAMPAIGN = Set.of("campaign-entity-scripts-empty-guard", "campaign-pattern-cache", "campaign-memory-empty-guard");
   static final Set<String> RETIRED_EXPERIMENTAL = Set.of(
      "render-sprite-batch", "render-engine-flame-batch", "campaign-pattern-cache", "campaign-reach-economy-cache", "campaign-fleet-broadphase"
   );
   private static final Set<String> RETIRED_EXPERIMENTAL_WARNED = ConcurrentHashMap.newKeySet();
   private final Properties p = new Properties();

   Config(Properties var1) {
      this.p.putAll(var1);
   }

   static void warn(String var0) {
      TurboRuntime.log(Level.WARNING, var0);
   }

   static Config load(Path var0) {
      Properties var1 = new Properties();
      readFileInto(var1, var0, true);
      return new Config(var1);
   }

   static Config load(Path var0, Path var1) {
      Properties var2 = new Properties();
      readFileInto(var2, var0, true);
      System.clearProperty("io.combatturbo.userConfigLoaded");
      System.clearProperty("io.combatturbo.userConfigPath");
      if (var1 != null) {
         Path var3 = var1.toAbsolutePath().normalize();
         System.setProperty("io.combatturbo.userConfigPath", var3.toString());
         if (Files.isRegularFile(var3)) {
            boolean var4 = readFileInto(var2, var3, false);
            System.setProperty("io.combatturbo.userConfigLoaded", Boolean.toString(var4));
         } else {
            System.setProperty("io.combatturbo.userConfigLoaded", "false");
         }
      } else {
         System.setProperty("io.combatturbo.userConfigLoaded", "false");
      }

      return new Config(var2);
   }

   static Path resolveUserOverridePath(Path var0) {
      if (Boolean.getBoolean("combatturbo.ignoreUserConfig")) {
         return null;
      } else {
         String var1 = System.getProperty("combatturbo.userConfig");
         if (var1 != null) {
            return var1.isBlank() ? null : Path.of(var1).toAbsolutePath().normalize();
         } else {
            String var2 = System.getProperty("com.fs.starfarer.settings.paths.saves");
            if (var2 != null && !var2.isBlank()) {
               Path var8 = Path.of(var2).toAbsolutePath().normalize().resolve("common");
               Path var9 = var8.resolve("combat_turbo_user.properties.data");
               Path var10 = var8.resolve("combat_turbo_user.properties");
               return !Files.isRegularFile(var9) && Files.isRegularFile(var10) ? var10 : var9;
            } else {
               if (var0 != null) {
                  Path var3 = var0.getParent();
                  if (var3 != null && var3.getFileName() != null && "mods".equalsIgnoreCase(var3.getFileName().toString())) {
                     Path var4 = var3.getParent();
                     if (var4 != null) {
                        Path var5 = var4.resolve("saves/common");
                        Path var6 = var5.resolve("combat_turbo_user.properties.data");
                        Path var7 = var5.resolve("combat_turbo_user.properties");
                        if (Files.isRegularFile(var6)) {
                           return var6;
                        }

                        if (Files.isRegularFile(var7)) {
                           return var7;
                        }

                        if (Files.isDirectory(var4.resolve("saves"))) {
                           return var6;
                        }
                     }
                  }
               }

               return null;
            }
         }
      }
   }

   private static boolean readFileInto(Properties var0, Path var1, boolean var2) {
      try {
         boolean var17;
         try (PushbackReader var3 = new PushbackReader(Files.newBufferedReader(var1), 1)) {
            int var16 = var3.read();
            if (var16 != -1 && var16 != 65279) {
               var3.unread(var16);
            }

            BufferedReader var5 = new BufferedReader(var3);

            try {
               StringBuilder var7 = new StringBuilder();
               int var8 = 0;

               String var6;
               while ((var6 = var5.readLine()) != null) {
                  var8++;
                  boolean var9 = var7.length() == 0 && (var6.stripLeading().startsWith("#") || var6.stripLeading().startsWith("!"));
                  var7.append(var6).append('\n');
                  int var10 = var6.length();

                  while (var10 > 0 && var6.charAt(var10 - 1) == '\\') {
                     var10--;
                  }

                  if (var9 || (var6.length() - var10 & 1) == 0) {
                     loadLine(var0, var7, var1, var8);
                     var7.setLength(0);
                  }
               }

               if (var7.length() != 0) {
                  loadLine(var0, var7, var1, var8);
               }
            } catch (Throwable var13) {
               try {
                  var5.close();
               } catch (Throwable var12) {
                  var13.addSuppressed(var12);
               }

               throw var13;
            }

            var5.close();
            if (var2) {
               System.clearProperty("io.combatturbo.configWarning");
            }

            var17 = true;
         }

         return var17;
      } catch (SecurityException | IOException var15) {
         if (var2) {
            var0.clear();
            String var4 = "Cannot read " + var1 + ": " + var15 + "; using built-in defaults";
            System.setProperty("io.combatturbo.configWarning", var4);
            warn(var4);
         } else {
            warn("Cannot read user override " + var1 + ": " + var15 + "; retaining base config");
         }

         return false;
      }
   }

   static void loadLine(Properties var0, StringBuilder var1, Path var2, int var3) throws IOException {
      try {
         var0.load(new StringReader(var1.toString()));
      } catch (IllegalArgumentException var5) {
         warn(var2 + ":" + var3 + ": skipping malformed property: " + var5.getMessage());
      }
   }

   private static Boolean parse(String var0, String var1) {
      String var2 = var1.trim();
      if (var2.equalsIgnoreCase("true")) {
         return true;
      } else if (var2.equalsIgnoreCase("false")) {
         return false;
      } else {
         warn("Invalid boolean " + var0 + "=" + var1 + "; using default");
         return null;
      }
   }

   boolean bool(String var1, boolean var2) {
      String var3 = this.p.getProperty(var1);
      if (var3 == null) {
         return var2;
      } else {
         Boolean var4 = parse(var1, var3);
         return var4 != null ? var4 : var2;
      }
   }

   String get(String var1, String var2) {
      return this.p.getProperty(var1, var2).trim();
   }

   private boolean patchEnabled(CombatPatch var1) {
      return this.requested(var1.id(), var1.defaultEnabled());
   }

   private boolean requested(String var1, boolean var2) {
      boolean var3 = this.requestedCore(var1, var2);
      if (RETIRED_EXPERIMENTAL.contains(var1) && !Boolean.getBoolean("combatturbo.dev.allowRetiredExperimental")) {
         if (var3 && RETIRED_EXPERIMENTAL_WARNED.add(var1)) {
            warn(
               "Patch "
                  + var1
                  + " is retired in v0.9.5 and ignored unless -Dcombatturbo.dev.allowRetiredExperimental=true is set; remove obsolete patch."
                  + var1
                  + " settings."
            );
         }

         return false;
      } else {
         return var3;
      }
   }

   private boolean requestedCore(String var1, boolean var2) {
      String var3 = "patch." + var1;
      String var4 = System.getProperty("combatturbo." + var3);
      if (var4 == null) {
         var4 = System.getProperty("combatturbo." + var3 + ".enabled");
      }

      if (var4 != null) {
         Boolean var5 = parse("combatturbo." + var3, var4);
         if (var5 != null) {
            return var5;
         }
      }

      boolean var10 = var1.startsWith("wave4-ai-guard-");
      boolean var6 = var10 || var1.equals("wave4-ai-parallel-loop");
      if (var10 && this.requested("wave4-ai-parallel-loop", false)) {
         return true;
      } else {
         String var7 = var6
            ? "wave4-ai"
            : (
               var1.startsWith("fighter-ai-")
                  ? "fighter-ai"
                  : (
                     WAVE5_RENDER.contains(var1)
                        ? "wave5-render"
                        : (WAVE5_CAMPAIGN.contains(var1) ? "wave5-campaign" : (CAMPAIGN.contains(var1) ? "wave4-campaign" : null))
                  )
            );
         if (var7 != null) {
            Boolean var8 = groupOverride(var7);
            if (var8 != null) {
               return var8;
            }

            if (var7.equals("wave5-campaign")) {
               Boolean var9 = groupOverride("wave4-campaign");
               if (var9 != null) {
                  return var9;
               }
            }
         }

         return this.p.containsKey(var3 + ".enabled") ? this.bool(var3 + ".enabled", var2) : this.bool(var3, var2);
      }
   }

   private static Boolean groupOverride(String var0) {
      String var1 = "combatturbo.patch." + var0;
      String var2 = System.getProperty(var1);
      return var2 == null ? null : parse(var1, var2);
   }

   boolean enabled(CombatPatch var1) {
      return this.bool("enabled", true)
         && this.bool("verify.bytecode", true)
         && this.patchEnabled(var1)
         && (!(var1 instanceof MethodTimingProbe) || this.bool("telemetry.enabled", false));
   }
}
