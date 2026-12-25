#!/system/bin/sh
# SPDX-License-Identifier: GPL-2.0-only
# FujiSU guard self-loader.
# Loader skeleton adapted from inforcqb/susfs4ksu-lkm feat/2.4.0 (GPL-2.0), built by FujiSU CI:
#   https://github.com/inforcqb/susfs4ksu-for-lkm  (module/load.sh)
# Check-first design: never stacks on a guard the manager already loaded and
# never replaces a built-in SUSFS - it only fills the gap when nothing else
# provides SUSFS (pure FujiSU setups without manager autoload).
#
# NOTE: ksud executes EVERY file in /data/adb/post-fs-data.d/ at boot,
# including *.disabled - renaming a foreign autoload script does NOT stop
# it. Such scripts must be moved out of that directory entirely (we keep
# them under /data/adb/fujisu_susfs/disabled-scripts/).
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

# --- compose load-time parameters ---
# This guard build takes its uname spoof via module parameters (the runtime
# /proc/susfs_uname node does not exist) and hides KSU from app processes by
# default (hide_from_apps=1 makes managers report "Not installed"), so both
# are configured right here at insmod time. The guard arms the uname hook at
# module_init ONLY when BOTH release and version are non-empty, and version
# contains spaces - passed as one quoted argv (the kernel's param parser
# honors the embedded double quotes, susfs_insmod forwards argv verbatim).
ensure_state
gen_release=""
gen_version=""
if get_bool spoof_uname 1 || get_bool custom_spoof_uname 0; then
    kernel_base=$(uname -r 2>/dev/null | grep -oE '^[0-9]+\.[0-9]+\.[0-9]+')
    if [ -n "$kernel_base" ]; then
        build_date=$(getprop ro.build.date 2>/dev/null | tr -s ' ')
        gen_release="${kernel_base}-${KMI}-$(random_decimal 1 9)-g$(random_decimal 10000000 99999999)-ab$(random_decimal 10000000 99999999)"
        gen_version="#1 SMP PREEMPT ${build_date:-FujiSU}"
        if get_bool custom_spoof_uname 0; then
            rel=$(get_value custom_kernel_release)
            ver=$(get_value custom_kernel_version)
            case "$rel" in ''|default) rel=$gen_release ;; esac
            case "$ver" in ''|default) ver=$gen_version ;; esac
            gen_release=$rel
            gen_version=$ver
        fi
        # guard buffers are 64 chars + NUL; never exceed them
        gen_release=$(printf '%s' "$gen_release" | cut -c1-64)
        gen_version=$(printf '%s' "$gen_version" | cut -c1-64)
        printf '%s\n' "$gen_release" > "$STATE_DIR/presented-release" 2>/dev/null || true
    fi
fi

# --- load with a bounded module_init window ---
LOAD_TIMEOUT=60
TIMEOUT_BIN=""
for candidate in timeout /system/bin/timeout; do
    if command -v "$candidate" >/dev/null 2>&1; then
        TIMEOUT_BIN=$(command -v "$candidate")
        break
    fi
done
# shellcheck disable=SC2086
if [ -n "$TIMEOUT_BIN" ]; then
    # -p reuses the hook probe map precomputed at install (or probes once).
    if [ -n "$gen_release" ]; then
        "$TIMEOUT_BIN" "$LOAD_TIMEOUT" "$GUARD/bin/susfs_insmod" -p "$KO" \
            expose_proc=1 hide_from_apps=0 uname_spoof_enabled=Y \
            "release=$gen_release" "version=\"$gen_version\""
    else
        "$TIMEOUT_BIN" "$LOAD_TIMEOUT" "$GUARD/bin/susfs_insmod" -p "$KO" \
            expose_proc=1 hide_from_apps=0
    fi
    rc=$?
else
    log "no timeout utility; loading without a module_init bound"
    if [ -n "$gen_release" ]; then
        "$GUARD/bin/susfs_insmod" -p "$KO" \
            expose_proc=1 hide_from_apps=0 uname_spoof_enabled=Y \
            "release=$gen_release" "version=\"$gen_version\""
    else
        "$GUARD/bin/susfs_insmod" -p "$KO" \
            expose_proc=1 hide_from_apps=0
    fi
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
# Best-effort runtime mirrors (load-time params are authoritative; these
# cover builds where the params are live-writable).
GP=/sys/module/susfs_guard_lkm/parameters
if [ -d "$GP" ]; then
    echo 0 > "$GP/hide_from_apps" 2>/dev/null || true
    if [ -n "$gen_release" ]; then
        echo "$gen_release" > "$GP/release" 2>/dev/null || true
        echo "$gen_version" > "$GP/version" 2>/dev/null || true
        echo Y > "$GP/uname_spoof_enabled" 2>/dev/null || true
    fi
fi
printf '%s\n' "guard self-load ($KMI, $MODE)" > "$STATE_DIR/guard_mode" 2>/dev/null || true
write_status "Active" "guard self-load"
exit 0
