package com.blocks.game;

import java.util.*;

/**
 * Just enough JSON for save files, so saving works the same in unit tests as on a phone. Objects
 * are Maps, arrays are Lists, whole numbers are Longs and other numbers are Doubles.
 */
final class Json {

    private final String s;
    private int i;

    private Json(String s) {
        this.s = s;
    }

    static String write(Object o) {
        StringBuilder out = new StringBuilder();
        write(out, o);
        return out.toString();
    }

    private static void write(StringBuilder out, Object o) {
        if (o instanceof Map) {
            out.append('{');
            boolean first = true;
            for (Map.Entry<?, ?> e : ((Map<?, ?>) o).entrySet()) {
                if (!first) out.append(',');
                first = false;
                write(out, e.getKey().toString());
                out.append(':');
                write(out, e.getValue());
            }
            out.append('}');
        } else if (o instanceof List) {
            out.append('[');
            boolean first = true;
            for (Object x : (List<?>) o) {
                if (!first) out.append(',');
                first = false;
                write(out, x);
            }
            out.append(']');
        } else if (o instanceof String) {
            out.append('"');
            for (char c : ((String) o).toCharArray()) {
                if (c == '"' || c == '\\') out.append('\\').append(c);
                else if (c < 0x20) out.append(String.format(Locale.ROOT, "\\u%04x", (int) c));
                else out.append(c);
            }
            out.append('"');
        } else out.append(o);
    }

    /** Throws IllegalArgumentException if the text isn't valid JSON. */
    static Object parse(String text) {
        Json j = new Json(text);
        try {
            Object v = j.value();
            j.space();
            if (j.i != text.length()) throw new IllegalArgumentException("trailing text");
            return v;
        } catch (IndexOutOfBoundsException e) {
            throw new IllegalArgumentException("cut short");
        }
    }

    private void space() {
        while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++;
    }

    private Object value() {
        space();
        char c = s.charAt(i);
        if (c == '{') {
            i++;
            Map<String, Object> m = new LinkedHashMap<String, Object>();
            space();
            if (s.charAt(i) == '}') {
                i++;
                return m;
            }
            while (true) {
                space();
                expect('"');
                String k = string();
                space();
                expect(':');
                m.put(k, value());
                space();
                if (s.charAt(i) == '}') {
                    i++;
                    return m;
                }
                expect(',');
            }
        }
        if (c == '[') {
            i++;
            List<Object> l = new ArrayList<Object>();
            space();
            if (s.charAt(i) == ']') {
                i++;
                return l;
            }
            while (true) {
                l.add(value());
                space();
                if (s.charAt(i) == ']') {
                    i++;
                    return l;
                }
                expect(',');
            }
        }
        if (c == '"') {
            i++;
            return string();
        }
        if (s.startsWith("true", i)) {
            i += 4;
            return Boolean.TRUE;
        }
        if (s.startsWith("false", i)) {
            i += 5;
            return Boolean.FALSE;
        }
        if (s.startsWith("null", i)) {
            i += 4;
            return null;
        }
        int start = i;
        while (i < s.length() && "+-.eE0123456789".indexOf(s.charAt(i)) >= 0) i++;
        String n = s.substring(start, i);
        if (n.indexOf('.') < 0 && n.indexOf('e') < 0 && n.indexOf('E') < 0) return Long.valueOf(n);
        return Double.valueOf(n);
    }

    private void expect(char c) {
        if (s.charAt(i++) != c) throw new IllegalArgumentException("expected " + c);
    }

    private String string() {
        StringBuilder out = new StringBuilder();
        while (true) {
            char c = s.charAt(i++);
            if (c == '"') return out.toString();
            if (c != '\\') {
                out.append(c);
                continue;
            }
            char e = s.charAt(i++);
            if (e == 'u') {
                out.append((char) Integer.parseInt(s.substring(i, i + 4), 16));
                i += 4;
            } else if (e == 'n') out.append('\n');
            else if (e == 't') out.append('\t');
            else if (e == 'r') out.append('\r');
            else if (e == 'b') out.append('\b');
            else if (e == 'f') out.append('\f');
            else out.append(e);
        }
    }
}
