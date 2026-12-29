#!/usr/bin/env bash
# Offline character-set / glyph-coverage scan. Run with --help for all options.
set -euo pipefail
HERE="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)"
JAR="$HERE/../release/sheep-fontfix-0.1.0.jar"
if [[ ! -f "$JAR" ]]; then
  JAR="$HERE/target/sheep-fontfix-0.1.0.jar"
fi
if [[ ! -f "$JAR" ]]; then
  echo "sheep-fontfix jar not built yet; run scripts/build.sh" >&2
  exit 1
fi
exec java -jar "$JAR" scan "$@"
