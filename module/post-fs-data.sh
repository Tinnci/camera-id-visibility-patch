#!/system/bin/sh
MODDIR=${0%/*}
LOGDIR=/data/local/tmp/camera-id-visibility-patch
mkdir -p "$LOGDIR"
{
  echo "post-fs-data $(date)"
  echo "KSU=${KSU:-false}"
  echo "MODDIR=$MODDIR"
  find "$MODDIR/system" -type f -maxdepth 8 -print 2>/dev/null
} >> "$LOGDIR/module.log" 2>&1

