package app.nitro.tv;

import android.app.ActivityManager;
import android.content.Context;
import android.content.SharedPreferences;

import java.io.BufferedReader;
import java.io.FileReader;

/** Modo leve: automático em aparelhos com pouca RAM (TV boxes baratas); pode ser forçado no menu Sistema. */
final class Perf {
    private Perf() {}

    static volatile boolean lite = false;

    /** pref "lite": -1 automático, 1 ligado, 0 desligado. */
    static void init(Context c) {
        SharedPreferences p = c.getSharedPreferences("nitro", Context.MODE_PRIVATE);
        int v = p.getInt("lite", -1);
        if (v == 1) {
            lite = true;
        } else if (v == 0) {
            lite = false;
        } else {
            boolean low = mem(c)[0] < 1700;
            try {
                ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
                low = low || am.isLowRamDevice();
            } catch (Throwable ignored) {
            }
            lite = low;
        }
    }

    /** Memória em MB: [0]=total, [1]=livre. Lê /proc/meminfo (firmwares de box barata erram no ActivityManager). */
    static long[] mem(Context c) {
        long total = 0, avail = 0, free = 0, buf = 0, cached = 0;
        try {
            BufferedReader r = new BufferedReader(new FileReader("/proc/meminfo"));
            String l;
            while ((l = r.readLine()) != null) {
                long v = num(l);
                if (l.startsWith("MemTotal")) total = v;
                else if (l.startsWith("MemAvailable")) avail = v;
                else if (l.startsWith("MemFree")) free = v;
                else if (l.startsWith("Buffers")) buf = v;
                else if (l.startsWith("Cached")) cached = v;
            }
            r.close();
        } catch (Throwable ignored) {
        }
        if (avail <= 0) avail = free + buf + cached;
        if (total <= 0) {
            try {
                ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
                ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
                am.getMemoryInfo(mi);
                total = mi.totalMem / 1024;
                avail = mi.availMem / 1024;
            } catch (Throwable ignored) {
            }
        }
        if (avail > total) avail = total;
        if (avail < 0) avail = 0;
        return new long[]{total / 1024, avail / 1024};
    }

    private static long num(String line) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (ch >= '0' && ch <= '9') b.append(ch);
        }
        try {
            return b.length() > 0 ? Long.parseLong(b.toString()) : 0;
        } catch (Throwable t) {
            return 0;
        }
    }

    static int maxChannels() {
        return lite ? 40 : 80;
    }
}
