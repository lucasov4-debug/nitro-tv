package app.nitro.tv;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.ActivityManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextClock;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Nitro: tela inicial com um único atalho, o YouTube. */
public class MainActivity extends Activity {

    // pacote, nome, cor
    private static final String[][] BRANDS = {
            {"com.teamsmart.videomanager.tv", "SmartTube", "#E53935"},
            {"com.google.android.youtube.tv", "YouTube", "#FF0033"},
            {"com.google.android.youtube", "YouTube", "#FF0033"},
    };

    private final Handler ui = new Handler(Looper.getMainLooper());
    private LinearLayout row;
    private TextView greeting;
    private GradientDrawable glowBg;
    private int glowColor = 0xFFE53935;
    private ValueAnimator glowAnim;
    private List<Apps.App> apps;
    private boolean scanning, updateAvail;
    private long lastFree;

    private final Runnable rescanRun = new Runnable() {
        @Override
        public void run() {
            rescan();
        }
    };

    private final BroadcastReceiver pkgRx = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            ui.removeCallbacks(rescanRun);
            ui.postDelayed(rescanRun, 800);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Perf.init(this);
        buildUi();
        fill();
        rescan();
        Updater.check(this, new Updater.Cb() {
            @Override
            public void done(boolean available) {
                updateAvail = available;
                if (available) fill();
            }
        });
        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_PACKAGE_ADDED);
        f.addAction(Intent.ACTION_PACKAGE_REMOVED);
        f.addDataScheme("package");
        try {
            registerReceiver(pkgRx, f);
        } catch (Throwable ignored) {
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        greeting.setText(h < 12 ? "Bom dia" : h < 18 ? "Boa tarde" : "Boa noite");
        freeMemory();
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        focusFirst();
    }

    @Override
    protected void onDestroy() {
        ui.removeCallbacksAndMessages(null);
        if (glowAnim != null) glowAnim.cancel();
        try {
            unregisterReceiver(pkgRx);
        } catch (Throwable ignored) {
        }
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        // launcher: Voltar não sai da home
    }

    // ---------------------------------------------------------------- UI

    private void buildUi() {
        FrameLayout root = new FrameLayout(this);

        // brilho ambiente na cor do tile focado (desligado em aparelho fraco)
        glowBg = new GradientDrawable();
        glowBg.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        glowBg.setGradientRadius(Ui.dp(this, 820));
        glowBg.setGradientCenter(0.3f, 0.55f);
        glowBg.setColors(new int[]{tint(glowColor), 0x00000000});
        if (!Perf.lite) {
            View glow = new View(this);
            glow.setBackground(glowBg);
            root.addView(glow, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setClipChildren(false);
        col.setClipToPadding(false);
        col.setPadding(Ui.dp(this, 56), Ui.dp(this, 26), Ui.dp(this, 56), Ui.dp(this, 44));
        root.addView(col, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        SpannableStringBuilder logo = new SpannableStringBuilder("nitro.");
        logo.setSpan(new ForegroundColorSpan(Ui.AMBER), 5, 6, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        TextView logoTv = Ui.text(this, "", 34, Ui.TEXT, false, Gravity.START);
        logoTv.setTypeface(Ui.black());
        logoTv.setText(logo);
        left.addView(logoTv);
        greeting = Ui.text(this, "", 16, Ui.MUTED, false, Gravity.START);
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        gp.topMargin = Ui.dp(this, 6);
        left.addView(greeting, gp);
        head.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout clockBox = new LinearLayout(this);
        clockBox.setOrientation(LinearLayout.VERTICAL);
        clockBox.setGravity(Gravity.END);
        TextClock time = new TextClock(this);
        time.setFormat24Hour("HH:mm");
        time.setFormat12Hour("HH:mm");
        time.setTextSize(TypedValue.COMPLEX_UNIT_SP, 44);
        time.setTextColor(Ui.TEXT);
        time.setTypeface(Ui.light());
        time.setGravity(Gravity.END);
        time.setIncludeFontPadding(false);
        TextClock date = new TextClock(this);
        date.setFormat24Hour("EEEE, d 'de' MMMM");
        date.setFormat12Hour("EEEE, d 'de' MMMM");
        date.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        date.setTextColor(Ui.MUTED);
        date.setGravity(Gravity.END);
        clockBox.addView(time);
        clockBox.addView(date);
        head.addView(clockBox);
        col.addView(head);

        FrameLayout mid = new FrameLayout(this);
        mid.setClipChildren(false);
        row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setClipChildren(false);
        row.setPadding(Ui.dp(this, 6), Ui.dp(this, 16), Ui.dp(this, 6), Ui.dp(this, 16));
        mid.addView(row, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER_VERTICAL | Gravity.START));
        col.addView(mid, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);

        if (!Perf.lite) root.getViewTreeObserver().addOnGlobalFocusChangeListener(new ViewTreeObserver.OnGlobalFocusChangeListener() {
            @Override
            public void onGlobalFocusChanged(View oldFocus, View newFocus) {
                if (newFocus != null && newFocus.getTag() instanceof Integer) setGlow((Integer) newFocus.getTag());
            }
        });
    }

    private static int tint(int c) {
        return (c & 0x00FFFFFF) | 0x66000000;
    }

    private void setGlow(int to) {
        if (to == glowColor) return;
        if (glowAnim != null) glowAnim.cancel();
        glowAnim = ValueAnimator.ofObject(new ArgbEvaluator(), glowColor, to);
        glowAnim.setDuration(380);
        glowAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                glowColor = (Integer) a.getAnimatedValue();
                glowBg.setColors(new int[]{tint(glowColor), 0x00000000});
            }
        });
        glowAnim.start();
    }

    // ---------------------------------------------------------------- dados

    private void rescan() {
        if (scanning) return;
        scanning = true;
        final Context app = getApplicationContext();
        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<Apps.App> l = Apps.scan(app);
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        scanning = false;
                        apps = l;
                        fill();
                    }
                });
            }
        }, "nitro-scan").start();
    }

    private void fill() {
        View cf = getCurrentFocus();
        int fi = (cf != null && cf.getParent() == row) ? row.indexOfChild(cf) : -1;
        row.removeAllViews();

        if (updateAvail) {
            View u = Ui.tile(this, "Atualização disponível\nToque para instalar", Ui.AMBER, null, false, 220, 203, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Updater.install(MainActivity.this);
                }
            });
            ((TextView) ((FrameLayout) u).getChildAt(0)).setTextColor(0xFF0A0F24);
            row.addView(u);
        }

        if (apps != null) {
            Map<String, Apps.App> byPkg = new HashMap<String, Apps.App>();
            for (Apps.App a : apps) byPkg.put(a.pkg, a);
            for (String[] br : BRANDS) {
                final Apps.App a = byPkg.get(br[0]);
                if (a == null) continue;
                row.addView(Ui.tile(this, br[1], Color.parseColor(br[2]), a.img, a.banner, 360, 203, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        try {
                            startActivity(a.launch);
                        } catch (Throwable t) {
                            Toast.makeText(MainActivity.this, "Não foi possível abrir", Toast.LENGTH_SHORT).show();
                        }
                    }
                }));
            }
            if (row.getChildCount() == (updateAvail ? 1 : 0)) {
                row.addView(Ui.tile(this, "YouTube não encontrado\nInstale o SmartTube", Color.parseColor("#E53935"), null, false, 360, 203,
                        new View.OnClickListener() {
                            @Override
                            public void onClick(View v) {
                                Toast.makeText(MainActivity.this, "Instale o SmartTube (github.com/yuliskov/SmartTube)", Toast.LENGTH_LONG).show();
                            }
                        }));
            }
        }
        // botão fixo: busca e instala a atualização
        View upd = Ui.tile(this, "Buscar atualização", Ui.SURFACE2, null, false, 200, 203, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Toast.makeText(MainActivity.this, "Verificando...", Toast.LENGTH_SHORT).show();
                Updater.check(MainActivity.this, new Updater.Cb() {
                    @Override
                    public void done(boolean available) {
                        if (available) {
                            updateAvail = true;
                            Toast.makeText(MainActivity.this, "Atualização encontrada", Toast.LENGTH_SHORT).show();
                            Updater.install(MainActivity.this);
                        } else {
                            Toast.makeText(MainActivity.this, "Você já está na versão mais recente", Toast.LENGTH_LONG).show();
                        }
                    }
                });
            }
        });
        row.addView(upd);
        if (fi >= 0 && row.getChildCount() > 0) row.getChildAt(Math.min(fi, row.getChildCount() - 1)).requestFocus();
        if (getCurrentFocus() == null) focusFirst();
    }

    private void focusFirst() {
        if (row.getChildCount() > 0) row.getChildAt(0).requestFocus();
    }

    /** Ao voltar para a home, fecha apps em segundo plano para sobrar RAM ao YouTube. */
    private void freeMemory() {
        long now = System.currentTimeMillis();
        if (now - lastFree < 20000 || apps == null) return;
        lastFree = now;
        final List<Apps.App> l = apps;
        final ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    for (Apps.App a : l) am.killBackgroundProcesses(a.pkg);
                } catch (Throwable ignored) {
                }
            }
        }, "nitro-free").start();
    }
}
