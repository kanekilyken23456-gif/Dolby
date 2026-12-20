package com.oplus.dolbybridge;

import android.media.audiofx.AudioEffect;
import android.util.Log;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.UUID;

/**
 * Kontrol effect "dap" (libswdap) di Global Output Mix (session 0).
 * Paket profil DMS: AudioEffect.setParameter(id=5, [cmd][0][nilai]).
 */
final class DapController {
    private static final String TAG = Dbg.TAG;
    private static final UUID UUID_DAP = UUID.fromString("9d4921da-8225-4f29-aefa-39537a04bcaa");
    private static final UUID TYPE_DAP = UUID.fromString("46d279d9-9be7-453d-9d7c-ef937f675587");
    private static final UUID TYPE_NULL = UUID.fromString("ec7178ec-e5e1-4432-a3f4-4657e6795210");

    private static final int PARAM_DMS_PACKET = 5;
    private static final int CMD_DS_ON = 0x00000000;
    private static final int CMD_PROFILE = 0x0a000000;
    private static final int EFFECT_CMD_SET_PARAM = 5;

    private AudioEffect effect;

    synchronized void setEnabled(boolean on) {
        try {
            if (effect == null) {
                create();
            }
            if (effect != null) {
                int r = effect.setEnabled(on);
                if (r != AudioEffect.SUCCESS) {
                    Log.e(TAG, "DAP setEnabled(" + on + ") gagal, kode=" + r);
                }
            }
        } catch (Throwable t) {
            Log.e(TAG, "DAP setEnabled gagal", t);
        }
    }

    private void create() {
        UUID[] types = { TYPE_DAP, TYPE_NULL };
        for (UUID t : types) {
            try {
                Constructor<AudioEffect> c = AudioEffect.class.getDeclaredConstructor(
                        UUID.class, UUID.class, int.class, int.class);
                c.setAccessible(true);
                effect = c.newInstance(t, UUID_DAP, 0, 0);
                Dbg.i("DAP dibuat (session 0), type=" + t);
                return;
            } catch (Throwable e) {
                Dbg.w("gagal membuat DAP, type=" + t, e);
                effect = null;
            }
        }
        Log.e(TAG, "effect DAP tidak dapat dibuat");
    }

    /** Cari method lewat getDeclaredMethods (getMethod diblokir untuk hidden API). */
    private static Method find(String name, Class<?>... params) {
        try {
            for (Method m : AudioEffect.class.getDeclaredMethods()) {
                if (!m.getName().equals(name)) continue;
                Class<?>[] p = m.getParameterTypes();
                if (p.length != params.length) continue;
                boolean ok = true;
                for (int i = 0; i < p.length; i++) {
                    if (p[i] != params[i]) { ok = false; break; }
                }
                if (ok) {
                    m.setAccessible(true);
                    return m;
                }
            }
        } catch (Throwable t) {
            Dbg.w("find(" + name + ") gagal", t);
        }
        return null;
    }

    private int invokeSetParameter(byte[] param, byte[] val) throws Exception {
        // 1) setParameter(byte[], byte[]) -- jalur yang dipakai di perangkat ini
        Method m = find("setParameter", byte[].class, byte[].class);
        if (m != null) {
            return (Integer) m.invoke(effect, param, val);
        }
        // 2) cadangan: command(EFFECT_CMD_SET_PARAM) dengan paket effect_param_t manual
        m = find("command", int.class, byte[].class, byte[].class);
        if (m != null) {
            int psize = (param.length + 3) & ~3;
            ByteBuffer cmd = ByteBuffer.allocate(8 + psize + val.length)
                    .order(ByteOrder.nativeOrder());
            cmd.putInt(param.length).putInt(val.length).put(param);
            cmd.position(8 + psize);
            cmd.put(val);
            byte[] reply = new byte[4];
            int n = (Integer) m.invoke(effect, EFFECT_CMD_SET_PARAM, cmd.array(), reply);
            int st = ByteBuffer.wrap(reply).order(ByteOrder.nativeOrder()).getInt();
            return st != 0 ? st : (n < 0 ? n : 0);
        }
        return -1;
    }

    private synchronized int sendDms(int cmd, int value) {
        try {
            if (effect == null) {
                create();
            }
            if (effect == null) {
                return -1;
            }
            byte[] param = ByteBuffer.allocate(4).order(ByteOrder.nativeOrder())
                    .putInt(PARAM_DMS_PACKET).array();
            byte[] val = ByteBuffer.allocate(12).order(ByteOrder.nativeOrder())
                    .putInt(cmd).putInt(0).putInt(value).array();
            int r = invokeSetParameter(param, val);
            if (r != 0) {
                Log.e(TAG, "DMS paket ditolak cmd=0x" + Integer.toHexString(cmd)
                        + " nilai=" + value + " status=" + r);
            } else {
                Dbg.i("DMS paket cmd=0x" + Integer.toHexString(cmd) + " nilai=" + value + " ok");
            }
            return r;
        } catch (Throwable t) {
            Log.e(TAG, "DMS paket gagal cmd=0x" + Integer.toHexString(cmd), t);
            return -1;
        }
    }

    synchronized void setDsOn(boolean on) {
        sendDms(CMD_DS_ON, on ? 1 : 0);
    }

    /** Profil DS: 0=Dynamic, 1=Movie, 2=Music, 3=Voice, 4=SpatialAudio. */
    synchronized void setDsProfile(int profile) {
        sendDms(CMD_PROFILE, profile);
    }

    synchronized void release() {
        if (effect != null) {
            try { effect.release(); } catch (Throwable ignored) { }
            effect = null;
        }
    }
}
