#!/system/bin/sh
# Tunggu boot selesai lalu masukkan bridge ke whitelist (cadangan dari sysconfig)
until [ "$(getprop sys.boot_completed)" = "1" ]; do sleep 2; done
sleep 5
cmd deviceidle whitelist +com.oplus.dolbybridge >/dev/null 2>&1
