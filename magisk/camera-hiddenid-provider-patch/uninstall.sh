#!/system/bin/sh
LOGDIR=/data/local/tmp/camera-hiddenid-provider-patch
mkdir -p "$LOGDIR"
echo "uninstall $(date)" >> "$LOGDIR/module.log" 2>&1
