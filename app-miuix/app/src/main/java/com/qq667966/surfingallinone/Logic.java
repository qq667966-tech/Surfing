package com.qq667966.surfingallinone;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** Pure logic equivalent to the v2.0 WebUI panel (patch/webroot/index.html RULE LOGIC).
 *  No Android imports: JVM unit tests compare payload output with panel samples.
 *  State format and marked-block names are unchanged for data compatibility. */
public final class Logic {
    private Logic() {}

    public static String q(String s) { return Json.quote(s == null ? "" : s); }
    /** Escape for mihomo regexp2: Pattern.quote emits \Q..\E which
     *  regexp2 rejects (panic in clash -t, v3.2.6 真机根因). */
    public static String regexEscape(String s) {
        StringBuilder sb = new StringBuilder();
        for (char c : (s == null ? "" : s).toCharArray()) {
            if ("\\.^$|?*+()[]{}".indexOf(c) >= 0) sb.append('\\');
            sb.append(c);
        }
        return sb.toString();
    }
    static String str(Object v) { return v == null ? "" : String.valueOf(v); }
    static boolean truthy(Object v) {
        if (v instanceof Boolean) return (Boolean) v;
        if (v instanceof Number) return ((Number) v).doubleValue() != 0;
        if (v instanceof String) return !((String) v).isEmpty();
        return v != null;
    }
    static List<Json.Obj> objs(Json.Obj o, String k) {
        Json.Arr a = o == null ? null : o.a(k);
        return a == null ? new ArrayList<>() : a.objs();
    }

    // ---------- rules ----------
    public static final String[] MANUAL_TYPES = {
        "DOMAIN-SUFFIX", "DOMAIN", "DOMAIN-KEYWORD", "IP-CIDR", "GEOIP", "DST-PORT", "SRC-IP-CIDR"};
    public static String manualLabel(String type) {
        switch (type == null ? "" : type) {
            case "DOMAIN-SUFFIX": return "域名后缀";
            case "DOMAIN": return "完整域名";
            case "DOMAIN-KEYWORD": return "域名关键词";
            case "IP-CIDR": case "IP-CIDR6": return "IP 段";
            case "GEOIP": return "国家/地区";
            case "DST-PORT": return "目标端口";
            case "SRC-IP-CIDR": return "来源设备 IP";
            default: return type == null ? "" : type;
        }
    }
    public static String behaviorLabel(String b) {
        if ("domain".equals(b)) return "域名名单";
        if ("ipcidr".equals(b)) return "IP 名单";
        if ("classical".equals(b)) return "混合规则";
        return b == null ? "" : b;
    }

    public static String actionTarget(Json.Obj r) {
        String a = r.s("action");
        if ("direct".equals(a)) return "DIRECT";
        if ("reject".equals(a)) return r.b("rejectDrop", false) ? "REJECT-DROP" : "REJECT";
        return r.s("group");
    }
    public static String actionLabel(Json.Obj r) {
        String a = r.s("action");
        if ("direct".equals(a)) return "直连 DIRECT";
        if ("reject".equals(a)) return r.b("rejectDrop", false) ? "拒绝 REJECT-DROP" : "拒绝 REJECT";
        String g = r.s("group");
        return "走代理 · " + (g.isEmpty() ? "未选策略组" : g);
    }
    public static Json.Obj migrateRule(Json.Obj in) {
        Json.Obj out = in.deepCopy();
        if (!truthy(out.get("kind"))) out.put("kind", "link");
        if (!truthy(out.get("action"))) {
            String t = out.s("target");
            if ("DIRECT".equals(t)) { out.put("action", "direct"); out.put("group", ""); }
            else if ("REJECT".equals(t) || "REJECT-DROP".equals(t)) {
                out.put("action", "reject"); out.put("rejectDrop", "REJECT-DROP".equals(t)); out.put("group", "");
            } else { out.put("action", "proxy"); out.put("group", t); }
        }
        String t = out.s("target");
        if ("proxy".equals(out.s("action")) && out.s("group").isEmpty() && !t.isEmpty()
                && !"DIRECT".equals(t) && !"REJECT".equals(t) && !"REJECT-DROP".equals(t))
            out.put("group", t);
        if (out.get("enabled") == null) out.put("enabled", true);
        out.put("target", actionTarget(out));
        return out;
    }

    public static String cleanDomain(String raw) {
        String v = str(raw).trim().toLowerCase(Locale.ROOT);
        v = v.replaceFirst("^[a-z][a-z0-9+.-]*://", "");
        v = v.split("/")[0].split("\\?")[0].split("#")[0];
        v = v.replaceFirst("^[^@]*@", "").replaceFirst(":\\d+$", "")
             .replaceFirst("^\\*\\.", "").replaceFirst("\\.$", "");
        return v;
    }
    private static final Pattern DOMAIN_RE =
        Pattern.compile("^[a-z0-9]([a-z0-9-]*[a-z0-9])?(\\.[a-z0-9]([a-z0-9-]*[a-z0-9])?)+$");
    public static boolean validDomain(String v) {
        return v != null && DOMAIN_RE.matcher(v).matches() && v.length() <= 253;
    }
    public static boolean validCidr(String v) {
        java.util.regex.Matcher m = Pattern.compile("^(.+)/(\\d{1,3})$").matcher(v);
        if (!m.matches()) return false;
        String addr = m.group(1);
        int prefix = Integer.parseInt(m.group(2));
        if (addr.contains(":")) return prefix <= 128 && addr.matches("^[0-9a-fA-F:]+$");
        String[] parts = addr.split("\\.", -1);
        if (prefix > 32 || parts.length != 4) return false;
        for (String p : parts) if (!p.matches("^\\d{1,3}$") || Integer.parseInt(p) > 255) return false;
        return true;
    }
    /** Returns {value,type} or {error}. */
    public static String[] cleanManualValue(String type, String raw) {
        String v0 = str(raw).trim();
        if (v0.isEmpty()) return new String[]{null, null, "请填写规则内容"};
        if (v0.contains(",")) return new String[]{null, null, "规则内容不能含逗号"};
        if ("DOMAIN-SUFFIX".equals(type) || "DOMAIN".equals(type)) {
            String v = cleanDomain(v0);
            if (!validDomain(v)) return new String[]{null, null, "域名格式不对，应如 example.com（不要带路径和端口）"};
            return new String[]{v, type, null};
        }
        if ("DOMAIN-KEYWORD".equals(type)) {
            if (v0.matches(".*\\s.*")) return new String[]{null, null, "关键词不能含空格"};
            return new String[]{v0.toLowerCase(Locale.ROOT), type, null};
        }
        if ("IP-CIDR".equals(type) || "IP-CIDR6".equals(type)
                || "SRC-IP-CIDR".equals(type) || "SRC-IP-CIDR6".equals(type)) {
            String v = v0.replaceAll("\\s+", "");
            if (!validCidr(v)) return new String[]{null, null, "IP 段格式不对，应如 1.2.3.0/24 或 192.168.1.50/32"};
            // vc51: 存量 IP-CIDR6（Tailscale fd7a 段）须可回读校验，
            // 否则热重载报未知规则类型。v4/v6 按地址自动归一。
            boolean v6 = v.contains(":");
            String t = type.startsWith("SRC-") ? (v6 ? "SRC-IP-CIDR6" : "SRC-IP-CIDR")
                                              : (v6 ? "IP-CIDR6" : "IP-CIDR");
            return new String[]{v, t, null};
        }
        if ("GEOIP".equals(type)) {
            String v = v0.toUpperCase(Locale.ROOT);
            if (!v.matches("^([A-Z]{2}|LAN)$")) return new String[]{null, null, "国家代码应为两位字母，如 CN、US；局域网写 LAN"};
            return new String[]{v, type, null};
        }
        if ("DST-PORT".equals(type)) {
            java.util.regex.Matcher m = Pattern.compile("^(\\d{1,5})(?:-(\\d{1,5}))?$").matcher(v0);
            if (!m.matches()) return new String[]{null, null, "端口应为 1-65535 的数字或范围，如 443、8000-9000"};
            int a = Integer.parseInt(m.group(1));
            int b = m.group(2) == null ? a : Integer.parseInt(m.group(2));
            if (a < 1 || b > 65535 || a > b) return new String[]{null, null, "端口范围不对，应在 1-65535 内且起始不大于结束"};
            return new String[]{v0, type, null};
        }
        return new String[]{null, null, "未知规则类型"};
    }
    public static String ruleLine(Json.Obj r) {
        String target = actionTarget(r);
        if ("link".equals(r.s("kind")) || "existing".equals(r.s("kind"))) {
            String n = r.s("name");
            return "RULE-SET," + (n.isEmpty() ? "未命名" : n) + "," + target;
        }
        String[] c = cleanManualValue(r.s("type"), r.s("value"));
        String type = c[1] != null ? c[1] : r.s("type");
        String value = c[0] != null ? c[0] : r.s("value");
        String line = type + "," + value + "," + target;
        if ("IP-CIDR".equals(type) || "IP-CIDR6".equals(type) || "GEOIP".equals(type)) line += ",no-resolve";
        return line;
    }
    public static String describeRule(Json.Obj r) {
        if ("existing".equals(r.s("kind"))) {
            return "自带规则集「" + r.s("name") + "」· " + behaviorLabel(r.s("behavior"));
        }
        if ("link".equals(r.s("kind"))) {
            String n = r.s("name");
            return "链接名单「" + (n.isEmpty() ? "未命名" : n) + "」· " + behaviorLabel(r.s("behavior"));
        }
        return manualLabel(r.s("type")) + " " + r.s("value");
    }
    public static Long ipv4ToInt(String ip) {
        if (ip == null) return null;
        String[] p = ip.split("\\.", -1);
        if (p.length != 4) return null;
        long n = 0;
        for (String x : p) {
            if (!x.matches("^\\d{1,3}$") || Integer.parseInt(x) > 255) return null;
            n = n * 256 + Integer.parseInt(x);
        }
        return n;
    }
    /** input keys host/ip/port/srcIp. Returns Boolean or null (unknown locally). */
    public static Boolean matchManualRule(Json.Obj r, Json.Obj input) {
        String host = input.s("host"), ip = input.s("ip");
        Object portO = input.get("port");
        Integer port = portO instanceof Number ? ((Number) portO).intValue() : null;
        String[] c = cleanManualValue(r.s("type"), r.s("value"));
        if (c[2] != null) return null;
        String v = c[0];
        switch (c[1]) {
            case "DOMAIN": return !host.isEmpty() && host.equals(v);
            case "DOMAIN-SUFFIX": return !host.isEmpty() && (host.equals(v) || host.endsWith("." + v));
            case "DOMAIN-KEYWORD": return !host.isEmpty() && host.contains(v);
            case "DST-PORT": {
                if (port == null) return null;
                java.util.regex.Matcher m = Pattern.compile("^(\\d+)(?:-(\\d+))?$").matcher(v);
                if (!m.matches()) return null;
                int a = Integer.parseInt(m.group(1));
                int b = m.group(2) == null ? a : Integer.parseInt(m.group(2));
                return port >= a && port <= b;
            }
            case "IP-CIDR": case "SRC-IP-CIDR": {
                String target = "SRC-IP-CIDR".equals(c[1])
                    ? (input.s("srcIp").isEmpty() ? ip : input.s("srcIp")) : ip;
                if (target.isEmpty()) return false;
                if (target.contains(":")) return null;
                Long ipN = ipv4ToInt(target);
                if (ipN == null) return false;
                String[] parts = v.split("/");
                Long netN = ipv4ToInt(parts[0]);
                int prefix = Integer.parseInt(parts[1]);
                if (netN == null) return null;
                if (prefix == 0) return true;
                long mask = 1L << (32 - prefix);
                return ipN / mask == netN / mask;
            }
            default: return null;
        }
    }
    public static Json.Obj parseTestInput(String raw) {
        String v = str(raw).trim().toLowerCase(Locale.ROOT);
        v = v.replaceFirst("^[a-z][a-z0-9+.-]*://", "").split("/")[0];
        Json.Obj out = new Json.Obj();
        if (v.matches("^\\d{1,5}$")) {
            out.put("host", ""); out.put("ip", ""); out.put("port", (double) Integer.parseInt(v));
            return out;
        }
        Integer port = null;
        java.util.regex.Matcher m = Pattern.compile(":(\\d{1,5})$").matcher(v);
        if (m.find() && !v.substring(0, v.length() - m.group(0).length()).contains(":")) {
            port = Integer.parseInt(m.group(1));
            v = v.substring(0, v.length() - m.group(0).length());
        }
        out.put("port", port == null ? null : (double) port);
        if (ipv4ToInt(v) != null) { out.put("host", ""); out.put("ip", v); }
        else { out.put("host", cleanDomain(v)); out.put("ip", ""); }
        return out;
    }
    /** Returns {name, format} inferred from a rule-list URL. */
    public static String[] inferFromUrl(String url) {
        String name = "", format = "";
        try {
            java.net.URI u = new java.net.URI(str(url).trim());
            String path = u.getPath() == null ? "" : u.getPath();
            String[] segs = path.split("/");
            String file = "";
            for (int i = segs.length - 1; i >= 0; i--)
                if (!segs[i].isEmpty()) { file = java.net.URLDecoder.decode(segs[i], "UTF-8"); break; }
            java.util.regex.Matcher m = Pattern.compile("\\.([a-z0-9]+)$", Pattern.CASE_INSENSITIVE).matcher(file);
            if (m.find()) {
                String e = m.group(1).toLowerCase(Locale.ROOT);
                if (e.equals("mrs")) format = "mrs";
                else if (e.equals("yaml") || e.equals("yml")) format = "yaml";
                else if (e.equals("txt") || e.equals("list")) format = "text";
                file = file.substring(0, file.length() - e.length() - 1);
            }
            name = file.replaceAll("[^A-Za-z0-9_-]+", "-").replaceAll("^-+|-+$", "");
            if (name.length() > 48) name = name.substring(0, 48);
            if (name.isEmpty() && u.getHost() != null) {
                name = u.getHost().replaceAll("[^A-Za-z0-9_-]+", "-");
                if (name.length() > 48) name = name.substring(0, 48);
            }
        } catch (Exception ignored) {}
        return new String[]{name, format};
    }


    /** One-screen rule add: auto-detect input kind.
     *  Returns Json.Obj rule skeleton (kind/type/value or name/url/behavior/format)
     *  or Obj with "error". Policy is chosen separately by the UI chips. */
    public static Json.Obj detectRuleInput(String raw) {
        Json.Obj out = new Json.Obj();
        String v = str(raw).trim();
        if (v.isEmpty()) { out.put("error", "先填域名、IP 段或规则集链接"); return out; }
        if (v.matches("(?i)^https?://\\S+$")
                && (v.matches("(?i).*\\.(mrs|yaml|yml|txt|list)(\\?.*)?$")
                    || v.matches("(?i).*(geosite|geoip|rule-?set).*"))) {
            String[] inf = inferFromUrl(v);
            if (inf[0].isEmpty()) { out.put("error", "链接里识别不出规则名"); return out; }
            out.put("kind", "link"); out.put("url", v); out.put("name", inf[0]);
            out.put("format", inf[1].isEmpty() ? "mrs" : inf[1]);
            out.put("behavior", recommendBehavior(v, out.s("format"))[0]);
            out.put("interval", 86400.0);
            return out;
        }
        if (v.matches("(?i)^https?://\\S+$")) {
            String dom = cleanDomain(v);
            if (validDomain(dom)) {
                out.put("kind", "manual"); out.put("type", "DOMAIN-SUFFIX"); out.put("value", dom);
                return out;
            }
        }
        if (v.contains("/") || v.contains(":")) {
            String cand = v.contains("/") ? v : v + (v.contains(":") ? "/128" : "/32");
            String[] c = cleanManualValue("IP-CIDR", cand);
            if (c[2] == null) {
                out.put("kind", "manual"); out.put("type", c[1]); out.put("value", c[0]);
                return out;
            }
            if (v.contains("/")) { out.put("error", c[2]); return out; }
        }
        if (ipv4ToInt(v) != null) {
            out.put("kind", "manual"); out.put("type", "IP-CIDR"); out.put("value", v + "/32");
            return out;
        }
        String dom = cleanDomain(v);
        if (validDomain(dom)) {
            out.put("kind", "manual"); out.put("type", "DOMAIN-SUFFIX"); out.put("value", dom);
            return out;
        }
        if (!v.contains(" ") && !v.contains(",")) {
            out.put("kind", "manual"); out.put("type", "DOMAIN-KEYWORD");
            out.put("value", v.toLowerCase(Locale.ROOT));
            return out;
        }
        out.put("error", "识别不了：填域名（如 example.com）、IP 段（如 1.2.3.0/24）或规则集链接");
        return out;
    }

    // ---------- four-step wizard (legacy, kept for state compat) ----------
    public static boolean validRuleUrl(String url) {
        return str(url).trim().matches("^https?://[^\\s\"']+$");
    }
    /** Returns {behavior, reason}. */
    public static String[] recommendBehavior(String url, String format) {
        String u = str(url).toLowerCase(Locale.ROOT);
        if (Pattern.compile("geoip|ipcidr|ip-cidr|ip_cidr|cidr|[/_-]ip([/_.\\-]|$)").matcher(u).find())
            return new String[]{"ipcidr", "链接里带 ip/cidr 字样，像是 IP 段名单"};
        if (Pattern.compile("geosite|domain|[/_-]site([/_.\\-]|$)").matcher(u).find())
            return new String[]{"domain", "链接里带 domain/geosite 字样，像是域名名单"};
        if (Pattern.compile("classical|combined|full-rules|rule-set|ruleset").matcher(u).find())
            return new String[]{"classical", "链接像完整规则集（混合命中）"};
        String fmt = (format == null || format.isEmpty()) ? inferFromUrl(url)[1] : format;
        if ("mrs".equals(fmt))
            return new String[]{"domain", ".mrs 二进制名单常见为域名名单，也可能是 IP 名单，请按名单实际内容确认"};
        if ("yaml".equals(fmt) || "text".equals(fmt))
            return new String[]{"classical", "yaml/text 名单常见为混合完整规则，请按名单实际内容确认"};
        return new String[]{"domain", "无法从链接判断，先推荐域名名单，请按名单实际内容确认"};
    }
    public static boolean actionStepValid(Json.Obj w, int step) {
        if (step == 3) return Arrays.asList("direct", "proxy", "reject").contains(w.s("action"));
        if (step == 4) {
            String a = w.s("action");
            if ("direct".equals(a) || "reject".equals(a)) return true;
            if ("proxy".equals(a)) return !w.s("group").isEmpty() && !w.s("group").contains(",");
            return false;
        }
        return false;
    }
    public static boolean linkStepValid(Json.Obj w, int step) {
        if (step == 1) return validRuleUrl(w.s("url")) && w.s("name").matches("^[A-Za-z0-9_-]{1,48}$");
        if (step == 2) return Arrays.asList("domain", "ipcidr", "classical").contains(w.s("behavior"));
        return actionStepValid(w, step);
    }
    public static boolean manualStepValid(Json.Obj w, int step) {
        boolean known = Arrays.asList(MANUAL_TYPES).contains(w.s("type"));
        if (step == 1) return known && cleanManualValue(w.s("type"), w.s("value"))[2] == null;
        if (step == 2) return known;
        return actionStepValid(w, step);
    }
    public static boolean linkCanEnter(Json.Obj w, int step) {
        for (int s = 1; s < step; s++) if (!linkStepValid(w, s)) return false;
        return true;
    }
    public static boolean manualCanEnter(Json.Obj w, int step) {
        for (int s = 1; s < step; s++) if (!manualStepValid(w, s)) return false;
        return true;
    }
    public static boolean linkCanAdd(Json.Obj w) {
        for (int s = 1; s <= 4; s++) if (!linkStepValid(w, s)) return false;
        return true;
    }
    public static boolean manualCanAdd(Json.Obj w) {
        for (int s = 1; s <= 4; s++) if (!manualStepValid(w, s)) return false;
        return true;
    }
    public static String actionPhrase(Json.Obj r) {
        String a = r.s("action");
        if ("direct".equals(a)) return "直连（DIRECT）";
        if ("reject".equals(a)) return "拒绝（" + (r.b("rejectDrop", false) ? "REJECT-DROP" : "REJECT") + "）";
        if ("proxy".equals(a)) {
            String g = r.s("group");
            if (g.isEmpty()) return "代理（还没选策略组）";
            return "代理（" + g + (g.endsWith("组") ? "" : "组") + "）";
        }
        return "还没选处理方式";
    }
    public static String previewSentence(Json.Obj r) {
        String subject;
        if ("link".equals(r.s("kind"))) {
            String noun = "domain".equals(r.s("behavior")) ? "域名"
                : "ipcidr".equals(r.s("behavior")) ? "IP"
                : "classical".equals(r.s("behavior")) ? "混合规则" : "规则";
            String n = r.s("name");
            subject = "命中名单「" + (n.isEmpty() ? "未命名" : n) + "」的" + noun;
        } else {
            String[] c = cleanManualValue(r.s("type"), r.s("value"));
            String type = c[1] != null ? c[1] : r.s("type");
            subject = "命中" + manualLabel(type) + " " + (c[0] != null ? c[0] : r.s("value"));
        }
        return "当访问" + subject + "时 → " + actionPhrase(r);
    }

    // ---------- settings ----------
    /** Fallback only when no actual port is known anywhere (config/status/
     *  state). Never use this as the generated IN-PORT port when an actual
     *  mixed-port is known: see knownMixedPort/resolveMixedPort (P0-7). */
    public static final int DEFAULT_MIXED_PORT = 7890;
    /** Settings keys the current UI does not show/edit. Values for these in
     *  state are defaults or stale copies, NOT user intent, so a save must
     *  never write them back over config.yaml (P0-9). A key only becomes
     *  writable when explicitly marked via setExplicitSetting /
     *  markSettingsExplicit (e.g. TUN tile toggle, settings import). */
    public static final String[] UNSHOWN_SETTING_KEYS = {
        "logLevel", "ipv6", "tcpConcurrent", "unifiedDelay", "sniffer",
        "tunEnable", "tunStack", "dnsMode", "mixedPort"};
    private static final String[] ALL_SETTING_KEYS = {
        "mode", "logLevel", "ipv6", "tcpConcurrent", "unifiedDelay", "sniffer",
        "tunEnable", "tunStack", "dnsMode", "mixedPort"};
    private static final String[] BOOL_SETTING_KEYS = {
        "ipv6", "tcpConcurrent", "unifiedDelay", "sniffer", "tunEnable"};

    public static java.util.Set<String> explicitSettingKeys(Json.Obj settings) {
        java.util.Set<String> out = new LinkedHashSet<>();
        if (settings != null && settings.a("__explicit") != null)
            for (String k : settings.a("__explicit").strs())
                if (Arrays.asList(ALL_SETTING_KEYS).contains(k)) out.add(k);
        return out;
    }
    /** Mark keys as explicit user intent so settingsLines may write them. */
    public static void markSettingsExplicit(Json.Obj state, String... keys) {
        if (state == null || keys == null) return;
        Json.Obj s = state.o("settings");
        if (s == null) { s = new Json.Obj(); state.put("settings", s); }
        java.util.Set<String> ex = explicitSettingKeys(s);
        for (String k : keys) if (Arrays.asList(ALL_SETTING_KEYS).contains(k)) ex.add(k);
        Json.Arr arr = new Json.Arr();
        for (String k : ex) arr.add(k);
        s.put("__explicit", arr);
    }
    /** Set one setting as explicit user intent (the only supported way for
     *  UI/tile code to change an unshown setting such as TUN or the port). */
    public static void setExplicitSetting(Json.Obj state, String key, Object value) {
        if (state == null) return;
        Json.Obj s = state.o("settings");
        if (s == null) { s = new Json.Obj(); state.put("settings", s); }
        s.put(key, value);
        markSettingsExplicit(state, key);
    }
    static int logLevelRank(String v) {
        switch (v == null ? "" : v.toLowerCase(Locale.ROOT)) {
            case "silent": return 0;
            case "error": return 1;
            case "warning": return 2;
            case "info": return 3;
            case "debug": return 4;
            default: return -1;
        }
    }
    /** Parse a port value (Number or String); 0 when absent/invalid. */
    public static int parsePort(Object v) {
        if (v == null) return 0;
        double d;
        if (v instanceof Number) d = ((Number) v).doubleValue();
        else {
            try { d = Double.parseDouble(String.valueOf(v).trim()); }
            catch (Exception e) { return 0; }
        }
        int p = (int) Math.round(d);
        return (p >= 1 && p <= 65535 && Math.abs(d - p) < 0.001) ? p : 0;
    }
    /**
     * Actual mixed-port, or 0 when unknown anywhere. Priority: an explicit
     * pending settings.mixedPort change (it is what the settings fragment
     * will write), then the live/config port from status, then a merged
     * state.mixedPort, then a non-explicit settings value as last resort.
     * A stale default in settings must never beat the config port (P0-7/9).
     */
    public static int knownMixedPort(Json.Obj state, Json.Obj status) {
        Json.Obj settings = state == null ? null : state.o("settings");
        if (settings != null && explicitSettingKeys(settings).contains("mixedPort")) {
            int p = parsePort(settings.get("mixedPort"));
            if (p > 0) return p;
        }
        if (status != null) {
            int p = parsePort(status.get("mixedPort"));
            if (p > 0) return p;
            Json.Obj cfg = status.o("config");
            if (cfg != null) {
                p = parsePort(cfg.get("mixedPort"));
                if (p > 0) return p;
            }
        }
        if (state != null) {
            int p = parsePort(state.get("mixedPort"));
            if (p > 0) return p;
        }
        if (settings != null) return parsePort(settings.get("mixedPort"));
        return 0;
    }
    /** Actual mixed-port for display/generation; DEFAULT only if unknown. */
    public static int resolveMixedPort(Json.Obj state, Json.Obj status) {
        int p = knownMixedPort(state, status);
        return p > 0 ? p : DEFAULT_MIXED_PORT;
    }
    private static Object coerceSetting(String key, Object v) {
        if (v == null || "".equals(v)) return null;
        if (Arrays.asList(BOOL_SETTING_KEYS).contains(key)) {
            if (v instanceof Boolean) return v;
            if ("true".equals(v)) return Boolean.TRUE;
            if ("false".equals(v)) return Boolean.FALSE;
            return null;
        }
        if ("mixedPort".equals(key)) {
            int p = parsePort(v);
            return p > 0 ? (double) p : null;
        }
        String s = String.valueOf(v).trim();
        if (s.isEmpty()) return null;
        if ("mode".equals(key) || "logLevel".equals(key)) s = s.toLowerCase(Locale.ROOT);
        return s;
    }
    private static String yamlScalar(String raw) {
        String v = raw == null ? "" : raw.trim();
        // Strip a trailing comment only when it is clearly separated and
        // the value is not quoted (values here are simple scalars).
        if (!v.startsWith("\"") && !v.startsWith("'")) {
            int hash = v.indexOf(" #");
            if (hash >= 0) v = v.substring(0, hash).trim();
        }
        if (v.length() >= 2 && ((v.startsWith("\"") && v.endsWith("\""))
                || (v.startsWith("'") && v.endsWith("'"))))
            v = v.substring(1, v.length() - 1);
        return v.trim();
    }
    /**
     * Parse the settings-relevant old values out of config.yaml text:
     * top-level mode/log-level/ipv6/tcp-concurrent/unified-delay/allow-lan/
     * mixed-port (falling back to port:) plus nested sniffer.enable,
     * tun.enable, tun.stack, dns.enhanced-mode. Only keys actually present
     * are returned, typed (Boolean/Double/String). Other config keys
     * (external-controller, socks-port, DNS lists, ...) are not managed by
     * the settings fragment and stay untouched in the file.
     */
    public static Json.Obj parseConfigSettings(String yaml) {
        Json.Obj out = new Json.Obj();
        if (yaml == null) return out;
        String section = "";
        boolean inMarked = false;
        int fallbackPort = 0;
        for (String line : yaml.split("\n")) {
            if (line.contains(">>> SurfingWebUI:")) { inMarked = true; continue; }
            if (line.contains("<<< SurfingWebUI:")) { inMarked = false; continue; }
            if (inMarked) continue;
            java.util.regex.Matcher top = Pattern.compile(
                "^([A-Za-z0-9_-]+):[ \\t]*(.*)$").matcher(line);
            if (top.matches()) {
                String key = top.group(1);
                String val = yamlScalar(top.group(2));
                section = val.isEmpty() ? key : "";
                String mapped = null;
                switch (key) {
                    case "mode": mapped = "mode"; break;
                    case "log-level": mapped = "logLevel"; break;
                    case "ipv6": mapped = "ipv6"; break;
                    case "tcp-concurrent": mapped = "tcpConcurrent"; break;
                    case "unified-delay": mapped = "unifiedDelay"; break;
                    case "mixed-port": mapped = "mixedPort"; break;
                    case "allow-lan":
                        if ("true".equals(val) || "false".equals(val))
                            out.put("allowLan", Boolean.valueOf(val));
                        break;
                    case "port":
                        if (fallbackPort == 0) fallbackPort = parsePort(val);
                        break;
                    default: break;
                }
                if (mapped != null && !val.isEmpty()) {
                    Object coerced = coerceSetting(mapped, val);
                    if (coerced != null) out.put(mapped, coerced);
                }
                continue;
            }
            if (section.isEmpty()) continue;
            java.util.regex.Matcher nested = Pattern.compile(
                "^  ([A-Za-z0-9_-]+):[ \\t]*(.*)$").matcher(line);
            if (!nested.matches()) continue;
            String key = nested.group(1);
            String val = yamlScalar(nested.group(2));
            if (val.isEmpty()) continue;
            String mapped = null;
            if ("sniffer".equals(section) && "enable".equals(key)) mapped = "sniffer";
            else if ("tun".equals(section) && "enable".equals(key)) mapped = "tunEnable";
            else if ("tun".equals(section) && "stack".equals(key)) mapped = "tunStack";
            else if ("dns".equals(section) && "enhanced-mode".equals(key)) mapped = "dnsMode";
            if (mapped != null) {
                Object coerced = coerceSetting(mapped, val);
                if (coerced != null) out.put(mapped, coerced);
            }
        }
        if (out.get("mixedPort") == null && fallbackPort > 0)
            out.put("mixedPort", (double) fallbackPort);
        return out;
    }
    /** Old config values carried in a status object (backend status.config
     *  strings + status.mixedPort), typed like parseConfigSettings. */
    public static Json.Obj configSettingsFromStatus(Json.Obj status) {
        Json.Obj out = new Json.Obj();
        if (status == null) return out;
        Json.Obj cfg = status.o("config");
        if (cfg != null) {
            for (String k : ALL_SETTING_KEYS) {
                Object coerced = coerceSetting(k, cfg.get(k));
                if (coerced != null) out.put(k, coerced);
            }
            Object allow = coerceSetting("sniffer", cfg.get("allowLan"));
            if (allow != null) out.put("allowLan", allow);
        }
        int p = parsePort(status.get("mixedPort"));
        if (p > 0) out.put("mixedPort", (double) p);
        return out;
    }
    /**
     * Merge old config values into a copy of state for saving (P0-9):
     * unshown TUN/DNS/log/port/etc. settings take the config value (or are
     * dropped when config has none, so the fragment emits empty = backend
     * leaves the file untouched); only explicitly marked keys keep the
     * state value. log-level therefore never downgrades (e.g. config info
     * vs state default silent) unless explicitly set. allowLan is backfilled
     * only when absent; state.mixedPort records the actual port.
     * configText, when given, wins over status.config (fresher).
     */
    public static Json.Obj mergeConfigIntoState(Json.Obj state, Json.Obj status,
                                                String configText) {
        Json.Obj out = state == null ? new Json.Obj() : state.deepCopy();
        Json.Obj cfg = configText != null
            ? parseConfigSettings(configText) : configSettingsFromStatus(status);
        Json.Obj raw = out.o("settings");
        java.util.Set<String> explicit = explicitSettingKeys(raw);
        if (raw != null || !cfg.isEmpty()) {
            Json.Obj eff = new Json.Obj();
            for (String k : ALL_SETTING_KEYS) {
                Object v = null;
                if (explicit.contains(k) && raw != null)
                    v = coerceSetting(k, raw.get(k));
                if (v == null && cfg.get(k) != null) v = cfg.get(k);
                if (v == null && "mode".equals(k) && raw != null)
                    v = coerceSetting(k, raw.get(k));
                if (v != null) eff.put(k, v);
            }
            // Belt and braces: never downgrade log-level silently.
            if (!explicit.contains("logLevel") && cfg.get("logLevel") != null
                    && logLevelRank(str(eff.get("logLevel")))
                        < logLevelRank(str(cfg.get("logLevel"))))
                eff.put("logLevel", cfg.get("logLevel"));
            if (!explicit.isEmpty()) {
                Json.Arr arr = new Json.Arr();
                for (String k : explicit) arr.add(k);
                eff.put("__explicit", arr);
            }
            out.put("settings", eff);
        }
        if (out.get("allowLan") == null && cfg.get("allowLan") != null)
            out.put("allowLan", cfg.get("allowLan"));
        int port = knownMixedPort(out, status);
        if (port == 0) port = parsePort(cfg.get("mixedPort"));
        if (port > 0) out.put("mixedPort", (double) port);
        return out;
    }
    public static Json.Obj defaultSettings() {
        Json.Obj s = new Json.Obj();
        s.put("mode", "rule"); s.put("logLevel", "silent"); s.put("ipv6", true);
        s.put("tcpConcurrent", true); s.put("unifiedDelay", true); s.put("sniffer", true);
        s.put("tunEnable", false); s.put("tunStack", "gvisor");
        s.put("dnsMode", "fake-ip"); s.put("mixedPort", (double) DEFAULT_MIXED_PORT);
        return s;
    }
    public static Json.Obj normalizeSettings(Json.Obj in) {
        Json.Obj out = defaultSettings();
        if (in != null) {
            for (String k : new ArrayList<>(out.keySet())) {
                Object v = in.get(k);
                if (v != null && !"".equals(v)) out.put(k, v);
            }
        }
        out.put("mixedPort", (double) out.i("mixedPort", DEFAULT_MIXED_PORT));
        for (String k : new String[]{"ipv6", "tcpConcurrent", "unifiedDelay", "sniffer", "tunEnable"}) {
            Object v = out.get(k);
            out.put(k, Boolean.TRUE.equals(v) || "true".equals(v));
        }
        out.put("mode", out.s("mode").toLowerCase(Locale.ROOT));
        return out;
    }
    public static String validateSettings(Json.Obj in) {
        Json.Obj v = normalizeSettings(in);
        if (!Arrays.asList("rule", "global", "direct").contains(v.s("mode"))) return "运行模式不合法";
        if (!Arrays.asList("silent", "error", "warning", "info", "debug").contains(v.s("logLevel"))) return "日志级别不合法";
        if (!Arrays.asList("system", "gvisor", "mixed").contains(v.s("tunStack"))) return "TUN 协议栈不合法";
        if (!Arrays.asList("fake-ip", "redir-host").contains(v.s("dnsMode"))) return "DNS 模式不合法";
        int port = v.i("mixedPort", 0);
        if (port < 1024 || port > 65535) return "混合端口应在 1024-65535 之间";
        if (Arrays.asList(1536, 7891, 9090, 1053).contains(port))
            return "混合端口与模块已有端口冲突（1536/7891/9090/1053）";
        return "";
    }
    public static String settingsLines(Json.Obj state) {
        return settingsLines(state, null);
    }
    /**
     * Settings fragment for the backend merge. Empty value = backend leaves
     * that config key untouched, so unshown keys (TUN/DNS/log/port/...) are
     * emitted empty unless explicitly marked as user intent (P0-9): a state
     * object full of defaults can no longer overwrite config.yaml, and
     * log-level is never silently downgraded. mode stays empty because it
     * is managed live via controller PATCH + config line (Store.setMode).
     * status is accepted for call-site symmetry/future checks; preservation
     * does not depend on it because empty already means "keep old value".
     */
    public static String settingsLines(Json.Obj state, Json.Obj status) {
        Json.Obj s = state == null ? null : state.o("settings");
        java.util.Set<String> explicit = explicitSettingKeys(s);
        StringBuilder sb = new StringBuilder();
        sb.append("secret=").append(state == null ? "" : state.s("secret")).append("\n");
        sb.append("allow_lan=").append(state == null || state.get("allowLan") == null ? ""
            : truthy(state.get("allowLan")) ? "true" : "false").append("\n");
        sb.append("mode=\n");
        int autoPort = state != null && state.b("autoPortEnabled", false)
            ? parsePort(state.get("autoPort")) : 0;
        if (autoPort == 0 && state != null && state.b("autoPortEnabled", false)) autoPort = 7891;
        sb.append("auto_port=").append(autoPort).append("\n");
        String[][] keys = {
            {"logLevel", "log_level"}, {"ipv6", "ipv6"},
            {"tcpConcurrent", "tcp_concurrent"}, {"unifiedDelay", "unified_delay"},
            {"sniffer", "sniffer"}, {"tunEnable", "tun_enable"},
            {"tunStack", "tun_stack"}, {"dnsMode", "dns_mode"},
            {"mixedPort", "mixed_port"}};
        for (String[] pair : keys) {
            String value = "";
            if (s != null && explicit.contains(pair[0])) {
                Object coerced = coerceSetting(pair[0], s.get(pair[0]));
                if (coerced instanceof Boolean) value = coerced.toString();
                else if (coerced instanceof Number)
                    value = String.valueOf(((Number) coerced).intValue());
                else if (coerced != null) value = String.valueOf(coerced);
            }
            sb.append(pair[1]).append("=").append(value).append("\n");
        }
        return sb.toString();
    }

    // ---------- subscriptions / presets / chain ----------
    public static Json.Obj migrateSubscription(Json.Obj in) {
        Json.Obj o = in == null ? new Json.Obj() : in.deepCopy();
        o.put("name", o.s("name").trim());
        o.put("url", o.s("url").trim());
        double interval = o.d("interval", 0);
        o.put("interval", interval == 0 ? 86400.0 : interval);
        o.put("filter", o.s("filter"));
        o.put("excludeFilter", o.s("excludeFilter"));
        o.put("userAgent", o.s("userAgent"));
        o.put("prefix", o.s("prefix"));
        o.put("suffix", o.s("suffix"));
        if (o.get("enabled") == null) o.put("enabled", true);
        return o;
    }
    private static final Pattern SUB_NAME_RE =
        Pattern.compile("^[A-Za-z0-9_\\-\\u4e00-\\u9fff]{1,48}$");
    public static boolean validRegex(String v) {
        if (v == null || v.isEmpty()) return true;
        if (v.contains("\n") || v.contains("\r") || v.length() > 500) return false;
        try {
            // Java supports (?i) natively; panel strips it for JS. Compile as-is,
            // but also accept JS-only constructs panel allowed by trying stripped form.
            Pattern.compile(v);
            return true;
        } catch (Exception e) {
            try { Pattern.compile(v.replaceFirst("^\\(\\?i\\)", "")); return true; }
            catch (Exception e2) { return false; }
        }
    }
    public static String validateSubscription(Json.Obj sub, List<Json.Obj> others,
                                              List<String> existingProviders) {
        Json.Obj x = migrateSubscription(sub);
        if (existingProviders != null && existingProviders.contains(x.s("name")))
            return "与配置已有订阅槽位重名：" + x.s("name") + "，换个名字";
        if (!SUB_NAME_RE.matcher(x.s("name")).matches()) return "订阅名只能用字母、数字、中文、_、-（1-48字）";
        if ("SurfingWebUI-订阅".equals(x.s("name")) || "SurfingWebUI-链式".equals(x.s("name")))
            return "订阅名与面板保留组名冲突";
        if (!x.s("url").matches("^https?://[^\\s\"']+$")) return "订阅链接必须是 http/https 且不含空格引号";
        double interval = x.d("interval", 0);
        if (interval != Math.rint(interval) || interval < 300 || interval > 604800)
            return "更新间隔应在 300 秒到 7 天之间";
        if (!validRegex(x.s("filter"))) return "过滤正则 filter 不合法";
        if (!validRegex(x.s("excludeFilter"))) return "排除正则 exclude-filter 不合法";
        if (x.s("userAgent").contains("\n") || x.s("userAgent").contains("\r") || x.s("userAgent").length() > 200)
            return "UA 不合法";
        if (x.s("prefix").contains("\n") || x.s("prefix").contains("\r") || x.s("prefix").length() > 50)
            return "节点前缀不合法";
        if (x.s("suffix").contains("\n") || x.s("suffix").contains("\r") || x.s("suffix").length() > 50)
            return "节点后缀不合法";
        if (others != null) for (Json.Obj o : others)
            if (migrateSubscription(o).s("name").equals(x.s("name")))
                return "已有同名动态订阅：" + x.s("name");
        return "";
    }
    public static String subscriptionYaml(Json.Obj x) {
        List<String> lines = new ArrayList<>(Arrays.asList(
            "  " + q(x.s("name")) + ":", "    type: http", "    url: " + q(x.s("url")),
            "    path: " + q("./proxies/surfing-webui-" + x.s("name") + ".yaml"),
            "    interval: " + (long) x.d("interval", 86400),
            "    health-check:", "      enable: true",
            "      url: https://www.gstatic.com/generate_204", "      interval: 300",
            "      timeout: 5000", "      lazy: true", "      expected-status: 204"));
        if (!x.s("filter").isEmpty()) lines.add("    filter: " + q(x.s("filter")));
        if (!x.s("excludeFilter").isEmpty()) lines.add("    exclude-filter: " + q(x.s("excludeFilter")));
        if (!x.s("userAgent").isEmpty()) {
            lines.add("    header:"); lines.add("      User-Agent:");
            lines.add("        - " + q(x.s("userAgent")));
        }
        List<String> ov = new ArrayList<>();
        if (!x.s("prefix").isEmpty()) ov.add("      additional-prefix: " + q(x.s("prefix")));
        if (!x.s("suffix").isEmpty()) ov.add("      additional-suffix: " + q(x.s("suffix")));
        if (!x.s("dialerProxy").isEmpty()) ov.add("      dialer-proxy: " + q(x.s("dialerProxy")));
        if (!ov.isEmpty()) { lines.add("    override:"); lines.addAll(ov); }
        return String.join("\n", lines);
    }
    public static final String[][] REGION_PRESETS = {
        {"香港", "香港|Hong Kong|HK|🇭🇰"}, {"台湾", "台湾|台灣|Taiwan|TW|🇹🇼"},
        {"日本", "日本|Japan|JP|🇯🇵|东京|大阪"}, {"新加坡", "新加坡|Singapore|SG|🇸🇬|狮城"},
        {"美国", "美国|United States|USA|US|🇺🇸|洛杉矶|纽约"}, {"韩国", "韩国|Korea|KR|🇰🇷|首尔"},
        {"英国", "英国|United Kingdom|UK|GB|🇬🇧|伦敦"}, {"德国", "德国|Germany|DE|🇩🇪|法兰克福"}};
    public static final String[][] EXCLUDE_PRESETS = {
        {"倍率/流量信息", "倍率|流量|剩余|已用|套餐"}, {"过期/到期提醒", "过期|到期|续费|重置"},
        {"官网/通知类", "官网|通知|公告|客服|订阅|更新"}, {"测试/无效节点", "测试|test|无效|失效|维护"}};
    public static String buildRegionFilter(List<String> labels) {
        List<String> keys = new ArrayList<>();
        for (String[] r : REGION_PRESETS) if (labels != null && labels.contains(r[0])) keys.add(r[1]);
        return keys.isEmpty() ? "" : "(?i)(" + String.join("|", keys) + ")";
    }
    public static String buildExcludeFilter(List<String> labels) {
        List<String> keys = new ArrayList<>();
        for (String[] r : EXCLUDE_PRESETS) if (labels != null && labels.contains(r[0])) keys.add(r[1]);
        return keys.isEmpty() ? "" : "(?i)(" + String.join("|", keys) + ")";
    }
    public static String validateChain(Json.Obj chain, Json.Obj state, Json.Obj status) {
        if (chain == null || !chain.b("enabled", false)) return "";
        if (chain.s("frontGroup").isEmpty()) return "先选前置策略组";
        if (chain.s("frontGroup").startsWith("SurfingWebUI-")) return "前置不能选面板生成的组，会成环";
        List<String> groups = status == null || status.a("groups") == null
            ? new ArrayList<>() : status.a("groups").strs();
        if (!groups.contains(chain.s("frontGroup")))
            return "前置策略组「" + chain.s("frontGroup") + "」在当前配置里不存在，刷新状态后重选";
        boolean landing = false;
        for (Json.Obj x : objs(state, "subscriptions"))
            if (x.b("enabled", true) && x.s("name").equals(chain.s("landingSub"))) landing = true;
        if (!landing) return "先选一个已启用的动态订阅作落地";
        return "";
    }

    // ---------- users ----------
    public static String todayStr() {
        Calendar c = Calendar.getInstance();
        return String.format(Locale.ROOT, "%04d-%02d-%02d",
            c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH));
    }
    public static boolean userExpired(Json.Obj u, String today) {
        String e = u.s("expiresAt");
        return e.matches("^\\d{4}-\\d{2}-\\d{2}$") && e.compareTo(today == null ? todayStr() : today) < 0;
    }
    public static boolean userActive(Json.Obj u, String today) {
        return u.b("enabled", false) && !userExpired(u, today);
    }
    public static String validateUser(Json.Obj u, List<Json.Obj> others) {
        if (!u.s("name").matches("^[A-Za-z0-9_-]{1,32}$")) return "用户名只能用字母、数字、_、-";
        if (others != null) for (Json.Obj o : others)
            if (o.s("name").equals(u.s("name"))) return "用户名已存在";
        if (!u.s("password").isEmpty() && u.s("password").matches(".*[\\s:\"'\\\\].*"))
            return "密码不能含空格、冒号、引号、反斜杠";
        if (("group".equals(u.s("mode")) || "node".equals(u.s("mode")))
                && (u.s("group").isEmpty() || u.s("group").contains(",")))
            return "node".equals(u.s("mode")) ? "请选择指定节点" : "请填写指定策略组名";
        if (!u.s("expiresAt").isEmpty() && !u.s("expiresAt").matches("^\\d{4}-\\d{2}-\\d{2}$"))
            return "到期日期格式应为 YYYY-MM-DD";
        if (!u.s("note").isEmpty()
                && (u.s("note").contains("\n") || u.s("note").contains("\r") || u.s("note").length() > 100))
            return "备注不合法（100字内单行）";
        return "";
    }
    /** 直接填入软件的完整代理链接，复制时只给链接本身。 */
    public static String proxyLink(Json.Obj u, int port) {
        try {
            String user = java.net.URLEncoder.encode(u.s("name"), "UTF-8").replace("+", "%20");
            String pass = java.net.URLEncoder.encode(u.s("password"), "UTF-8").replace("+", "%20");
            return "http://" + user + ":" + pass + "@127.0.0.1:" + (port > 0 ? port : 7890);
        } catch (Exception e) {
            return "http://" + u.s("name") + ":" + u.s("password") + "@127.0.0.1:" + (port > 0 ? port : 7890);
        }
    }
    public static String shareText(Json.Obj u, String host, int port) {
        List<String> lines = new ArrayList<>(Arrays.asList(
            "代理连接信息",
            "本机软件地址：127.0.0.1（不同软件用不同账号，走不同节点）",
            "局域网他人地址：" + (host == null || host.isEmpty() ? "手机局域网IP" : host),
            "端口：" + (parsePort(port) > 0 ? String.valueOf(port)
                : "未获取（请刷新状态后重新分享，勿猜端口）"),
            "用户名：" + u.s("name"), "密码：" + u.s("password"),
            "到期：" + (u.s("expiresAt").isEmpty() ? "长期" : u.s("expiresAt"))));
        if (!u.s("note").isEmpty()) lines.add("备注：" + u.s("note"));
        return String.join("\n", lines);
    }

    // ---------- state migration / import ----------
    public static Json.Obj migrateState(Json.Obj s) {
        Json.Obj out = new Json.Obj();
        out.put("users", new Json.Arr());
        out.put("rules", new Json.Arr());
        out.put("subscriptions", new Json.Arr());
        Json.Obj chain = new Json.Obj();
        chain.put("enabled", false); chain.put("frontGroup", ""); chain.put("landingSub", "");
        out.put("chain", chain);
        out.put("secret", "");
        // allowLan absent stays absent: settingsLines then emits empty
        // and the backend keeps config allow-lan instead of a default.
        out.put("settings", null);
        out.put("groups", new Json.Arr());
        Json.Obj dns = new Json.Obj();
        dns.put("nameserver", ""); dns.put("fallback", ""); dns.put("fakeipFilter", "");
        out.put("dns", dns);
        out.put("hosts", new Json.Arr());
        Json.Obj automation = new Json.Obj();
        automation.put("refreshHours", 0.0); automation.put("lastRefresh", 0.0);
        out.put("automation", automation);
        Json.Obj webhook = new Json.Obj();
        webhook.put("type", "bark"); webhook.put("url", "");
        out.put("webhook", webhook);
        Json.Obj userDefaults = new Json.Obj();
        userDefaults.put("mode", "fixed"); userDefaults.put("group", "");
        userDefaults.put("action", "proxy");
        out.put("userDefaults", userDefaults);
        if (s != null) {
            if (s.a("users") != null) out.put("users", Json.copy(s.a("users")));
            if (s.a("rules") != null) {
                Json.Arr rules = new Json.Arr();
                for (Json.Obj r : s.a("rules").objs()) {
                    // Built-in 自定义规则 set is locked to 特殊地址 in
                    // config; a stale override in state must never
                    // re-emit it as proxy/direct (豆姐 P0).
                    if ("existing".equals(r.s("kind")) && "自定义规则".equals(r.s("name")))
                        continue;
                    rules.add(migrateRule(r));
                }
                out.put("rules", rules);
            }
            if (s.get("autoPortEnabled") != null)
                out.put("autoPortEnabled", s.b("autoPortEnabled", false));
            if (parsePort(s.get("autoPort")) > 0)
                out.put("autoPort", (double) parsePort(s.get("autoPort")));
            if (s.a("subscriptions") != null) {
                Json.Arr subs = new Json.Arr();
                for (Json.Obj x : s.a("subscriptions").objs()) subs.add(migrateSubscription(x));
                out.put("subscriptions", subs);
            }
            if (s.o("chain") != null) {
                Json.Obj c = new Json.Obj();
                c.put("enabled", s.o("chain").b("enabled", false));
                c.put("frontGroup", s.o("chain").s("frontGroup"));
                c.put("landingSub", s.o("chain").s("landingSub"));
                out.put("chain", c);
            }
            if (s.get("secret") instanceof String) out.put("secret", s.s("secret"));
            if (s.get("allowLan") != null) out.put("allowLan", s.get("allowLan"));
            if (s.o("settings") != null) {
                // Keep settings sparse: only keys actually present (typed),
                // plus the explicit-intent marker. Filling defaults here
                // used to turn them into write-backs over config (P0-9).
                Json.Obj rawSettings = s.o("settings");
                Json.Obj sparse = new Json.Obj();
                for (String k : ALL_SETTING_KEYS) {
                    Object coerced = coerceSetting(k, rawSettings.get(k));
                    if (coerced != null) sparse.put(k, coerced);
                }
                java.util.Set<String> ex = explicitSettingKeys(rawSettings);
                if (!ex.isEmpty()) {
                    Json.Arr arr = new Json.Arr();
                    for (String k : ex) arr.add(k);
                    sparse.put("__explicit", arr);
                }
                out.put("settings", sparse);
            }
            if (parsePort(s.get("mixedPort")) > 0)
                out.put("mixedPort", (double) parsePort(s.get("mixedPort")));
            if (s.a("groups") != null) out.put("groups", Json.copy(s.a("groups")));
            if (s.o("dns") != null) {
                Json.Obj d = new Json.Obj();
                d.put("nameserver", s.o("dns").s("nameserver"));
                d.put("fallback", s.o("dns").s("fallback"));
                d.put("fakeipFilter", s.o("dns").s("fakeipFilter"));
                out.put("dns", d);
            }
            if (s.a("hosts") != null) out.put("hosts", Json.copy(s.a("hosts")));
            if (s.o("automation") != null) {
                Json.Obj a = new Json.Obj();
                a.put("refreshHours", s.o("automation").d("refreshHours", 0));
                a.put("lastRefresh", s.o("automation").d("lastRefresh", 0));
                out.put("automation", a);
            }
            if (s.o("userDefaults") != null) {
                Json.Obj d = new Json.Obj();
                String m = s.o("userDefaults").s("mode");
                d.put("mode", ("round".equals(m) || "group".equals(m)) ? m : "fixed");
                d.put("group", s.o("userDefaults").s("group"));
                String a = s.o("userDefaults").s("action");
                d.put("action", ("direct".equals(a) || "reject".equals(a)) ? a : "proxy");
                out.put("userDefaults", d);
            }
            if (s.o("webhook") != null) {
                Json.Obj w = new Json.Obj();
                String t = s.o("webhook").s("type");
                w.put("type", t.isEmpty() ? "bark" : t);
                w.put("url", s.o("webhook").s("url"));
                out.put("webhook", w);
            }
        }
        return out;
    }
    /** Returns error string, or "" and fills outState[0]. */
    public static String validateImportState(Json.Obj obj, List<String> existingProviders,
                                             Json.Obj[] outState) {
        if (obj == null) return "导入内容不是 JSON 对象";
        for (String k : new String[]{"users", "rules", "subscriptions"})
            if (obj.get(k) != null && !(obj.get(k) instanceof Json.Arr)) return k + " 应为数组";
        Json.Obj st = migrateState(obj);
        if (!st.s("secret").isEmpty() && !st.s("secret").matches("^[A-Za-z0-9._-]*$"))
            return "secret 含非法字符";
        Set<String> seen = new LinkedHashSet<>();
        Set<String> seenTargets = new java.util.HashSet<>();
        List<Json.Obj> users = objs(st, "users");
        for (Json.Obj u : users) {
            List<Json.Obj> others = new ArrayList<>(users);
            others.remove(u);
            String e = validateUser(u, others);
            if (!e.isEmpty()) return "用户「" + (u.s("name").isEmpty() ? "?" : u.s("name")) + "」：" + e;
            if (u.s("password").isEmpty()) return "用户「" + u.s("name") + "」缺密码";
            if (!seen.add(u.s("name"))) return "用户名重复：" + u.s("name");
            if (("group".equals(u.s("mode")) || "node".equals(u.s("mode")))
                    && !u.s("group").isEmpty() && u.b("enabled", true)
                    && !seenTargets.add(u.s("group")))
                return "用户节点/策略组重复：" + u.s("group") + "，不能与其他用户共用";
        }
        for (Json.Obj r : objs(st, "rules")) {
            if ("link".equals(r.s("kind"))) {
                if (!r.s("name").matches("^[A-Za-z0-9_-]{1,48}$")) return "规则链接名不合法：" + r.s("name");
                if (!validRuleUrl(r.s("url"))) return "规则链接不合法：" + r.s("name");
                if (!Arrays.asList("domain", "ipcidr", "classical").contains(r.s("behavior")))
                    return "规则命中类型不合法：" + r.s("name");
            } else {
                String[] c = cleanManualValue(r.s("type"), r.s("value"));
                if (c[2] != null) return "单条规则 " + r.s("type") + " " + r.s("value") + "：" + c[2];
            }
            if (!Arrays.asList("direct", "proxy", "reject").contains(r.s("action")))
                return "规则处理方式不合法";
            if ("proxy".equals(r.s("action")) && r.s("group").isEmpty())
                return "有规则选了代理但没选策略组";
        }
        List<Json.Obj> subs = objs(st, "subscriptions");
        for (Json.Obj x : subs) {
            List<Json.Obj> others = new ArrayList<>(subs);
            others.remove(x);
            String e = validateSubscription(x, others,
                existingProviders == null ? new ArrayList<>() : existingProviders);
            if (!e.isEmpty()) return "订阅「" + (x.s("name").isEmpty() ? "?" : x.s("name")) + "」：" + e;
        }
        if (st.o("settings") != null) {
            String e = validateSettings(st.o("settings"));
            if (!e.isEmpty()) return "设置：" + e;
            // Settings present in an imported file are explicit user
            // intent, unlike defaults/state copies (P0-9).
            if (obj.o("settings") != null) {
                java.util.List<String> present = new ArrayList<>();
                for (String k : UNSHOWN_SETTING_KEYS)
                    if (obj.o("settings").get(k) != null) present.add(k);
                if (!present.isEmpty())
                    markSettingsExplicit(st, present.toArray(new String[0]));
            }
        }
        if (outState != null && outState.length > 0) outState[0] = st;
        return "";
    }

    // ---------- custom groups / hosts / templates / connections ----------
    public static String validateCustomGroup(Json.Obj g, Json.Obj state, Json.Obj status) {
        if (g == null || !g.s("name").matches("^[^\\s,]{1,40}$")) return "组名不能为空且不能含空格逗号";
        if (!Arrays.asList("select", "url-test", "fallback", "load-balance").contains(g.s("type")))
            return "类型不合法";
        List<String> members = g.a("members") == null ? new ArrayList<>() : g.a("members").strs();
        members.removeIf(s -> s.isEmpty());
        if (members.isEmpty()) return "至少选一个成员";
        List<Json.Obj> mine = objs(state, "groups");
        for (String m : members) {
            if (m.equals(g.s("name"))) return "成员不能包含自己（循环引用）";
            for (Json.Obj other : mine) {
                if (other.s("name").equals(m) && other.a("members") != null
                        && other.a("members").strs().contains(g.s("name")))
                    return "与组「" + m + "」互相引用（循环）";
            }
        }
        if (!"select".equals(g.s("type"))) {
            if (!g.s("url").isEmpty() && !g.s("url").matches("^https?://[^\\s\"']+$")) return "测速 URL 不合法";
            double interval = g.d("interval", 0);
            if (interval != 0 && (interval < 10 || interval > 86400)) return "测速间隔应在 10-86400 秒";
            double tol = g.d("tolerance", 0);
            if (tol != 0 && (tol < 0 || tol > 1000)) return "容差应在 0-1000";
        }
        return "";
    }
    public static String customGroupYaml(Json.Obj g) {
        List<String> members = g.a("members") == null ? new ArrayList<>() : g.a("members").strs();
        StringBuilder y = new StringBuilder();
        y.append("  - name: ").append(q(g.s("name"))).append("\n    type: ").append(g.s("type"))
         .append("\n    proxies:");
        for (String m : members) y.append("\n      - ").append(q(m));
        if (!"select".equals(g.s("type"))) {
            String url = g.s("url").isEmpty() ? "https://www.gstatic.com/generate_204" : g.s("url");
            long interval = g.d("interval", 0) == 0 ? 300 : (long) g.d("interval", 300);
            y.append("\n    url: ").append(q(url)).append("\n    interval: ").append(interval);
            if ("url-test".equals(g.s("type"))) {
                long tol = g.d("tolerance", 0) == 0 ? 50 : (long) g.d("tolerance", 50);
                y.append("\n    tolerance: ").append(tol);
            }
            if ("load-balance".equals(g.s("type")))
                y.append("\n    strategy: ")
                 .append("round-robin".equals(g.s("strategy")) ? "round-robin" : "consistent-hashing");
        }
        return y.toString();
    }
    public static String validateHost(Json.Obj h) {
        if (!validDomain(h.s("domain").toLowerCase(Locale.ROOT))) return "域名不合法";
        if (ipv4ToInt(h.s("ip")) == null && !h.s("ip").matches("^[0-9a-fA-F:]+$")) return "IP 不合法";
        return "";
    }



    /** Parse authentication users already in config.yaml (skip marked auth). */
    public static List<Json.Obj> parseAuthUsers(String yaml) {
        List<Json.Obj> out = new ArrayList<>();
        if (yaml == null) return out;
        String section = "";
        boolean inMarked = false;
        Pattern itemRe = Pattern.compile("^\\s*-\\s*(.+?)\\s*$");
        for (String line : yaml.split("\n")) {
            // Our own marked auth block IS the account list; skipping it
            // made state loss unrecoverable and the next apply wiped
            // config authentication (3 accounts -> 0, 2026-12-24).
            if (line.contains(">>> SurfingWebUI:") || line.contains("<<< SurfingWebUI:"))
                continue;
            if (!line.isEmpty() && line.charAt(0) != ' ' && line.charAt(0) != '#'
                    && line.contains(":")) {
                section = line.substring(0, line.indexOf(':')).trim();
                continue;
            }
            if (!"authentication".equals(section)) continue;
            java.util.regex.Matcher m = itemRe.matcher(line);
            if (m.matches()) {
                String v = yamlKey(m.group(1));
                int colon = v.indexOf(':');
                if (colon <= 0) continue;
                Json.Obj o = new Json.Obj();
                o.put("name", v.substring(0, colon).trim());
                o.put("password", v.substring(colon + 1));
                out.add(o);
            }
        }
        return out;
    }
    /** Parse proxy-providers subscription slots from config.yaml (skip marked). */
    public static List<Json.Obj> parseSubscriptions(String yaml) {
        List<Json.Obj> out = new ArrayList<>();
        if (yaml == null) return out;
        String section = "";
        boolean inMarked = false;
        Json.Obj cur = null;
        Pattern entryRe = Pattern.compile("^  (\"(?:[^\"]+)\"|'(?:[^']+)'|[^\\s:#][^:]*?):\\s*(#.*)?$");
        Pattern fieldRe = Pattern.compile("^    ([A-Za-z_-]+):\\s*(.+?)\\s*$");
        for (String line : yaml.split("\n")) {
            if (line.contains(">>> SurfingWebUI:")) { inMarked = true; continue; }
            if (line.contains("<<< SurfingWebUI:")) { inMarked = false; continue; }
            if (inMarked) continue;
            if (!line.isEmpty() && line.charAt(0) != ' ' && line.charAt(0) != '#'
                    && line.contains(":")) {
                section = line.substring(0, line.indexOf(':')).trim();
                cur = null;
                continue;
            }
            if (!"proxy-providers".equals(section)) continue;
            java.util.regex.Matcher em = entryRe.matcher(line);
            if (em.matches()) {
                cur = new Json.Obj();
                cur.put("name", yamlKey(em.group(1)));
                cur.put("url", ""); cur.put("type", "http"); cur.put("interval", 0.0);
                out.add(cur);
                continue;
            }
            if (cur != null) {
                java.util.regex.Matcher fm = fieldRe.matcher(line);
                if (fm.matches()) {
                    String k = fm.group(1), v = yamlKey(fm.group(2));
                    if ("url".equals(k)) cur.put("url", v);
                    else if ("type".equals(k)) cur.put("type", v);
                    else if ("interval".equals(k)) {
                        try { cur.put("interval", Double.parseDouble(v)); } catch (Exception ignored) {}
                    }
                }
            }
        }
        // Only real subscription slots: nested YAML keys such as
        // "override:" / "health-check:" under a provider (or anchor
        // templates) must not be mistaken for slots. A real slot has
        // an http(s) url.
        List<Json.Obj> real = new ArrayList<>();
        for (Json.Obj o : out) {
            String name = o.s("name");
            if ("override".equals(name) || "health-check".equals(name)
                    || name.startsWith("<<")) continue;
            String url = o.s("url");
            if (url.startsWith("http://") || url.startsWith("https://")) real.add(o);
        }
        return real;
    }
    // ---------- existing config templates (rule-providers in config.yaml) ----------
    private static String yamlKey(String raw) {
        String v = raw.trim();
        if (v.length() >= 2 && ((v.startsWith("\"") && v.endsWith("\""))
                || (v.startsWith("'") && v.endsWith("'"))))
            v = v.substring(1, v.length() - 1);
        return v.trim();
    }
    /**
     * Parse rule-providers + their RULE-SET target from config.yaml text.
     * Skips our own marked blocks (SurfingWebUI:providers / :rules) so only
     * the config's built-in templates are returned, in file order.
     * Each Obj: name, behavior, type, format, target ("" if unreferenced).
     */
    public static List<Json.Obj> parseExistingTemplates(String yaml) {
        List<Json.Obj> out = new ArrayList<>();
        if (yaml == null) return out;
        java.util.Map<String, String> anchors = new java.util.HashMap<>();
        java.util.Map<String, Json.Obj> byName = new java.util.LinkedHashMap<>();
        java.util.Map<String, String> targets = new java.util.HashMap<>();
        String section = "";
        boolean inMarked = false;
        Json.Obj cur = null;
        Pattern entryRe = Pattern.compile("^  (\"(?:[^\"]+)\"|'(?:[^']+)'|[^\\s:#][^:]*?):\\s*(#.*)?$");
        Pattern fieldRe = Pattern.compile("^    ([A-Za-z_<<-]+):\\s*(.+?)\\s*(#.*)?$");
        Pattern anchorRe = Pattern.compile("&([A-Za-z0-9_-]+)");
        Pattern ruleSetRe = Pattern.compile("^\\s*-\\s*\"?RULE-SET,([^,\"]+),([^,\"]+)");
        for (String line : yaml.split("\n")) {
            if (line.contains(">>> SurfingWebUI:")) { inMarked = true; continue; }
            if (line.contains("<<< SurfingWebUI:")) { inMarked = false; continue; }
            if (inMarked) continue;
            java.util.regex.Matcher am = anchorRe.matcher(line);
            if (am.find() && line.contains("behavior:")) {
                java.util.regex.Matcher bm = Pattern.compile("behavior:\\s*([A-Za-z]+)").matcher(line);
                if (bm.find()) anchors.put(am.group(1), bm.group(1));
            }
            if (!line.isEmpty() && line.charAt(0) != ' ' && line.charAt(0) != '#'
                    && line.contains(":")) {
                section = line.substring(0, line.indexOf(':')).trim();
                cur = null;
                continue;
            }
            if ("rule-providers".equals(section)) {
                java.util.regex.Matcher em = entryRe.matcher(line);
                if (em.matches()) {
                    String name = yamlKey(em.group(1));
                    cur = new Json.Obj();
                    cur.put("name", name); cur.put("behavior", "");
                    cur.put("type", ""); cur.put("format", ""); cur.put("target", "");
                    byName.put(name, cur); out.add(cur);
                    continue;
                }
                if (cur != null) {
                    java.util.regex.Matcher fm = fieldRe.matcher(line);
                    if (fm.matches()) {
                        String k = fm.group(1), v = yamlKey(fm.group(2));
                        if ("<<".equals(k)) {
                            String anchor = v.replace("*", "").trim();
                            String b = anchors.get(anchor);
                            if (b == null) {
                                if (anchor.equalsIgnoreCase("Domain")) b = "domain";
                                else if (anchor.equalsIgnoreCase("IPCIDR")) b = "ipcidr";
                                else if (anchor.equalsIgnoreCase("Classical")) b = "classical";
                                else if (anchor.equalsIgnoreCase("Local")) b = "classical";
                            }
                            if (b != null && cur.s("behavior").isEmpty()) cur.put("behavior", b);
                            if (anchor.equalsIgnoreCase("Local") && cur.s("type").isEmpty())
                                cur.put("type", "file");
                        } else if ("behavior".equals(k) || "type".equals(k) || "format".equals(k)) {
                            cur.put(k, v);
                        } else if ("path".equals(k) && cur.s("format").isEmpty()) {
                            int dot = v.lastIndexOf('.');
                            if (dot > 0) cur.put("format", v.substring(dot + 1));
                        }
                    }
                }
            } else if ("rules".equals(section)) {
                java.util.regex.Matcher rm = ruleSetRe.matcher(line);
                if (rm.find()) targets.putIfAbsent(rm.group(1).trim(), rm.group(2).trim());
            }
        }
        for (Json.Obj o : out) {
            String t = targets.get(o.s("name"));
            if (t != null) o.put("target", t);
        }
        return out;
    }
    /** Returns Obj {count,up,down,byUser:[[k,v]..],byHost,byChain} top10 each. */
    public static Json.Obj aggregateConnections(List<Json.Obj> conns) {
        java.util.Map<String, Double> byUser = new java.util.LinkedHashMap<>();
        java.util.Map<String, Double> byHost = new java.util.LinkedHashMap<>();
        java.util.Map<String, Double> byChain = new java.util.LinkedHashMap<>();
        double up = 0, down = 0;
        if (conns != null) for (Json.Obj c : conns) {
            Json.Obj md = c.o("metadata");
            String u = md == null || md.s("inboundUser").isEmpty() ? "(本机)" : md.s("inboundUser");
            String h = md == null ? "?"
                : (!md.s("host").isEmpty() ? md.s("host")
                   : (!md.s("destinationIP").isEmpty() ? md.s("destinationIP") : "?"));
            String ch = c.a("chains") != null && !c.a("chains").isEmpty()
                ? str(c.a("chains").get(0)) : "?";
            double total = c.d("upload", 0) + c.d("download", 0);
            up += c.d("upload", 0); down += c.d("download", 0);
            byUser.merge(u, total, Double::sum);
            byHost.merge(h, total, Double::sum);
            byChain.merge(ch, total, Double::sum);
        }
        Json.Obj out = new Json.Obj();
        out.put("count", (double) (conns == null ? 0 : conns.size()));
        out.put("up", up); out.put("down", down);
        out.put("byUser", top10(byUser));
        out.put("byHost", top10(byHost));
        out.put("byChain", top10(byChain));
        return out;
    }
    private static Json.Arr top10(java.util.Map<String, Double> map) {
        List<java.util.Map.Entry<String, Double>> list = new ArrayList<>(map.entrySet());
        list.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));
        Json.Arr out = new Json.Arr();
        for (int i = 0; i < Math.min(10, list.size()); i++) {
            Json.Arr pair = new Json.Arr();
            pair.add(list.get(i).getKey()); pair.add(list.get(i).getValue());
            out.add(pair);
        }
        return out;
    }

    // ---------- payload (equivalent to panel buildFragments + buildPayload) ----------
    public static final class Fragments {
        public String auth = "", groups = "", providers = "", subscriptions = "",
            ruleLines = "", settings = "", dnshosts = "", hosts = "", expiry = "";
    }
    public static Fragments buildFragments(Json.Obj state, Json.Obj status, String today) {
        if (today == null) today = todayStr();
        List<Json.Obj> allUsers = objs(state, "users");
        List<Json.Obj> users = new ArrayList<>();
        for (Json.Obj u : allUsers)
            if (userActive(u, today) && !u.b("external", false)) users.add(u);
        List<Json.Obj> rules = new ArrayList<>();
        for (Json.Obj r : objs(state, "rules")) if (r.b("enabled", false)) rules.add(migrateRule(r));
        List<Json.Obj> subs = new ArrayList<>();
        for (Json.Obj x : objs(state, "subscriptions"))
            if (x.b("enabled", false)) subs.add(migrateSubscription(x));
        Json.Obj chain = state.o("chain") == null ? new Json.Obj() : state.o("chain");
        Fragments f = new Fragments();
        if (!users.isEmpty()) {
            StringBuilder sb = new StringBuilder("# >>> SurfingWebUI:auth\nauthentication:\n");
            for (int i = 0; i < users.size(); i++) {
                if (i > 0) sb.append("\n");
                sb.append("  - ").append(q(users.get(i).s("name") + ":" + users.get(i).s("password")));
            }
            sb.append("\n# <<< SurfingWebUI:auth\n"); // no skip-auth: 127.0.0.1 software must use its own account so IN-USER can assign its node
            f.auth = sb.toString();
        }
        Json.Obj chainProvider = null;
        if (chain.b("enabled", false)) {
            String cerr = validateChain(chain, state, status);
            if (!cerr.isEmpty()) throw new IllegalArgumentException("链式代理：" + cerr);
            for (Json.Obj x : subs) if (x.s("name").equals(chain.s("landingSub"))) {
                chainProvider = x.deepCopy();
                chainProvider.put("name", x.s("name") + "-chain");
                chainProvider.put("dialerProxy", chain.s("frontGroup"));
            }
        }
        List<Json.Obj> allSubs = new ArrayList<>(subs);
        if (chainProvider != null) allSubs.add(chainProvider);
        if (!allSubs.isEmpty()) {
            StringBuilder sb = new StringBuilder("  # >>> SurfingWebUI:subscriptions\n");
            for (int i = 0; i < allSubs.size(); i++) {
                if (i > 0) sb.append("\n");
                sb.append(subscriptionYaml(allSubs.get(i)));
            }
            sb.append("\n  # <<< SurfingWebUI:subscriptions\n");
            f.subscriptions = sb.toString();
        }
        boolean needFixed = false, needRound = false;
        Json.Obj userDefaults = state.o("userDefaults");
        if (userDefaults == null) {
            userDefaults = new Json.Obj();
            userDefaults.put("mode", "fixed"); userDefaults.put("group", "");
            userDefaults.put("action", "proxy");
        }
        if (userDefaults != null && !"direct".equals(userDefaults.s("action"))
                && !"reject".equals(userDefaults.s("action"))) {
            if ("round".equals(userDefaults.s("mode"))) needRound = true;
            else if (!"group".equals(userDefaults.s("mode"))) needFixed = true;
        }
        if (state.b("autoPortEnabled", false)) needFixed = true;
        for (Json.Obj u : allUsers) {
            if (!userActive(u, today) || !"proxy".equals(u.s("action").isEmpty() ? "proxy" : u.s("action")))
                continue;
            if ("fixed".equals(u.s("mode"))) needFixed = true;
            if ("round".equals(u.s("mode"))) needRound = true;
        }
        List<String> groupBlocks = new ArrayList<>();
        LinkedHashSet<String> prov = new LinkedHashSet<>();
        if (status != null && status.a("providers") != null)
            for (String p : status.a("providers").strs()) if (!p.isEmpty()) prov.add(p);
        for (Json.Obj x : subs) prov.add(x.s("name"));
        StringBuilder use = new StringBuilder("    use:\n");
        for (String p : prov) use.append("      - ").append(q(p)).append("\n");
        // Pinned-node users (auto-select): a provider node name is not a
        // valid rule target by itself (kernel: proxy not found), so wrap
        // it in a per-user select group filtered to exactly that node.
        java.util.Map<String, String> pinnedGroup = new java.util.HashMap<>();
        {
            java.util.Set<String> known = new java.util.HashSet<>();
            if (status != null && status.a("groups") != null)
                known.addAll(status.a("groups").strs());
            for (Json.Obj g : objs(state, "groups")) known.add(g.s("name"));
            for (Json.Obj u : allUsers) {
                if (!userActive(u, today)
                        || !("group".equals(u.s("mode")) || "node".equals(u.s("mode")))) continue;
                String g = u.s("group");
                if (g.isEmpty() || known.contains(g) || prov.isEmpty()) continue;
                String gn = "SurfingWebUI-用户-" + u.s("name");
                pinnedGroup.put(u.s("name"), gn);
                groupBlocks.add("  - name: " + q(gn)
                    + "\n    type: select\n" + use
                    + "    filter: " + q("(?i)^" + regexEscape(g) + "$"));
            }
        }
        if (needFixed || needRound) {
            if (prov.isEmpty())
                throw new IllegalArgumentException("没探测到 proxy-providers，无法建随机分配组；请先确认订阅已填好再刷新状态");
            // Avoid the main user's current node: allocation groups
            // exclude it so a software account never lands on the node
            // the phone itself is using (status.mainNode injected by
            // Store.applyState from the live controller chain).
            String mainNode = status == null ? "" : status.s("mainNode");
            java.util.LinkedHashSet<String> exclNodes = new java.util.LinkedHashSet<>();
            if (!mainNode.isEmpty()) exclNodes.add(mainNode);
            for (Json.Obj u : allUsers)
                if (("group".equals(u.s("mode")) || "node".equals(u.s("mode")))
                        && !u.s("group").isEmpty()) exclNodes.add(u.s("group"));
            StringBuilder exclPat = new StringBuilder();
            for (String n : exclNodes) {
                if (exclPat.length() > 0) exclPat.append("|");
                exclPat.append(regexEscape(n));
            }
            String excl = exclNodes.isEmpty() ? ""
                : "    exclude-filter: " + q("(?i)^(?:" + exclPat + ")$") + "\n";
            if (needFixed) groupBlocks.add("  - name: " + q("SurfingWebUI-固定随机")
                + "\n    type: load-balance\n    strategy: consistent-hashing\n    hash-key: in-user\n"
                + use + excl + "    url: https://www.gstatic.com/generate_204\n    interval: 300\n    lazy: true");
            if (needRound) groupBlocks.add("  - name: " + q("SurfingWebUI-轮流")
                + "\n    type: load-balance\n    strategy: round-robin\n"
                + use + excl + "    url: https://www.gstatic.com/generate_204\n    interval: 300\n    lazy: true");
        }
        if (!subs.isEmpty()) {
            StringBuilder sb = new StringBuilder("  - name: " + q("SurfingWebUI-订阅")
                + "\n    type: select\n    proxies:\n      - DIRECT\n    use:\n");
            for (int i = 0; i < subs.size(); i++) {
                if (i > 0) sb.append("\n");
                sb.append("      - ").append(q(subs.get(i).s("name")));
            }
            groupBlocks.add(sb.toString());
        }
        if (chainProvider != null) {
            groupBlocks.add("  - name: " + q("SurfingWebUI-链式")
                + "\n    type: select\n    proxies:\n      - DIRECT\n    use:\n      - "
                + q(chainProvider.s("name")));
        }
        for (Json.Obj g : objs(state, "groups")) {
            if (!g.b("enabled", true)) continue;
            String e = validateCustomGroup(g, state, status);
            if (!e.isEmpty())
                throw new IllegalArgumentException("策略组「" + (g.s("name").isEmpty() ? "?" : g.s("name")) + "」：" + e);
            groupBlocks.add(customGroupYaml(g));
        }
        if (!groupBlocks.isEmpty())
            f.groups = "  # >>> SurfingWebUI:groups\n" + String.join("\n", groupBlocks)
                + "\n  # <<< SurfingWebUI:groups\n";
        List<Json.Obj> linkRules = new ArrayList<>();
        for (Json.Obj r : rules) if ("link".equals(r.s("kind"))) linkRules.add(r);
        if (!linkRules.isEmpty()) {
            StringBuilder sb = new StringBuilder("  # >>> SurfingWebUI:providers\n");
            for (int i = 0; i < linkRules.size(); i++) {
                Json.Obj r = linkRules.get(i);
                if (!r.s("name").matches("^[A-Za-z0-9_-]{1,48}$"))
                    throw new IllegalArgumentException("规则名只能用字母、数字、_、-：" + r.s("name"));
                if (!r.s("url").matches("^https?://[^\\s\"']+$"))
                    throw new IllegalArgumentException("规则链接必须是 http/https 且不含空格引号：" + r.s("name"));
                if (i > 0) sb.append("\n");
                String ext = "mrs".equals(r.s("format")) ? "mrs" : r.s("format");
                sb.append("  ").append(r.s("name")).append(":\n    type: http\n    behavior: ")
                  .append(r.s("behavior")).append("\n    format: ").append(r.s("format"))
                  .append("\n    url: ").append(q(r.s("url")))
                  .append("\n    path: ").append(q("./ruleset/surfing-webui-" + r.s("name") + "." + ext))
                  .append("\n    interval: ").append((long) r.d("interval", 0));
            }
            sb.append("\n  # <<< SurfingWebUI:providers\n");
            f.providers = sb.toString();
        }
        List<String> lines = new ArrayList<>();
        for (Json.Obj u : allUsers) {
            String target;
            if (!userActive(u, today)) {
                if (!u.b("external", false)) continue;
                target = "REJECT";
            } else if ("direct".equals(u.s("action"))) target = "DIRECT";
            else if ("reject".equals(u.s("action"))) target = "REJECT";
            else target = "fixed".equals(u.s("mode")) ? "SurfingWebUI-固定随机"
                : "round".equals(u.s("mode")) ? "SurfingWebUI-轮流"
                : pinnedGroup.getOrDefault(u.s("name"), u.s("group"));
            if (target == null || target.isEmpty())
                throw new IllegalArgumentException("用户「" + u.s("name") + "」选了指定组但没选策略组");
            if (!u.s("ip").isEmpty()) {
                String cidr = u.s("ip") + (u.s("ip").contains(":") ? "/128" : "/32");
                lines.add("  - " + q("SRC-IP-CIDR," + cidr + "," + target));
            } else {
                lines.add("  - " + q("IN-USER," + u.s("name") + "," + target));
            }
        }
        if (state.b("autoPortEnabled", false)) {
            int ap = parsePort(state.get("autoPort"));
            if (ap == 0) ap = 7891;
            lines.add("  - " + q("IN-PORT," + ap + ",SurfingWebUI-固定随机"));
        }
        // Total mode for everyone else coming in on the mixed port
        // without an account (LAN devices): without this they fell
        // through to the split rules and the user total mode never took
        // effect. The port is the actual mixed-port (explicit pending
        // change, else status/config, else state), never a hard-coded
        // guess: a wrong IN-PORT silently disables user allocation
        // after a port change, so unknown port fails loudly (P0-7).
        if (userDefaults != null) {
            String dt;
            if ("direct".equals(userDefaults.s("action"))) dt = "DIRECT";
            else if ("reject".equals(userDefaults.s("action"))) dt = "REJECT";
            else if ("round".equals(userDefaults.s("mode"))) dt = "SurfingWebUI-轮流";
            else if ("group".equals(userDefaults.s("mode"))) dt = userDefaults.s("group");
            else dt = "SurfingWebUI-固定随机";
            if (dt != null && !dt.isEmpty()) {
                int inPort = knownMixedPort(state, status);
                if (inPort <= 0)
                    throw new IllegalArgumentException(
                        "读不到实际 mixed-port，已停止生成 IN-PORT 总模式规则"
                        + "以防写错端口导致用户分节点静默失效；"
                        + "请刷新状态或检查 config.yaml 的 mixed-port 后重试");
                lines.add("  - " + q("IN-PORT," + inPort + "," + dt));
            }
        }
        for (Json.Obj r : rules) {
            if ("existing".equals(r.s("kind")) && "自定义规则".equals(r.s("name")))
                continue; // locked to 特殊地址 in config, never override
            if ("proxy".equals(r.s("action")) && (r.s("group").isEmpty() || r.s("group").contains(",")))
                throw new IllegalArgumentException("规则「" + describeRule(r) + "」选了走代理但没选策略组");
            if ("manual".equals(r.s("kind"))) {
                String[] c = cleanManualValue(r.s("type"), r.s("value"));
                if (c[2] != null)
                    throw new IllegalArgumentException("规则「" + describeRule(r) + "」：" + c[2]);
            }
            lines.add("  - " + q(ruleLine(r)));
        }
        if (!lines.isEmpty())
            f.ruleLines = "  # >>> SurfingWebUI:rules\n" + String.join("\n", lines)
                + "\n  # <<< SurfingWebUI:rules\n";
        List<String> expiryRows = new ArrayList<>();
        for (Json.Obj u : allUsers)
            if (!u.s("expiresAt").isEmpty()) expiryRows.add(u.s("name") + "\t" + u.s("expiresAt"));
        f.expiry = expiryRows.isEmpty() ? "" : String.join("\n", expiryRows) + "\n";
        f.settings = settingsLines(state, status);
        Json.Obj d = state.o("dns") == null ? new Json.Obj() : state.o("dns");
        f.dnshosts = "dns_nameserver=" + d.s("nameserver") + "\ndns_fallback=" + d.s("fallback")
            + "\ndns_fakeip_filter=" + d.s("fakeipFilter") + "\n";
        List<Json.Obj> hostRows = new ArrayList<>();
        for (Json.Obj h : objs(state, "hosts")) if (h.b("enabled", true)) hostRows.add(h);
        for (Json.Obj h : hostRows) {
            String e = validateHost(h);
            if (!e.isEmpty())
                throw new IllegalArgumentException("Hosts「" + (h.s("domain").isEmpty() ? "?" : h.s("domain")) + "」：" + e);
        }
        if (!hostRows.isEmpty()) {
            StringBuilder sb = new StringBuilder("  # >>> SurfingWebUI:hosts\n");
            for (int i = 0; i < hostRows.size(); i++) {
                if (i > 0) sb.append("\n");
                sb.append("  ").append(q(hostRows.get(i).s("domain")))
                  .append(": ").append(q(hostRows.get(i).s("ip")));
            }
            sb.append("\n  # <<< SurfingWebUI:hosts\n");
            f.hosts = sb.toString();
        }
        return f;
    }
    public static String buildPayload(Json.Obj state, Json.Obj status) {
        // Merge old config values (from status; Store.applyState first
        // refreshes status from config.yaml) so unshown settings in the
        // serialized state reflect reality instead of defaults (P0-9).
        Json.Obj st = mergeConfigIntoState(state, status, null);
        if (!objs(st, "users").isEmpty()) st.put("allowEmptyAuth", false);
        // panel maps rules through migrateRule before serializing state
        if (st.a("rules") != null) {
            Json.Arr rules = new Json.Arr();
            for (Json.Obj r : st.a("rules").objs()) rules.add(migrateRule(r));
            st.put("rules", rules);
        }
        Fragments f = buildFragments(st, status, null);
        return "===STATE===\n" + Json.write(st) + "\n===AUTH===\n" + f.auth
            + "===GROUPS===\n" + f.groups + "===PROVIDERS===\n" + f.providers
            + "===SUBSCRIPTIONS===\n" + f.subscriptions
            + "===RULES===\n" + f.ruleLines + "===EXPIRY===\n" + f.expiry
            + "===DNSHOSTS===\n" + f.dnshosts + "===HOSTS===\n" + f.hosts
            + "===SETTINGS===\n" + f.settings;
    }

    // ---------- misc helpers ----------
    public static String genPassword(int n) {
        String cs = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789";
        java.security.SecureRandom rnd = new java.security.SecureRandom();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < (n <= 0 ? 16 : n); i++) sb.append(cs.charAt(rnd.nextInt(cs.length())));
        return sb.toString();
    }
    /** Human uptime: 45秒 / 15分30秒 / 2小时15分 / 3天2小时. */
    public static String formatUptime(long seconds) {
        if (seconds < 0) return "";
        long d = seconds / 86400, h = seconds % 86400 / 3600;
        long m = seconds % 3600 / 60, s = seconds % 60;
        if (d > 0) return d + "天" + h + "小时";
        if (h > 0) return h + "小时" + m + "分";
        if (m > 0) return m + "分" + s + "秒";
        return s + "秒";
    }
    /**
     * Kernel runtime from /proc snapshots (no streaming /memory or
     * /traffic endpoint): /proc/uptime first field, /proc/<pid>/stat
     * starttime (field 22, clock ticks since boot) and VmRSS from
     * /proc/<pid>/status. Returns Obj {uptimeSeconds, uptime,
     * memoryRssBytes, memory} with only the values that could be read.
     */
    public static Json.Obj parseKernelRuntime(String procUptime, String procStat,
                                              String procStatus, long clkTck) {
        Json.Obj out = new Json.Obj();
        try {
            double bootUptime = Double.parseDouble(
                procUptime.trim().split("\\s+")[0]);
            int close = procStat.lastIndexOf(')');
            if (close >= 0 && clkTck > 0) {
                // Tokens after comm: state is field 3, starttime field 22.
                String[] f = procStat.substring(close + 1).trim().split("\\s+");
                long startTicks = Long.parseLong(f[22 - 3]);
                long elapsed = Math.round(bootUptime - (double) startTicks / clkTck);
                if (elapsed >= 0) {
                    out.put("uptimeSeconds", (double) elapsed);
                    out.put("uptime", formatUptime(elapsed));
                }
            }
        } catch (Exception ignored) {}
        if (procStatus != null) {
            java.util.regex.Matcher m = Pattern.compile(
                "(?m)^VmRSS:[ \t]*(\\d+)[ \t]*kB").matcher(procStatus);
            if (m.find()) {
                double bytes = Double.parseDouble(m.group(1)) * 1024.0;
                out.put("memoryRssBytes", bytes);
                out.put("memory", bytes);
            }
        }
        return out;
    }
    public static String humanBytes(double bytes) {
        if (bytes < 1024) return (long) bytes + " B";
        String[] units = {"KB", "MB", "GB", "TB"};
        double v = bytes;
        int i = -1;
        while (v >= 1024 && i < units.length - 1) { v /= 1024; i++; }
        return String.format(Locale.ROOT, "%.1f %s", v, units[i]);
    }
    /** Extract first http(s) URL that looks like a subscription/rule link from clipboard text. */
    public static String extractLink(String text) {
        if (text == null) return "";
        java.util.regex.Matcher m = Pattern.compile("https?://[^\\s\"'<>]+").matcher(text);
        return m.find() ? m.group() : "";
    }
    /** Parse clash://install-config?url= / surfing://install-config?url= / surfing://import?url= */
    public static String parseInstallConfigUrl(String uri) {
        if (uri == null) return "";
        java.util.regex.Matcher m = Pattern.compile("[?&]url=([^&]+)").matcher(uri);
        if (!m.find()) return "";
        try { return java.net.URLDecoder.decode(m.group(1), "UTF-8"); }
        catch (Exception e) { return m.group(1); }
    }
}
