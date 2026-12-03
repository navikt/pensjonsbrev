#!/usr/bin/env bash
# Usage: check-published-versions.sh <base-ref> [<head-ref>]
# Fails if a published artifact has changes in its sources or ABI dump without a version increase.
set -euo pipefail

base="$1"
head="${2:-HEAD}"

# artifact name | version file | path prefixes whose changes require a version bump
artifacts=(
  "brevdata|gradle/published/brevdata.properties|brevbaker/brevdata/src/main/ brevbaker/brevdata/api/"
  "markup|gradle/published/markup.properties|brevbaker/markup/model/src/main/ brevbaker/markup/model/api/ brevbaker/markup/dsl/src/main/ brevbaker/markup/dsl/api/"
  "brevbaker-api|gradle/published/brevbaker-api.properties|brevbaker/brevbaker-api/src/main/ brevbaker/brevbaker-api/api/"
  "pensjon-api-model|pensjon/pensjon-api-model/gradle.properties|pensjon/pensjon-api-model/src/main/"
  "alder-api-model|alder/alder-api-model/gradle.properties|alder/alder-api-model/src/main/"
  "ufoere-api-model|ufoere/ufoere-api-model/gradle.properties|ufoere/ufoere-api-model/src/main/"
)

read_version() {
  git show "$1:$2" 2>/dev/null | sed -n 's/^[[:space:]]*version[[:space:]]*=[[:space:]]*//p' | tr -d '[:space:]' | head -n1 || true
}

changed_files="$(git diff --name-only "$base" "$head")"
failed=0

for entry in "${artifacts[@]}"; do
  IFS='|' read -r name version_file paths <<<"$entry"

  changed="$(awk -v prefixes="$paths" 'BEGIN { n = split(prefixes, p, " ") } { for (i = 1; i <= n; i++) if (index($0, p[i]) == 1) { print; next } }' <<<"$changed_files")"
  [[ -z "$changed" ]] && continue

  old="$(read_version "$base" "$version_file")"
  new="$(read_version "$head" "$version_file")"

  if [[ -z "$new" ]]; then
    echo "::error file=$version_file::$name: fant ikke 'version' i $version_file"
    failed=1
  elif [[ -z "$old" ]]; then
    echo "✅ $name: ny versjon $new"
  elif [[ "$old" != "$new" && "$(printf '%s\n%s\n' "$old" "$new" | sort -V | tail -n1)" == "$new" ]]; then
    echo "✅ $name: $old -> $new"
  else
    echo "::error file=$version_file::$name er endret, men versjonen i $version_file er ikke økt (var $old, er $new)"
    echo "Endrede filer for $name:"
    sed 's/^/  - /' <<<"$changed"
    failed=1
  fi
done

exit "$failed"
