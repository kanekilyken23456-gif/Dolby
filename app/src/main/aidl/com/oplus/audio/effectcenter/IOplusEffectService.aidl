package com.oplus.audio.effectcenter;

import com.oplus.audio.effectcenter.IEffectServiceCallback;

// Hasil ekstrak dari AudioEffectCenter 17.0.18 (descriptor + urutan transaksi).
// JANGAN ubah urutan atau tipe parameter.
interface IOplusEffectService {
    void setEnabled(boolean enabled);                                   // 1
    boolean getEnabled();                                               // 2
    void setMusicIeqPreset(int preset);                                 // 3
    int getMusicIeqPreset();                                            // 4
    void setEffectCategory(int category);                               // 5
    int getEffectCategory();                                            // 6
    void setMusicGeqBandGains(in int[] gains);                          // 7
    int[] getMusicGeqBandGains();                                       // 8
    boolean isBtDeviceSupported(String device);                         // 9
    void setParameter(String key, String value);                        // 10
    String getParameters(String key);                                   // 11
    void registerCallback(IEffectServiceCallback callback);             // 12
    void unRegisterCallback(IEffectServiceCallback callback);           // 13
    void setCustomGeqBandGains(in int[] gains, boolean headset, int presetType); // 14
    int[] getCustomGeqBandGains(boolean headset);                       // 15
    int getCustomPresetEQType(boolean headset);                         // 16
}
