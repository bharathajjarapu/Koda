#!/usr/bin/env bash
set -euo pipefail
export LC_ALL=C

if [[ $# -ne 2 ]]; then
    echo 'Usage: bash scripts/local/sync-upstream.sh <new-sync-branch> <report-directory>' >&2
    exit 1
fi
branch=$1
mkdir -p -- "$2"
out=$(cd -- "$2" && pwd -P)
cd -- "$(git rev-parse --show-toplevel)"
if [[ "$out" == "$PWD" || "$out" == "$PWD/"* ]]; then
    echo 'Use a report directory outside the worktree.' >&2
    exit 1
fi
status=$(git status --porcelain=v1)
if [[ -n "$status" || $(git rev-parse --is-shallow-repository) == true ]] ||
    git rev-parse -q --verify MERGE_HEAD >/dev/null; then
    echo 'Run from a clean, full checkout without a merge in progress.' >&2
    exit 1
fi

base=$(git rev-parse --verify 'refs/heads/local-edition^{commit}')
git fetch --no-tags https://github.com/ivorisnoob/Koda.git refs/heads/beta
upstream=$(git rev-parse --verify 'FETCH_HEAD^{commit}')
finish() {
    printf 'Upstream sync %s. Report: %s\n' "$1" "$report"
    if [[ -n ${GITHUB_OUTPUT:-} ]]; then
        printf 'outcome=%s\nbase=%s\nupstream=%s\ncandidate=%s\n' "$1" "$base" "$upstream" "${candidate:-}" >> "$GITHUB_OUTPUT"
    fi
    exit "$2"
}
report="$out/report.md"
printf '# Koda Local upstream sync\n\nLocal base `%s`\n\nUpstream beta `%s`\n' "$base" "$upstream" > "$report"
if git merge-base --is-ancestor "$upstream" "$base"; then
    printf '\nUpstream beta is already integrated.\n' >> "$report"
    finish noop 0
else
    [[ $? -eq 1 ]] || exit 1
fi
common=$(git merge-base "$base" "$upstream")

work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT
manifest=scripts/local/removed-paths.txt
git show "$base:$manifest" > "$work/removals"
git show "$base:scripts/local/removed-prefixes.txt" > "$work/prefixes"
git diff --name-status -z --no-renames --diff-filter=AM "$common" "$upstream" -- > "$work/changes"
git diff --name-status -z -M --diff-filter=R "$common" "$upstream" -- > "$work/renames"

declare -A removed=() modified=() renamed=()
additions=() prefixes=()
while IFS= read -r path || [[ -n "$path" ]]; do
    [[ -z "$path" || "$path" == \#* ]] || removed["$path"]=1
done < "$work/removals"
while IFS= read -r prefix || [[ -n "$prefix" ]]; do
    [[ -z "$prefix" || "$prefix" == \#* ]] && continue
    [[ "$prefix" == */ ]] || { printf 'Missing trailing slash: %q\n' "$prefix" >&2; exit 1; }
    prefixes+=("$prefix")
done < "$work/prefixes"
while IFS= read -r -d '' status && IFS= read -r -d '' path; do
    if [[ "$status" == A ]]; then
        additions+=("$path")
    else
        modified["$path"]=1
    fi
done < "$work/changes"
printf '\n## Upstream renames to review\n\n' >> "$report"
while IFS= read -r -d '' status && IFS= read -r -d '' old && IFS= read -r -d '' path; do
    renamed["$old"]=1
    renamed["$path"]=1
    printf '    %q -> %q\n' "$old" "$path" >> "$report"
done < "$work/renames"

git switch --create "$branch" "$base"
if ! git -c rerere.enabled=false -c merge.renames=true merge --no-ff --no-commit "$upstream"; then
    git rev-parse --verify MERGE_HEAD >/dev/null || exit 1
fi

is_removed() {
    [[ "$1" != .github/workflows && "$1" != .github/workflows/* ]] || return 1
    [[ ${removed["$1"]+yes} ]] && return 0
    local prefix
    for prefix in "${prefixes[@]}"; do
        [[ "$1" == "$prefix"* ]] && return 0
    done
    return 1
}

printf '\n## Removed paths kept deleted\n\n' >> "$report"
git status --porcelain=v1 -z --untracked-files=no --no-renames > "$work/status"
while IFS= read -r -d '' entry; do
    path=${entry:3}
    if [[ ${entry:0:2} == DU && "$path" != .github/workflows && "$path" != .github/workflows/* &&
        ${removed["$path"]+yes} && ${modified["$path"]+yes} && ! ${renamed["$path"]+yes} ]]; then
        git --literal-pathspecs rm -- "$path"
        printf '    %q\n' "$path" >> "$report"
    fi
done < "$work/status"

printf '\n## Upstream additions\n\n' >> "$report"
added_removals=false
for path in "${additions[@]}"; do
    if is_removed "$path" && [[ ! ${renamed["$path"]+yes} && "$path" != *$'\n'* && "$path" != *$'\r'* ]] &&
        ! git cat-file -e "$base:$path" 2>/dev/null &&
        git --literal-pathspecs diff --cached --quiet "$upstream" -- "$path" &&
        [[ -f "$path" || -L "$path" ]]; then
        # Without --cached, git rm rejects a newly staged file even when it matches the worktree.
        git --literal-pathspecs rm --cached -- "$path"
        rm -- "$path"
        removed["$path"]=1
        added_removals=true
        printf '    Drop   %q\n' "$path" >> "$report"
    else
        printf '    Review %q\n' "$path" >> "$report"
    fi
done

# String files are upstream's minus what nothing references (fork strings live in
# values/strings_local.xml), so they are rebuilt from upstream and pruned, never merged.
printf '\n## Unused strings pruned\n\n' >> "$report"
prune_failed=false
if bash scripts/local/rebuild-strings.sh "$upstream" "$work/strings" >> "$report" 2>&1; then
    while IFS= read -r path; do
        git --literal-pathspecs add -- "$path"
    done < "$work/strings"
else
    printf '\nString pruning failed; resolve the conflicts above, then run scripts/local/rebuild-strings.sh.\n' >> "$report"
    prune_failed=true
fi
git diff --name-only -z --diff-filter=U -- > "$work/conflicts"
git diff --cached --name-only -z "$base" -- .github/workflows > "$work/workflows"
git diff --cached --name-only -z --no-renames --diff-filter=D "$upstream" -- > "$work/deletions"
git ls-files -z --deduplicate > "$work/tracked"
print_paths() {
    [[ -s "$2" ]] || return 0
    printf '\n## %s\n\n' "$1"
    while IFS= read -r -d '' path; do
        printf '    %q\n' "$path"
    done < "$2"
}
print_paths 'Unresolved conflicts' "$work/conflicts" >> "$report"
print_paths 'Workflow changes require manual review' "$work/workflows" >> "$report"
while IFS= read -r -d '' path; do
    [[ ${removed["$path"]+yes} ]] || printf '%s\0' "$path"
done < "$work/deletions" > "$work/unlisted"
print_paths 'Unlisted removals require manual review' "$work/unlisted" >> "$report"
while IFS= read -r -d '' path; do
    [[ ! ${removed["$path"]+yes} ]] || printf '%s\0' "$path"
done < "$work/tracked" > "$work/restored"
print_paths 'Listed removals still in the index' "$work/restored" >> "$report"

if "$added_removals"; then
    if ! git diff --cached --quiet "$base" -- "$manifest"; then
        printf '\nReview the upstream edit to the removal inventory before recording new removals.\n' >> "$report"
        finish blocked 2
    fi
    {
        sed -n '/^#/p' "$work/removals"
        printf '%s\n' "${!removed[@]}" | sort -u
    } > "$manifest"
    git add -- "$manifest"
fi

if "$prune_failed" || [[ -s "$work/conflicts" || -s "$work/workflows" || -s "$work/unlisted" || -s "$work/restored" ]]; then
    finish blocked 2
fi

if ! git diff --cached --check > "$work/diff-check"; then
    printf '\n## Merge diff check failed\n\n' >> "$report"
    sed 's/^/    /' "$work/diff-check" >> "$report"
    finish blocked 2
fi
base_time=$(git show -s --format=%ct "$base")
upstream_time=$(git show -s --format=%ct "$upstream")
date=$((base_time > upstream_time ? base_time : upstream_time))
GIT_AUTHOR_DATE="@$date +0000" GIT_COMMITTER_DATE="@$date +0000" git commit -m 'Merge upstream beta into Koda Local'
candidate=$(git rev-parse HEAD)
[[ $(git rev-list --parents -n 1 HEAD) == "$candidate $base $upstream" ]]
git diff --quiet "$base" "$candidate" -- .github/workflows
printf '\nCandidate `%s`\n' "$candidate" >> "$report"
finish ready 0
