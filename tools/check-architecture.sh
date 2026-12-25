#!/usr/bin/env bash
#
# ZzuCampus layered architecture & logging guardrail.
# Run locally or in CI: bash tools/check-architecture.sh
#
# Rules enforced:
#   1. core  -> must not depend on model / data / ui / ai / widget / reminder
#   2. model -> must not depend on data / ui / ai / widget / reminder
#   3. data  -> must not depend on ui
#   4. widget -> must not depend on ui
#   5. src/main must not call raw android.util.Log.* outside core/AppLog.kt

set -euo pipefail

SRC="app/src/main/kotlin/edu/zzu/campushelper"

strip_comments() {
  grep -rnE "edu\.zzu\.campushelper\." "$1" --include='*.kt' 2>/dev/null \
    | tr -d '\r' \
    | grep -vE ':[0-9]+: *(//|\*)' \
    | sed -E 's://.*::' || true
}

fail=0
report() {
  local title="$1"
  local body="$2"
  if [[ -n "$body" ]]; then
    echo "FAIL: $title"
    echo "$body"
    fail=1
  fi
}

if [[ -d "$SRC/core" ]]; then
  core_bad=$(strip_comments "$SRC/core" | grep -E "edu\.zzu\.campushelper\.(model|data|ui|ai|widget|reminder)\." || true)
  report "core layer must not depend on feature/data/ui layers" "$core_bad"
fi

if [[ -d "$SRC/model" ]]; then
  model_bad=$(strip_comments "$SRC/model" | grep -E "edu\.zzu\.campushelper\.(data|ui|ai|widget|reminder)\." || true)
  report "model layer must not depend on data/ui/ai/widget/reminder" "$model_bad"
fi

if [[ -d "$SRC/data" ]]; then
  data_bad=$(strip_comments "$SRC/data" | grep -E "edu\.zzu\.campushelper\.ui\." || true)
  report "data layer must not depend on ui" "$data_bad"
fi

if [[ -d "$SRC/widget" ]]; then
  widget_bad=$(strip_comments "$SRC/widget" | grep -E "edu\.zzu\.campushelper\.ui\." || true)
  report "widget layer must not depend on ui" "$widget_bad"
fi

raw_log_bad=$(grep -rnE '\bLog\.(v|d|i|w|e|wtf)\(' "$SRC" --include='*.kt' 2>/dev/null \
  | tr -d '\r' \
  | grep -vE '/core/AppLog\.kt:' \
  | grep -vE ':[0-9]+: *(//|\*)' || true)
report "raw Log.* found in src/main; route through AppLog for sanitization" "$raw_log_bad"

if [[ $fail -eq 0 ]]; then
  echo "OK: Layered dependency direction verified (core -> model -> data -> ui; widget decoupled from ui)"
  echo "OK: Logging exit verified (no raw Log.* outside core/AppLog.kt)"
fi

exit $fail
