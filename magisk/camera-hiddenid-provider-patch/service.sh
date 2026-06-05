#!/system/bin/sh
MODDIR=${0%/*}
LOGDIR=/data/local/tmp/camera-hiddenid-provider-patch
mkdir -p "$LOGDIR"
{
  echo "service $(date)"
  echo "KSU=${KSU:-false}"
  echo "MODDIR=$MODDIR"
  getprop init.svc.sec-camera-provider-3-0
  getprop init.svc.cameraserver
  dumpsys media.camera | sed -n '1,120p'
} >> "$LOGDIR/boot-camera-state.log" 2>&1
