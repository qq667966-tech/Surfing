package com.qq667966.surfingallinone;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.LinkedHashSet;
import java.util.Set;

/** App-local preferences (not part of shared state.json) + shared actions
 *  used by MainActivity, tiles, notification, widget and automation. */
public final class Store {
    private Store() {}
    private static final String PREF = "surfing_allinone";

    public static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }
    public static boolean getBool(Context c, String k, boolean def) {
        return prefs(c).getBoolean(k, def);
    }
    public static void putBool(Context c, String k, boolean v) {
        prefs(c).edit().putBoolean(k, v).apply();
    }
    public static String getStr(Context c, String k, String def) {
        return prefs(c).getString(k, def);
    }
    public static void putStr(Context c, String k, String v) {
        prefs(c).edit().putString(k, v).apply();
    }
    public static Set<String> favorites(Context c) {
        return new LinkedHashSet<>(prefs(c).getStringSet("favorites", new LinkedHashSet<>()));
    }
    public static void setFavorite(Context c, String name, boolean fav) {
        Set<String> s = favorites(c);
        if (fav) s.add(name); else s.remove(name);
        prefs(c).edit().putStringSet("favorites", s).apply();
    }

    // ---- shared state access (root backend) ----
    /**
     * Backend status enriched for the UI (P1): mixedPort parsed/validated
     * (mixedPortInt, 0 = unknown; mixedPort string kept for compatibility),
     * plus real kernel uptime/memory from /proc (uptime text, uptimeSeconds,
     * memory/memoryRssBytes in bytes) when running. No streaming endpoints.
     */
    /** 首启授权引导：真发起 su 请求触发管理器弹窗，回读 uid 确认。 */
    public static String requestRoot() throws Exception {
        Root.Result r = Root.su("id -u", 60);
        if (r.out.trim().startsWith("0")) return "root 已授权，状态已刷新";
        throw new Exception("未授予 root：请在授权弹窗点「允许」，或去 SukiSU「超级用户」列表开启本 App 后重试");
    }
    /** 透明代理方式 TPROXY/REDIRECT/MIXED（box.config proxy_method）。 */
    public static String proxyMethod() throws Exception {
        Root.Result r = Root.su("grep -m1 '^proxy_method=' /data/adb/box_bll/scripts/box.config");
        String v = r.out.trim().replace("proxy_method=", "").replace("\"", "").trim();
        if (v.isEmpty()) throw new Exception("未读到 proxy_method，可能未授予 root");
        return v;
    }
    public static String setProxyMethod(String method) throws Exception {
        if (!method.equals("TPROXY") && !method.equals("REDIRECT") && !method.equals("MIXED"))
            throw new Exception("代理方式不合法：" + method);
        Root.su("CFG=/data/adb/box_bll/scripts/box.config; cp \"$CFG\" \"$CFG.appbak\"; "
            + "sed -i 's/^proxy_method=.*/proxy_method=\"" + method + "\"/' \"$CFG\"");
        if (!method.equals(proxyMethod())) throw new Exception("写入后回读不一致，已保留备份");
        return "透明代理方式已改为 " + method + "（回读确认），重启服务生效";
    }
    /** UID 应用断网名单 block.list（box.block 维护）。 */
    public static java.util.List<String> blockList() throws Exception {
        Root.Result r = Root.su("cat /data/adb/box_bll/block.list 2>/dev/null");
        java.util.List<String> out = new java.util.ArrayList<>();
        for (String l : r.out.split("\n")) { String s = l.trim(); if (!s.isEmpty()) out.add(s); }
        return out;
    }
    public static String setBlocked(String pkg, boolean block) throws Exception {
        if ("com.mobiletools.systemhelper".equals(pkg) && !block)
            throw new Exception("默认锁定项不能移除");
        if (!pkg.matches("[A-Za-z0-9_.]+")) throw new Exception("包名不合法");
        Root.su("sh /data/adb/box_bll/scripts/box.block " + (block ? "add " : "del ") + pkg
            + "; sh /data/adb/box_bll/scripts/box.block reload");
        boolean has = blockList().contains(pkg);
        if (has != block) throw new Exception("断网名单回读不一致，请重试");
        return block ? "已断网：" + pkg : "已恢复联网：" + pkg;
    }
    public static Json.Obj loadStatus() throws Exception {
        Json.Obj status = Root.backend("status");
        int port = Logic.parsePort(status.get("mixedPort"));
        status.put("mixedPortInt", (double) port);
        status.put("mixedPortValid", port > 0);
        Json.Obj cfg = status.o("config");
        if (cfg != null && port > 0 && Logic.parsePort(cfg.get("mixedPort")) <= 0)
            cfg.put("mixedPort", String.valueOf(port));
        status.put("uptime", "");
        status.put("uptimeSeconds", 0.0);
        status.put("memory", 0.0);
        status.put("memoryRssBytes", 0.0);
        if (status.b("running", false)) {
            try {
                Json.Obj rt = kernelRuntime();
                for (java.util.Map.Entry<String, Object> e : rt.entrySet())
                    status.put(e.getKey(), e.getValue());
            } catch (Exception ignored) {
                // Runtime unknown stays empty/0; UI must not show fake values.
            }
        }
        return status;
    }
    /** Actual mixed-port from status/state, 0 when unknown (see Logic). */
    public static int mixedPort(Json.Obj status, Json.Obj state) {
        return Logic.knownMixedPort(state, status);
    }
    /** Settings-relevant old values parsed fresh from config.yaml. */
    public static Json.Obj loadConfigSettings() throws Exception {
        return Logic.parseConfigSettings(loadConfigText());
    }
    /** Actual mixed-port read fresh from config.yaml; throws when the
     *  config cannot be read or has no mixed-port/port (明示, no guessing). */
    public static int loadMixedPort() throws Exception {
        int port = Logic.parsePort(loadConfigSettings().get("mixedPort"));
        if (port <= 0)
            throw new Exception("config.yaml 里没读到 mixed-port，无法确认实际端口");
        return port;
    }
    /**
     * Real kernel runtime from /proc: pid file (verified against cmdline,
     * pidof fallback), /proc/uptime + /proc/<pid>/stat starttime for
     * uptime, VmRSS from /proc/<pid>/status for memory. Returns Obj with
     * pid/uptime/uptimeSeconds/memory/memoryRssBytes for what was read;
     * empty Obj when the kernel process is not found.
     */
    public static Json.Obj kernelRuntime() throws Exception {
        String script =
            "PID=$(cat /data/adb/box_bll/run/clash.pid 2>/dev/null); "
            + "case \"$PID\" in ''|*[!0-9]*) PID=\"\";; esac; "
            + "if [ -n \"$PID\" ] && [ ! -d \"/proc/$PID\" ]; then PID=\"\"; fi; "
            + "if [ -z \"$PID\" ]; then "
            + "for p in $(pidof clash 2>/dev/null); do PID=$p; break; done; fi; "
            + "if [ -z \"$PID\" ]; then echo PID=; exit 0; fi; "
            + "CMD=$(tr '\\0' ' ' < /proc/$PID/cmdline 2>/dev/null); "
            + "case \"$CMD\" in *clash*|*mihomo*) ;; *) echo PID=; exit 0;; esac; "
            + "echo PID=$PID; "
            + "echo CLK=$(getconf CLK_TCK 2>/dev/null || echo 100); "
            + "echo UPTIME=$(cat /proc/uptime 2>/dev/null); "
            + "echo STAT=$(cat /proc/$PID/stat 2>/dev/null); "
            + "grep -E '^VmRSS:' /proc/$PID/status 2>/dev/null";
        Root.Result r = Root.su(script);
        Json.Obj out = new Json.Obj();
        String pid = "", uptime = "", stat = "", statusText = "";
        long clk = 100;
        for (String line : r.out.split("\n")) {
            if (line.startsWith("PID=")) pid = line.substring(4).trim();
            else if (line.startsWith("CLK=")) {
                try { clk = Long.parseLong(line.substring(4).trim()); }
                catch (Exception ignored) {}
            } else if (line.startsWith("UPTIME=")) uptime = line.substring(7);
            else if (line.startsWith("STAT=")) stat = line.substring(5);
            else if (line.startsWith("VmRSS:")) statusText = line;
        }
        if (pid.isEmpty()) return out;
        Json.Obj rt = Logic.parseKernelRuntime(uptime, stat, statusText, clk);
        out.putAll(rt);
        try { out.put("pid", (double) Long.parseLong(pid)); }
        catch (Exception ignored) {}
        return out;
    }
    public static Json.Obj loadState() throws Exception {
        // backend get-state prints the raw state JSON (no ok wrapper)
        Root.Result r = Root.su(Root.BACKEND + " get-state");
        String text = r.out.trim();
        if (text.isEmpty()) throw new Exception("读取状态失败，可能未授予 root 权限或模块未安装");
        return Logic.migrateState(Json.parseObj(text));
    }
    public static String loadConfigText() throws Exception {
        Root.Result r = Root.su("cat /data/adb/box_bll/clash/config.yaml");
        if (r.out.trim().isEmpty())
            throw new Exception("读取 config.yaml 失败，可能未授予 root 权限或模块未安装");
        return r.out;
    }
    /** Built-in templates: rule-providers already in config.yaml. */
    public static java.util.List<Json.Obj> loadExistingTemplates() throws Exception {
        return Logic.parseExistingTemplates(loadConfigText());
    }
    /**
     * Edit/delete an existing proxy-providers slot in place (the region the
     * module backs up/restores on update). Name/url travel base64; backup
     * kept at config.yaml.appbak. Returns reload note for honest feedback.
     */
    public static String editExistingSubscription(String name, String url, boolean delete)
            throws Exception {
        return editExistingSubscription(name, url, delete, -1);
    }
    /** intervalSec >0 writes explicit interval (overrides anchor), 0 removes
     *  explicit interval back to anchor default, -1 leaves untouched. */
    public static String editExistingSubscription(String name, String url, boolean delete,
                                                  long intervalSec) throws Exception {
        String script =
            "CFG=/data/adb/box_bll/clash/config.yaml; "
            + "NAME=$(printf %s '" + Root.b64(name) + "' | base64 -d); "
            + "URL=$(printf %s '" + Root.b64(url == null ? "" : url) + "' | base64 -d); "
            + "DEL=" + (delete ? "1" : "0") + "; INT=" + intervalSec + "; "
            + "cp \"$CFG\" \"$CFG.appbak\" || exit 3; "
            + "NAME=\"$NAME\" URL=\"$URL\" DEL=\"$DEL\" INT=\"$INT\" awk '"
            + "BEGIN{name=ENVIRON[\"NAME\"]; url=ENVIRON[\"URL\"]; del=ENVIRON[\"DEL\"]; intv=ENVIRON[\"INT\"]+0}"
            + " /^proxy-providers:/{sec=1; print; next}"
            + " sec && /^[^ #]/{sec=0; inblk=0}"
            + " sec && /^  [^ #]/{line=$0; sub(/^  /,\"\",line); sub(/:.*/,\"\",line);"
            + " gsub(/\"/,\"\",line);"
            + " inblk=(line==name); if(inblk){found=1; if(del) next} print; next}"
            + " inblk && del{next}"
            + " inblk && /^    interval:/{if(intv<0){print; next} if(intv>0 && !idone){print \"    interval: \" intv; idone=1} next}"
            + " inblk && /^    url:/{print \"    url: \\\"\" url \"\\\"\"; done=1;"
            + " if(intv>0 && !idone){print \"    interval: \" intv; idone=1} next}"
            + " {print}"
            + " END{if(!found) exit 4; if(!del && !done) exit 5}"
            + "' \"$CFG\" > \"$CFG.apptmp\" && mv \"$CFG.apptmp\" \"$CFG\"";
        Root.Result r = Root.su(script);
        if (r.code != 0) {
            Root.su("cp /data/adb/box_bll/clash/config.yaml.appbak "
                + "/data/adb/box_bll/clash/config.yaml 2>/dev/null");
            throw new Exception(r.code == 4 ? "配置里没找到订阅「" + name + "」"
                : r.code == 5 ? "订阅「" + name + "」没有 url 行，无法编辑链接"
                : "写入配置失败（code=" + r.code + "），已恢复备份");
        }
        // Read back: the slot must now carry exactly the saved URL
        // (or be gone, when deleting) before we claim success.
        if (!delete) {
            boolean found = false;
            for (Json.Obj s : Logic.parseSubscriptions(loadConfigText())) {
                if (name.equals(s.s("name"))) {
                    found = url != null && url.equals(s.s("url"))
                        && (intervalSec < 0 || (long) s.d("interval", 0) == intervalSec);
                    break;
                }
            }
            if (!found) {
                Root.su("cp /data/adb/box_bll/clash/config.yaml.appbak "
                    + "/data/adb/box_bll/clash/config.yaml 2>/dev/null");
                throw new Exception("保存后读回校验失败，已恢复备份，请重试");
            }
        }
        try {
            Root.backend("reload");
        } catch (Exception e) {
            return "已保存并读回校验，控制器不通未热重载，重启服务生效";
        }
        if (delete) return "已热重载";
        // New link must actually fetch: trigger provider update and
        // read back node count / update time.
        try {
            return "已热重载，" + refreshSubscription(name);
        } catch (Exception e) {
            return "已保存并热重载，但刷新拉取失败：" + e.getMessage();
        }
    }
    /** Refresh one subscription via controller and read back the result:
     *  PUT triggers the fetch, then poll the provider until updatedAt
     *  moves (or nodes appear) so success means nodes really updated. */
    public static String refreshSubscription(String name) throws Exception {
        String beforeAt = "";
        int beforeCnt = -1;
        try {
            Json.Obj p = Root.api("GET", "/providers/proxies/" + Root.enc(name), null);
            beforeAt = p.s("updatedAt");
            beforeCnt = p.a("proxies") == null ? 0 : p.a("proxies").size();
        } catch (Exception ignored) {}
        try {
            Root.api("PUT", "/providers/proxies/" + Root.enc(name), null);
        } catch (Exception e) {
            throw new Exception("刷新失败，控制器不通或服务未运行：" + e.getMessage());
        }
        long deadline = System.currentTimeMillis() + 25000;
        String lastAt = beforeAt;
        int lastCnt = beforeCnt;
        while (System.currentTimeMillis() < deadline) {
            try {
                Json.Obj p = Root.api("GET", "/providers/proxies/" + Root.enc(name), null);
                lastAt = p.s("updatedAt");
                lastCnt = p.a("proxies") == null ? 0 : p.a("proxies").size();
                if (!lastAt.isEmpty() && !lastAt.equals(beforeAt) && lastCnt > 0) {
                    return "订阅「" + name + "」已更新：" + lastCnt + " 个节点";
                }
                if (beforeCnt < 0 && lastCnt > 0) {
                    return "订阅「" + name + "」已更新：" + lastCnt + " 个节点";
                }
            } catch (Exception ignored) {}
            Thread.sleep(1000);
        }
        if (lastCnt > 0 && !lastAt.isEmpty() && lastAt.equals(beforeAt)) {
            return "订阅「" + name + "」已触发更新，节点 " + lastCnt
                + " 个（更新时间未变化，可能源站无新内容）";
        }
        throw new Exception("刷新已触发但 25 秒内未读到新节点，请检查订阅链接或网络");
    }
    /**
     * Apply state: merge old config values first (P0-9), then payload ->
     * backend apply (merge + backup + hot reload). Unshown TUN/DNS/log/
     * port/etc. settings take the current config.yaml values (fresh read,
     * status.config fallback) and are emitted empty in the fragment, so
     * saving can never overwrite them with defaults or downgrade log-level;
     * only explicitly marked settings are written. The IN-PORT total-mode
     * rule uses the actual mixed-port from that same config read (P0-7).
     */
    public static Json.Obj applyState(Json.Obj state, Json.Obj status) throws Exception {
        Json.Obj st = state == null ? new Json.Obj() : state.deepCopy();
        Json.Obj stStatus = status == null ? new Json.Obj() : status;
        String configText = null;
        String configError = "";
        try {
            configText = loadConfigText();
        } catch (Exception e) {
            configError = e.getMessage() == null ? "" : e.getMessage();
        }
        if (configText != null) {
            // Refresh status from the fresh config so every consumer
            // (merge, IN-PORT, main-node chain) sees actual values.
            Json.Obj cfgSettings = Logic.parseConfigSettings(configText);
            int port = Logic.parsePort(cfgSettings.get("mixedPort"));
            if (port > 0) stStatus.put("mixedPort", String.valueOf(port));
            Json.Obj cfg = stStatus.o("config");
            if (cfg == null) { cfg = new Json.Obj(); stStatus.put("config", cfg); }
            for (java.util.Map.Entry<String, Object> e : cfgSettings.entrySet()) {
                Object v = e.getValue();
                cfg.put(e.getKey(), v instanceof Boolean ? v.toString()
                    : v instanceof Number
                        ? String.valueOf(((Number) v).intValue())
                        : String.valueOf(v));
            }
            st = Logic.mergeConfigIntoState(st, stStatus, configText);
        } else {
            // Config unreadable: unshown settings still emit empty
            // (backend keeps old values); IN-PORT port comes from status
            // or buildPayload fails loudly instead of guessing.
            st = Logic.mergeConfigIntoState(st, stStatus, null);
        }
        // Inject the main user's live node (resolve 总模式 chain) so
        // per-software allocation groups can exclude it.
        try {
            Json.Obj proxies = Root.api("GET", "/proxies", null).o("proxies");
            if (proxies != null) {
                String cur = "总模式";
                for (int i = 0; i < 5; i++) {
                    Json.Obj g = proxies.o(cur);
                    if (g == null || g.s("now").isEmpty()) break;
                    cur = g.s("now");
                }
                if (!cur.equals("总模式")) stStatus.put("mainNode", cur);
            }
        } catch (Exception ignored) { }
        String payload;
        try {
            payload = Logic.buildPayload(st, stStatus);
        } catch (IllegalArgumentException e) {
            if (!configError.isEmpty())
                throw new Exception(e.getMessage()
                    + "（读取 config.yaml 失败：" + configError + "）");
            throw e;
        }
        Json.Obj r = Root.backend("apply", Root.b64(payload));
        Root.clearSecretCache();
        return r;
    }

    // ---- replacement basics: app filter / wifi / backup / connections ----
    private static String normalizePackage(String raw) {
        if (raw == null) return "";
        // Backend stores "0:<pkg>"; the UI works with plain package names.
        return raw.trim().replaceFirst("^[0-9]+:", "");
    }
    /**
     * Load app filter with shape validation (P0-5): a malformed/empty
     * backend reply throws instead of looking like an empty list, so the
     * UI can keep saving disabled. Packages are normalized to plain names
     * (backend "0:" prefix stripped) and de-duplicated.
     */
    public static Json.Obj loadAppFilter() throws Exception {
        Json.Obj r = Root.backend("appfilter-get");
        String mode = r.s("mode");
        if (mode.equals("off")) {
            // Master switch off: backend keeps saved mode in savedMode.
            String saved = r.s("savedMode");
            r.put("mode", (saved.equals("whitelist") || saved.equals("core"))
                ? saved : "blacklist");
            r.put("enabled", false);
            mode = r.s("mode");
        } else if (!r.b("enabled", true)) {
            r.put("enabled", false);
        } else {
            r.put("enabled", true);
        }
        if (!mode.equals("blacklist") && !mode.equals("whitelist")
                && !mode.equals("core"))
            throw new Exception("读取应用过滤失败：后端返回模式不合法「" + mode + "」");
        if (r.a("packages") == null)
            throw new Exception("读取应用过滤失败：后端未返回名单，已禁止保存以防清名单");
        java.util.LinkedHashSet<String> pkgs = new java.util.LinkedHashSet<>();
        for (String raw : r.a("packages").strs()) {
            String pkg = normalizePackage(raw);
            if (!pkg.isEmpty()) pkgs.add(pkg);
        }
        Json.Arr arr = new Json.Arr();
        for (String pkg : pkgs) arr.add(pkg);
        r.put("packages", arr);
        r.put("count", (double) pkgs.size());
        return r;
    }
    public static String saveAppFilter(String mode, java.util.List<String> packages)
            throws Exception {
        return saveAppFilter(mode, packages, false);
    }
    /**
     * Save app filter with anti-clear guard (P0-5, Store layer): the
     * current list is re-read first; if that read fails, or the new list
     * is empty while the current one is not (and allowClear is false),
     * saving is refused with an explicit error and nothing is written.
     * Intentional clearing must pass allowClear=true after UI confirm.
     * Package names are validated, never silently dropped or altered.
     */
    public static String saveAppFilter(String mode, java.util.List<String> packages,
                                       boolean allowClear) throws Exception {
        return saveAppFilter(mode, packages, allowClear, true);
    }
    public static String saveAppFilter(String mode, java.util.List<String> packages,
                                       boolean allowClear, boolean enabled) throws Exception {
        if (mode == null || (!mode.equals("blacklist") && !mode.equals("whitelist")
                && !mode.equals("core")))
            throw new Exception("应用过滤模式不合法：" + mode);
        if (packages == null)
            throw new Exception("应用过滤名单为空对象，已拒绝保存以防清名单");
        java.util.LinkedHashSet<String> clean = new java.util.LinkedHashSet<>();
        for (String raw : packages) {
            String pkg = normalizePackage(raw);
            if (pkg.isEmpty()) continue;
            if (!pkg.matches("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+$"))
                throw new Exception("包名不合法：「" + raw + "」，未保存");
            clean.add(pkg);
        }
        Json.Obj current;
        try {
            current = loadAppFilter();
        } catch (Exception e) {
            throw new Exception("读取现有应用过滤失败，已停止保存以防清空名单："
                + e.getMessage());
        }
        int currentCount = current.a("packages") == null
            ? 0 : current.a("packages").size();
        if (clean.isEmpty() && currentCount > 0 && !allowClear)
            throw new Exception("新名单为空但现有名单有 " + currentCount
                + " 个应用，已拒绝保存以防误清；确要清空请在界面确认清空后再保存");
        StringBuilder sb = new StringBuilder();
        for (String pkg : clean) sb.append("0:").append(pkg).append("\n");
        Json.Obj r = Root.backend("appfilter-set", mode, Root.b64(sb.length() == 0 ? "\n" : sb.toString()),
            enabled ? "on" : "off");
        // Read-back verify from the backend's post-write reply.
        if (r.a("packages") == null)
            throw new Exception("应用过滤保存后读回校验失败：后端未返回名单");
        java.util.Set<String> back = new java.util.LinkedHashSet<>();
        for (String raw : r.a("packages").strs()) {
            String pkg = normalizePackage(raw);
            if (!pkg.isEmpty()) back.add(pkg);
        }
        String backMode = r.s("mode").equals("off") ? r.s("savedMode") : r.s("mode");
        if (!mode.equals(backMode) || r.b("enabled", true) != enabled || !back.equals(clean))
            throw new Exception("应用过滤保存后读回不一致（模式 " + r.s("mode")
                + "，名单 " + back.size() + " 个），请重新读取确认");
        return "应用过滤已保存（" + (enabled ? mode : "总开关已关闭") + "，" + clean.size()
            + " 个应用，重启服务生效）";
    }
    private static final String[] WIFI_KEYS = {"enable_ssid_filter",
        "enable_mac_filter", "use_wifi_list_mode", "blacklist_wifi_ssids",
        "whitelist_wifi_ssids", "blacklist_wifi_macs", "whitelist_wifi_macs",
        "enable_ap_proxy"};
    private static String unquoteBoxValue(String raw) {
        String v = raw == null ? "" : raw.trim();
        if (v.length() >= 2 && v.startsWith("\"") && v.endsWith("\"")) {
            String inner = v.substring(1, v.length() - 1);
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < inner.length(); i++) {
                char c = inner.charAt(i);
                if (c == '\\' && i + 1 < inner.length()
                        && "\"$`\\".indexOf(inner.charAt(i + 1)) >= 0) {
                    sb.append(inner.charAt(i + 1));
                    i++;
                } else sb.append(c);
            }
            return sb.toString();
        }
        if (v.length() >= 2 && v.startsWith("'") && v.endsWith("'"))
            return v.substring(1, v.length() - 1);
        return v;
    }
    /**
     * WiFi SSID/MAC filter + hotspot proxy keys from box.config.
     * Throws when box.config is missing/unreadable or contains none of
     * the keys (no fake "loaded with defaults"); presentKeys/missingKeys
     * arrays tell the UI exactly which keys exist. Values are returned
     * exactly as stored (shell escapes undone, nothing stripped).
     */
    public static Json.Obj loadWifiFilter() throws Exception {
        Root.Result r = Root.su(
            "CFG=/data/adb/box_bll/scripts/box.config; "
            + "if [ ! -f \"$CFG\" ]; then echo __MISSING_FILE__; exit 3; fi; "
            + "grep -E '^(enable_ssid_filter|enable_mac_filter|"
            + "use_wifi_list_mode|blacklist_wifi_ssids|whitelist_wifi_ssids|"
            + "blacklist_wifi_macs|whitelist_wifi_macs|enable_ap_proxy)=' "
            + "\"$CFG\"; echo __GREP_RC__=$?");
        if (r.out.contains("__MISSING_FILE__"))
            throw new Exception("读取 WiFi 过滤失败：box.config 不存在，模块可能未安装");
        Json.Obj o = new Json.Obj();
        for (String line : r.out.split("\n")) {
            int i = line.indexOf('=');
            if (i > 0 && !line.startsWith("__"))
                o.put(line.substring(0, i), unquoteBoxValue(line.substring(i + 1)));
        }
        Json.Arr present = new Json.Arr(), missing = new Json.Arr();
        for (String k : WIFI_KEYS)
            (o.get(k) != null ? present : missing).add(k);
        if (present.isEmpty())
            throw new Exception("读取 WiFi 过滤失败：box.config 里没找到 WiFi 过滤键，"
                + "已禁止保存以防假成功");
        o.put("presentKeys", present);
        o.put("missingKeys", missing);
        return o;
    }
    /**
     * Save WiFi filter without silently altering characters (P1): values
     * travel base64 and are written with proper shell double-quote
     * escaping, so spaces, /, #, ', ", $, `, \\ and unicode survive
     * exactly; only newline/CR (unrepresentable in box.config) are
     * rejected loudly. Missing keys in box.config, missing fields in the
     * input, or a read-back mismatch all throw (with backup restore)
     * instead of reporting success.
     */
    public static String saveWifiFilter(Json.Obj v) throws Exception {
        if (v == null) throw new Exception("WiFi 过滤数据为空，未保存");
        for (String k : WIFI_KEYS) {
            if (v.get(k) == null)
                throw new Exception("WiFi 过滤缺少字段 " + k + "，未保存");
            String val = v.s(k);
            if (val.contains("\n") || val.contains("\r"))
                throw new Exception("WiFi 过滤字段 " + k
                    + " 不能含换行，未保存（内容未被改动）");
            if (val.length() > 2000)
                throw new Exception("WiFi 过滤字段 " + k + " 过长，未保存");
        }
        for (String k : new String[]{"enable_ssid_filter", "enable_mac_filter",
                "enable_ap_proxy"}) {
            if (!v.s(k).equals("true") && !v.s(k).equals("false"))
                throw new Exception("WiFi 过滤字段 " + k + " 应为 true/false，未保存");
        }
        if (!v.s("use_wifi_list_mode").equals("blacklist")
                && !v.s("use_wifi_list_mode").equals("whitelist"))
            throw new Exception("WiFi 名单模式应为 blacklist/whitelist，未保存");
        Json.Obj current = loadWifiFilter();
        if (current.a("missingKeys") != null && !current.a("missingKeys").isEmpty())
            throw new Exception("box.config 缺少 WiFi 过滤键 "
                + current.a("missingKeys").strs() + "，已停止保存（键不存在不报成功）");
        StringBuilder script = new StringBuilder(
            "CFG=/data/adb/box_bll/scripts/box.config; "
            + "cp \"$CFG\" \"$CFG.bak-wifi\" || exit 4; ");
        for (String k : WIFI_KEYS) {
            script.append("export SURF_WIFI_").append(k)
                .append("=$(printf %s '").append(Root.b64(v.s(k)))
                .append("' | base64 -d); ");
        }
        script.append(
            "awk 'BEGIN{ n=split(\"").append(String.join(" ", WIFI_KEYS))
            .append("\",keys,\" \"); for(i=1;i<=n;i++){"
                + "val=ENVIRON[\"SURF_WIFI_\" keys[i]]; "
                + "gsub(/\\\\/,\"\\\\\\\\\",val); gsub(/\"/,\"\\\\\\\"\",val); "
                + "gsub(/\\$/,\"\\\\$\",val); gsub(/`/,\"\\\\`\",val); "
                + "want[keys[i]]=val} } "
                + "{ line=$0; eq=index(line,\"=\"); "
                + "k=(eq>0?substr(line,1,eq-1):\"\"); "
                + "if(k in want){ print k \"=\\\"\" want[k] \"\\\"\"; seen[k]=1; next } "
                + "print } "
                + "END{ for(i=1;i<=n;i++) if(!(keys[i] in seen)) exit 5 }' "
                + "\"$CFG\" > \"$CFG.wifitmp\"; rc=$?; "
                + "if [ $rc -eq 0 ]; then cat \"$CFG.wifitmp\" > \"$CFG\"; rc=$?; fi; "
                + "rm -f \"$CFG.wifitmp\"; exit $rc");
        Root.Result r = Root.su(script.toString());
        if (r.code != 0) {
            Root.su("cp /data/adb/box_bll/scripts/box.config.bak-wifi "
                + "/data/adb/box_bll/scripts/box.config 2>/dev/null");
            throw new Exception(r.code == 5
                ? "WiFi 过滤保存失败：box.config 里有键不存在，已恢复备份"
                : "WiFi 过滤保存失败 code=" + r.code + "，已恢复备份");
        }
        Json.Obj back = loadWifiFilter();
        for (String k : WIFI_KEYS) {
            if (!v.s(k).equals(back.s(k))) {
                Root.su("cp /data/adb/box_bll/scripts/box.config.bak-wifi "
                    + "/data/adb/box_bll/scripts/box.config 2>/dev/null");
                throw new Exception("WiFi 过滤保存后读回不一致（字段 " + k
                    + "），已恢复备份");
            }
        }
        return "WiFi 过滤已保存（重启服务生效）";
    }
    /**
     * Backup list with date/size (P1): newest first, each Obj
     * {name, modifiedAt (epoch seconds), dateText, sizeBytes, sizeText}.
     * Empty list when the backup dir does not exist yet; throws when the
     * directory cannot be read.
     */
    public static java.util.List<Json.Obj> listBackupInfos() throws Exception {
        Root.Result r = Root.su(
            "D=/data/adb/box_bll/webui/backups; "
            + "if [ ! -d \"$D\" ]; then exit 0; fi; "
            + "for f in \"$D\"/*.yaml; do [ -f \"$f\" ] || continue; "
            + "stat -c '%Y|%s|%n' \"$f\" 2>/dev/null || echo \"0|0|$f\"; done");
        if (r.code != 0)
            throw new Exception("读取备份列表失败 code=" + r.code
                + (r.err.trim().isEmpty() ? "" : "：" + r.err.trim()));
        java.util.List<Json.Obj> out = new java.util.ArrayList<>();
        java.text.SimpleDateFormat fmt = new java.text.SimpleDateFormat(
            "yyyy-MM-dd HH:mm", java.util.Locale.ROOT);
        for (String line : r.out.split("\n")) {
            String[] parts = line.trim().split("\\|", 3);
            if (parts.length < 3) continue;
            String path = parts[2];
            String name = path.substring(path.lastIndexOf('/') + 1);
            if (!name.matches("^[A-Za-z0-9._-]+\\.yaml$")) continue;
            long mtime = 0, size = 0;
            try { mtime = Long.parseLong(parts[0].trim()); } catch (Exception ignored) {}
            try { size = Long.parseLong(parts[1].trim()); } catch (Exception ignored) {}
            Json.Obj o = new Json.Obj();
            o.put("name", name);
            o.put("modifiedAt", (double) mtime);
            o.put("dateText", mtime > 0 ? fmt.format(new java.util.Date(mtime * 1000L)) : "日期未知");
            o.put("sizeBytes", (double) size);
            o.put("sizeText", Logic.humanBytes(size));
            out.add(o);
        }
        out.sort((a, b) -> {
            int byTime = Double.compare(b.d("modifiedAt", 0), a.d("modifiedAt", 0));
            return byTime != 0 ? byTime : b.s("name").compareTo(a.s("name"));
        });
        return out;
    }
    /** Backup names only (newest first), kept for existing UI callers.
     *  Use listBackupInfos() for date/size display. */
    public static java.util.List<String> listBackups() throws Exception {
        java.util.List<String> out = new java.util.ArrayList<>();
        for (Json.Obj o : listBackupInfos()) out.add(o.s("name"));
        return out;
    }
    public static String backupNow() throws Exception {
        Root.Result r = Root.su("mkdir -p /data/adb/box_bll/webui/backups; "
            + "F=config-$(date +%Y%m%d-%H%M%S).yaml; "
            + "cp /data/adb/box_bll/clash/config.yaml "
            + "/data/adb/box_bll/webui/backups/$F && "
            + "echo $F && stat -c %s /data/adb/box_bll/webui/backups/$F");
        String[] lines = r.out.trim().split("\n");
        String name = lines.length > 0 ? lines[0].trim() : "";
        long size = 0;
        if (lines.length > 1) {
            try { size = Long.parseLong(lines[1].trim()); } catch (Exception ignored) {}
        }
        if (r.code != 0 || name.isEmpty() || size <= 0)
            throw new Exception("备份失败（未生成有效备份文件）");
        return "已备份：" + name + "（" + Logic.humanBytes(size) + "）";
    }
    /** Delete one backup by name; verifies removal. */
    public static String deleteBackup(String name) throws Exception {
        if (name == null || !name.matches("^[A-Za-z0-9._-]+\\.yaml$"))
            throw new Exception("备份文件名不合法");
        Root.Result r = Root.su(
            "F=/data/adb/box_bll/webui/backups/" + name + "; "
            + "if [ ! -f \"$F\" ]; then echo __NOT_FOUND__; exit 3; fi; "
            + "rm -f \"$F\"; if [ -e \"$F\" ]; then exit 4; fi; echo __DELETED__");
        if (r.out.contains("__NOT_FOUND__"))
            throw new Exception("备份「" + name + "」不存在，可能已被删除");
        if (r.code != 0 || !r.out.contains("__DELETED__"))
            throw new Exception("删除备份「" + name + "」失败 code=" + r.code);
        return "已删除备份 " + name;
    }
    public static String restoreBackup(String name) throws Exception {
        if (name == null || !name.matches("^[A-Za-z0-9._-]+\\.yaml$"))
            throw new Exception("备份文件名不合法");
        Root.Result r = Root.su(
            "B=/data/adb/box_bll/webui/backups/" + name + "; "
            + "if [ ! -f \"$B\" ]; then echo __NOT_FOUND__; exit 3; fi; "
            + "cp /data/adb/box_bll/clash/config.yaml "
            + "/data/adb/box_bll/clash/config.yaml.appbak && "
            + "cp \"$B\" /data/adb/box_bll/clash/config.yaml");
        if (r.out.contains("__NOT_FOUND__"))
            throw new Exception("备份「" + name + "」不存在，未恢复");
        if (r.code != 0) throw new Exception("恢复备份失败");
        try {
            Root.backend("reload");
            return "已恢复备份 " + name + " 并热重载";
        } catch (Exception e) {
            Root.su("cp /data/adb/box_bll/clash/config.yaml.appbak "
                + "/data/adb/box_bll/clash/config.yaml");
            throw new Exception("恢复后热重载失败，已回滚原配置：" + e.getMessage());
        }
    }
    /** Import a full YAML config from URL (backup + validate + reload,
     *  rollback on any failure). */
    public static String importYamlUrl(String url) throws Exception {
        if (!url.matches("^https?://[^\\s\"']+$")) throw new Exception("链接不合法");
        String script = "CFG=/data/adb/box_bll/clash/config.yaml; "
            + "URL=$(printf %s '" + Root.b64(url) + "' | base64 -d); "
            + "curl -sL -m 30 -o \"$CFG.importtmp\" \"$URL\" || exit 3; "
            + "grep -q 'proxy-groups:' \"$CFG.importtmp\" || exit 4; "
            + "grep -q 'rules:' \"$CFG.importtmp\" || exit 4; "
            + "cp \"$CFG\" \"$CFG.appbak\" && mv \"$CFG.importtmp\" \"$CFG\"";
        Root.Result r = Root.su(script);
        if (r.code == 3) throw new Exception("下载配置失败，检查链接或网络");
        if (r.code == 4) throw new Exception("下载内容不是有效的 Clash YAML（缺 proxy-groups/rules），未导入");
        if (r.code != 0) throw new Exception("导入失败 code=" + r.code);
        try {
            Root.backend("reload");
            return "YAML 配置已导入并热重载（原配置已备份）";
        } catch (Exception e) {
            Root.su("cp /data/adb/box_bll/clash/config.yaml.appbak "
                + "/data/adb/box_bll/clash/config.yaml");
            try { Root.backend("reload"); } catch (Exception ignored) {}
            throw new Exception("导入后热重载失败，已回滚原配置：" + e.getMessage());
        }
    }
    public static Json.Obj loadConnections() throws Exception {
        return Root.api("GET", "/connections", null);
    }
    public static String closeAllConnections() throws Exception {
        Root.api("DELETE", "/connections", null);
        return "已断开全部连接";
    }

    // ---- shared actions (blocking; call from IO thread) ----
    public static boolean serviceRunning() {
        // Raw backend status only: polling loops must not pay for the
        // /proc uptime/memory enrichment in loadStatus().
        try { return Root.backend("status").b("running", false); }
        catch (Exception e) { return false; }
    }
    public static String toggleService() throws Exception {
        boolean running = serviceRunning();
        Root.backend("service", running ? "stop" : "start");
        return running ? "服务已停止" : "服务已启动";
    }
    /** Core boot autostart truth: module start script skips when
     *  /data/adb/box_bll/manual or module disable exists. The old switch
     *  only wrote an App preference, so it never controlled the core.
     *  Returns "on"/"off" from real files. */
    public static String bootAutostartState() throws Exception {
        Root.Result r = Root.su(
            "if [ -f /data/adb/box_bll/manual ] || [ -f /data/adb/modules/Surfing/disable ]; "
            + "then echo off; else echo on; fi");
        String v = r.out.trim();
        if (!v.equals("on") && !v.equals("off"))
            throw new Exception("读取开机自启状态失败");
        return v;
    }
    /** Toggle core boot autostart for real + read back. Off writes the
     *  manual marker (module stays enabled, inotify/service untouched);
     *  on removes manual and any stale module disable marker. */
    public static String setBootAutostart(boolean on) throws Exception {
        Root.Result r = Root.su(on
            ? "rm -f /data/adb/box_bll/manual /data/adb/modules/Surfing/disable; echo done"
            : "mkdir -p /data/adb/box_bll && touch /data/adb/box_bll/manual; echo done");
        if (r.code != 0 || !r.out.contains("done"))
            throw new Exception("写入开机自启失败（root 未授权？）");
        String back = bootAutostartState();
        if (back.equals("on") != on)
            throw new Exception("开机自启写入后回读不一致，请重试");
        return on ? "开机自启已开启（已回读确认）" : "开机自启已关闭（已回读确认）";
    }
    public static String setService(boolean start) throws Exception {
        Root.backend("service", start ? "start" : "stop");
        // Read back: only claim success when the service state matches.
        long deadline = System.currentTimeMillis() + 15000;
        while (System.currentTimeMillis() < deadline) {
            if (serviceRunning() == start)
                return start ? "服务已启动（已回读确认）" : "服务已停止（已回读确认）";
            Thread.sleep(800);
        }
        throw new Exception(start ? "启动后回读仍未运行，请看模块日志"
                                  : "停止后回读仍在运行，请看模块日志");
    }
    /** Restart backend service: stop, start, wait until controller answers. */
    public static String restartService() throws Exception {
        if (serviceRunning()) {
            Root.backend("service", "stop");
            long d1 = System.currentTimeMillis() + 15000;
            while (serviceRunning() && System.currentTimeMillis() < d1) Thread.sleep(800);
        }
        Root.backend("service", "start");
        long deadline = System.currentTimeMillis() + 30000;
        while (System.currentTimeMillis() < deadline) {
            if (serviceRunning()) {
                try {
                    String v = Root.api("GET", "/version", null).s("version");
                    return "后端已重启，控制器 " + v + " 已恢复";
                } catch (Exception ignored) {}
            }
            Thread.sleep(1000);
        }
        throw new Exception("重启后 30 秒控制器未恢复，请看模块日志");
    }
    /** Live mode straight from the controller (not stale status). */
    public static String currentModeApi() throws Exception {
        String m = Root.api("GET", "/configs", null).s("mode");
        if (m.isEmpty()) throw new Exception("控制器未返回当前模式");
        return m;
    }
    /** Cycle rule -> global -> direct via controller PATCH. */
    public static String cycleMode() throws Exception {
        String cur;
        try { cur = currentModeApi(); }
        catch (Exception e) { cur = currentMode(loadStatus()); }
        String next = "rule".equals(cur) ? "global" : "global".equals(cur) ? "direct" : "rule";
        return setMode(next);
    }
    /**
     * Switch mode for real: PATCH /configs on the controller, read back
     * to confirm the kernel actually changed, then persist the mode line
     * in config.yaml so a service restart keeps it. No full apply/reload
     * (that was slow and could be overwritten by stale settings).
     */
    public static String setMode(String mode) throws Exception {
        if (!mode.equals("rule") && !mode.equals("global") && !mode.equals("direct"))
            throw new Exception("模式不合法：" + mode);
        if ("global".equals(mode)) {
            // Global = everything through the main group. Point GLOBAL at
            // 总模式 first so no split-rule group keeps deciding traffic.
            try {
                Json.Obj g = Root.api("GET", "/proxies/GLOBAL", null);
                java.util.List<String> all = g.a("all") == null
                    ? java.util.Collections.emptyList() : g.a("all").strs();
                if (all.contains("总模式") && !"总模式".equals(g.s("now"))) {
                    Json.Obj gb = new Json.Obj(); gb.put("name", "总模式");
                    Root.api("PUT", "/proxies/GLOBAL", gb);
                }
            } catch (Exception ignored) { }
        }
        Json.Obj body = new Json.Obj();
        body.put("mode", mode);
        try {
            Root.api("PATCH", "/configs", body);
        } catch (Exception e) {
            throw new Exception("模式切换失败，控制器不通或服务未运行：" + e.getMessage());
        }
        String back = currentModeApi();
        if (!mode.equals(back))
            throw new Exception("模式切换未生效：控制器回读仍为 " + modeLabel(back) + "模式");
        // Persist to config.yaml (top-level mode: line only), verify readback.
        Root.Result r = Root.su(
            "CFG=/data/adb/box_bll/clash/config.yaml; cp \"$CFG\" \"$CFG.appbak\"; "
            + "sed -i 's/^mode:.*/mode: " + mode + "/' \"$CFG\"; "
            + "grep -m1 '^mode:' \"$CFG\"");
        boolean persisted = r.out.contains("mode: " + mode);
        return "模式已切换：" + modeLabel(mode) + "（控制器已回读确认"
            + (persisted ? "，重启服务保持" : "，落盘失败重启后恢复原模式") + "）";
    }
    public static String modeLabel(String mode) {
        if ("global".equals(mode)) return "全局";
        if ("direct".equals(mode)) return "直连";
        return "规则";
    }
    public static String toggleTun() throws Exception {
        Json.Obj status = loadStatus();
        Json.Obj state = loadState();
        // Current TUN state from config.yaml (status.config fallback),
        // never from a settings default; the change is marked explicit
        // so applyState writes it instead of preserving the old value.
        Json.Obj cfg;
        try { cfg = loadConfigSettings(); }
        catch (Exception e) { cfg = Logic.configSettingsFromStatus(status); }
        boolean current = cfg.get("tunEnable") instanceof Boolean
            ? (Boolean) cfg.get("tunEnable")
            : Logic.normalizeSettings(state.o("settings")).b("tunEnable", false);
        boolean next = !current;
        Logic.setExplicitSetting(state, "tunEnable", next);
        applyState(state, status);
        return "TUN 已" + (next ? "开启（可能需重启服务生效）" : "关闭");
    }
    /** Switch a selector group and read back: success only when the
     *  controller reports the new current node. */
    public static String switchNode(String group, String node) throws Exception {
        Json.Obj body = new Json.Obj();
        body.put("name", node);
        try {
            Root.api("PUT", "/proxies/" + Root.enc(group), body);
        } catch (Exception e) {
            throw new Exception("节点切换失败，控制器不通或服务未运行：" + e.getMessage());
        }
        String now = Root.api("GET", "/proxies/" + Root.enc(group), null).s("now");
        if (!node.equals(now))
            throw new Exception("节点切换未生效：控制器回读当前为「" + now + "」");
        return "已切换 " + group + " → " + node + "（已回读确认）";
    }
    /**
     * Test all nodes and auto-select the best by the original core rule:
     * trigger the url-test group (ALL·延迟最低) full delay test so the
     * kernel picks the lowest-latency node, point the main group at it,
     * and read back the effective node. Returns JSON
     * {best, msg, delays:{node:ms}}.
     */
    public static String testAllAndSelectBest(String mainGroup) throws Exception {
        Json.Obj proxies = Root.api("GET", "/proxies", null).o("proxies");
        if (proxies == null) throw new Exception("控制器未返回节点列表");
        String urlTestGroup = "";
        for (java.util.Map.Entry<String, Object> e : proxies.entrySet()) {
            if (e.getValue() instanceof Json.Obj) {
                Json.Obj v = (Json.Obj) e.getValue();
                if ("URLTest".equals(v.s("type")) && e.getKey().contains("延迟最低")) {
                    urlTestGroup = e.getKey(); break;
                }
            }
        }
        if (urlTestGroup.isEmpty()) {
            for (java.util.Map.Entry<String, Object> e : proxies.entrySet()) {
                if (e.getValue() instanceof Json.Obj
                        && "URLTest".equals(((Json.Obj) e.getValue()).s("type"))) {
                    urlTestGroup = e.getKey(); break;
                }
            }
        }
        if (urlTestGroup.isEmpty())
            throw new Exception("没找到自动优选组（url-test），无法自动优选");
        Json.Obj delays = Root.api("GET", "/group/" + Root.enc(urlTestGroup)
            + "/delay?url=" + Root.enc("https://www.gstatic.com/generate_204")
            + "&timeout=5000", null);
        String best = ""; int bestMs = Integer.MAX_VALUE;
        Json.Obj delayMap = new Json.Obj();
        for (java.util.Map.Entry<String, Object> e : delays.entrySet()) {
            int ms = (int) Math.round(((Number) e.getValue()).doubleValue());
            if (ms > 0) {
                delayMap.put(e.getKey(), (double) ms);
                if (ms < bestMs) { bestMs = ms; best = e.getKey(); }
            }
        }
        if (best.isEmpty())
            throw new Exception("全部节点测速超时，未能自动优选，请检查订阅或网络");
        String note = "";
        if (!mainGroup.isEmpty() && !mainGroup.equals(urlTestGroup)) {
            switchNode(mainGroup, urlTestGroup);
            note = "，总模式已切到「" + urlTestGroup + "」";
        }
        String now = groupNowApi(urlTestGroup);
        Json.Obj out = new Json.Obj();
        out.put("best", now.isEmpty() ? best : now);
        out.put("delays", delayMap);
        out.put("msg", "测速完成，自动优选「" + out.s("best") + "」"
            + (delayMap.get(out.s("best")) != null
                ? " " + (int) delayMap.d(out.s("best"), 0) + "ms" : "")
            + note + "（已回读确认）");
        return Json.write(out);
    }
    /** Optimize the group the main selector currently points at:
     *  delay-test every member; Selector groups switch to the lowest,
     *  auto groups (url-test/fallback/load-balance) let the kernel pick
     *  after the test, then read back the effective member. */
    public static String optimizeCurrentGroup(String mainGroup) throws Exception {
        Json.Obj proxies = Root.api("GET", "/proxies", null).o("proxies");
        if (proxies == null) throw new Exception("控制器未返回策略组，服务未运行");
        Json.Obj main = proxies.o(mainGroup);
        if (main == null) throw new Exception("没找到总模式策略组「" + mainGroup + "」");
        String current = main.s("now");
        String target = current;
        Json.Obj targetObj = target.isEmpty() ? null : proxies.o(target);
        if (targetObj == null || targetObj.a("all") == null
                || targetObj.a("all").strs().isEmpty()) {
            target = mainGroup; targetObj = main;
        }
        Json.Obj delays = Root.api("GET", "/group/" + Root.enc(target)
            + "/delay?url=" + Root.enc("https://www.gstatic.com/generate_204")
            + "&timeout=5000", null);
        String best = ""; int bestMs = Integer.MAX_VALUE;
        Json.Obj delayMap = new Json.Obj();
        for (java.util.Map.Entry<String, Object> e : delays.entrySet()) {
            if (!(e.getValue() instanceof Number)) continue;
            int ms = (int) Math.round(((Number) e.getValue()).doubleValue());
            if (ms > 0) {
                delayMap.put(e.getKey(), (double) ms);
                if (ms < bestMs) { bestMs = ms; best = e.getKey(); }
            }
        }
        if (best.isEmpty())
            throw new Exception("「" + target + "」成员测速全部超时，未能优选");
        String type = targetObj.s("type");
        if ("Selector".equalsIgnoreCase(type)) switchNode(target, best);
        String now = groupNowApi(target);
        if (now.isEmpty()) now = best;
        if ("Selector".equalsIgnoreCase(type) && !now.equals(best))
            throw new Exception("优选切换未生效，回读仍是「" + now + "」");
        Json.Obj out = new Json.Obj();
        out.put("best", now);
        out.put("group", target);
        out.put("delays", delayMap);
        out.put("msg", "已优选 " + now
            + (delayMap.get(now) != null
                ? " · " + (int) delayMap.d(now, 0) + "ms" : ""));
        return Json.write(out);
    }
    /** Current node of a group straight from the controller. */
    public static String groupNowApi(String group) throws Exception {
        return Root.api("GET", "/proxies/" + Root.enc(group), null).s("now");
    }
    /** Delay test for a group/node via controller. Returns ms. */
    public static int speedTest(String name) throws Exception {
        return speedTestUrl(name, "https://www.gstatic.com/generate_204");
    }
    /** Delay of the group's current path to one target URL, measured by
     *  the kernel through the real proxy chain. Returns ms. */
    public static int speedTestUrl(String name, String url) throws Exception {
        try {
            Json.Obj r = Root.api("GET", "/proxies/" + Root.enc(name)
                + "/delay?url=" + Root.enc(url)
                + "&timeout=5000", null);
            double d = r.d("delay", -1);
            if (d < 0) throw new Exception("控制器未返回延迟");
            return (int) d;
        } catch (Exception e) {
            throw new Exception("测速失败，控制器不通或节点超时：" + e.getMessage());
        }
    }
    /** Update every rule provider (原版基础功能补齐): list from
     *  controller, PUT each, report how many succeeded. */
    public static String updateRuleProviders() throws Exception {
        Json.Obj provs = Root.api("GET", "/providers/rules", null).o("providers");
        if (provs == null || provs.isEmpty())
            throw new Exception("控制器未返回规则集，服务未运行或无规则集");
        int ok = 0; int fail = 0;
        for (String name : provs.keySet()) {
            try {
                Root.api("PUT", "/providers/rules/" + Root.enc(name), null);
                ok++;
            } catch (Exception e) { fail++; }
        }
        if (ok == 0) throw new Exception("规则集更新全部失败，控制器不通或网络异常");
        return "规则集已更新 " + ok + " 个" + (fail > 0 ? "，失败 " + fail + " 个" : "");
    }
    /** Delay-test every member of one policy group in one controller
     *  call (/group/{name}/delay). Returns JSON {member: ms}. */
    public static String groupDelayTest(String group) throws Exception {
        Json.Obj delays = Root.api("GET", "/group/" + Root.enc(group)
            + "/delay?url=" + Root.enc("https://www.gstatic.com/generate_204")
            + "&timeout=5000", null);
        Json.Obj out = new Json.Obj();
        for (java.util.Map.Entry<String, Object> e : delays.entrySet()) {
            if (e.getValue() instanceof Number) {
                int ms = (int) Math.round(((Number) e.getValue()).doubleValue());
                if (ms > 0) out.put(e.getKey(), (double) ms);
            }
        }
        if (out.isEmpty())
            throw new Exception("「" + group + "」测速全部超时");
        return Json.write(out);
    }
    /** Egress IP via public echo service (through current proxy rules). */
    public static String egressIp() throws Exception {
        java.net.HttpURLConnection c = (java.net.HttpURLConnection)
            new java.net.URL("https://api.ipify.org").openConnection();
        c.setConnectTimeout(5000); c.setReadTimeout(5000);
        try (java.io.BufferedReader br = new java.io.BufferedReader(
                new java.io.InputStreamReader(c.getInputStream(),
                    java.nio.charset.StandardCharsets.UTF_8))) {
            String ip = br.readLine();
            if (ip == null || ip.trim().isEmpty()) throw new Exception("出口 IP 查询无结果");
            return ip.trim();
        }
    }
    private static String httpGet(String url) throws Exception {
        java.net.HttpURLConnection c = (java.net.HttpURLConnection)
            new java.net.URL(url).openConnection();
        c.setConnectTimeout(6000); c.setReadTimeout(6000);
        c.setRequestProperty("User-Agent", "Mozilla/5.0");
        StringBuilder sb = new StringBuilder();
        try (java.io.BufferedReader br = new java.io.BufferedReader(
                new java.io.InputStreamReader(c.getInputStream(),
                    java.nio.charset.StandardCharsets.UTF_8))) {
            String line; while ((line = br.readLine()) != null) sb.append(line);
        }
        return sb.toString();
    }
    private static String joinPlace(String... parts) {
        java.util.LinkedHashSet<String> set = new java.util.LinkedHashSet<>();
        for (String part : parts) {
            if (part == null) continue;
            String t = part.trim();
            if (!t.isEmpty() && !"null".equals(t)) set.add(t);
        }
        return String.join(" ", set);
    }
    /** Egress IP + physical location (country/region/city + ISP),
     *  multi-source so one rate-limited service does not drop the
     *  location: ipwho.is -> ipapi.co -> ip-api.com -> bare IP. */
    public static String egressIpRegion() throws Exception {
        // 中文地名优先（v3.1.3）：ip-api lang=zh-CN -> ipwho.is lang=zh-CN
        // -> ipapi.co（英文兜底）-> bare IP。
        try {
            Json.Obj o = (Json.Obj) Json.parse(httpGet(
                "http://ip-api.com/json/?lang=zh-CN&fields=status,country,regionName,city,isp,query"));
            String ip = o.s("query");
            String place = joinPlace(o.s("country"), o.s("regionName"), o.s("city"));
            String isp = o.s("isp");
            if (!ip.isEmpty() && !place.isEmpty())
                return ip + " · " + place;
        } catch (Exception ignored) {}
        try {
            Json.Obj o = (Json.Obj) Json.parse(httpGet("https://ipwho.is/?lang=zh-CN"));
            String ip = o.s("ip");
            String place = joinPlace(o.s("country"), o.s("region"), o.s("city"));
            String isp = o.o("connection") != null ? o.o("connection").s("isp") : "";
            if (!ip.isEmpty() && !place.isEmpty())
                return ip + " · " + place;
        } catch (Exception ignored) {}
        try {
            Json.Obj o = (Json.Obj) Json.parse(httpGet("https://ipapi.co/json/"));
            String ip = o.s("ip");
            String place = joinPlace(o.s("country_name"), o.s("region"), o.s("city"));
            String isp = o.s("org");
            if (!ip.isEmpty() && !place.isEmpty())
                return ip + " · " + place;
        } catch (Exception ignored) {}
        return egressIp() + " · 位置查询失败";
    }
    public static String backendLogs() throws Exception {
        return backendLogs(120);
    }
    /**
     * Read-only tail of the newest backend log (P0-3/P1). Primary path is
     * the backend's own "logs module" (clash/log/*.log, run/run.log,
     * run/check.log, newest first); fallback is a direct tail of the
     * newest non-empty candidate incl. run_error/global-rules logs.
     * ANSI codes are stripped and output is capped keeping the tail.
     * Throws only when reading itself fails; "no log file" is returned
     * as an explicit message naming the searched paths.
     */
    public static String backendLogs(int maxLines) throws Exception {
        int limit = Math.max(10, Math.min(500, maxLines));
        try {
            Json.Obj r = Root.backend("logs", "module");
            if (r.a("lines") != null && !r.a("lines").isEmpty()) {
                java.util.List<String> lines = r.a("lines").strs();
                if (lines.size() > limit)
                    lines = lines.subList(lines.size() - limit, lines.size());
                return capLogText(String.join("\n", lines));
            }
        } catch (Exception ignored) {
            // Fall through to direct tail; older backend may lack "logs".
        }
        Root.Result r = Root.su(
            "F=$(ls -t /data/adb/box_bll/clash/log/*.log "
            + "/data/adb/box_bll/run/run.log /data/adb/box_bll/run/check.log "
            + "/data/adb/box_bll/run/run_error.log "
            + "/data/adb/box_bll/webui/global-rules.log 2>/dev/null "
            + "| while read f; do if [ -s \"$f\" ]; then echo \"$f\"; break; fi; done); "
            + "if [ -n \"$F\" ]; then echo \"日志文件：$F\"; tail -n " + limit
            + " \"$F\"; else echo __NO_LOG__; fi");
        String out = r.out.trim();
        if (out.contains("__NO_LOG__")) {
            return "未找到日志文件（已查 clash/log/*.log、run/run.log、"
                + "run/check.log、run/run_error.log、webui/global-rules.log）。"
                + "服务可能从未启动，或 log-level 为 silent 不写日志。";
        }
        if (out.isEmpty())
            throw new Exception("读取后端日志失败 code=" + r.code
                + (r.err.trim().isEmpty() ? "，可能未授予 root 权限"
                    : "：" + r.err.trim()));
        return capLogText(out);
    }
    private static String capLogText(String text) {
        String clean = text.replaceAll("\u001B\\[[0-9;]*[A-Za-z]", "");
        int cap = 12000;
        if (clean.length() > cap) {
            clean = "…（日志过长，只显示尾部）\n"
                + clean.substring(clean.length() - cap);
        }
        return clean;
    }
    /** Current mode from status config (fallback state settings). */
    public static String currentMode(Json.Obj status) {
        if (status != null && status.o("config") != null) {
            String m = status.o("config").s("mode");
            if (!m.isEmpty()) return m;
        }
        return "rule";
    }
}

