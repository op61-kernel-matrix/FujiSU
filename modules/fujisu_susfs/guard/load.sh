#!/system/bin/sh
# SPDX-License-Identifier: GPL-2.0-only
# FujiSU guard self-loader.
# Loader skeleton adapted from inforcqb/susfs4ksu-for-lkm (GPL-2.0, ver2.3.0):
#   https://github.com/inforcqb/susfs4ksu-for-lkm  (module/load.sh)
# Check-first design: never stacks on a guard the manager already loaded and
# never replaces a built-in SUSFS - it only fills the gap when nothing else
# provides SUSFS (pure FujiSU setups without manager autoload).
MODDIR=${0%/*}
MODDIR=${MODDIR%/*}
. "$MODDIR/fujisu.sh"
GUARD=$MODDIR/guard

[ -f "$MODDIR/disable" ] && exit 0
[ -f "$MODDIR/remove" ] && exit 0
[ "$(getprop persist.sys.safemode)" != 1 ] || exit 0
[ "$(getprop ro.sys.safemode)" != 1 ] || exit 0
umask 077

REL=$(cat /proc/sys/kernel/osrelease 2>/dev/null) || REL="unknown"
BOOT_ID=$(cat /proc/sys/kernel/random/boot_id 2>/dev/null)

# Already provided this boot (manager autoload or an earlier pass)?
if [ -d /sys/module/susfs_guard_lkm ]; then
    log "guard already loaded (manager autoload or earlier pass); nothing to do"
    printf '%s\n' "guard preloaded" > "$STATE_DIR/guard_mode" 2>/dev/null || true
    write_status "Active" "guard preloaded"
    exit 0
fi
# Built-in SUSFS kernel? Then there is nothing to load.
if [ -e /proc/susfs_path ]; then
    log "built-in SUSFS detected; guard load skipped"
    printf '%s\n' "builtin susfs" > "$STATE_DIR/guard_mode" 2>/dev/null || true
    write_status "Active" "builtin susfs"
    exit 0
fi

# --- KMI selection: override file, then release string, then daemon ---
. "$GUARD/kmi.sh"
KMI=""
MODE=auto
OVERRIDE=$(kmi_override_value "$GUARD")
if [ -n "$OVERRIDE" ]; then
    KMI=$(select_kmi_override "$GUARD") && MODE=custom
fi
if [ -z "$KMI" ] && [ "$REL" != unknown ]; then
    KMI=$(select_kmi "$REL" "$GUARD") || KMI=""
    if [ -n "$KMI" ] && [ ! -s "$GUARD/lib/susfs_guard_lkm-$KMI.ko" ]; then
        log "release matched $KMI but its .ko is missing; trying daemon current-kmi"
        KMI=""
    fi
fi
if [ -z "$KMI" ]; then
    KMI=$(select_kmi_from_daemon "$GUARD") || {
        log "KMI detection failed: no packaged .ko for kernel $REL"
        write_status "Error" "no kmi for $REL"
        exit 1
    }
    MODE=daemon
fi

KO="$GUARD/lib/susfs_guard_lkm-$KMI.ko"
[ -s "$KO" ] || { log "missing .ko for $KMI"; write_status "Error" "missing ko $KMI"; exit 1; }
log "kernel $REL -> guard KMI $KMI ($MODE)"

# --- load with a bounded module_init window ---
LOAD_TIMEOUT=60
TIMEOUT_BIN=""
for candidate in timeout /system/bin/timeout; do
    if command -v "$candidate" >/dev/null 2>&1; then
        TIMEOUT_BIN=$(command -v "$candidate")
        break
    fi
done
if [ -n "$TIMEOUT_BIN" ]; then
    # -p reuses the hook probe map precomputed at install (or probes once).
    "$TIMEOUT_BIN" "$LOAD_TIMEOUT" "$GUARD/bin/susfs_insmod" -p "$KO" expose_proc=1
    rc=$?
else
    log "no timeout utility; loading without a module_init bound"
    "$GUARD/bin/susfs_insmod" -p "$KO" expose_proc=1
    rc=$?
fi

if [ "$rc" = 124 ]; then
    log "guard load timed out after ${LOAD_TIMEOUT}s ($KMI)"
    write_status "Error" "load timeout $KMI"
    exit 124
fi
if [ "$rc" != 0 ]; then
    log "susfs_insmod failed rc=$rc ($KMI)"
    write_status "Error" "load failed $KMI"
    exit "$rc"
fi

log "guard loaded ($MODE): $KMI"
printf '%s\n' "guard self-load ($KMI, $MODE)" > "$STATE_DIR/guard_mode" 2>/dev/null || true
write_status "Active" "guard self-load"
exit 0
