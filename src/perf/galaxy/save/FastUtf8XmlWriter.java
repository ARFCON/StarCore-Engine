package perf.galaxy.save;
/* Adapted from SSOptimizer (MIT, Copyright (c) 2026 KasumiNova); see LICENSE-SSOPTIMIZER-MIT.txt. */
import com.thoughtworks.xstream.io.ExtendedHierarchicalStreamWriter;
import com.thoughtworks.xstream.io.HierarchicalStreamWriter;
import com.thoughtworks.xstream.io.StreamException;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
/**
 * Directly encodes XML as UTF-8 byte chunks written synchronously to an OutputStream,
 * replacing XStream's Xerces/TXW2 writer stack. Ported from SSOptimizer sso-save
 * FastUtf8XmlWriter; the SPSC background writer thread, jctools queues, log4j and the
 * save-progress overlay hooks are removed, so writes are synchronous and ordered.
 * <p>
 * Follows StAX semantics: {@link #flush()} flushes buffered bytes and the underlying
 * stream, while {@link #close()} flushes and releases this writer without closing the
 * underlying OutputStream. Repeated close/flush after close are no-ops.
 * Node ids are assigned pre-order starting at 1 (see {@link NodeIdAwareWriter}).
 */
public final class FastUtf8XmlWriter implements ExtendedHierarchicalStreamWriter, NodeIdAwareWriter {
    private static final int DEFAULT_CHUNK_SIZE = 65_536;
    private static final int MIN_CHUNK_SIZE = 4096;
    private static final int INITIAL_STACK_DEPTH = 32;
    private static final byte[] XML_DECLARATION = "<?xml version=\"1.0\" ?>".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] ESC_AMP = "&amp;".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] ESC_LT = "&lt;".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] ESC_GT = "&gt;".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] ESC_QUOT = "&quot;".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] ESC_CR = "&#xd;".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] ESC_LF = "&#xa;".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] ESC_TAB = "&#x9;".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] TRUE_BYTES = "true".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] FALSE_BYTES = "false".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] MIN_INT_BYTES = "-2147483648".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] MIN_LONG_BYTES = "-9223372036854775808".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] ASCII_DIGITS = {
            '0', '1', '2', '3', '4', '5', '6', '7', '8', '9',
            'a', 'b', 'c', 'd', 'e', 'f', 'g', 'h', 'i', 'j',
            'k', 'l', 'm', 'n', 'o', 'p', 'q', 'r', 's', 't',
            'u', 'v', 'w', 'x', 'y', 'z'
    };
    private final OutputStream outputStream;
    private final int chunkSize;
    private byte[] buf;
    private int pos;
    private XmlUtf8NameCache.EncodedXmlName[] tagStack =
            new XmlUtf8NameCache.EncodedXmlName[INITIAL_STACK_DEPTH];
    private int[] nodeIdStack = new int[INITIAL_STACK_DEPTH];
    private int depth;
    private int nextNodeId;
    private boolean startTagOpen;
    private boolean closed;
    private Throwable failure;
    public FastUtf8XmlWriter(final OutputStream outputStream) {
        this(outputStream, DEFAULT_CHUNK_SIZE, 32, true);
    }
    /**
     * @param chunkSize flush granularity in bytes (clamped to at least 4096)
     * @param queueCapacity retained for API compatibility; unused in synchronous mode
     * @param writeXmlDeclaration whether to emit the XML declaration
     */
    public FastUtf8XmlWriter(final OutputStream outputStream, final int chunkSize,
                             final int queueCapacity, final boolean writeXmlDeclaration) {
        this.outputStream = outputStream;
        this.chunkSize = Math.max(MIN_CHUNK_SIZE, chunkSize);
        this.buf = new byte[this.chunkSize];
        if (writeXmlDeclaration) {
            writeRawBytes(XML_DECLARATION);
        }
    }
    @Override
    public void startNode(final String name) {
        startEncodedNode(XmlUtf8NameCache.encode(name));
    }
    @Override
    @SuppressWarnings("rawtypes")
    public void startNode(final String name, final Class clazz) {
        startEncodedNode(XmlUtf8NameCache.encode(name));
    }
    public void startEncodedNode(final XmlUtf8NameCache.EncodedXmlName encodedName) {
        if (startTagOpen) {
            writeByte((byte) '>');
        }
        if (depth == tagStack.length) {
            final int nextCapacity = tagStack.length * 2;
            tagStack = Arrays.copyOf(tagStack, nextCapacity);
            nodeIdStack = Arrays.copyOf(nodeIdStack, nextCapacity);
        }
        tagStack[depth] = encodedName;
        nodeIdStack[depth] = ++nextNodeId;
        depth++;
        final byte[] nameBytes = encodedName.nameBytes;
        ensureCapacity(1 + nameBytes.length);
        buf[pos++] = '<';
        System.arraycopy(nameBytes, 0, buf, pos, nameBytes.length);
        pos += nameBytes.length;
        startTagOpen = true;
    }
    @Override
    public void addAttribute(final String name, final String value) {
        addEncodedAttribute(XmlUtf8NameCache.encodeAttrPrefix(name), value);
    }
    public void addEncodedAttribute(final byte[] attrPrefixBytes, final String value) {
        writeRawBytes(attrPrefixBytes);
        if (value != null && !value.isEmpty()) {
            writeEscapedUtf8(value, true);
        }
        writeByte((byte) '"');
    }
    public void addEncodedIdAttribute(final byte[] attrPrefixBytes, final int referenceId) {
        if (referenceId < 0) {
            throw new IllegalArgumentException("Reference id must be non-negative: " + referenceId);
        }
        ensureCapacity(attrPrefixBytes.length + 8);
        System.arraycopy(attrPrefixBytes, 0, buf, pos, attrPrefixBytes.length);
        pos += attrPrefixBytes.length;
        pos += writeCompactAscii(referenceId, buf, pos);
        buf[pos++] = '"';
    }
    public void addEncodedIntAttribute(final byte[] attrPrefixBytes, final int value) {
        ensureCapacity(attrPrefixBytes.length + 12);
        System.arraycopy(attrPrefixBytes, 0, buf, pos, attrPrefixBytes.length);
        pos += attrPrefixBytes.length;
        writeIntAsciiUnchecked(value);
        buf[pos++] = '"';
    }
    public void addEncodedLongAttribute(final byte[] attrPrefixBytes, final long value) {
        ensureCapacity(attrPrefixBytes.length + 21);
        System.arraycopy(attrPrefixBytes, 0, buf, pos, attrPrefixBytes.length);
        pos += attrPrefixBytes.length;
        writeLongAsciiUnchecked(value);
        buf[pos++] = '"';
    }
    public void addEncodedBooleanAttribute(final byte[] attrPrefixBytes, final boolean value) {
        final byte[] lit = value ? TRUE_BYTES : FALSE_BYTES;
        ensureCapacity(attrPrefixBytes.length + lit.length + 1);
        System.arraycopy(attrPrefixBytes, 0, buf, pos, attrPrefixBytes.length);
        pos += attrPrefixBytes.length;
        System.arraycopy(lit, 0, buf, pos, lit.length);
        pos += lit.length;
        buf[pos++] = '"';
    }
    public void addEncodedFloatAttribute(final byte[] attrPrefixBytes, final float value) {
        writeRawBytes(attrPrefixBytes);
        writeSafeAsciiString(Float.toString(value));
        writeByte((byte) '"');
    }
    public void addEncodedDoubleAttribute(final byte[] attrPrefixBytes, final double value) {
        writeRawBytes(attrPrefixBytes);
        writeSafeAsciiString(Double.toString(value));
        writeByte((byte) '"');
    }
    public void writeEncodedLeafInt(final XmlUtf8NameCache.EncodedXmlName name, final int value) {
        closePendingStartTag();
        final byte[] open = name.openTagBytes;
        final byte[] close = name.closeTagBytes;
        ensureCapacity(open.length + 11 + close.length);
        System.arraycopy(open, 0, buf, pos, open.length);
        pos += open.length;
        writeIntAsciiUnchecked(value);
        System.arraycopy(close, 0, buf, pos, close.length);
        pos += close.length;
    }
    public void writeEncodedLeafLong(final XmlUtf8NameCache.EncodedXmlName name, final long value) {
        closePendingStartTag();
        final byte[] open = name.openTagBytes;
        final byte[] close = name.closeTagBytes;
        ensureCapacity(open.length + 20 + close.length);
        System.arraycopy(open, 0, buf, pos, open.length);
        pos += open.length;
        writeLongAsciiUnchecked(value);
        System.arraycopy(close, 0, buf, pos, close.length);
        pos += close.length;
    }
    public void writeEncodedLeafBoolean(final XmlUtf8NameCache.EncodedXmlName name, final boolean value) {
        closePendingStartTag();
        final byte[] open = name.openTagBytes;
        final byte[] lit = value ? TRUE_BYTES : FALSE_BYTES;
        final byte[] close = name.closeTagBytes;
        ensureCapacity(open.length + lit.length + close.length);
        System.arraycopy(open, 0, buf, pos, open.length);
        pos += open.length;
        System.arraycopy(lit, 0, buf, pos, lit.length);
        pos += lit.length;
        System.arraycopy(close, 0, buf, pos, close.length);
        pos += close.length;
    }
    public void writeEncodedLeafFloat(final XmlUtf8NameCache.EncodedXmlName name, final float value) {
        closePendingStartTag();
        writeRawBytes(name.openTagBytes);
        writeSafeAsciiString(Float.toString(value));
        writeRawBytes(name.closeTagBytes);
    }
    public void writeEncodedLeafDouble(final XmlUtf8NameCache.EncodedXmlName name, final double value) {
        closePendingStartTag();
        writeRawBytes(name.openTagBytes);
        writeSafeAsciiString(Double.toString(value));
        writeRawBytes(name.closeTagBytes);
    }
    public void writeEncodedLeafString(final XmlUtf8NameCache.EncodedXmlName name, final String value) {
        closePendingStartTag();
        writeRawBytes(name.openTagBytes);
        if (value != null && !value.isEmpty()) {
            writeEscapedUtf8(value, false);
        }
        writeRawBytes(name.closeTagBytes);
    }
    @Override
    public void setValue(final String text) {
        closePendingStartTag();
        if (text != null && !text.isEmpty()) {
            writeEscapedUtf8(text, false);
        }
    }
    @Override
    public void endNode() {
        depth--;
        final XmlUtf8NameCache.EncodedXmlName encodedName = tagStack[depth];
        tagStack[depth] = null;
        if (startTagOpen) {
            ensureCapacity(2);
            buf[pos++] = '/';
            buf[pos++] = '>';
            startTagOpen = false;
        } else {
            writeRawBytes(encodedName.closeTagBytes);
        }
    }
    @Override
    public int ssoptimizer$currentNodeId() {
        return depth == 0 ? 0 : nodeIdStack[depth - 1];
    }
    @Override
    public void flush() {
        if (closed) {
            checkFailure();
            return;
        }
        try {
            flushChunk();
            outputStream.flush();
        } catch (final IOException | RuntimeException e) {
            failure = e;
            throw streamFailure(e);
        }
    }
    @Override
    public void close() {
        if (closed) {
            checkFailure();
            return;
        }
        try {
            flushChunk();
            outputStream.flush();
            closed = true;
        } catch (final IOException | RuntimeException e) {
            failure = e;
            throw streamFailure(e);
        }
    }
    @Override
    public HierarchicalStreamWriter underlyingWriter() {
        return this;
    }
    private void closePendingStartTag() {
        if (startTagOpen) {
            writeByte((byte) '>');
            startTagOpen = false;
        }
    }
    private void writeByte(final byte b) {
        if (pos == buf.length) {
            flushChunk();
        }
        buf[pos++] = b;
    }
    private void writeRawBytes(final byte[] bytes) {
        int offset = 0;
        final int len = bytes.length;
        while (offset < len) {
            if (pos == buf.length) {
                flushChunk();
            }
            final int copy = Math.min(len - offset, buf.length - pos);
            System.arraycopy(bytes, offset, buf, pos, copy);
            pos += copy;
            offset += copy;
        }
    }
    private void writeSafeAsciiString(final String s) {
        ensureCapacity(s.length());
        for (int i = 0; i < s.length(); i++) {
            buf[pos++] = (byte) s.charAt(i);
        }
    }
    private void writeEscapedUtf8(final String text, final boolean attribute) {
        final int len = text.length();
        int i = 0;
        while (i < len) {
            final char c = text.charAt(i);
            if (c < 0x80) {
                if (isCleanAscii(c, attribute)) {
                    i = writeAsciiRun(text, i, len, attribute);
                } else {
                    writeAsciiSpecial(c, attribute);
                    i++;
                }
            } else {
                i = writeNonAscii(text, i, len);
            }
        }
    }
    private static boolean isCleanAscii(final char c, final boolean attribute) {
        return c >= 0x20 && c < 0x80 && c != '&' && c != '<' && c != '>' && (!attribute || c != '"');
    }
    private int writeAsciiRun(final String text, int i, final int len, final boolean attribute) {
        while (i < len) {
            if (pos == buf.length) {
                flushChunk();
            }
            int p = pos;
            final byte[] local = buf;
            while (i < len && p < local.length) {
                final char ch = text.charAt(i);
                if (!isCleanAscii(ch, attribute)) {
                    break;
                }
                local[p++] = (byte) ch;
                i++;
            }
            pos = p;
            if (i < len && !isCleanAscii(text.charAt(i), attribute)) {
                break;
            }
        }
        return i;
    }
    private void writeAsciiSpecial(final char c, final boolean attribute) {
        switch (c) {
            case '&' -> writeRawBytes(ESC_AMP);
            case '<' -> writeRawBytes(ESC_LT);
            case '>' -> writeRawBytes(ESC_GT);
            case '"' -> writeRawBytes(ESC_QUOT);
            case '\r' -> writeRawBytes(ESC_CR);
            case '\n' -> {
                if (attribute) writeRawBytes(ESC_LF);
                else writeByte((byte) '\n');
            }
            case '\t' -> {
                if (attribute) writeRawBytes(ESC_TAB);
                else writeByte((byte) '\t');
            }
            default -> writeByte((byte) c);
        }
    }
    private int writeNonAscii(final String text, final int index, final int len) {
        final char c = text.charAt(index);
        if (c < 0x800) {
            ensureCapacity(2);
            buf[pos++] = (byte) (0xC0 | (c >> 6));
            buf[pos++] = (byte) (0x80 | (c & 0x3F));
            return index + 1;
        }
        if (Character.isHighSurrogate(c) && index + 1 < len
                && Character.isLowSurrogate(text.charAt(index + 1))) {
            final int cp = Character.toCodePoint(c, text.charAt(index + 1));
            ensureCapacity(4);
            buf[pos++] = (byte) (0xF0 | (cp >> 18));
            buf[pos++] = (byte) (0x80 | ((cp >> 12) & 0x3F));
            buf[pos++] = (byte) (0x80 | ((cp >> 6) & 0x3F));
            buf[pos++] = (byte) (0x80 | (cp & 0x3F));
            return index + 2;
        }
        if (Character.isSurrogate(c)) {
            writeByte((byte) '?');
            return index + 1;
        }
        ensureCapacity(3);
        buf[pos++] = (byte) (0xE0 | (c >> 12));
        buf[pos++] = (byte) (0x80 | ((c >> 6) & 0x3F));
        buf[pos++] = (byte) (0x80 | (c & 0x3F));
        return index + 1;
    }
    private void writeIntAsciiUnchecked(final int value) {
        if (value == Integer.MIN_VALUE) {
            System.arraycopy(MIN_INT_BYTES, 0, buf, pos, MIN_INT_BYTES.length);
            pos += MIN_INT_BYTES.length;
            return;
        }
        int v = value;
        if (v < 0) {
            buf[pos++] = '-';
            v = -v;
        }
        if (v < 10) {
            buf[pos++] = (byte) ('0' + v);
            return;
        }
        final int start = pos;
        while (v != 0) {
            final int q = v / 10;
            buf[pos++] = (byte) ('0' + (v - q * 10));
            v = q;
        }
        reverseBytes(buf, start, pos - 1);
    }
    private void writeLongAsciiUnchecked(final long value) {
        if (value == Long.MIN_VALUE) {
            System.arraycopy(MIN_LONG_BYTES, 0, buf, pos, MIN_LONG_BYTES.length);
            pos += MIN_LONG_BYTES.length;
            return;
        }
        long v = value;
        if (v < 0L) {
            buf[pos++] = '-';
            v = -v;
        }
        if (v < 10L) {
            buf[pos++] = (byte) ('0' + (int) v);
            return;
        }
        final int start = pos;
        while (v != 0L) {
            final long q = v / 10L;
            buf[pos++] = (byte) ('0' + (int) (v - q * 10L));
            v = q;
        }
        reverseBytes(buf, start, pos - 1);
    }
    private static int writeCompactAscii(final int value, final byte[] dst, final int offset) {
        if (value < 36) {
            dst[offset] = ASCII_DIGITS[value];
            return 1;
        }
        int current = value;
        int len = 0;
        while (current != 0) {
            dst[offset + len++] = ASCII_DIGITS[current % 36];
            current /= 36;
        }
        for (int left = 0, right = len - 1; left < right; left++, right--) {
            final byte tmp = dst[offset + left];
            dst[offset + left] = dst[offset + right];
            dst[offset + right] = tmp;
        }
        return len;
    }
    private static void reverseBytes(final byte[] array, int left, int right) {
        while (left < right) {
            final byte tmp = array[left];
            array[left] = array[right];
            array[right] = tmp;
            left++;
            right--;
        }
    }
    private void ensureCapacity(final int needed) {
        if (needed > buf.length) {
            flushChunk();
            buf = new byte[needed];
        } else if (pos + needed > buf.length) {
            flushChunk();
        }
    }
    private void flushChunk() {
        checkFailure();
        if (pos == 0) {
            return;
        }
        try {
            outputStream.write(buf, 0, pos);
            pos = 0;
        } catch (final IOException | RuntimeException e) {
            failure = e;
            throw streamFailure(e);
        }
    }
    private void checkFailure() {
        final Throwable err = failure;
        if (err != null) {
            throw streamFailure(err);
        }
    }
    private static StreamException streamFailure(final Throwable cause) {
        if (cause instanceof StreamException) {
            return (StreamException) cause;
        }
        return new StreamException("UTF-8 XML 写出失败", cause);
    }
}
