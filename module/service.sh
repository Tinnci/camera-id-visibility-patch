#!/system/bin/sh
LOGDIR=/data/local/tmp/camera-id-visibility-patch
mkdir -p "$LOGDIR"
{
  echo "service $(date)"
  getprop init.svc.cameraserver
  dumpsys media.camera | sed -n '1,120p'
} >> "$LOGDIR/boot-camera-state.log" 2>&1

