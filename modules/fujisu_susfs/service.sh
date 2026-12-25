#!/system/bin/sh
# Late stage: maps sweep, settings, status refresh.
MODDIR=${0%/*}
. "$MODDIR/fujisu.sh"
ensure_state

sleep 8

if guard_active; then
    apply_late
    log "late rules applied"
    mode=$(cat "$STATE_DIR/guard_mode" 2>/dev/null)
    write_status "Active" "${mode:-late load}"
else
    write_status "Standby" "waiting guard"
fi
