#!/system/bin/sh
# FujiSU shield watchdog.
#   Daemon mode:  watchdog.sh            (watches the module dir, never exits)
#   Check mode:   watchdog.sh check      (single self-heal pass, for polling)
#   Inotify mode: watchdog.sh DIR EVENT FILE (invoked by inotifyd)
#
# Self-heals a foreign disable flag and restores the module from backup if a
# bully removes it. Other modules are only ever *disabled* (never uninstalled,
# never blocked from flashing) via neutralize.sh, and only when they carry
# scripts that attack foreign modules.

MODDIR=${MODDIR:-/data/adb/modules/fujisu_susfs}
STATE_DIR=/data/adb/fujisu_susfs

# --- handler / single-pass mode ---
if [ "$1" = "check" ] || [ -n "$2" ]; then
    # Restore if the module dir was removed while armed
    if [ ! -d "$MODDIR" ]; then
        if [ -f "$STATE_DIR/module-backup.zip" ] && [ -f "$STATE_DIR/shield.active" ]; then
            BUSYBOX=$(command -v busybox); BUSYBOX=${BUSYBOX:-/data/adb/ksu/bin/busybox}
            mkdir -p "$MODDIR"
            ( cd "$MODDIR" && "$BUSYBOX" unzip -o -q "$STATE_DIR/module-backup.zip" ) 2>/dev/null || exit 1
            chmod 0755 "$MODDIR"/*.sh "$MODDIR/tools/susfs" 2>/dev/null
            rm -f "$MODDIR/disable"
            printf '%s module dir was removed; restored from backup\n' \
                "$(date '+%Y-%m-%d %H:%M:%S')" >> "$STATE_DIR/bully.log" 2>/dev/null
        fi
        exit 0
    fi

    # Self-heal a foreign disable flag. A user toggle-off in the FujiSU
    # manager always drops the user_disabled marker first.
    if [ -f "$MODDIR/disable" ]; then
        if [ -f "$STATE_DIR/user_disabled" ]; then
            rm -f "$STATE_DIR/user_disabled"
            exit 0
        fi
        rm -f "$MODDIR/disable"
        printf '%s foreign disable flag removed\n' \
            "$(date '+%Y-%m-%d %H:%M:%S')" >> "$STATE_DIR/bully.log" 2>/dev/null
        sh "$MODDIR/neutralize.sh" quiet >/dev/null 2>&1 || true
    fi

    # Repair a clobbered module card description. Staged module installs
    # (modules_update merge / manager metadata refresh) overwrite module.prop
    # with the zip's static text; the engine line must be re-armed.
    desc=$(sed -n 's#^description=##p' "$MODDIR/module.prop" 2>/dev/null | head -n 1)
    case "$desc" in
        *" | "*) ;;  # healthy: live engine line present
        *)
            if [ -f "$MODDIR/fujisu.sh" ]; then
                . "$MODDIR/fujisu.sh" 2>/dev/null
                st=$(sed -n '1p' "$STATE_DIR/fujisu_status" 2>/dev/null | cut -d'|' -f1)
                [ -n "$st" ] && write_status "$st" "guard self-load" 2>/dev/null
            fi
            ;;
    esac
    exit 0
fi

# --- daemon mode ---
[ -f "$STATE_DIR/shield.active" ] || exit 0
INOTIFYD=$(command -v inotifyd)
if [ -z "$INOTIFYD" ] && [ -x /data/adb/ksu/bin/inotifyd ]; then
    INOTIFYD=/data/adb/ksu/bin/inotifyd
fi
# busybox ships the inotifyd applet on FujiSU installs
BB=$(command -v busybox); BB=${BB:-/data/adb/ksu/bin/busybox}
if [ -z "$INOTIFYD" ] && [ -x "$BB" ] && "$BB" inotifyd 2>&1 | grep -qi usage; then
    INOTIFYD="$BB inotifyd"
fi

if [ -n "$INOTIFYD" ]; then
    exec $INOTIFYD "$0" "$MODDIR":cdn
fi

# Polling fallback (5s) when inotifyd is unavailable
while [ -f "$STATE_DIR/shield.active" ]; do
    sh "$0" check
    sleep 5
done
exit 0
