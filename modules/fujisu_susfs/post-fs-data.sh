#!/system/bin/sh
# Early stage: runs right after the FujiSU manager loads the SUSFS guard.
MODDIR=${0%/*}
. "$MODDIR/fujisu.sh"
ensure_state

log "post-fs-data start"

if guard_active; then
    apply_early
    log "early rules applied"
    write_status "Active" "early load"
else
    log "guard not loaded yet; standby. Enable SUSFS guard in the FujiSU manager."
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
