package perf.galaxy.compat;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Small strict JSON reader for galaxy-compat declarations. It intentionally rejects duplicate keys,
 * NaN/Infinity, trailing data, control characters and nesting deeper than 16. No external dependency
 * and no lenient literal/trailing-comma handling: malformed input never becomes a partial policy.
 */
public final class StrictJson {
    public static final int MAX_BYTES = 256 * 1024;
    public static final int MAX_DEPTH = 16;

    private StrictJson() {
    }

    public static Object parse(byte[] data) throws ParseException {
        if (data == null) throw new ParseException("null input");
        if (data.length > MAX_BYTES) throw new ParseException("declaration exceeds " + MAX_BYTES + " bytes");
        return new Parser(new String(data, StandardCharsets.UTF_8)).parseDocument();
    }

    public static Object parse(String text) throws ParseException {
        if (text == null) throw new ParseException("null input");
        if (text.length() > MAX_BYTES) throw new ParseException("declaration exceeds " + MAX_BYTES + " bytes");
        return new Parser(text).parseDocument();
    }

    public static final class ParseException extends Exception {
        private static final long serialVersionUID = 1L;

        public ParseException(String message) {
            super(message);
        }
    }

    private static final class Parser {
        private final String text;
        private int pos;
        private int line = 1;
        private int lineStart;

        Parser(String text) {
            this.text = text;
        }

        Object parseDocument() throws ParseException {
            skipWhitespace();
            Object value = parseValue(0);
            skipWhitespace();
            if (pos != text.length()) throw error("unexpected trailing content");
            return value;
        }

        private Object parseValue(int depth) throws ParseException {
            if (depth > MAX_DEPTH) throw error("nesting deeper than " + MAX_DEPTH);
            skipWhitespace();
            if (pos >= text.length()) throw error("unexpected end of input");
            char c = text.charAt(pos);
            switch (c) {
                case '{':
                    return parseObject(depth);
                case '[':
                    return parseArray(depth);
                case '"':
                    return parseString();
                case 't':
                    expectWord("true");
                    return Boolean.TRUE;
                case 'f':
                    expectWord("false");
                    return Boolean.FALSE;
                case 'n':
                    expectWord("null");
                    return null;
                default:
                    if (c == '-' || (c >= '0' && c <= '9')) return parseNumber();
                    throw error("unexpected character '" + printable(c) + "'");
            }
        }

        private Map<String, Object> parseObject(int depth) throws ParseException {
            Map<String, Object> map = new LinkedHashMap<String, Object>();
            pos++;
            skipWhitespace();
            if (peek('}')) {
                pos++;
                return map;
            }
            while (true) {
                skipWhitespace();
                if (!peek('"')) throw error("expected string key");
                String key = parseString();
                if (map.containsKey(key)) throw error("duplicate key '" + key + "'");
                skipWhitespace();
                expect(':');
                Object value = parseValue(depth + 1);
                map.put(key, value);
                skipWhitespace();
                if (peek(',')) {
                    pos++;
                    continue;
                }
                expect('}');
                return map;
            }
        }

        private List<Object> parseArray(int depth) throws ParseException {
            List<Object> list = new ArrayList<Object>();
            pos++;
            skipWhitespace();
            if (peek(']')) {
                pos++;
                return list;
            }
            while (true) {
                list.add(parseValue(depth + 1));
                skipWhitespace();
                if (peek(',')) {
                    pos++;
                    continue;
                }
                expect(']');
                return list;
            }
        }

        private String parseString() throws ParseException {
            expect('"');
            StringBuilder out = new StringBuilder();
            while (pos < text.length()) {
                char c = text.charAt(pos++);
                if (c == '"') return out.toString();
                if (c < 0x20) throw error("unescaped control character in string");
                if (c != '\\') {
                    out.append(c);
                    continue;
                }
                if (pos >= text.length()) throw error("unterminated escape");
                char esc = text.charAt(pos++);
                switch (esc) {
                    case '"': out.append('"'); break;
                    case '\\': out.append('\\'); break;
                    case '/': out.append('/'); break;
                    case 'b': out.append('\b'); break;
                    case 'f': out.append('\f'); break;
                    case 'n': out.append('\n'); break;
                    case 'r': out.append('\r'); break;
                    case 't': out.append('\t'); break;
                    case 'u':
                        if (pos + 4 > text.length()) throw error("short unicode escape");
                        int code = 0;
                        for (int i = 0; i < 4; i++) {
                            int digit = Character.digit(text.charAt(pos + i), 16);
                            if (digit < 0) throw error("invalid unicode escape");
                            code = (code << 4) | digit;
                        }
                        pos += 4;
                        out.append((char) code);
                        break;
                    default:
                        throw error("invalid escape '\\" + printable(esc) + "'");
                }
            }
            throw error("unterminated string");
        }

        private Object parseNumber() throws ParseException {
            int start = pos;
            if (peek('-')) pos++;
            if (pos >= text.length()) throw error("invalid number");
            if (peek('0')) {
                pos++;
            } else if (isDigit(text.charAt(pos))) {
                while (pos < text.length() && isDigit(text.charAt(pos))) pos++;
            } else {
                throw error("invalid number");
            }
            boolean integral = true;
            if (pos < text.length() && text.charAt(pos) == '.') {
                integral = false;
                pos++;
                if (pos >= text.length() || !isDigit(text.charAt(pos))) throw error("invalid fraction");
                while (pos < text.length() && isDigit(text.charAt(pos))) pos++;
            }
            if (pos < text.length() && (text.charAt(pos) == 'e' || text.charAt(pos) == 'E')) {
                integral = false;
                pos++;
                if (pos < text.length() && (text.charAt(pos) == '+' || text.charAt(pos) == '-')) pos++;
                if (pos >= text.length() || !isDigit(text.charAt(pos))) throw error("invalid exponent");
                while (pos < text.length() && isDigit(text.charAt(pos))) pos++;
            }
            String token = text.substring(start, pos);
            if (integral) {
                try {
                    return Long.valueOf(token);
                } catch (NumberFormatException overflow) {
                    throw error("integer out of range");
                }
            }
            double value = Double.parseDouble(token);
            if (Double.isNaN(value) || Double.isInfinite(value)) throw error("non-finite number");
            return Double.valueOf(value);
        }

        private void expectWord(String word) throws ParseException {
            if (!text.startsWith(word, pos)) throw error("unexpected token");
            pos += word.length();
            if (pos < text.length()) {
                char c = text.charAt(pos);
                if (Character.isLetterOrDigit(c) || c == '_' || c == '$') throw error("invalid literal");
            }
        }

        private void skipWhitespace() {
            while (pos < text.length()) {
                char c = text.charAt(pos);
                if (c == '\n') {
                    pos++;
                    line++;
                    lineStart = pos;
                } else if (c == ' ' || c == '\t' || c == '\r') {
                    pos++;
                } else {
                    return;
                }
            }
        }

        private boolean peek(char expected) {
            return pos < text.length() && text.charAt(pos) == expected;
        }

        private void expect(char expected) throws ParseException {
            if (!peek(expected)) throw error("expected '" + expected + "'");
            pos++;
        }

        private static boolean isDigit(char c) {
            return c >= '0' && c <= '9';
        }

        private static String printable(char c) {
            return c >= 0x20 && c < 0x7f ? String.valueOf(c) : "?";
        }

        private ParseException error(String message) {
            return new ParseException("line " + line + " column " + (pos - lineStart + 1) + ": " + message);
        }
    }
}
