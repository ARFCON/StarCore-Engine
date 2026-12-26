package perf.galaxy.assets;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** Immutable compiled script class bytes (opaque; cached verbatim). */
public final class CompiledScript {
    public static final class ClassFile {
        private final String name;
        private final byte[] bytes;

        public ClassFile(String name, byte[] bytes) {
            if (name == null || name.trim().isEmpty() || name.length() > 4096) {
                throw new IllegalArgumentException("class name");
            }
            Objects.requireNonNull(bytes, "bytes");
            this.name = name;
            this.bytes = bytes.clone();
        }

        public String name() { return name; }
        public byte[] bytes() { return bytes.clone(); }
        public int size() { return bytes.length; }
    }

    private final List<ClassFile> classes;

    public CompiledScript(List<ClassFile> classes) {
        if (classes == null || classes.isEmpty()) {
            throw new IllegalArgumentException("compiled script must contain at least one class");
        }
        List<ClassFile> copy = new ArrayList<>();
        Set<String> names = new HashSet<>();
        for (ClassFile file : classes) {
            if (file == null || !names.add(file.name())) {
                throw new IllegalArgumentException("duplicate/null class file");
            }
            copy.add(file);
        }
        this.classes = Collections.unmodifiableList(copy);
    }

    public List<ClassFile> classes() { return classes; }

    public ClassFile find(String name) {
        for (ClassFile file : classes) {
            if (file.name().equals(name)) {
                return file;
            }
        }
        return null;
    }
}
