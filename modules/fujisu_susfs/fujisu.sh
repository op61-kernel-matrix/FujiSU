#!/system/bin/sh
# FujiSU SUSFS engine - shared library.
# Sourced by every stage script. Pure POSIX sh, no eval, no network.

MODID=fujisu_susfs
MODDIR=${MODDIR:-/data/adb/modules/$MODID}
STATE_DIR=/data/adb/fujisu_susfs
CONFIG=$STATE_DIR/config.conf
RULES_DIR=$STATE_DIR/rules
LOG=$STATE_DIR/activity.log
BULLY_LOG=$STATE_DIR/bully.log
STATUS_FILE=$MODDIR/fujisu_status
BACKUP_ZIP=$STATE_DIR/module-backup.zip
BIN=$STATE_DIR/tools/susfs

# Guard loader facts (owned by the FujiSU manager, never by this module)
FUJISUD=/data/adb/ksu/bin/fujisud
[ -x "$FUJISUD" ] || FUJISUD=/data/adb/ksud

log() {
    line="[FujiSU-SuSFS] $*"
    echo "$line"
    mkdir -p "$STATE_DIR" 2>/dev/null
    printf '%s %s\n' "$(date '+%Y-%m-%d %H:%M:%S' 2>/dev/null)" "$line" >> "$LOG" 2>/dev/null || true
}

ensure_state() {
    mkdir -p "$STATE_DIR" "$STATE_DIR/tools" "$RULES_DIR"
    [ -f "$CONFIG" ] || cp "$MODDIR/defaults.conf" "$CONFIG" 2>/dev/null
    migrate_config
    for f in paths paths_loop maps kstat redirects priority_uids; do
        [ -f "$RULES_DIR/$f.txt" ] || : > "$RULES_DIR/$f.txt"
    done
    # The susfs userspace tool is bundled in the zip; keep a persistent copy.
    if [ ! -x "$BIN" ]; then
        cp -f "$MODDIR/tools/susfs" "$BIN" 2>/dev/null
        chmod 0755 "$BIN" 2>/dev/null
    fi
}

# Append keys introduced by newer module versions to an existing config.
# Existing user values always win; nothing is ever overwritten.
migrate_config() {
    [ -f "$CONFIG" ] || return 0
    while IFS= read -r line || [ -n "$line" ]; do
        case "$line" in ''|'#'*) continue ;; esac
        key=${line%%=*}
        grep -q "^${key}=" "$CONFIG" 2>/dev/null || printf '%s\n' "$line" >> "$CONFIG" 2>/dev/null
    done < "$MODDIR/defaults.conf"
    # Factory defaults that changed between versions: rewrite only when the
    # stored value still equals the OLD factory value (i.e. untouched by user).
    while IFS='|' read -r key oldval newval; do
        cur=$(sed -n "s/^${key}=//p" "$CONFIG" 2>/dev/null | tail -n 1)
        if [ "$cur" = "$oldval" ]; then
            sed -i "s|^${key}=.*|${key}=${newval}|" "$CONFIG" 2>/dev/null
            log "migrated default ${key}: ${oldval} -> ${newval}"
        fi
    done <<'MIGRATE'
priority_uid|0|1
enable_avc_log_spoofing|1|0
spoof_cmdline_or_bootconfig|1|0
MIGRATE
}

get_bool() {
    key=$1 default=$2
    value=$(sed -n "s/^${key}=//p" "$CONFIG" 2>/dev/null | tail -n 1)
    [ -n "$value" ] || value=$default
    [ "$value" = "1" ]
}

get_value() {
    sed -n "s/^$1=//p" "$CONFIG" 2>/dev/null | tail -n 1
}

set_value() {
    key=$1 val=$2
    touch "$CONFIG"
    if grep -q "^${key}=" "$CONFIG" 2>/dev/null; then
        sed -i "s|^${key}=.*|${key}=${val}|" "$CONFIG"
    else
        printf '%s=%s\n' "$key" "$val" >> "$CONFIG"
    fi
}

susfs() {
    [ -x "$BIN" ] || return 127
    "$BIN" "$@"
}

guard_active() {
    susfs show version >/dev/null 2>&1
}

susfs_version() {
    susfs show version 2>/dev/null | tr -d '[:space:]'
}

current_kmi() {
    kmi=$("$FUJISUD" boot-info current-kmi 2>/dev/null | cut -d- -f1-2)
    if [ -n "$kmi" ]; then
        echo "$kmi"
    else
        uname -r 2>/dev/null | grep -oE 'android[0-9]+-[0-9.]+' | head -n 1
    fi
}

random_decimal() {
    min=$1 max=$2
    span=$((max - min + 1))
    echo $((min + RANDOM % span))
}

# Static card line (info combo) paired with the live engine line. Kept to ONE
# short line: KSU-lineage cards cap the description at 3 rendered lines, so the
# engine line goes first and this summary second to fit the budget.
DESC_BASE='FujiSU SUSFS rules engine + web dashboard. Never touches other modules.'

# state|mode|kmi|susfs|shield
# Also rewrites module.prop's description so ANY KernelSU-lineage manager
# shows a live status line on the module card.
write_status() {
    state=${1:-Standby}
    mode=${2:-guard off}
    kmi=$(current_kmi); [ -n "$kmi" ] || kmi="-"
    if guard_active; then
        ver=$(susfs_version); [ -n "$ver" ] || ver="loaded"
        susfs_seg="SUSFS $ver"
    else
        susfs_seg="guard off"
    fi
    shield="-"
    [ -f "$STATE_DIR/shield.active" ] && shield="shield on"
    printf '%s|%s|%s|%s|%s\n' "$state" "$mode" "$kmi" "$susfs_seg" "$shield" > "$STATUS_FILE.tmp" 2>/dev/null \
        && mv -f "$STATUS_FILE.tmp" "$STATUS_FILE" 2>/dev/null

    # Engine line for the module card, matching the guard-module layout:
    #   ✅ Active | ⚡ early load | 🐧 android14-6.1 | 🔒 SUSFS v2.4.0
    case "$state" in
        Active)  state_icon="✅" ;;
        Error)   state_icon="❌" ;;
        *)       state_icon="⏸️" ;;
    esac
    case "$mode" in
        *preload*) mode_icon="📥" ;;
        *builtin*) mode_icon="🏗️" ;;
        *late*)   mode_icon="🔌" ;;
        *self-load*)
            # our own loader got it in at post-fs-data: that is the fast path
            mode="early load"; mode_icon="⚡" ;;
        *early*)  mode_icon="⚡" ;;
        *)        mode_icon="⏳" ;;
    esac
    if guard_active; then
        ver=$(susfs_version); [ -n "$ver" ] || ver="v?"
        susfs_seg="🔒 SUSFS $ver"
    else
        susfs_seg="🔒 SUSFS off"
    fi
    desc="$state_icon $state | $mode_icon $mode | 🐧 $kmi | $susfs_seg"
    [ "$shield" = "shield on" ] && desc="$desc | 🛡️ shielded"
    # Card layout: static description paragraph + blank-line escape + engine
    # line. KSU-lineage managers render the literal \n as a line break, so the
    # card keeps the info combo AND the live status strip.
    # '\\\\n' survives shell + sed as the literal two-char \n; the manager's
    # properties parser decodes it into a real newline for the card renderer.
    desc_block="${desc}\\\\n${DESC_BASE}"
    # '#' is the sed delimiter: the text contains '-' but never '#' or '&'.
    sed -i "s#^description=.*#description=$desc_block#" "$MODDIR/module.prop" 2>/dev/null || true
}

apply_uname_spoof() {
    kernel_base=$(uname -r 2>/dev/null | grep -oE '^[0-9]+\.[0-9]+\.[0-9]+')
    [ -n "$kernel_base" ] || return 0
    build_date=$(getprop ro.build.date 2>/dev/null | tr -s ' ')
    generated_version="#1 SMP PREEMPT ${build_date:-FujiSU}"
    kmi=$(current_kmi)
    if [ -n "$kmi" ]; then
        generated_release="${kernel_base}-${kmi}-$(random_decimal 1 9)-g$(random_decimal 10000000 99999999)-ab$(random_decimal 10000000 99999999)"
    else
        generated_release="${kernel_base}-g$(random_decimal 10000000 99999999)"
    fi

    if get_bool custom_spoof_uname 0; then
        rel=$(get_value custom_kernel_release); [ -n "$rel" ] && [ "$rel" != "default" ] || rel=$generated_release
        ver=$(get_value custom_kernel_version); [ -n "$ver" ] && [ "$ver" != "default" ] || ver=$generated_version
        susfs set_uname "$rel" "$ver" >/dev/null 2>&1 || true
        printf '%s\n' "$rel" > "$STATE_DIR/presented-release"
    elif get_bool spoof_uname 1; then
        susfs set_uname "$generated_release" "$generated_version" >/dev/null 2>&1 || true
        printf '%s\n' "$generated_release" > "$STATE_DIR/presented-release"
    fi
}

apply_single_lines() {
    file=$1 command=$2
    [ -f "$file" ] || return 0
    while IFS= read -r line || [ -n "$line" ]; do
        case "$line" in ''|'#'*) continue ;; esac
        susfs "$command" "$line" >/dev/null 2>&1 || true
    done < "$file"
}

apply_field_lines() {
    file=$1 command=$2 fields=$3
    [ -f "$file" ] || return 0
    while IFS='|' read -r a b c d rest || [ -n "$a$b$c$d$rest" ]; do
        case "$a" in ''|'#'*) continue ;; esac
        case "$fields" in
            2) [ -n "$b" ] && susfs "$command" "$a" "$b" >/dev/null 2>&1 || true ;;
            3) [ -n "$c" ] && susfs "$command" "$a" "$b" "$c" >/dev/null 2>&1 || true ;;
            4) [ -n "$d" ] && susfs "$command" "$a" "$b" "$c" "$d" >/dev/null 2>&1 || true ;;
        esac
    done < "$file"
}

apply_priority_uids() {
    [ -f "$RULES_DIR/priority_uids.txt" ] || return 0
    uids=$(sed 's/#.*//' "$RULES_DIR/priority_uids.txt" | tr -d '[:space:]' | grep -v '^$' | paste -sd, - 2>/dev/null)
    [ -n "$uids" ] && susfs set_priority_uid_filter "$uids" >/dev/null 2>&1 || true
}

apply_early() {
    guard_active || return 1
    # NOTE: the uname spoof is applied by guard/load.sh at insmod time
    # (module params release=/uname_spoof_enabled=); this guard build has no
    # runtime /proc/susfs_uname node. Same for bootconfig - the guard exposes
    # no runtime node for it, so cmdline spoofing is load-time only elsewhere.
    if get_bool spoof_cmdline_or_bootconfig 0; then
        log "note: bootconfig spoof has no runtime interface on this guard; skipped"
    fi

    get_bool hide_sus_mnts_for_non_su_procs 1 && susfs hide_sus_mnts_for_non_su_procs 1 >/dev/null 2>&1 || true
    get_bool enable_avc_log_spoofing 1 && susfs enable_avc_log_spoofing 1 >/dev/null 2>&1 || true
    if get_bool kernel_log 0; then susfs enable_log 1 >/dev/null 2>&1 || true; else susfs enable_log 0 >/dev/null 2>&1 || true; fi

    get_bool hide_paths 1 && apply_single_lines "$RULES_DIR/paths.txt" add_sus_path
    get_bool hide_path_loop 1 && apply_single_lines "$RULES_DIR/paths_loop.txt" add_sus_path_loop
    get_bool spoof_kstat 1 && apply_field_lines "$RULES_DIR/kstat.txt" add_sus_kstat 4
    get_bool open_redirect 1 && apply_field_lines "$RULES_DIR/redirects.txt" add_open_redirect 4
    get_bool priority_uid 0 && apply_priority_uids

    if get_bool hide_suspicious_pty 0; then
        i=0
        while [ "$i" -le 5 ]; do
            susfs add_sus_path_loop "/dev/pts/$i" >/dev/null 2>&1 || true
            i=$((i + 1))
        done
    fi

    # ADB plug-in: hide the adbd control socket from non-root processes.
    # Off by default — known to freeze some builds.
    get_bool adb_plug_in 0 && susfs add_sus_path_loop "/dev/socket/adbd" >/dev/null 2>&1 || true

    # OEM unlock toggle mask: ro.oem_unlock_supported -> 0 removes the toggle
    # from Settings on builds that expose it. Property-only, hides nothing else.
    if get_bool mask_oem_unlock_toggle 1 && command -v resetprop >/dev/null 2>&1; then
        cur=$(resetprop ro.oem_unlock_supported 2>/dev/null)
        if [ -n "$cur" ] && [ "$cur" != "0" ]; then
            resetprop -n ro.oem_unlock_supported 0 >/dev/null 2>&1 || true
        fi
    fi

    # Vector injection mask: hide zygisk_vector's injected zygisk files from
    # process maps. Mapping only — the module itself keeps working untouched.
    if get_bool mask_vector_injection 1; then
        for p in /data/adb/modules/zygisk_vector/zygisk/*; do
            [ -e "$p" ] || continue
            susfs add_sus_map "$p" >/dev/null 2>&1 || true
        done
    fi
    return 0
}

apply_late() {
    guard_active || return 1
    get_bool hide_maps 1 && apply_single_lines "$RULES_DIR/maps.txt" add_sus_map

    if get_bool developer_options 0; then settings put global development_settings_enabled 1 >/dev/null 2>&1; else settings put global development_settings_enabled 0 >/dev/null 2>&1; fi
    if get_bool usb_debugging 0; then settings put global adb_enabled 1 >/dev/null 2>&1; else settings put global adb_enabled 0 >/dev/null 2>&1; fi
    if get_bool wireless_debugging 0; then settings put global adb_wifi_enabled 1 >/dev/null 2>&1; else settings put global adb_wifi_enabled 0 >/dev/null 2>&1; fi

    if get_bool hide_custom_rom 1; then
        for name in lineage infinity evolution crdroid mistos axion pixelos rising lunaris halcyon havoc alphadroid bliss calyx derpfest graphene lmodroid lumine matrixx clover yaap aospa; do
            find /system /system_ext /vendor /product -iname "*$name*" 2>/dev/null | while IFS= read -r path; do
                susfs add_sus_map "$path" >/dev/null 2>&1 || true
                susfs add_sus_path_loop "$path" >/dev/null 2>&1 || true
            done
        done
    fi

    if get_bool mask_gapps_traces 0; then
        find /system /system_ext /vendor /product -iname "*gapps*" 2>/dev/null | while IFS= read -r path; do
            susfs add_sus_map "$path" >/dev/null 2>&1 || true
            susfs add_sus_path_loop "$path" >/dev/null 2>&1 || true
        done
        find /data -maxdepth 1 -iname "*gapps*" 2>/dev/null | while IFS= read -r path; do
            susfs add_sus_map "$path" >/dev/null 2>&1 || true
            susfs add_sus_path_loop "$path" >/dev/null 2>&1 || true
        done
        find /data/misc /data/dalvik-cache /data/resource-cache -iname "*gapps*" 2>/dev/null | while IFS= read -r path; do
            susfs add_sus_map "$path" >/dev/null 2>&1 || true
            susfs add_sus_path_loop "$path" >/dev/null 2>&1 || true
        done
    fi

    if get_bool hide_debug_props 1; then
        if command -v resetprop >/dev/null 2>&1; then
            resetprop ro.debuggable 0 >/dev/null 2>&1 || true
            resetprop ro.secure 1 >/dev/null 2>&1 || true
        fi
    fi

    write_effective_config
    return 0
}

# Dump the effective post-defaults state for the webui. Single file in
# STATE, read with one cat - webview shells are unreliable at reading the
# module dir's config files directly, and effective state beats raw config.
write_effective_config() {
    out=$STATE_DIR/effective.conf
    tmp=$out.tmp
    : > "$tmp"
    for f in "$CONFIG" "$MODDIR/defaults.conf"; do
        [ -f "$f" ] || continue
        while IFS= read -r line || [ -n "$line" ]; do
            case "$line" in ''|'#'*) continue ;; esac
            key=${line%%=*}
            grep -q "^${key}=" "$tmp" 2>/dev/null && continue
            val=$(get_value "$key")
            [ -n "$val" ] || val=${line#*=}
            printf '%s=%s\n' "$key" "$val" >> "$tmp"
        done < "$f"
    done
    mv -f "$tmp" "$out" 2>/dev/null
}

count_rule_lines() {
    total=0; applied=0
    for f in paths paths_loop maps kstat redirects; do
        n=$(sed 's/#.*//' "$RULES_DIR/$f.txt" 2>/dev/null | grep -cve '^\s*$')
        total=$((total + n))
    done
    # Mounts hidden by the custom-ROM sweep and pty hiding are runtime-derived;
    # report rule-file based numbers on the card.
    applied=$total
    echo "$applied $total"
}
