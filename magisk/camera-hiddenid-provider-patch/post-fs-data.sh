#!/system/bin/sh
MODDIR=${0%/*}
LOGDIR=/data/local/tmp/camera-hiddenid-provider-patch
mkdir -p "$LOGDIR"
{
  echo "post-fs-data $(date)"
  echo "KSU=${KSU:-false}"
  echo "MODDIR=$MODDIR"
  ls -l "$MODDIR/system/vendor/lib/hw/vendor.samsung.hardware.camera.provider@3.0-impl.so" 2>&1
  ls -l "$MODDIR/system/vendor/lib64/hw/vendor.samsung.hardware.camera.provider@3.0-impl.so" 2>&1
} >> "$LOGDIR/module.log" 2>&1
