package com.qq667966.surfingallinone;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Process;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Global crash capture: writes stack trace to external files dir
 *  crash.log (visible via file manager, no root needed) and shows a
 *  plain (non-Compose) crash page with the path, so a real-device
 *  crash can be located from the log instead of guessing. */
public final class Crash {
    private Crash() {}

    public static File logFile(Context c) {
        File dir = c.getExternalFilesDir(null);
        if (dir == null) dir = c.getFilesDir();
        return new File(dir, "crash.log");
    }

    public static void install(final Context ctx) {
        final Thread.UncaughtExceptionHandler prev =
            Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            try {
                StringWriter sw = new StringWriter();
                error.printStackTrace(new PrintWriter(sw));
                String stamp = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT)
                    .format(new Date());
                String text = stamp + " thread=" + thread.getName() + "\n" + sw + "\n";
                try (FileWriter w = new FileWriter(logFile(ctx), true)) {
                    w.write(text);
                }
                Intent i = new Intent(ctx, CrashActivity.class);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                i.putExtra("path", logFile(ctx).getAbsolutePath());
                i.putExtra("trace", text);
                ctx.startActivity(i);
            } catch (Throwable ignored) {
                // fall through to previous handler / kill below
            }
            // We already showed our own page; end the process instead of
            // re-entering the system crash dialog.
            Process.killProcess(Process.myPid());
            System.exit(10);
        });
    }

    public static final class App extends Application {
        @Override public void onCreate() {
            super.onCreate();
            install(this);
        }
    }

    /** Plain Views page (no Compose) so it works even if Compose/Miuix
     *  itself is what crashed. */
    public static final class CrashActivity extends Activity {
        @Override protected void onCreate(Bundle savedInstanceState) {
            super.onCreate(savedInstanceState);
            String path = getIntent().getStringExtra("path");
            String trace = getIntent().getStringExtra("trace");
            LinearLayout root = new LinearLayout(this);
            root.setOrientation(LinearLayout.VERTICAL);
            int pad = (int) (20 * getResources().getDisplayMetrics().density);
            root.setPadding(pad, pad, pad, pad);
            TextView title = new TextView(this);
            title.setText("应用崩溃了，日志已保存");
            title.setTextSize(20);
            root.addView(title);
            TextView body = new TextView(this);
            body.setText("把这个文件发给开发者即可定位：\n" + path
                + "\n\n重启手机不能修复应用本身的崩溃；刷模块后需要重启让服务生效，"
                + "但闪退请以日志为准。\n\n" + (trace == null ? "" : trace));
            body.setTextSize(13);
            body.setTextIsSelectable(true);
            ScrollView scroll = new ScrollView(this);
            scroll.addView(body);
            root.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
            Button close = new Button(this);
            close.setText("关闭");
            close.setOnClickListener(v -> finish());
            root.addView(close);
            setContentView(root);
        }
    }
}
