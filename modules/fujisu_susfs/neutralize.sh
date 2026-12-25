#!/system/bin/sh
# FujiSU shield neutralizer.
# Scans OTHER modules for scripts that disable or remove foreign modules
# (e.g. `touch /data/adb/modules/*/disable` style loops). Offenders are
# disabled - never uninstalled, never blocked from flashing, and this module
# itself never disables anything proactively.

MODDIR=${MODDIR:-/data/adb/modules/fujisu_susfs}
STATE_DIR=/data/adb/fujisu_susfs
MODID=fujisu_susfs
BULLY_LOG=$STATE_DIR/bully.log
quiet=$1

. "$MODDIR/fujisu.sh" 2>/dev/null || true

[ -f "$STATE_DIR/shield.active" ] || exit 0

found=""
for dir in /data/adb/modules/*; do
    id=${dir##*/}
    [ "$id" = "$MODID" ] && continue
    [ -d "$dir" ] || continue
    # Skip modules we already neutralized (leave them disabled)
    if [ -f "$dir/disable" ] && [ -f "$STATE_DIR/neutralized.$id" ]; then
        continue
    fi
    hit=$(
        grep -lE 'touch[[:space:]]+[^#]*/disable|for[[:space:]].*in[[:space:]]+[^#]*/data/adb/modules/\*|modules/\*/disable|rm[[:space:]]+-rf[[:space:]]+[^#]*/data/adb/modules/\*' \
            "$dir"/*.sh 2>/dev/null | head -n 1
    )
    if [ -n "$hit" ]; then
        found="$found $id"
        touch "$dir/disable" 2>/dev/null
        : > "$STATE_DIR/neutralized.$id"
        printf '%s neutralized bully module: %s (%s)\n' \
            "$(date '+%Y-%m-%d %H:%M:%S')" "$id" "$(basename "$hit")" >> "$BULLY_LOG" 2>/dev/null
    fi
done

if [ -n "$found" ] && [ "$quiet" != "quiet" ]; then
    echo "Shield neutralized:$found"
fi
exit 0
