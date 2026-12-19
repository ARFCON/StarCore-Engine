package perf.galaxy.test;

import com.thoughtworks.xstream.io.HierarchicalStreamReader;
import com.thoughtworks.xstream.io.StreamException;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Objects;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import javax.xml.parsers.DocumentBuilderFactory;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import perf.galaxy.agent.FastXmlWriterPatcher;
import perf.galaxy.save.FastUtf8XmlReader;
import perf.galaxy.save.FastUtf8XmlWriter;
import perf.galaxy.save.NodeIdAwareWriter;
import perf.galaxy.save.XmlUtf8NameCache;

public final class FastXmlWriterTest {
    private FastXmlWriterTest() {
    }

    public static void register(TestRunner runner) {
        runner.run("save: FastUtf8XmlWriter round-trips through FastUtf8XmlReader", FastXmlWriterTest::roundTrip);
        runner.run("save: FastUtf8XmlWriter output is well-formed XML", FastXmlWriterTest::wellFormed);
        runner.run("save: FastUtf8XmlWriter primitive attributes and leaves", FastXmlWriterTest::primitives);
        runner.run("save: FastUtf8XmlWriter node ids follow preorder", FastXmlWriterTest::nodeIds);
        runner.run("save: FastUtf8XmlWriter close keeps stream open", FastXmlWriterTest::closeSemantics);
        runner.run("save: FastUtf8XmlWriter propagates IO failure", FastXmlWriterTest::ioFailure);
        runner.run("save: FastXmlWriterPatcher replaces createWriter", FastXmlWriterTest::patcher);
    }

    private static void roundTrip() {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        FastUtf8XmlWriter writer = new FastUtf8XmlWriter(out);
        writer.startNode("root");
        writer.addAttribute("id", "r1");
        writer.addAttribute("empty", "");
        writer.startNode("child");
        writer.addAttribute("name", "a&b<c>\"d\"");
        writer.addAttribute("ws", "line1\nline2\r\ttab");
        writer.setValue("text & < > \r\n\t \u4e2d\u6587 \uD83D\uDE00");
        writer.endNode();
        writer.startNode("empty");
        writer.endNode();
        writer.startNode("weird_name");
        writer.addAttribute("attr_name", "v");
        writer.setValue("x");
        writer.endNode();
        writer.startNode("dup");
        writer.setValue("one");
        writer.endNode();
        writer.startNode("dup");
        writer.setValue("two");
        writer.endNode();
        writer.endNode();
        writer.close();
        String xml = new String(out.toByteArray(), StandardCharsets.UTF_8);
        check(xml.startsWith("<?xml version=\"1.0\" ?>"), "declaration prefix: " + xml.substring(0, Math.min(40, xml.length())));
        check(!xml.contains("\uFFFD"), "valid UTF-8 without replacement chars");
        check(xml.contains("<!--") == false, "no comments");
        HierarchicalStreamReader reader = new FastUtf8XmlReader(new ByteArrayInputStream(out.toByteArray()));
        check("root".equals(reader.getNodeName()), "root name");
        check("r1".equals(reader.getAttribute("id")), "root id");
        check("".equals(reader.getAttribute("empty")), "empty attribute");
        check(reader.hasMoreChildren(), "has first child");
        reader.moveDown();
        check("child".equals(reader.getNodeName()), "child name");
        check("a&b<c>\"d\"".equals(reader.getAttribute("name")), "escaped attribute round-trip");
        check("line1\nline2\r\ttab".equals(reader.getAttribute("ws")), "attribute whitespace round-trip");
        check("text & < > \r\n\t \u4e2d\u6587 \uD83D\uDE00".equals(reader.getValue()), "text round-trip");
        reader.moveUp();
        reader.moveDown();
        check("empty".equals(reader.getNodeName()), "empty element");
        reader.moveUp();
        reader.moveDown();
        check("weird_name".equals(reader.getNodeName()), "underscore name round-trip");
        check("v".equals(reader.getAttribute("attr_name")), "underscore attribute round-trip");
        check("x".equals(reader.getValue()), "weird value");
        reader.moveUp();
        reader.moveDown();
        check("dup".equals(reader.getNodeName()) && "one".equals(reader.getValue()), "first dup");
        reader.moveUp();
        reader.moveDown();
        check("dup".equals(reader.getNodeName()) && "two".equals(reader.getValue()), "second dup");
        reader.moveUp();
        check(!reader.hasMoreChildren(), "no extra children");
        reader.close();
    }

    private static void wellFormed() {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        FastUtf8XmlWriter writer = new FastUtf8XmlWriter(out);
        writer.startNode("save");
        writer.addAttribute("version", "1.0");
        writer.addAttribute("quote", "a\"b&<c>");
        writer.addAttribute("multi", "x\r\ny\tz");
        writer.startNode("text");
        writer.setValue("hello & <world> \"quoted\" \u4e2d\u6587 \uD83D\uDE00");
        writer.endNode();
        writer.startNode("empty");
        writer.endNode();
        writer.startNode("nested");
        writer.startNode("leaf");
        writer.setValue("v");
        writer.endNode();
        writer.endNode();
        writer.endNode();
        writer.close();
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(false);
            Document doc = factory.newDocumentBuilder().parse(new ByteArrayInputStream(out.toByteArray()));
            Element root = doc.getDocumentElement();
            check("save".equals(root.getTagName()), "document root");
            check("1.0".equals(root.getAttribute("version")), "dom version");
            check("a\"b&<c>".equals(root.getAttribute("quote")), "dom quote attr");
            check("x\r\ny\tz".equals(root.getAttribute("multi")), "dom whitespace attr");
            Element text = (Element) root.getElementsByTagName("text").item(0);
            check("hello & <world> \"quoted\" \u4e2d\u6587 \uD83D\uDE00".equals(text.getTextContent()), "dom text");
            Element empty = (Element) root.getElementsByTagName("empty").item(0);
            check(empty != null && "".equals(empty.getTextContent()), "dom empty");
            Element leaf = (Element) root.getElementsByTagName("leaf").item(0);
            check("v".equals(leaf.getTextContent()), "dom leaf");
        } catch (Exception failure) {
            throw new AssertionError("XML is not well formed: " + out, failure);
        }
    }

    private static void primitives() {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        FastUtf8XmlWriter writer = new FastUtf8XmlWriter(out);
        writer.startNode("root");
        writer.addEncodedIntAttribute(XmlUtf8NameCache.encodeAttrPrefix("i"), Integer.MIN_VALUE);
        writer.addEncodedLongAttribute(XmlUtf8NameCache.encodeAttrPrefix("l"), Long.MIN_VALUE);
        writer.addEncodedBooleanAttribute(XmlUtf8NameCache.encodeAttrPrefix("b"), true);
        writer.addEncodedFloatAttribute(XmlUtf8NameCache.encodeAttrPrefix("f"), 1.5f);
        writer.addEncodedDoubleAttribute(XmlUtf8NameCache.encodeAttrPrefix("d"), -2.25d);
        writer.addEncodedIdAttribute(XmlUtf8NameCache.encodeAttrPrefix("ref"), 35);
        writer.addEncodedIdAttribute(XmlUtf8NameCache.encodeAttrPrefix("ref2"), 36);
        writer.addEncodedIdAttribute(XmlUtf8NameCache.encodeAttrPrefix("ref3"), 0);
        writer.writeEncodedLeafInt(XmlUtf8NameCache.encode("li"), -7);
        writer.writeEncodedLeafLong(XmlUtf8NameCache.encode("ll"), 9223372036854775807L);
        writer.writeEncodedLeafBoolean(XmlUtf8NameCache.encode("lb"), false);
        writer.writeEncodedLeafFloat(XmlUtf8NameCache.encode("lf"), 2.5f);
        writer.writeEncodedLeafDouble(XmlUtf8NameCache.encode("ld"), 3.25d);
        writer.writeEncodedLeafString(XmlUtf8NameCache.encode("ls"), "s&s");
        writer.startEncodedNode(XmlUtf8NameCache.encode("hand"));
        writer.addAttribute("max", "1");
        writer.setValue("t");
        writer.endNode();
        writer.endNode();
        writer.close();
        HierarchicalStreamReader reader = new FastUtf8XmlReader(new ByteArrayInputStream(out.toByteArray()));
        check("-2147483648".equals(reader.getAttribute("i")), "min int attr");
        check("-9223372036854775808".equals(reader.getAttribute("l")), "min long attr");
        check("true".equals(reader.getAttribute("b")), "bool attr");
        check("1.5".equals(reader.getAttribute("f")), "float attr");
        check("-2.25".equals(reader.getAttribute("d")), "double attr");
        check("z".equals(reader.getAttribute("ref")), "id 35 = z");
        check("10".equals(reader.getAttribute("ref2")), "id 36 = 10");
        check("0".equals(reader.getAttribute("ref3")), "id 0 = 0");
        String[] names = { "li", "ll", "lb", "lf", "ld", "ls", "hand" };
        String[] values = { "-7", "9223372036854775807", "false", "2.5", "3.25", "s&s", "t" };
        for (int idx = 0; idx < names.length; idx++) {
            check(reader.hasMoreChildren(), "missing child " + names[idx]);
            reader.moveDown();
            check(names[idx].equals(reader.getNodeName()), "child name " + idx);
            check(values[idx].equals(reader.getValue()), "child value " + names[idx] + " got " + reader.getValue());
            reader.moveUp();
        }
        check(!reader.hasMoreChildren(), "no extra leaf children");
        reader.close();
    }

    private static void nodeIds() {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        FastUtf8XmlWriter writer = new FastUtf8XmlWriter(out);
        NodeIdAwareWriter ids = writer;
        check(ids.ssoptimizer$currentNodeId() == 0, "id outside nodes");
        writer.startNode("a");
        check(ids.ssoptimizer$currentNodeId() == 1, "root id 1");
        writer.startNode("b", String.class);
        check(ids.ssoptimizer$currentNodeId() == 2, "child id 2");
        writer.startNode("c");
        check(ids.ssoptimizer$currentNodeId() == 3, "grandchild id 3");
        writer.endNode();
        check(ids.ssoptimizer$currentNodeId() == 2, "back to 2");
        writer.startNode("d");
        check(ids.ssoptimizer$currentNodeId() == 4, "sibling id 4");
        writer.endNode();
        writer.endNode();
        check(ids.ssoptimizer$currentNodeId() == 1, "back to 1");
        writer.endNode();
        check(ids.ssoptimizer$currentNodeId() == 0, "closed root id 0");
        for (int i = 0; i < 40; i++) {
            writer.startNode("n" + i);
            check(ids.ssoptimizer$currentNodeId() == 5 + i, "deep id " + i);
        }
        for (int i = 0; i < 40; i++) {
            writer.endNode();
        }
        check(ids.ssoptimizer$currentNodeId() == 0, "deep stack unwound");
        writer.close();
        check(writer.underlyingWriter() == writer, "underlyingWriter returns self");
    }

    private static void closeSemantics() {
        TrackingOutputStream out = new TrackingOutputStream();
        FastUtf8XmlWriter writer = new FastUtf8XmlWriter(out);
        writer.startNode("root");
        writer.setValue("v");
        writer.endNode();
        writer.flush();
        check(out.size() > 0, "flush wrote bytes");
        check(!out.closed, "flush must not close stream");
        writer.close();
        check(!out.closed, "close must not close underlying stream");
        int sizeAfterClose = out.size();
        writer.close();
        writer.flush();
        check(out.size() == sizeAfterClose, "repeated close/flush no-op");
        ByteArrayOutputStream plain = new ByteArrayOutputStream();
        FastUtf8XmlWriter noDecl = new FastUtf8XmlWriter(plain, 4096, 8, false);
        noDecl.startNode("a");
        noDecl.endNode();
        noDecl.close();
        check("<a/>".equals(new String(plain.toByteArray(), StandardCharsets.UTF_8)), "no declaration and empty tag");
    }

    private static void ioFailure() {
        OutputStream failing = new OutputStream() {
            @Override
            public void write(int b) throws IOException {
                throw new IOException("boom");
            }
            @Override
            public void write(byte[] b, int off, int len) throws IOException {
                throw new IOException("boom");
            }
        };
        FastUtf8XmlWriter writer = new FastUtf8XmlWriter(failing);
        writer.startNode("a");
        writer.endNode();
        boolean threw = false;
        try {
            writer.close();
        } catch (StreamException expected) {
            threw = true;
        }
        check(threw, "close must surface IOException as StreamException");
        threw = false;
        try {
            writer.close();
        } catch (StreamException expected) {
            threw = true;
        }
        check(threw, "repeated close rethrows recorded failure");
    }

    private static void patcher() {
        byte[] original = readClass("starfarer_obf.jar", "com/fs/starfarer/campaign/save/CampaignGameManager$5");
        byte[] patched = FastXmlWriterPatcher.patch(original);
        check(patched != null && patched.length > 0, "patcher returned no class");
        ClassNode node = new ClassNode();
        new ClassReader(patched).accept(node, 0);
        MethodNode writerMethod = null;
        for (MethodNode method : node.methods) {
            if ("createWriter".equals(method.name)
                    && "(Ljava/io/OutputStream;)Lcom/thoughtworks/xstream/io/HierarchicalStreamWriter;".equals(method.desc)) {
                writerMethod = method;
            }
        }
        check(writerMethod != null, "createWriter missing");
        int inits = 0;
        boolean returnsWriter = false;
        for (AbstractInsnNode insn : writerMethod.instructions.toArray()) {
            if (insn instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) insn;
                if ("perf/galaxy/save/FastUtf8XmlWriter".equals(call.owner)
                        && "<init>".equals(call.name) && "(Ljava/io/OutputStream;)V".equals(call.desc)) {
                    inits++;
                }
            }
            if (insn.getOpcode() == org.objectweb.asm.Opcodes.ARETURN) {
                returnsWriter = true;
            }
        }
        check(inits == 1, "expected one FastUtf8XmlWriter init, got " + inits);
        check(returnsWriter, "missing ARETURN");
        byte[] other = readClass("starfarer_obf.jar", "com/fs/starfarer/campaign/CampaignEngine");
        check(FastXmlWriterPatcher.patch(other) == null, "patcher must ignore non-target class");
    }

    private static byte[] readClass(String jarName, String internalName) {
        String core = System.getProperty("starsector.core", "D:\\y\\E\\c\\Starsector\\starsector-core");
        Path jarPath = Paths.get(core, jarName);
        if (!Files.isRegularFile(jarPath)) {
            jarPath = Paths.get("D:\\y\\E\\c\\Starsector\\starsector-core", jarName);
        }
        try (ZipFile zip = new ZipFile(jarPath.toFile())) {
            ZipEntry entry = Objects.requireNonNull(zip.getEntry(internalName + ".class"), "missing class: " + internalName);
            try (InputStream input = zip.getInputStream(entry)) {
                return input.readAllBytes();
            }
        } catch (IOException failure) {
            throw new IllegalStateException(failure);
        }
    }

    private static final class TrackingOutputStream extends ByteArrayOutputStream {
        boolean closed;

        @Override
        public void close() throws IOException {
            closed = true;
            super.close();
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
