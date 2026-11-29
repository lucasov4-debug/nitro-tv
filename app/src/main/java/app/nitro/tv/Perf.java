package app.nitro.tv;

import android.app.ActivityManager;
import android.content.Context;
import android.content.SharedPreferences;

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
            boolean low = false;
            try {
                ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
                ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
                am.getMemoryInfo(mi);
                low = mi.totalMem < 1700L * 1024 * 1024 || am.isLowRamDevice();
            } catch (Throwable ignored) {
            }
            lite = low;
        }
    }

    static int maxChannels() {
        return lite ? 40 : 80;
    }
}
