#!/usr/bin/env bash
#-----------------------------------------------------------------------
#  select_jdk.sh  --  meant to be SOURCED by the packaging scripts:
#
#      source "$(dirname "$0")/select_jdk.sh"
#      select_jdk
#
#  Lists every JDK installed on this machine that has JavaFX bundled
#  (e.g. Zulu "fx", Liberica "full") and lets you choose one. JDKs
#  without bundled JavaFX are NOT listed.
#
#  Searched locations: SDKMAN, /usr/libexec/java_home, /Library/Java/...,
#  ~/Library/Java/..., /usr/lib/jvm, and $JAVA_HOME.
#
#  Exports:
#      JAVA_HOME     the chosen JDK (also put first on PATH)
#      MODULE_PATH   value for jpackage --module-path  ($JAVA_HOME/jmods)
#
#  Selection:
#    - KLIKR_JAVA_HOME=/path   explicit, no question asked (must have JavaFX)
#    - no terminal (CI, pipe)  default JDK, no question asked
#    - otherwise               numbered list, Enter = default
#  Default = SDKMAN "current", else $JAVA_HOME, else the first in the list.
#
#  To get a JavaFX-bundled JDK:  sdk install java 27.0.0-fx+35-zulu
#-----------------------------------------------------------------------

_sj_candidates=()

_sj_has_fx() { [ -f "$1/jmods/javafx.base.jmod" ]; }

# Add a JDK home to the candidate list: must have jpackage AND bundled JavaFX; deduplicated
_sj_add() {
    local p="$1" c
    [ -n "$p" ] && [ -d "$p" ] || return 0
    p="$(cd "$p" && pwd -P)" || return 0
    [ -x "$p/bin/jpackage" ] || return 0
    _sj_has_fx "$p" || return 0
    for c in "${_sj_candidates[@]:-}"; do
        [ "$c" = "$p" ] && return 0
    done
    _sj_candidates+=("$p")
}

_sj_label() {
    local h="$1" v i
    v="$(sed -n 's/^JAVA_VERSION="\(.*\)"/\1/p' "$h/release" 2>/dev/null | head -1)"
    i="$(sed -n 's/^IMPLEMENTOR="\(.*\)"/\1/p' "$h/release" 2>/dev/null | head -1)"
    echo "${v:-?} ${i:-}"
}

select_jdk() {
    local sdk_dir="$HOME/.sdkman/candidates/java"
    local sdk_current="" java_home_real="" d line ans i n default_idx=0 chosen=""

    [ -d "$sdk_dir/current" ] && sdk_current="$(cd "$sdk_dir/current" && pwd -P)"
    [ -n "${JAVA_HOME:-}" ] && [ -d "$JAVA_HOME" ] && java_home_real="$(cd "$JAVA_HOME" && pwd -P)"

    # ---- explicit override ----
    if [ -n "${KLIKR_JAVA_HOME:-}" ]; then
        chosen="$KLIKR_JAVA_HOME"
        if [ ! -x "$chosen/bin/jpackage" ] || ! _sj_has_fx "$chosen"; then
            echo "ERROR: KLIKR_JAVA_HOME='$chosen' is not a JDK with jpackage and bundled JavaFX."
            return 1
        fi
    else
        # ---- gather JavaFX-bundled JDKs ----
        _sj_candidates=()
        _sj_add "$sdk_current"
        for d in "$sdk_dir"/*/; do
            case "$d" in */current/) ;; *) _sj_add "$d" ;; esac
        done
        if [ -x /usr/libexec/java_home ]; then
            while IFS= read -r line; do
                _sj_add "$line"
            done < <(/usr/libexec/java_home -V 2>&1 | grep -o ' /.*$' | sed 's/^ //')
        fi
        for d in /Library/Java/JavaVirtualMachines/*/Contents/Home \
                 "$HOME"/Library/Java/JavaVirtualMachines/*/Contents/Home \
                 /usr/lib/jvm/*; do
            _sj_add "$d"
        done
        _sj_add "$java_home_real"

        n=${#_sj_candidates[@]}
        if [ "$n" -eq 0 ]; then
            echo "ERROR: no installed JDK with bundled JavaFX (and jpackage) was found."
            echo "       Install one, e.g.:  sdk install java 27.0.0-fx+35-zulu"
            return 1
        fi

        # default: SDKMAN current, else $JAVA_HOME, else first
        for ((i = 0; i < n; i++)); do
            if [ -n "$sdk_current" ] && [ "${_sj_candidates[$i]}" = "$sdk_current" ]; then default_idx=$i; break; fi
            if [ -n "$java_home_real" ] && [ "${_sj_candidates[$i]}" = "$java_home_real" ]; then default_idx=$i; fi
        done

        if [ ! -t 0 ]; then
            chosen="${_sj_candidates[$default_idx]}"          # non interactive
        else
            echo "JDKs with bundled JavaFX found on this machine:"
            for ((i = 0; i < n; i++)); do
                printf "  %d) %s\n       %s%s%s\n" "$((i + 1))" "${_sj_candidates[$i]}" \
                    "$(_sj_label "${_sj_candidates[$i]}")" \
                    "$([ "${_sj_candidates[$i]}" = "$sdk_current" ] && echo '  (SDKMAN current)')" \
                    "$([ "$i" -eq "$default_idx" ] && echo '  (default)')"
            done
            read -r -p "Select [1-$n] (Enter = $((default_idx + 1))): " ans
            if [ -z "$ans" ]; then
                chosen="${_sj_candidates[$default_idx]}"
            elif [[ "$ans" =~ ^[0-9]+$ ]] && [ "$ans" -ge 1 ] && [ "$ans" -le "$n" ]; then
                chosen="${_sj_candidates[$((ans - 1))]}"
            else
                echo "ERROR: invalid selection '$ans'"; return 1
            fi
        fi
    fi

    export JAVA_HOME="$chosen"
    export PATH="$JAVA_HOME/bin:$PATH"
    export MODULE_PATH="$JAVA_HOME/jmods"

    echo "Using JDK  : $JAVA_HOME"
    echo "             $(_sj_label "$JAVA_HOME")"
    echo "Module path: $MODULE_PATH"
}
