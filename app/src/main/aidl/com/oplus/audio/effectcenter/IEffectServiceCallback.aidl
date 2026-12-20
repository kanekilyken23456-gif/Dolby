package com.oplus.audio.effectcenter;

// Urutan = nomor transaksi 1..6, jangan diubah.
interface IEffectServiceCallback {
    void EffectServiceStatusChangeCallback();               // 1
    void EffectServiceConnectStatusCallback(boolean b);     // 2
    void EffectServiceDsCallback(boolean b);                // 3
    void EffectServiceProfileCallback(int profile);         // 4
    void EffectServiceIsBtSupported(boolean b);             // 5
    void EffectServiceConnectDeviceStatusChangeCallback(int device); // 6
}
