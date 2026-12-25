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

# The guard LKM is loaded by the FujiSU manager itself (install screen toggle
# or Settings). This module only drives rules - never downloads or loads
# kernel modules on its own.

# Self-protection backup: lets the shield restore this module if a bully
# removes it while the shield is armed. The zip being installed is the
# module content itself.
[ -f "$ZIPFILE" ] && cp -f "$ZIPFILE" "$STATE_DIR/module-backup.zip" 2>/dev/null || true

chmod 0755 "$MODPATH"/*.sh "$MODPATH/tools/susfs" 2>/dev/null

ui_print "- Guard LKM is managed by the FujiSU manager (SUSFS guard switch)"
ui_print "- Reboot required: rules apply at post-fs-data"
ui_print "- This module never touches other modules"
