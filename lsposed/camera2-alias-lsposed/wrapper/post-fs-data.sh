#!/system/bin/sh
MODDIR=${0%/*}
LOG=/data/local/tmp/camera2-alias-lsposed-config.log
DB_DIR=/data/adb/lspd/config
DB=$DB_DIR/modules_config.db

{
  echo "post-fs-data $(date)"
  echo "moddir=$MODDIR"

  if [ ! -f "$MODDIR/modules_config.db" ]; then
    echo "missing bundled modules_config.db"
    exit 0
  fi

  if [ -f "$DB" ]; then
    cp -f "$DB" "$DB.bak_cameraalias_$(date +%Y%m%d_%H%M%S)" 2>&1 || true
  fi

  rm -f "$DB_DIR/modules_config.db-wal" "$DB_DIR/modules_config.db-shm" 2>&1 || true
  rm -f "$DB_DIR/modules_config.db.new" "$DB_DIR/write_test" "$DB_DIR/write_test2" 2>&1 || true
  rm -f /data/adb/modules/camera_alias_write_test 2>&1 || true

  cp -f "$MODDIR/modules_config.db" "$DB" 2>&1
  chown root:root "$DB" 2>&1 || true
  chmod 600 "$DB" 2>&1 || true
  echo "installed LSPosed config db"
} >> "$LOG" 2>&1
