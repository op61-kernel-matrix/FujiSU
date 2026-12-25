#!/system/bin/sh
# Early stage: runs right after the FujiSU manager loads the SUSFS guard.
MODDIR=${0%/*}
. "$MODDIR/fujisu.sh"
ensure_state

log "post-fs-data start"

# Self-load the bundled guard LKM when nothing else provides SUSFS. Check-first:
# skips silently when the manager autoloaded the guard or the kernel has a
# built-in SUSFS, so it coexists with - never weakens - the manager path.
sh "$MODDIR/guard/load.sh" >/dev/null 2>&1 || log "guard self-load not available this boot"

# If a foreign loader preloaded the guard, its defaults may hide KSU from
# manager processes (hide_from_apps=1 -> "Not installed"). The param is
# live-writable; normalize it so any manager keeps working.
if guard_active; then
    hp=/sys/module/susfs_guard_lkm/parameters/hide_from_apps
    if [ -f "$hp" ] && [ "$(cat "$hp" 2>/dev/null)" != "0" ]; then
        echo 0 > "$hp" 2>/dev/null && log "normalized hide_from_apps=0 on preloaded guard"
    fi
fi

if guard_active; then
    apply_early
    log "early rules applied"
    mode=$(cat "$STATE_DIR/guard_mode" 2>/dev/null)
    write_status "Active" "${mode:-early load}"
else
    log "guard not loaded; standby"
    write_status "Standby" "waiting guard"
fi

# Arm the shield (self-heal + bully neutralizer)
if get_bool shield_enabled 1; then
    touch "$STATE_DIR/shield.active"
    rm -f "$STATE_DIR/watchdog.pid"
    nohup sh "$MODDIR/watchdog.sh" >/dev/null 2>&1 &
    echo $! > "$STATE_DIR/watchdog.pid" 2>/dev/null
else
    rm -f "$STATE_DIR/shield.active"
fi

# One boot-time neutralize pass (covers events while the device was off)
sh "$MODDIR/neutralize.sh" quiet >/dev/null 2>&1 || true
