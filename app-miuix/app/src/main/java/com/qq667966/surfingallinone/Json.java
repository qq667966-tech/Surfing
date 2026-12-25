package com.qq667966.surfingallinone;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Minimal JSON parser/writer, no Android dependency (JVM-testable).
 *  Values: Obj, Arr, String, Double, Boolean, null. Key order preserved. */
public final class Json {
    private Json() {}

    public static final class Obj extends LinkedHashMap<String, Object> {
        public Obj put2(String k, Object v) { put(k, v); return this; }
        public String s(String k, String def) {
            Object v = get(k);
            return v == null ? def : (v instanceof String ? (String) v : String.valueOf(v));
        }
        public String s(String k) { return s(k, ""); }
        public boolean b(String k, boolean def) {
            Object v = get(k);
            if (v instanceof Boolean) return (Boolean) v;
            if (v instanceof String) return "true".equals(v);
            return def;
        }
        public double d(String k, double def) {
            Object v = get(k);
            if (v instanceof Number) return ((Number) v).doubleValue();
            try { return v == null ? def : Double.parseDouble(String.valueOf(v)); }
            catch (Exception e) { return def; }
        }
        public int i(String k, int def) { return (int) d(k, def); }
        public Obj o(String k) { Object v = get(k); return v instanceof Obj ? (Obj) v : null; }
        public Arr a(String k) { Object v = get(k); return v instanceof Arr ? (Arr) v : null; }
        public Obj deepCopy() { return (Obj) copy(this); }
    }

    public static final class Arr extends ArrayList<Object> {
        public Arr add2(Object v) { add(v); return this; }
        public List<Obj> objs() {
            List<Obj> out = new ArrayList<>();
            for (Object v : this) if (v instanceof Obj) out.add((Obj) v);
            return out;
        }
        public List<String> strs() {
            List<String> out = new ArrayList<>();
            for (Object v : this) if (v != null) out.add(String.valueOf(v));
            return out;
        }
    }

    public static Object copy(Object v) {
        if (v instanceof Obj) {
            Obj o = new Obj();
            for (Map.Entry<String, Object> e : ((Obj) v).entrySet()) o.put(e.getKey(), copy(e.getValue()));
            return o;
        }
        if (v instanceof Arr) {
            Arr a = new Arr();
            for (Object x : (Arr) v) a.add(copy(x));
            return a;
        }
        return v;
    }

    public static Object parse(String text) {
        if (text == null) throw new IllegalArgumentException("empty json");
        int[] p = {0};
        Object v = value(text, p);
        ws(text, p);
        if (p[0] != text.length()) throw new IllegalArgumentException("trailing data at " + p[0]);
        return v;
    }
    public static Obj parseObj(String text) {
        Object v = parse(text);
        if (!(v instanceof Obj)) throw new IllegalArgumentException("not a json object");
        return (Obj) v;
    }

    private static void ws(String t, int[] p) {
        while (p[0] < t.length()) {
            char c = t.charAt(p[0]);
            if (c == ' ' || c == '\t' || c == '\n' || c == '\r') p[0]++; else break;
        }
    }
    private static Object value(String t, int[] p) {
        ws(t, p);
        if (p[0] >= t.length()) throw new IllegalArgumentException("unexpected end");
        char c = t.charAt(p[0]);
        if (c == '{') {
            p[0]++; Obj o = new Obj(); ws(t, p);
            if (p[0] < t.length() && t.charAt(p[0]) == '}') { p[0]++; return o; }
            while (true) {
                ws(t, p);
                String k = string(t, p);
                ws(t, p);
                expect(t, p, ':');
                o.put(k, value(t, p));
                ws(t, p);
                if (p[0] < t.length() && t.charAt(p[0]) == ',') { p[0]++; continue; }
                expect(t, p, '}');
                return o;
            }
        }
        if (c == '[') {
            p[0]++; Arr a = new Arr(); ws(t, p);
            if (p[0] < t.length() && t.charAt(p[0]) == ']') { p[0]++; return a; }
            while (true) {
                a.add(value(t, p));
                ws(t, p);
                if (p[0] < t.length() && t.charAt(p[0]) == ',') { p[0]++; continue; }
                expect(t, p, ']');
                return a;
            }
        }
        if (c == '"') return string(t, p);
        if (t.startsWith("true", p[0])) { p[0] += 4; return Boolean.TRUE; }
        if (t.startsWith("false", p[0])) { p[0] += 5; return Boolean.FALSE; }
        if (t.startsWith("null", p[0])) { p[0] += 4; return null; }
        int start = p[0];
        while (p[0] < t.length() && "-+0123456789.eE".indexOf(t.charAt(p[0])) >= 0) p[0]++;
        if (start == p[0]) throw new IllegalArgumentException("bad value at " + p[0]);
        return Double.parseDouble(t.substring(start, p[0]));
    }
    private static void expect(String t, int[] p, char c) {
        if (p[0] >= t.length() || t.charAt(p[0]) != c)
            throw new IllegalArgumentException("expected " + c + " at " + p[0]);
        p[0]++;
    }
    private static String string(String t, int[] p) {
        expect(t, p, '"');
        StringBuilder sb = new StringBuilder();
        while (p[0] < t.length()) {
            char c = t.charAt(p[0]++);
            if (c == '"') return sb.toString();
            if (c == '\\') {
                if (p[0] >= t.length()) break;
                char e = t.charAt(p[0]++);
                switch (e) {
                    case '"': sb.append('"'); break;
                    case '\\': sb.append('\\'); break;
                    case '/': sb.append('/'); break;
                    case 'b': sb.append('\b'); break;
                    case 'f': sb.append('\f'); break;
                    case 'n': sb.append('\n'); break;
                    case 'r': sb.append('\r'); break;
                    case 't': sb.append('\t'); break;
                    case 'u': {
                        int code = Integer.parseInt(t.substring(p[0], p[0] + 4), 16);
                        p[0] += 4;
                        // surrogate pair
                        if (Character.isHighSurrogate((char) code) && p[0] + 6 <= t.length()
                                && t.charAt(p[0]) == '\\' && t.charAt(p[0] + 1) == 'u') {
                            int lo = Integer.parseInt(t.substring(p[0] + 2, p[0] + 6), 16);
                            if (Character.isLowSurrogate((char) lo)) {
                                p[0] += 6;
                                sb.append(Character.toChars(Character.toCodePoint((char) code, (char) lo)));
                                break;
                            }
                        }
                        sb.append((char) code);
                        break;
                    }
                    default: throw new IllegalArgumentException("bad escape \\" + e);
                }
            } else sb.append(c);
        }
        throw new IllegalArgumentException("unterminated string");
    }

    public static String write(Object v) {
        StringBuilder sb = new StringBuilder();
        write(v, sb);
        return sb.toString();
    }
    private static void write(Object v, StringBuilder sb) {
        if (v == null) { sb.append("null"); return; }
        if (v instanceof String) { quote((String) v, sb); return; }
        if (v instanceof Boolean) { sb.append(v); return; }
        if (v instanceof Number) {
            double d = ((Number) v).doubleValue();
            if (d == Math.rint(d) && Math.abs(d) < 1e15) sb.append((long) d);
            else sb.append(v);
            return;
        }
        if (v instanceof Obj) {
            sb.append('{');
            boolean first = true;
            for (Map.Entry<String, Object> e : ((Obj) v).entrySet()) {
                if (e.getValue() == null && e.getKey().startsWith("__")) continue;
                if (!first) sb.append(',');
                first = false;
                quote(e.getKey(), sb); sb.append(':'); write(e.getValue(), sb);
            }
            sb.append('}'); return;
        }
        if (v instanceof Arr || v instanceof List) {
            sb.append('[');
            boolean first = true;
            for (Object x : (List<?>) v) {
                if (!first) sb.append(',');
                first = false; write(x, sb);
            }
            sb.append(']'); return;
        }
        quote(String.valueOf(v), sb);
    }
    /** JSON.stringify-compatible quoting (also used as YAML double-quoted scalar, same as panel q()). */
    public static String quote(String s) {
        StringBuilder sb = new StringBuilder();
        quote(s == null ? "" : s, sb);
        return sb.toString();
    }
    private static void quote(String s, StringBuilder sb) {
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\b': sb.append("\\b"); break;
                case '\f': sb.append("\\f"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
            }
        }
        sb.append('"');
    }
}
