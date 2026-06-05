#!/system/bin/sh
LOGDIR=/data/local/tmp/camera-id-visibility-patch
mkdir -p "$LOGDIR"
echo "uninstall $(date)" >> "$LOGDIR/module.log" 2>&1

