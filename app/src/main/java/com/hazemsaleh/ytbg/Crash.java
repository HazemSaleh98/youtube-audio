package com.hazemsaleh.ytbg;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;

/** Keeps the last crash on disk so it can be read back instead of the app dying silently. */
public class Crash {

    private static File file(Context c) { return new File(c.getFilesDir(), "last-crash.txt"); }

    public static void install(final Context ctx) {
        final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            try {
                StringWriter sw = new StringWriter();
                sw.write("thread: " + t.getName() + "\n");
                e.printStackTrace(new PrintWriter(sw));
                try (FileOutputStream fos = new FileOutputStream(file(ctx))) {
                    fos.write(sw.toString().getBytes("UTF-8"));
                }
            } catch (Throwable ignored) {}
            if (prev != null) prev.uncaughtException(t, e);
        });
    }

    public static String read(Context c) {
        try {
            File f = file(c);
            if (!f.exists()) return null;
            byte[] b = new byte[(int) f.length()];
            java.io.FileInputStream in = new java.io.FileInputStream(f);
            int n = in.read(b);
            in.close();
            return n > 0 ? new String(b, 0, n, "UTF-8") : null;
        } catch (Throwable t) {
            return null;
        }
    }

    public static void clear(Context c) {
        try { file(c).delete(); } catch (Throwable ignored) {}
    }
}
