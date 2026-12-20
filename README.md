# Oplus Dolby Bridge v0.9

Menjawab action com.oplus.dolbyeffect.controlservice.START supaya Settings > Dolby Atmos
terhubung, lalu meneruskan preset ke effect DAP (libswdap).

Pemetaan preset: Cerdas -> Dynamic (0), Musik -> Music (2), Teater -> Movie (1), Game -> Spatial (4).

## Build
1. Unggah isi folder ini ke repo GitHub.
2. Actions > build-bridge > Run workflow.
3. Unduh artifact OplusDolbyBridge_Module.zip, pasang lewat KernelSU/Magisk, reboot.

## Log
Build rilis tidak menulis log debug. Hanya kegagalan nyata yang dicatat (tag DolbyBridge, level E).
Untuk diagnosa: ubah `Dbg.ON` menjadi true di Dbg.java, build ulang, lalu
    su -c "logcat -v time -s DolbyBridge"
Dbg.ON = true juga mengaktifkan jalur tes manual:
    am startservice -n com.oplus.dolbybridge/.DolbyBridgeService --ei prof N
Kembalikan ke false sebelum rilis.

## Kalau bootloop
Hapus folder /data/adb/modules/oplus_dolby_bridge dari recovery.
