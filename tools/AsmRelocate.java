import java.io.InputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Enumeration;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.Remapper;

public final class AsmRelocate {
    private static final String SRC = "org/objectweb/asm/";
    private static final String DST = "io/combatturbo/shaded/org/objectweb/asm/";

    private AsmRelocate() {
    }

    public static void main(String[] args) throws Exception {
        Path output = Paths.get(args[0]);
        for (int index = 1; index < args.length; index++) {
            relocateJar(Paths.get(args[index]), output);
        }
    }

    private static void relocateJar(Path input, Path output) throws IOException {
        try (JarFile jar = new JarFile(input.toFile())) {
            Enumeration<JarEntry> entries = jar.entries();
            while (entries.hasMoreElements()) {
                JarEntry entry = entries.nextElement();
                String name = entry.getName();
                if (!name.endsWith(".class") || name.endsWith("module-info.class")) {
                    continue;
                }
                try (InputStream stream = jar.getInputStream(entry)) {
                    relocateClass(name, stream, output);
                }
            }
        }
    }

    private static void relocateClass(String name, InputStream stream, Path output) throws IOException {
        ClassReader reader = new ClassReader(stream);
        ClassWriter writer = new ClassWriter(0);
        ClassRemapper remapper = new ClassRemapper(writer, new PrefixRemapper());
        reader.accept(remapper, 0);
        Path target = output.resolve("io/combatturbo/shaded").resolve(name);
        Files.createDirectories(target.getParent());
        Files.write(target, writer.toByteArray());
    }

    private static final class PrefixRemapper extends Remapper {
        @Override
        public String map(String internalName) {
            if (internalName.startsWith(SRC)) {
                return DST + internalName.substring(SRC.length());
            }
            return internalName;
        }
    }
}
