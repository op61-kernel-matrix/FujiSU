#!/system/bin/sh
# Full removal: disarm the shield and drop FujiSU SUSFS state.
MODDIR=${0%/*}
STATE_DIR=/data/adb/fujisu_susfs

# Uninstall requested through the manager is legitimate; stop the watchdog.
[ -f "$STATE_DIR/watchdog.pid" ] && kill "$(cat "$STATE_DIR/watchdog.pid" 2>/dev/null)" 2>/dev/null
rm -f "$STATE_DIR/shield.active" "$STATE_DIR/watchdog.pid"

# Keep user rules and config by default (same policy as SuSFS-NS); a full
# purge can be done by deleting /data/adb/fujisu_susfs manually.
rm -f "$STATE_DIR"/neutralized.* "$STATE_DIR/module-backup.zip" 2>/dev/null
exit 0
