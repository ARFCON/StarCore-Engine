/*
 * Decompiled with CFR 0.152.
 */
package io.combatturbo.agent.campaign;

import java.net.URL;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.security.CodeSource;
import java.security.ProtectionDomain;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ModAttribution {
    static final ModTag VANILLA = new ModTag(0, "vanilla", "Core engine");
    static final ModTag UNKNOWN = new ModTag(1, "unknown", "Unknown source");
    static final ModTag SHARED = new ModTag(2, "shared", "Shared library");
    static final int LIMIT = 512;
    static final Map<Path, ModTag> paths = new ConcurrentHashMap<Path, ModTag>();
    static final ModTag[] tags = new ModTag[512];
    static int next = 3;
    static final ClassValue<ModTag> classes;
    static final Pattern TOK;

    public static ModTag of(Class<?> clazz) {
        return clazz == null ? UNKNOWN : classes.get(clazz);
    }

    static ModTag resolve(Path path) {
        try {
            Path path2;
            path = path.toRealPath(new LinkOption[0]);
            String string = path.getFileName().toString().toLowerCase(Locale.ROOT);
            Path path3 = path2 = Files.isDirectory(path, new LinkOption[0]) ? path : path.getParent();
            for (int i = 0; i <= 2 && path3 != null && path3.getParent() != null; ++i, path3 = path3.getParent()) {
                boolean bl;
                boolean bl2 = bl = path3.getParent().getFileName() != null && path3.getParent().getFileName().toString().equalsIgnoreCase("mods");
                if (!bl && (!Files.isDirectory(path, new LinkOption[0]) || !Files.isRegularFile(path3.resolve("mod_info.json"), LinkOption.NOFOLLOW_LINKS))) continue;
                Path path4 = path3.resolve("mod_info.json");
                if (!Files.isRegularFile(path4, LinkOption.NOFOLLOW_LINKS) || Files.size(path4) > 524288L) {
                    return UNKNOWN;
                }
                Map<String, String> map = ModAttribution.fields(Files.readString(path4));
                String string2 = map.get("id");
                String string3 = map.get("name");
                if (string2 == null || string3 == null || string2.isBlank() || string3.isBlank()) {
                    return UNKNOWN;
                }
                return ModAttribution.mod(string2, string3);
            }
            if (path2 != null && path2.getFileName() != null && path2.getFileName().toString().equalsIgnoreCase("starsector-core")) {
                return Set.of("starfarer.api.jar", "starfarer_obf.jar", "fs.common_obf.jar").contains(string) ? VANILLA : SHARED;
            }
        }
        catch (Exception exception) {
            // empty catch block
        }
        return UNKNOWN;
    }

    static Map<String, String> fields(String string) {
        HashMap<String, String> hashMap = new HashMap<String, String>();
        Matcher matcher = TOK.matcher(string);
        int n = 0;
        int n2 = 0;
        String string2 = "";
        while (matcher.find()) {
            String string3 = matcher.group();
            if (string3.startsWith("#") || string3.startsWith("//") || string3.startsWith("/*")) continue;
            if (string3.equals("{") || string3.equals("[")) {
                ++n;
                n2 = 0;
                continue;
            }
            if (string3.equals("}") || string3.equals("]")) {
                --n;
                n2 = 0;
                continue;
            }
            if (n != 1) continue;
            if (string3.equals(",")) {
                n2 = 0;
                continue;
            }
            if (string3.equals(":")) {
                n2 = n2 == 1 ? 2 : 3;
                continue;
            }
            if (string3.startsWith("\"") && n2 == 0) {
                string2 = string3.substring(1, string3.length() - 1);
                n2 = 1;
                continue;
            }
            if (n2 == 2 && string3.startsWith("\"") && (string2.equals("id") || string2.equals("name"))) {
                hashMap.put(string2, ModAttribution.unquote(string3));
            }
            n2 = 3;
        }
        return hashMap;
    }

    static String unquote(String string) {
        StringBuilder stringBuilder = new StringBuilder();
        for (int i = 1; i < string.length() - 1 && stringBuilder.length() < 120; ++i) {
            int n = string.charAt(i);
            if (n == 92) {
                if ((n = string.charAt(++i)) == 117) {
                    n = (char)Integer.parseInt(string.substring(i + 1, i + 5), 16);
                    i += 4;
                } else if ("nrtbf".indexOf(n) >= 0) {
                    n = 32;
                }
            }
            stringBuilder.append(Character.isISOControl((char)n) ? (char)' ' : (char)n);
        }
        return stringBuilder.toString();
    }

    static synchronized ModTag mod(String string, String string2) {
        int n;
        for (n = 3; n < next; ++n) {
            if (!ModAttribution.tags[n].id.equals(string)) continue;
            return tags[n];
        }
        if (next == 512) {
            return UNKNOWN;
        }
        n = next++;
        ModAttribution.tags[n] = new ModTag(n, string, string2);
        return ModAttribution.tags[n];
    }

    private ModAttribution() {
    }

    static {
        ModAttribution.tags[0] = VANILLA;
        ModAttribution.tags[1] = UNKNOWN;
        ModAttribution.tags[2] = SHARED;
        classes = new ClassValue<ModTag>(){

            /*
             * WARNING - Removed try catching itself - possible behaviour change.
             */
            @Override
            protected ModTag computeValue(Class<?> clazz) {
                try {
                    URL uRL;
                    ProtectionDomain protectionDomain = clazz.getProtectionDomain();
                    CodeSource codeSource = protectionDomain == null ? null : protectionDomain.getCodeSource();
                    URL uRL2 = uRL = codeSource == null ? null : codeSource.getLocation();
                    if (uRL == null || !"file".equalsIgnoreCase(uRL.getProtocol()) || !uRL.getHost().isEmpty()) {
                        return UNKNOWN;
                    }
                    Path path = Path.of(uRL.toURI()).toRealPath(new LinkOption[0]);
                    ModTag modTag = paths.get(path);
                    if (modTag != null) {
                        return modTag;
                    }
                    Map<Path, ModTag> map = paths;
                    synchronized (map) {
                        return paths.size() >= 4096 ? ModAttribution.resolve(path) : paths.computeIfAbsent(path, ModAttribution::resolve);
                    }
                }
                catch (Throwable throwable) {
                    return UNKNOWN;
                }
            }
        };
        TOK = Pattern.compile("\"(?:\\\\.|[^\"\\\\])*\"|//[^\\r\\n]*|#[^\\r\\n]*|/\\*.*?\\*/|[{}\\[\\]:,]|[^\\s]", 32);
    }

    public record ModTag(int number, String id, String name) {
    }
}

