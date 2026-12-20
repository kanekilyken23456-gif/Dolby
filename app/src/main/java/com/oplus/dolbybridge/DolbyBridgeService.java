package com.oplus.dolbybridge;

import android.app.Service;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Binder;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.RemoteCallbackList;

import com.oplus.audio.effectcenter.IEffectServiceCallback;
import com.oplus.audio.effectcenter.IOplusEffectService;

import java.util.Arrays;

/**
 * Pengganti service Dolby OPlus (action com.oplus.dolbyeffect.controlservice.START).
 * Status disimpan di SharedPreferences, switch dan preset Dolby diteruskan ke effect DAP.
 * Log detail hanya aktif bila Dbg.ON = true.
 */
public class DolbyBridgeService extends Service {
    // Jumlah band GEQ belum diketahui pasti; ubah kalau UI Equalizer error.
    private static final int GEQ_BANDS = 7;

    private final RemoteCallbackList<IEffectServiceCallback> callbacks = new RemoteCallbackList<>();
    private SharedPreferences prefs;
    private DapController dap;
    private HandlerThread thread;
    private Handler handler;

    @Override
    public void onCreate() {
        super.onCreate();
        prefs = getSharedPreferences("state", MODE_PRIVATE);
        dap = new DapController();
        thread = new HandlerThread("DolbyBridgeCb");
        thread.start();
        handler = new Handler(thread.getLooper());
        Dbg.i("service dibuat");
        if (prefs.getBoolean("enabled", true)) {
            dap.setEnabled(true);
            dap.setDsOn(true);
            dap.setDsProfile(dsProfileFor(prefs.getInt("category", 0)));
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        // Jalur tes manual: hanya aktif bila Dbg.ON = true
        // am startservice -n com.oplus.dolbybridge/.DolbyBridgeService --ei prof N
        if (Dbg.ON && intent != null && intent.hasExtra("dap")) {
            boolean on = intent.getBooleanExtra("dap", false);
            Dbg.i("TES manual: dap=" + on);
            dap.setEnabled(on);
        }
        if (Dbg.ON && intent != null && intent.hasExtra("prof")) {
            int p = intent.getIntExtra("prof", 0);
            Dbg.i("TES manual: profil DS=" + p);
            dap.setDsProfile(p);
        }
        if (Dbg.ON && intent != null && intent.hasExtra("dson")) {
            boolean on = intent.getBooleanExtra("dson", true);
            Dbg.i("TES manual: DS on=" + on);
            dap.setDsOn(on);
        }
        return START_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) {
        Dbg.i("Settings bind ke service");
        return binder;
    }

    @Override
    public void onDestroy() {
        dap.release();
        thread.quitSafely();
        callbacks.kill();
        super.onDestroy();
    }

    private void log(String what) {
        Dbg.i(what + " (uid=" + Binder.getCallingUid() + ")");
    }

    private interface CbCall { void run(IEffectServiceCallback cb) throws Exception; }

    private void broadcast(final CbCall call) {
        handler.post(() -> {
            int n = callbacks.beginBroadcast();
            try {
                for (int i = 0; i < n; i++) {
                    try { call.run(callbacks.getBroadcastItem(i)); }
                    catch (Exception e) { Dbg.w("callback gagal", e); }
                }
            } finally {
                callbacks.finishBroadcast();
            }
        });
    }

    private final IOplusEffectService.Stub binder = new IOplusEffectService.Stub() {
        @Override public void setEnabled(boolean enabled) {
            if (Dbg.ON) log("setEnabled(" + enabled + ")");
            prefs.edit().putBoolean("enabled", enabled).apply();
            dap.setEnabled(enabled);
            dap.setDsOn(enabled);
            broadcast(cb -> cb.EffectServiceDsCallback(enabled));
            broadcast(cb -> cb.EffectServiceStatusChangeCallback());
        }

        @Override public boolean getEnabled() {
            boolean v = prefs.getBoolean("enabled", true);
            if (Dbg.ON) log("getEnabled() -> " + v);
            return v;
        }

        @Override public void setMusicIeqPreset(int preset) {
            if (Dbg.ON) log("setMusicIeqPreset(" + preset + ")");
            prefs.edit().putInt("ieq", preset).apply();
        }

        @Override public int getMusicIeqPreset() {
            int v = prefs.getInt("ieq", 0);
            if (Dbg.ON) log("getMusicIeqPreset() -> " + v);
            return v;
        }

        @Override public void setEffectCategory(int category) {
            // Ini panggilan ganti preset (Music / Movie / Game / dll). Nilainya dicatat untuk pemetaan.
            if (Dbg.ON) log("setEffectCategory(" + category + ")  <-- GANTI PRESET");
            prefs.edit().putInt("category", category).apply();
            dap.setDsProfile(dsProfileFor(category));
            broadcast(cb -> cb.EffectServiceProfileCallback(category));
        }

        @Override public int getEffectCategory() {
            int v = prefs.getInt("category", 0);
            if (Dbg.ON) log("getEffectCategory() -> " + v);
            return v;
        }

        @Override public void setMusicGeqBandGains(int[] gains) {
            if (Dbg.ON) log("setMusicGeqBandGains(" + Arrays.toString(gains) + ")");
            prefs.edit().putString("geq_music", Arrays.toString(gains)).apply();
        }

        @Override public int[] getMusicGeqBandGains() {
            if (Dbg.ON) log("getMusicGeqBandGains()");
            return parse(prefs.getString("geq_music", null));
        }

        @Override public boolean isBtDeviceSupported(String device) {
            if (Dbg.ON) log("isBtDeviceSupported(" + device + ") -> false");
            return false;
        }

        @Override public void setParameter(String key, String value) {
            if (Dbg.ON) log("setParameter(" + key + ", " + value + ")");
            prefs.edit().putString("p_" + key, value).apply();
        }

        @Override public String getParameters(String key) {
            String v;
            if ("dolby_get_device_status".equals(key)) {
                v = "0"; // Settings memanggil parseInt() pada nilai ini
            } else if ("dolby_get_dolby_state".equals(key)) {
                v = prefs.getBoolean("enabled", true) ? "1" : "0";
            } else if ("dolby_get_dolby_profile".equals(key)) {
                v = String.valueOf(prefs.getInt("category", 0));
            } else {
                v = prefs.getString("p_" + key, null);
            }
            if (Dbg.ON) log("getParameters(" + key + ") -> " + v);
            return v;
        }

        @Override public void registerCallback(IEffectServiceCallback cb) {
            if (Dbg.ON) log("registerCallback");
            if (cb != null) {
                callbacks.register(cb);
                broadcast(c -> c.EffectServiceConnectStatusCallback(true));
            }
        }

        @Override public void unRegisterCallback(IEffectServiceCallback cb) {
            if (Dbg.ON) log("unRegisterCallback");
            if (cb != null) callbacks.unregister(cb);
        }

        @Override public void setCustomGeqBandGains(int[] gains, boolean headset, int presetType) {
            if (Dbg.ON) log("setCustomGeqBandGains(" + Arrays.toString(gains) + ", headset=" + headset + ", type=" + presetType + ")");
            prefs.edit().putString("geq_custom_" + headset, Arrays.toString(gains))
                    .putInt("preset_type_" + headset, presetType).apply();
        }

        @Override public int[] getCustomGeqBandGains(boolean headset) {
            if (Dbg.ON) log("getCustomGeqBandGains(" + headset + ")");
            return parse(prefs.getString("geq_custom_" + headset, null));
        }

        @Override public int getCustomPresetEQType(boolean headset) {
            int v = prefs.getInt("preset_type_" + headset, 0);
            if (Dbg.ON) log("getCustomPresetEQType(" + headset + ") -> " + v);
            return v;
        }
    };

    /** Preset UI: 0 Cerdas, 1 Musik, 2 Teater, 3 Game  ->  profil DS: 0 Dynamic, 2 Music, 1 Movie, 4 Spatial. */
    private static int dsProfileFor(int category) {
        switch (category) {
            case 1: return 2;   // Musik  -> Music
            case 2: return 1;   // Teater -> Movie
            case 3: return 4;   // Game   -> SpatialAudio (hasil uji buta: skor tertinggi)
            default: return 0;  // Cerdas -> Dynamic
        }
    }

    private static int[] parse(String s) {
        int[] out = new int[GEQ_BANDS];
        if (s == null) return out;
        try {
            String[] p = s.replace("[", "").replace("]", "").split(",");
            if (p.length > 0 && !p[0].trim().isEmpty()) {
                out = new int[p.length];
                for (int i = 0; i < p.length; i++) out[i] = Integer.parseInt(p[i].trim());
            }
        } catch (Exception ignored) { }
        return out;
    }
}
