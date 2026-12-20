package com.oplus.dolbybridge;

import android.util.Log;

/**
 * Log debug. Di build rilis dimatikan total (ON = false).
 * Ubah ON menjadi true hanya saat perlu diagnosa, lalu kembalikan sebelum rilis.
 * Saat ON = true, jalur tes manual (am startservice --ei prof N) juga aktif.
 */
final class Dbg {
    static final boolean ON = false;
    static final String TAG = "DolbyBridge";

    private Dbg() { }

    static void i(String msg) {
        if (ON) Log.i(TAG, msg);
    }

    static void w(String msg, Throwable t) {
        if (ON) Log.w(TAG, msg, t);
    }
}
