package perf.galaxy.test;

import com.thoughtworks.xstream.io.HierarchicalStreamReader;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import perf.galaxy.save.FastUtf8XmlReader;

public final class FastXmlReaderTest {
    private FastXmlReaderTest() {
    }

    public static void register(TestRunner runner) {
        runner.run("save: FastUtf8XmlReader reads elements and attributes", FastXmlReaderTest::readSimple);
    }

    private static void readSimple() {
        String xml = "<root><child a=\"1\">v</child><empty/></root>";
        HierarchicalStreamReader reader = new FastUtf8XmlReader(
                new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
        check("root".equals(reader.getNodeName()), "root name");
        check(reader.hasMoreChildren(), "has child");
        reader.moveDown();
        check("child".equals(reader.getNodeName()), "child name");
        check("1".equals(reader.getAttribute("a")), "attribute");
        check("v".equals(reader.getValue()), "value");
        reader.moveUp();
        check(reader.hasMoreChildren(), "has second child");
        reader.moveDown();
        check("empty".equals(reader.getNodeName()), "empty name");
        reader.moveUp();
        reader.close();
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
