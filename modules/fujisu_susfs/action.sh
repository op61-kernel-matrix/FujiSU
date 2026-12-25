#!/system/bin/sh
# Module action: re-apply all rules now and print a compact status report.
MODDIR=${0%/*}
. "$MODDIR/fujisu.sh"
ensure_state

if guard_active; then
    apply_early
    apply_late
    mode=$(cat "$STATE_DIR/guard_mode" 2>/dev/null); write_status "Active" "${mode:-early load}"
    echo "FujiSU SUSFS: rules re-applied."
    echo "KMI: $(current_kmi)"
    echo "SUSFS: $(susfs_version)"
    counts=$(count_rule_lines)
    echo "Rules: $counts lines (applied of listed)"
else
    write_status "Standby" "waiting guard"
    echo "FujiSU SUSFS: guard module is not loaded."
    echo "Enable the SUSFS guard switch in the FujiSU manager (install screen or Settings), then reboot."
fi

if [ -s "$BULLY_LOG" ]; then
    echo ""
    echo "Shield events (latest):"
    tail -n 3 "$BULLY_LOG" 2>/dev/null
fi
