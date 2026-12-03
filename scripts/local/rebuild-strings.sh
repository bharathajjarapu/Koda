#!/usr/bin/env bash
# Rebuild every values*/strings.xml from an upstream commit, then drop what nothing
# references. Koda Local's string files are always "upstream minus dead"; fork-only
# strings live in values/strings_local.xml. Writes the paths it touched to <changed-list>.
# Usage: bash scripts/local/rebuild-strings.sh <upstream-commit> <changed-list>
set -euo pipefail
upstream=$1
changed=$(realpath -m -- "$2")
cd -- "$(git rev-parse --show-toplevel)"
removed=scripts/local/removed-paths.txt
git ls-tree -r -z --name-only "$upstream" -- app/src/main/res |
    while IFS= read -r -d '' path; do
        [[ "$path" =~ ^app/src/main/res/values[^/]*/strings\.xml$ ]] || continue
        grep -qxF -- "$path" "$removed" && continue
        git show "$upstream:$path" > "$path"
        printf '%s\n' "$path"
    done > "$changed.rebuilt"
python3 scripts/local/prune-strings.py --changed-file "$changed.pruned" >&2
sort -u "$changed.rebuilt" "$changed.pruned" > "$changed"
rm -f -- "$changed.rebuilt" "$changed.pruned"
