package com.qq667966.surfingallinone;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import android.widget.RemoteViews;
import android.widget.Toast;

/** System integration: QS tiles, persistent notification, widget, shortcuts
 *  activity, boot handling.
 *
 *  v3.1.9 audit P0-6/P0-8 (AUDIT-V2-DECISION-20261223):
 *  - No silent external control. A static-shortcut extra (the old
 *    "from_shortcut") is copyable by any app from the APK, so it is never
 *    trusted: shortcut/deep-link start/stop/toggle always needs an in-person
 *    confirmation dialog in ExternalActivity.
 *  - Widget/notification actions go through exported=false receivers reached
 *    only by explicit-component PendingIntents created by this app (the
 *    launcher/system sends them with this app's identity). The exported
 *    AppWidgetProvider itself only renders status, it never toggles.
 *  - automation / scheduled start-stop / SSID scenes are DISABLED (no
 *    settings UI ever shipped for them): manifest components disabled +
 *    not exported, code paths below early-return. Re-enabling needs a new
 *    spec (P2), not just flipping a pref. WiFi SSID/MAC filtering in
 *    MainActivity is a separate feature and is untouched. */
public final class Components {
    private Components() {}

    // Legacy automation actions: kept as constants so old senders fail
    // visibly in one place; AutomationReceiver is disabled, see below.
    public static final String ACTION_START = "com.qq667966.surfingallinone.action.START";
    public static final String ACTION_STOP = "com.qq667966.surfingallinone.action.STOP";
    public static final String ACTION_TOGGLE = "com.qq667966.surfingallinone.action.TOGGLE";
    public static final String ACTION_MODE = "com.qq667966.surfingallinone.action.MODE";
    public static final String ACTION_NODE = "com.qq667966.surfingallinone.action.NODE";

    // Internal actions, only ever sent via explicit PendingIntents to
    // exported=false receivers in this package.
    static final String ACTION_WIDGET_TOGGLE =
        "com.qq667966.surfingallinone.action.WIDGET_TOGGLE";
    static final String ACTION_NOTIFY_TOGGLE =
        "com.qq667966.surfingallinone.action.NOTIFY_TOGGLE";
    static final String ACTION_NOTIFY_MODE =
        "com.qq667966.surfingallinone.action.NOTIFY_MODE";

    /** P0-8: automation/schedule/SSID-scene are停用 in v3.1.9. Via a
     *  method so disabled bodies stay compilable for a future P2 spec. */
    static final boolean AUTOMATION_DISABLED = true;
    static boolean automationDisabled() { return AUTOMATION_DISABLED; }

    /** Defense in depth on top of exported=false: the delivered intent must
     *  be an explicit intent addressed to a component in our own package.
     *  Implicit broadcasts and other apps' explicit intents (which the
     *  system already blocks for exported=false) are ignored. */
    static boolean isOwnExplicit(Context context, Intent intent, Class<?> cls) {
        if (intent == null) return false;
        ComponentName cn = intent.getComponent();
        return cn != null
            && context.getPackageName().equals(cn.getPackageName())
            && cls.getName().equals(cn.getClassName());
    }

    /** Toggle with readback (Store.setService waits until the backend
     *  reports the new state), so tile/widget/notification refresh after
     *  this returns shows kernel truth, not the pre-toggle state. Throws
     *  instead of guessing when status cannot be read. */
    static String toggleWithReadback() throws Exception {
        boolean running = Store.loadStatus().b("running", false);
        return Store.setService(!running);
    }

    /** Live mode from the kernel controller (/configs) when running;
     *  config-file mode from status only as the stopped-state fallback.
     *  Returns "" when running but the controller does not answer, so
     *  callers show 状态未知 instead of a possibly stale config value. */
    static String liveMode(Json.Obj status, boolean running) {
        if (running) {
            try { return Store.currentModeApi(); }
            catch (Exception e) { return ""; }
        }
        return Store.currentMode(status);
    }

    static String modeText(String mode) {
        return mode == null || mode.isEmpty()
            ? "模式未知" : Store.modeLabel(mode) + "模式";
    }

    public static void toast(Context c, String msg) {
        new Handler(Looper.getMainLooper()).post(() ->
            Toast.makeText(c.getApplicationContext(), msg, Toast.LENGTH_SHORT).show());
    }

    /** Run blocking action on IO thread, toast result, refresh tiles/widget. */
    public static void runAction(Context ctx, java.util.concurrent.Callable<String> work) {
        Context app = ctx.getApplicationContext();
        Root.IO.execute(() -> {
            try {
                String msg = work.call();
                if (msg != null && !msg.isEmpty()) toast(app, msg);
            } catch (Exception e) {
                toast(app, e.getMessage() == null ? "执行失败" : e.getMessage());
            }
            refreshAll(app);
        });
    }

    public static void refreshAll(Context ctx) {
        try {
            TileService.requestListeningState(ctx,
                new ComponentName(ctx, ServiceTile.class));
            TileService.requestListeningState(ctx,
                new ComponentName(ctx, ModeTile.class));
            TileService.requestListeningState(ctx,
                new ComponentName(ctx, TunTile.class));
            TileService.requestListeningState(ctx,
                new ComponentName(ctx, SpeedTile.class));
        } catch (Exception ignored) {}
        WidgetProvider.updateAll(ctx);
        if (Store.getBool(ctx, "notify_enabled", false)) {
            Intent i = new Intent(ctx, NotifyService.class);
            i.setAction("refresh");
            try { ctx.startForegroundService(i); } catch (Exception ignored) {}
        }
    }

    // ---------------- QS tiles ----------------
    public abstract static class BaseTile extends TileService {
        @Override public void onStartListening() { super.onStartListening(); update(); }
        @Override public void onTileAdded() { super.onTileAdded(); update(); }
        protected abstract void update();
        protected void setTile(String label, String subtitle, int state) {
            Tile t = getQsTile();
            if (t == null) return;
            t.setLabel(label);
            if (Build.VERSION.SDK_INT >= 29) t.setSubtitle(subtitle);
            t.setState(state);
            t.updateTile();
        }
        protected void openApp(String page) {
            Intent i = new Intent(this, MainActivity.class);
            i.putExtra("page", page);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (Build.VERSION.SDK_INT >= 34) {
                PendingIntent pi = PendingIntent.getActivity(this, page.hashCode(), i,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                startActivityAndCollapse(pi);
            } else {
                startActivityAndCollapse(i);
            }
        }
    }

    public static class ServiceTile extends BaseTile {
        @Override protected void update() {
            Root.IO.execute(() -> {
                String sub;
                int state;
                try {
                    Json.Obj st = Store.loadStatus();
                    boolean running = st.b("running", false);
                    sub = (running ? "运行中" : "已停止") + " · "
                        + modeText(liveMode(st, running));
                    state = running ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE;
                } catch (Exception e) {
                    // Never claim 已停止 when we simply could not read.
                    sub = "状态读取失败";
                    state = Tile.STATE_UNAVAILABLE;
                }
                String s = sub;
                int st2 = state;
                new Handler(Looper.getMainLooper()).post(() ->
                    setTile("Surfing 开关", s, st2));
            });
        }
        @Override public void onClick() {
            super.onClick();
            runAction(this, Components::toggleWithReadback);
        }
    }

    public static class ModeTile extends BaseTile {
        @Override protected void update() {
            Root.IO.execute(() -> {
                String sub;
                int state;
                try {
                    Json.Obj st = Store.loadStatus();
                    boolean running = st.b("running", false);
                    if (!running) {
                        sub = "已停止（启动后可切模式）";
                        state = Tile.STATE_INACTIVE;
                    } else {
                        String mode = liveMode(st, true);
                        sub = mode.isEmpty()
                            ? "模式未知（控制器未响应）"
                            : Store.modeLabel(mode) + "（点按循环）";
                        state = mode.isEmpty() ? Tile.STATE_UNAVAILABLE
                            : "direct".equals(mode)
                                ? Tile.STATE_INACTIVE : Tile.STATE_ACTIVE;
                    }
                } catch (Exception e) {
                    sub = "状态读取失败";
                    state = Tile.STATE_UNAVAILABLE;
                }
                String s = sub;
                int st2 = state;
                new Handler(Looper.getMainLooper()).post(() ->
                    setTile("Surfing 模式", s, st2));
            });
        }
        @Override public void onClick() {
            super.onClick();
            runAction(this, Store::cycleMode);
        }
    }

    public static class TunTile extends BaseTile {
        @Override protected void update() {
            Root.IO.execute(() -> {
                String sub;
                int state;
                try {
                    Json.Obj st = Store.loadStatus();
                    boolean running = st.b("running", false);
                    Boolean on = null;
                    if (running) {
                        // Kernel truth: /configs tun.enable.
                        try {
                            Json.Obj tun = Root.api("GET", "/configs", null).o("tun");
                            if (tun != null) on = tun.b("enable", false);
                        } catch (Exception ignored) {}
                    } else if (st.o("config") != null) {
                        on = "true".equals(st.o("config").s("tunEnable"));
                    }
                    if (on == null) {
                        sub = running ? "状态未知（控制器未响应）" : "状态未知";
                        state = Tile.STATE_UNAVAILABLE;
                    } else {
                        sub = (on ? "已开启" : "已关闭")
                            + (running ? "" : "（服务已停止）");
                        state = on ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE;
                    }
                } catch (Exception e) {
                    sub = "状态读取失败";
                    state = Tile.STATE_UNAVAILABLE;
                }
                String s = sub;
                int st2 = state;
                new Handler(Looper.getMainLooper()).post(() ->
                    setTile("Surfing TUN", s, st2));
            });
        }
        @Override public void onClick() {
            super.onClick();
            runAction(this, Store::toggleTun);
        }
    }

    public static class SpeedTile extends BaseTile {
        @Override protected void update() {
            setTile("Surfing 测速", "打开节点页测速", Tile.STATE_INACTIVE);
        }
        @Override public void onClick() {
            super.onClick();
            openApp("nodes");
        }
    }

    // ---------------- persistent notification ----------------
    public static class NotifyService extends Service {
        private final Handler handler = new Handler(Looper.getMainLooper());
        private boolean polling = false;
        private final Runnable poll = new Runnable() {
            @Override public void run() {
                refresh();
                handler.postDelayed(this, 5000);
            }
        };

        @Override public IBinder onBind(Intent intent) { return null; }

        @Override public int onStartCommand(Intent intent, int flags, int startId) {
            if (!Store.getBool(this, "notify_enabled", false)) {
                stopForeground(true);
                stopSelf();
                return START_NOT_STICKY;
            }
            ensureChannel();
            try {
                if (android.os.Build.VERSION.SDK_INT >= 34) {
                    startForeground(1001, buildNotification("正在读取状态…", ""),
                        android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
                } else {
                    startForeground(1001, buildNotification("正在读取状态…", ""));
                }
            } catch (Exception e) {
                stopSelf();
                return START_NOT_STICKY;
            }
            if (!polling) {
                polling = true;
                handler.post(poll);
            } else {
                refresh();
            }
            return START_STICKY;
        }

        @Override public void onDestroy() {
            handler.removeCallbacks(poll);
            polling = false;
            super.onDestroy();
        }

        private void ensureChannel() {
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null && nm.getNotificationChannel("surfing_status") == null) {
                NotificationChannel ch = new NotificationChannel(
                    "surfing_status", "Surfing 状态", NotificationManager.IMPORTANCE_LOW);
                ch.setShowBadge(false);
                nm.createNotificationChannel(ch);
            }
        }

        private PendingIntent actionIntent(String action, int code) {
            // Explicit component + own package, delivered to an
            // exported=false receiver: only this PendingIntent (sent with
            // our identity) can trigger it, other apps cannot.
            Intent i = new Intent(this, NotifyActionReceiver.class);
            i.setPackage(getPackageName());
            i.setAction(action);
            return PendingIntent.getBroadcast(this, code, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        }

        private Notification buildNotification(String title, String text) {
            Intent open = new Intent(this, MainActivity.class);
            open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            PendingIntent openPi = PendingIntent.getActivity(this, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            Notification.Builder b = new Notification.Builder(this, "surfing_status")
                .setSmallIcon(android.R.drawable.stat_sys_upload)
                .setContentTitle(title)
                .setContentText(text)
                .setContentIntent(openPi)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .addAction(new Notification.Action.Builder(null, "启停",
                    actionIntent(ACTION_NOTIFY_TOGGLE, 1)).build())
                .addAction(new Notification.Action.Builder(null, "切模式",
                    actionIntent(ACTION_NOTIFY_MODE, 2)).build())
                .addAction(new Notification.Action.Builder(null, "打开",
                    openPi).build());
            return b.build();
        }

        // Last running/mode/node signature seen by the 5s poll; on change
        // we actively push widget + tiles so they do not sit stale until
        // the widget's 30-minute system period (see widget_info.xml).
        private volatile String lastSignature = null;

        private void refresh() {
            Root.IO.execute(() -> {
                String title = "Surfing";
                String text = "";
                String signature;
                try {
                    Json.Obj st = Store.loadStatus();
                    boolean running = st.b("running", false);
                    String mode = liveMode(st, running);
                    title = "Surfing " + (running ? "运行中" : "已停止")
                        + " · " + modeText(mode);
                    String node = running ? currentNode(st) : "";
                    signature = running + "|" + mode + "|" + node;
                    if (running) {
                        String speed = trafficText();
                        text = (node.isEmpty() ? "" : "节点 " + node)
                            + (speed.isEmpty() ? "" : (node.isEmpty() ? "" : " · ") + speed);
                        if (text.isEmpty()) text = "节点未知（控制器未响应）";
                    } else {
                        text = "点「启停」启动服务";
                    }
                } catch (Exception e) {
                    title = "Surfing 状态未知";
                    text = "状态读取失败（root/模块未就绪）";
                    signature = "error";
                }
                Notification n = buildNotification(title, text);
                NotificationManager nm = getSystemService(NotificationManager.class);
                if (nm != null) nm.notify(1001, n);
                if (!signature.equals(lastSignature)) {
                    boolean first = lastSignature == null;
                    lastSignature = signature;
                    if (!first) {
                        WidgetProvider.updateAll(this);
                        try {
                            TileService.requestListeningState(this,
                                new ComponentName(this, ServiceTile.class));
                            TileService.requestListeningState(this,
                                new ComponentName(this, ModeTile.class));
                            TileService.requestListeningState(this,
                                new ComponentName(this, TunTile.class));
                        } catch (Exception ignored) {}
                    }
                }
            });
        }
    }

    public static class NotifyActionReceiver extends BroadcastReceiver {
        @Override public void onReceive(Context context, Intent intent) {
            if (!isOwnExplicit(context, intent, NotifyActionReceiver.class)) return;
            String a = intent.getAction();
            if (ACTION_NOTIFY_TOGGLE.equals(a))
                runAction(context, Components::toggleWithReadback);
            else if (ACTION_NOTIFY_MODE.equals(a))
                runAction(context, Store::cycleMode);
        }
    }

    /** 总模式策略组 name, same判定 as MainActivity AppData.mainGroup:
     *  exact 总模式, then GLOBAL (case-insensitive), then name hints
     *  (skipping SurfingWebUI- panel groups), then first non-panel group.
     *  Group order: status.groups first (as in App), then /proxies keys. */
    static String mainGroupName(Json.Obj status, Json.Obj proxies) {
        java.util.List<String> gs = new java.util.ArrayList<>();
        if (status != null && status.a("groups") != null)
            for (String g : status.a("groups").strs())
                if (!g.isEmpty() && !gs.contains(g)) gs.add(g);
        if (proxies != null)
            for (String k : proxies.keySet())
                if (!k.isEmpty() && !gs.contains(k)) gs.add(k);
        if (gs.isEmpty()) return "";
        for (String g : gs) if ("总模式".equals(g)) return g;
        for (String g : gs) if ("GLOBAL".equalsIgnoreCase(g)) return g;
        String[] hints = {"总模式", "主选择", "模式选择", "节点选择", "代理选择", "总", "主"};
        for (String h : hints)
            for (String g : gs)
                if (g.contains(h) && !g.startsWith("SurfingWebUI-")) return g;
        for (String g : gs) if (!g.startsWith("SurfingWebUI-")) return g;
        return gs.get(0);
    }

    /** Current node = 总模式组's "now" from the kernel, exactly what the
     *  App home shows (groupNow[mainGroup]); "" if unknown. Deliberately
     *  NOT GLOBAL.now and NOT the first Selector group: those disagreed
     *  with the App whenever 总模式 pointed at another group/node. The
     *  raw "now" is shown as-is even if it names a sub-group (e.g.
     *  ALL·延迟最低), matching the App. */
    public static String currentNode(Json.Obj status) {
        try {
            Json.Obj proxies = Root.api("GET", "/proxies", null).o("proxies");
            if (proxies == null) return "";
            String group = mainGroupName(status, proxies);
            Json.Obj g = group.isEmpty() ? null : proxies.o(group);
            return g == null ? "" : g.s("now");
        } catch (Exception ignored) {}
        return "";
    }

    public static String currentNode() {
        Json.Obj status = null;
        try { status = Store.loadStatus(); } catch (Exception ignored) {}
        return currentNode(status);
    }

    /** One sample from /traffic stream: "↑ x/s ↓ y/s". */
    public static String trafficText() {
        try {
            java.net.HttpURLConnection conn = (java.net.HttpURLConnection)
                new java.net.URL("http://127.0.0.1:9090/traffic").openConnection();
            conn.setConnectTimeout(2000);
            conn.setReadTimeout(3000);
            String sec = Root.secret();
            if (!sec.isEmpty()) conn.setRequestProperty("Authorization", "Bearer " + sec);
            try (java.io.BufferedReader br = new java.io.BufferedReader(
                    new java.io.InputStreamReader(conn.getInputStream(),
                        java.nio.charset.StandardCharsets.UTF_8))) {
                String line = br.readLine();
                conn.disconnect();
                if (line == null) return "";
                Json.Obj t = Json.parseObj(line);
                return "↑ " + Logic.humanBytes(t.d("up", 0)) + "/s ↓ "
                    + Logic.humanBytes(t.d("down", 0)) + "/s";
            }
        } catch (Exception e) {
            return "";
        }
    }

    // ---------------- home-screen widget ----------------
    /** Exported only so the system AppWidgetService can deliver
     *  APPWIDGET_UPDATE; this provider NEVER changes service state.
     *  The toggle click goes to WidgetActionReceiver (exported=false)
     *  via an explicit-component PendingIntent, so no other app can
     *  forge it with an implicit or explicit broadcast (P0-6). */
    public static class WidgetProvider extends AppWidgetProvider {
        @Override public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
            for (int id : ids) updateOne(context, manager, id);
        }
        @Override public void onReceive(Context context, Intent intent) {
            // Only system app-widget actions; anything else (incl. the old
            // forgeable "widget_toggle") is ignored.
            String a = intent == null ? "" : String.valueOf(intent.getAction());
            if (a.startsWith("android.appwidget.action.")) super.onReceive(context, intent);
        }
        public static void updateAll(Context context) {
            try {
                AppWidgetManager manager = AppWidgetManager.getInstance(context);
                int[] ids = manager.getAppWidgetIds(
                    new ComponentName(context, WidgetProvider.class));
                for (int id : ids) updateOne(context, manager, id);
            } catch (Exception ignored) {}
        }
        private static PendingIntent togglePendingIntent(Context context) {
            Intent toggle = new Intent(context, WidgetActionReceiver.class);
            toggle.setPackage(context.getPackageName());
            toggle.setAction(ACTION_WIDGET_TOGGLE);
            return PendingIntent.getBroadcast(context, 10, toggle,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        }
        private static PendingIntent openPendingIntent(Context context) {
            Intent open = new Intent(context, MainActivity.class);
            open.setPackage(context.getPackageName());
            open.putExtra("page", "nodes");
            open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            return PendingIntent.getActivity(context, 11, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        }
        private static void updateOne(Context context, AppWidgetManager manager, int id) {
            RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget);
            views.setTextViewText(R.id.widget_title, "Surfing");
            views.setTextViewText(R.id.widget_status, "读取中…");
            views.setOnClickPendingIntent(R.id.widget_toggle, togglePendingIntent(context));
            views.setOnClickPendingIntent(R.id.widget_status, openPendingIntent(context));
            manager.updateAppWidget(id, views);
            Root.IO.execute(() -> {
                String status;
                try {
                    Json.Obj st = Store.loadStatus();
                    boolean running = st.b("running", false);
                    status = (running ? "运行中" : "已停止") + " · "
                        + modeText(liveMode(st, running));
                    if (running) {
                        String node = currentNode(st);
                        if (!node.isEmpty()) status += "\n" + node;
                    }
                } catch (Exception e) {
                    status = "状态未知（root/模块未就绪）";
                }
                RemoteViews v = new RemoteViews(context.getPackageName(), R.layout.widget);
                v.setTextViewText(R.id.widget_title, "Surfing");
                v.setTextViewText(R.id.widget_status, status);
                v.setOnClickPendingIntent(R.id.widget_toggle, togglePendingIntent(context));
                v.setOnClickPendingIntent(R.id.widget_status, openPendingIntent(context));
                manager.updateAppWidget(id, v);
            });
        }
    }

    /** Widget toggle target: exported=false, no intent-filter, explicit
     *  PendingIntent only. Another app sending the same action (implicit
     *  or explicit) is blocked by the system and, belt-and-braces, by
     *  isOwnExplicit below. */
    public static class WidgetActionReceiver extends BroadcastReceiver {
        @Override public void onReceive(Context context, Intent intent) {
            if (!isOwnExplicit(context, intent, WidgetActionReceiver.class)) return;
            if (ACTION_WIDGET_TOGGLE.equals(intent.getAction()))
                runAction(context, Components::toggleWithReadback);
        }
    }

    // ---------------- shortcuts / deep-link actions ----------------
    /** Exported entry for launcher shortcuts and surfing://toggle|start|stop
     *  deep links. P0-6: NOTHING in the incoming intent authenticates the
     *  sender — extras like the old "from_shortcut" are readable from the
     *  APK and copyable by any app, and referrer can be spoofed — so every
     *  state-changing request needs an in-person confirmation tap here.
     *  A forged intent from another app can at most pop this dialog; it
     *  cannot confirm it. Non-control pages (nodes/subs_add/...) are pure
     *  navigation and forward to MainActivity routing unchanged. */
    public static class ExternalActivity extends Activity {
        private boolean acted = false;
        private AlertDialog dialog;

        @Override protected void onCreate(android.os.Bundle savedInstanceState) {
            super.onCreate(savedInstanceState);
            Intent intent = getIntent();
            Uri data = intent == null ? null : intent.getData();
            String page = intent == null ? null : intent.getStringExtra("page");
            String host = data == null ? "" : String.valueOf(data.getHost());
            boolean deepLink = data != null && "surfing".equals(data.getScheme());
            // Exact scheme+host match only (no substring matching).
            String control = null;
            if ("toggle".equals(page) || (deepLink && "toggle".equals(host)))
                control = "toggle";
            else if (deepLink && "start".equals(host)) control = "start";
            else if (deepLink && "stop".equals(host)) control = "stop";

            if (control == null) {
                Intent main = new Intent(this, MainActivity.class);
                if (page != null) main.putExtra("page", page);
                if (data != null) main.setData(data);
                main.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(main);
                finish();
                return;
            }
            String verb = "start".equals(control) ? "启动"
                : "stop".equals(control) ? "停止" : "启动/停止";
            String c = control;
            dialog = new AlertDialog.Builder(this,
                    android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Surfing 服务")
                .setMessage("确定要" + verb + " Surfing 服务吗？\n"
                    + "（快捷方式/外部链接触发，需本人确认；取消则不做任何更改）")
                .setPositiveButton("确定" + verb, (d, w) -> {
                    if (acted) return;
                    acted = true;
                    if ("start".equals(c))
                        runAction(this, () -> Store.setService(true));
                    else if ("stop".equals(c))
                        runAction(this, () -> Store.setService(false));
                    else
                        runAction(this, Components::toggleWithReadback);
                    finish();
                })
                .setNegativeButton("取消", (d, w) -> finish())
                .setOnCancelListener(d -> finish())
                .create();
            dialog.show();
        }

        @Override protected void onDestroy() {
            if (dialog != null && dialog.isShowing()) dialog.dismiss();
            super.onDestroy();
        }
    }

    // ---------------- automation broadcast: DISABLED (P0-8) ----------------
    /**停用: no settings UI ever shipped for automation, so this receiver is
     *  android:enabled=false + exported=false in the manifest and returns
     *  immediately even if somehow delivered. Silent external start/stop/
     *  mode/node control must not come back without a new P2 spec with
     *  real authentication; the human-confirmed ExternalActivity above is
     *  the only external control path in v3.1.9. */
    public static class AutomationReceiver extends BroadcastReceiver {
        @Override public void onReceive(Context context, Intent intent) {
            if (automationDisabled()) return;
        }
    }

    // ---------------- boot (kept) / schedule / SSID scene: DISABLED ----------------
    public static class BootReceiver extends BroadcastReceiver {
        @Override public void onReceive(Context context, Intent intent) {
            String a = intent.getAction();
            if (!Intent.ACTION_BOOT_COMPLETED.equals(a)
                    && !"android.intent.action.QUICKBOOT_POWERON".equals(a)) return;
            if (Store.getBool(context, "boot_autostart", false))
                runAction(context, () -> Store.setService(true));
            if (Store.getBool(context, "notify_enabled", false)) {
                try { context.startForegroundService(new Intent(context, NotifyService.class)); }
                catch (Exception ignored) {}
            }
            // P0-8: do not (re)schedule 定时/SSID-scene work; proactively
            // cancel anything an older build may have left registered.
            cancelScheduleAlarms(context);
            cancelSceneJob(context);
        }
    }

    /**停用 (P0-8): manifest disabled + exported=false; never acts. */
    public static class AlarmReceiver extends BroadcastReceiver {
        @Override public void onReceive(Context context, Intent intent) {
            if (automationDisabled()) return;
        }
    }

    /**停用 (P0-8): cancels any previously scheduled alarms, schedules
     *  nothing. Kept (not deleted) so the disable is explicit and old
     *  PendingIntents from earlier builds get cleaned up on boot. */
    public static void scheduleAlarms(Context context) {
        cancelScheduleAlarms(context);
    }

    private static void cancelScheduleAlarms(Context context) {
        try {
            AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
            if (am == null) return;
            // Legacy request codes/actions from the pre-disable build.
            String[] actions = {"schedule_start", "schedule_stop"};
            int[] codes = {20, 21};
            for (int i = 0; i < actions.length; i++) {
                Intent intent = new Intent(context, AlarmReceiver.class);
                intent.setAction(actions[i]);
                PendingIntent pi = PendingIntent.getBroadcast(context, codes[i], intent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                am.cancel(pi);
                pi.cancel();
            }
        } catch (Exception ignored) {}
    }

    /**停用 (P0-8): manifest disabled + exported=false; finishes at once. */
    public static class SceneJobService extends JobService {
        @Override public boolean onStartJob(JobParameters params) {
            jobFinished(params, false);
            return false;
        }
        @Override public boolean onStopJob(JobParameters params) { return false; }
    }

    /**停用 (P0-8): cancels any previously scheduled scene job. */
    public static void scheduleSceneJob(Context context) {
        cancelSceneJob(context);
    }

    private static void cancelSceneJob(Context context) {
        try {
            JobScheduler js = (JobScheduler) context.getSystemService(
                Context.JOB_SCHEDULER_SERVICE);
            if (js != null) js.cancel(3001);
        } catch (Exception ignored) {}
    }

    /** Current Wi-Fi SSID or "" (needs location permission on Android 10+). */
    public static String currentSsid(Context context) {
        try {
            WifiManager wm = (WifiManager) context.getApplicationContext()
                .getSystemService(Context.WIFI_SERVICE);
            if (wm == null) return "";
            WifiInfo info = wm.getConnectionInfo();
            if (info == null) return "";
            String ssid = info.getSSID();
            if (ssid == null || ssid.contains("<unknown")) return "";
            return ssid.replaceAll("^\"|\"$", "");
        } catch (Exception e) {
            return "";
        }
    }

    /**停用 (P0-8): SSID scenes never apply in v3.1.9. Body kept only as
     *  reference for a future P2 spec; unreachable while disabled.
     *  NOTE: this is not the WiFi SSID/MAC 过滤 feature (MainActivity),
     *  which is separate and untouched. */
    public static void checkScene(Context context) {
        if (automationDisabled()) return;
        if (!Store.getBool(context, "scene_enabled", false)) return;
        String ssid = currentSsid(context);
        String last = Store.getStr(context, "scene_last_ssid", "\0");
        if (ssid.equals(last)) return;
        Store.putStr(context, "scene_last_ssid", ssid);
        if (ssid.isEmpty()) return;
        try {
            Object parsed = Json.parse(Store.getStr(context, "scene_rules", "[]"));
            if (!(parsed instanceof Json.Arr)) return;
            for (Json.Obj rule : ((Json.Arr) parsed).objs()) {
                if (!ssid.equals(rule.s("ssid"))) continue;
                String action = rule.s("action");
                if ("start".equals(action)) runAction(context, () -> Store.setService(true));
                else if ("stop".equals(action)) runAction(context, () -> Store.setService(false));
                else if ("rule".equals(action) || "global".equals(action) || "direct".equals(action))
                    runAction(context, () -> Store.setMode(action));
                return;
            }
        } catch (Exception ignored) {}
    }
}
