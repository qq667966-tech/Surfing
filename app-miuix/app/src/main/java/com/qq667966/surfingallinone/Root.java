package com.qq667966.surfingallinone;

import android.content.Context;
import android.util.Base64;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Root execution + mihomo controller API.
 *  Security: su only runs fixed backend paths with fixed subcommands; any
 *  external string travels as base64 argument (same protocol as WebUI panel).
 *  Secret / subscription URLs are never logged. */
public final class Root {
    private Root() {}

    public static final String BACKEND = "/data/adb/box_bll/scripts/box.webui";
    public static final ExecutorService IO = Executors.newFixedThreadPool(3);

    public interface Callback<T> {
        void onResult(T value, String error);
    }

    public static <T> void async(Context ctx, Callable<T> work, Callback<T> cb) {
        IO.execute(() -> {
            try {
                T v = work.call();
                runOnUi(ctx, () -> cb.onResult(v, null));
            } catch (Throwable e) {
                String msg = e.getMessage() == null ? e.toString() : e.getMessage();
                runOnUi(ctx, () -> cb.onResult(null, msg));
            }
        });
    }
    private static void runOnUi(Context ctx, Runnable r) {
        new android.os.Handler(android.os.Looper.getMainLooper()).post(r);
    }

    public static final class Result {
        public int code;
        public String out = "";
        public String err = "";
    }

    /** Run a fixed shell command via su. Caller must only pass constant strings
     *  plus base64-encoded arguments. */
    public static Result su(String command) throws Exception {
        return su(command, 120);
    }
    public static Result su(String command, int timeoutSec) throws Exception {
        Process p = new ProcessBuilder("su", "-c", command)
            .redirectErrorStream(false).start();
        StringBuilder out = new StringBuilder(), err = new StringBuilder();
        Thread t1 = pump(p.getInputStream(), out);
        Thread t2 = pump(p.getErrorStream(), err);
        boolean done = p.waitFor(timeoutSec, java.util.concurrent.TimeUnit.SECONDS);
        if (!done) {
            p.destroyForcibly();
            t1.join(1000); t2.join(1000);
            throw new Exception("root 命令超时（" + timeoutSec + " 秒），可能授权框未处理或服务卡住");
        }
        int code = p.exitValue();
        t1.join(2000); t2.join(2000);
        Result r = new Result();
        r.code = code; r.out = out.toString(); r.err = err.toString();
        return r;
    }
    private static Thread pump(InputStream in, StringBuilder sb) {
        Thread t = new Thread(() -> {
            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(in, StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) sb.append(line).append('\n');
            } catch (Exception ignored) {}
        });
        t.start();
        return t;
    }

    public static String b64(String s) {
        return Base64.encodeToString(s.getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP);
    }

    /** Call backend subcommand; args must already be safe (fixed words or base64). */
    public static Json.Obj backend(String... args) throws Exception {
        StringBuilder cmd = new StringBuilder(BACKEND);
        for (String a : args) cmd.append(' ').append(a);
        Result r = su(cmd.toString());
        String text = r.out.trim();
        if (text.isEmpty()) {
            if (r.code == 127 || r.err.contains("not found"))
                throw new Exception("模块未安装或后端不存在（" + BACKEND + "），请先刷入 Surfing 模块");
            throw new Exception("后端无输出（code=" + r.code + "）"
                + (r.err.trim().isEmpty() ? "，可能未授予 root 权限" : "：" + firstLine(r.err)));
        }
        Json.Obj obj;
        try {
            obj = Json.parseObj(text);
        } catch (Exception e) {
            // Backend error JSON can carry raw validate-log bytes that break
            // strict parsing; surface the error text itself, never hide it
            // behind 无法解析 (老大自定义规则保存失败只看到截断 JSON).
            java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("\"error\"\\s*:\\s*\"(.*)\"\\s*}?$", java.util.regex.Pattern.DOTALL)
                .matcher(text.trim());
            if (m.find()) throw new Exception(m.group(1)
                .replace("\\\"", "\"").replace("\\\\", "\\"));
            throw new Exception("后端返回无法解析：" + firstLine(text));
        }
        if (!obj.b("ok", false)) {
            String msg = obj.s("error");
            throw new Exception(msg.isEmpty() ? "后端执行失败" : msg);
        }
        return obj;
    }
    private static String firstLine(String s) {
        String t = s.trim();
        int i = t.indexOf('\n');
        return i >= 0 ? t.substring(0, i) : t;
    }

    /** Probe root + module presence. Returns human-readable state. */
    public static String probe() {
        try {
            Result r = su("id -u; test -f " + BACKEND + " && echo MODULE_OK || echo MODULE_MISSING", 20);
            if (!r.out.contains("0")) return "无 root 权限：请在 Root 管理器里给本 App 授权后重试";
            if (r.out.contains("MODULE_MISSING"))
                return "模块未安装：未找到 " + BACKEND + "，请先刷入 Surfing 模块包";
            return "";
        } catch (Exception e) {
            return "无 root 权限：su 执行失败，请确认已 Root 并授权本 App";
        }
    }

    private static volatile String cachedSecret = null;
    /** Read controller secret from config via root (fixed command). Memory only. */
    public static String secret() {
        if (cachedSecret != null) return cachedSecret;
        try {
            Result r = su("grep -E '^secret:' /data/adb/box_bll/clash/config.yaml | head -1");
            String line = r.out.trim();
            String v = line.replaceFirst("^secret:\\s*", "").trim();
            if (v.length() >= 2 && v.startsWith("\"") && v.endsWith("\""))
                v = v.substring(1, v.length() - 1);
            if (v.length() >= 2 && v.startsWith("'") && v.endsWith("'"))
                v = v.substring(1, v.length() - 1);
            cachedSecret = v;
        } catch (Exception e) {
            cachedSecret = "";
        }
        return cachedSecret;
    }
    public static void clearSecretCache() { cachedSecret = null; }

    /** Direct mihomo external-controller call on 127.0.0.1:9090.
     *  Returns parsed JSON (empty Obj for 204). Throws with human message. */
    public static Json.Obj api(String method, String path, Json.Obj body) throws Exception {
        // P0 状态源解耦：先无 secret 直读（不触发 su），401 才读 secret 重试。
        try {
            return apiInternal(method, path, body, "");
        } catch (Exception e) {
            if (e.getMessage() != null && e.getMessage().startsWith("控制器 secret")) {
                String sec = secret();
                if (!sec.isEmpty()) return apiInternal(method, path, body, sec);
            }
            throw e;
        }
    }
    private static Json.Obj apiInternal(String method, String path, Json.Obj body, String sec) throws Exception {
        String url = "http://127.0.0.1:9090" + path;
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setRequestMethod(method);
        conn.setConnectTimeout(3000);
        conn.setReadTimeout(15000);
        if (!sec.isEmpty()) conn.setRequestProperty("Authorization", "Bearer " + sec);
        if (body != null) {
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json");
            try (OutputStream os = conn.getOutputStream()) {
                os.write(Json.write(body).getBytes(StandardCharsets.UTF_8));
            }
        }
        int code = conn.getResponseCode();
        InputStream in = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
        String text = "";
        if (in != null) {
            StringBuilder sb = new StringBuilder();
            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(in, StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) sb.append(line).append('\n');
            }
            text = sb.toString().trim();
        }
        conn.disconnect();
        if (code == 401) { clearSecretCache(); throw new Exception("控制器 secret 不匹配，请刷新状态后重试"); }
        if (code >= 400) throw new Exception("控制器 HTTP " + code + (text.isEmpty() ? "" : "：" + firstLine(text)));
        if (text.isEmpty()) return new Json.Obj();
        Object v = Json.parse(text);
        if (v instanceof Json.Obj) return (Json.Obj) v;
        Json.Obj wrap = new Json.Obj();
        wrap.put("result", v);
        return wrap;
    }

    public static String enc(String s) {
        try { return URLEncoder.encode(s, "UTF-8").replace("+", "%20"); }
        catch (Exception e) { return s; }
    }
}
