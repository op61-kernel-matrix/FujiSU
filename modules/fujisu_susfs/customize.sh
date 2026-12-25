#!/system/bin/sh

SKIPUNZIP=0
ui_print "- FujiSU (SuSFS+LKM/GKI)"
ui_print "- Official SUSFS controller for the FujiSU root manager"

[ "$ARCH" = "arm64" ] || [ "$ARCH" = "arm64-v8a" ] || abort "! arm64 is required"
[ -n "$KSU" ] || abort "! KernelSU or a compatible fork (FujiSU) is required"

MODDIR=/data/adb/modules/fujisu_susfs
STATE_DIR=/data/adb/fujisu_susfs

mkdir -p "$STATE_DIR/rules" "$STATE_DIR/tools"

# Persist user config across module updates
[ -f "$STATE_DIR/config.conf" ] || cp "$MODPATH/defaults.conf" "$STATE_DIR/config.conf"

# The module ships its own guard loader: per-KMI .ko for 5.10-6.18 plus
# susfs_insmod. At boot it picks the right KMI automatically and only loads
# when no other SUSFS source exists (manager autoload / built-in are kept).

# Self-protection backup: lets the shield restore this module if a bully
# removes it while the shield is armed. The zip being installed is the
# module content itself.
[ -f "$ZIPFILE" ] && cp -f "$ZIPFILE" "$STATE_DIR/module-backup.zip" 2>/dev/null || true

chmod 0755 "$MODPATH"/*.sh "$MODPATH/tools/susfs" 2>/dev/null
chmod 0755 "$MODPATH"/guard/*.sh "$MODPATH"/guard/bin/susfs_insmod 2>/dev/null

# Pre-compute the hook probe map while the manager has a live tracefs; every
# later '-p' load reuses it instead of probing again. Failure is not fatal.
if [ -x "$MODPATH/guard/bin/susfs_insmod" ]; then
    if "$MODPATH/guard/bin/susfs_insmod" -P >/dev/null 2>&1; then
        ui_print "- hook probe map ready ($(uname -r 2>/dev/null))"
    else
        ui_print "- probe map will be built on first boot"
    fi
fi

ui_print "- Bundled guard LKM: auto KMI select (5.10 - 6.18), self-loads at boot"
ui_print "- Check-first loader: never replaces manager autoload or built-in SUSFS"
ui_print "- Reboot required: rules apply at post-fs-data"
ui_print "- This module never touches other modules"
