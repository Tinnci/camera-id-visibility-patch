#!/system/bin/sh
MODDIR=${0%/*}
LOG=/data/local/tmp/camera2-alias-lsposed-config.log

{
  echo "service $(date)"
  for i in $(seq 1 60); do
    [ "$(getprop sys.boot_completed)" = "1" ] && break
    sleep 2
  done

  if ! pm path com.driezy.cameraalias >/dev/null 2>&1; then
    pm install -r "$MODDIR/camera2-alias-lsposed.apk" 2>&1 || true
  fi

  pm path com.driezy.cameraalias 2>&1 || true
  pm path lv.mcprotector.mcpro24fps 2>&1 || true
  pm path com.driezy.camera2fileprobe 2>&1 || true
} >> "$LOG" 2>&1
