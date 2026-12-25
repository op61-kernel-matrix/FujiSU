#!/system/bin/sh
# Boot completed: final status + shield sanity check.
MODDIR=${0%/*}
. "$MODDIR/fujisu.sh"
ensure_state

# Re-apply late sweeps that need a fully booted system
if guard_active; then
    if get_bool hide_all_apps_uid 0 && [ -r /data/system/packages.list ]; then
        packages=$(awk '$2 >= 10000 {out=out (out ? "," : "") $1} END {print out}' /data/system/packages.list 2>/dev/null)
        [ -n "$packages" ] && susfs set_priority_uid_filter "$packages" >/dev/null 2>&1 || true
    fi
    mode=$(cat "$STATE_DIR/guard_mode" 2>/dev/null); write_status "Active" "${mode:-early load}"
else
    write_status "Standby" "waiting guard"
fi

# Make sure the watchdog survived
if get_bool shield_enabled 1 && [ -f "$STATE_DIR/watchdog.pid" ]; then
    kill -0 "$(cat "$STATE_DIR/watchdog.pid")" 2>/dev/null || {
        nohup sh "$MODDIR/watchdog.sh" >/dev/null 2>&1 &
        echo $! > "$STATE_DIR/watchdog.pid" 2>/dev/null
    }
fi
