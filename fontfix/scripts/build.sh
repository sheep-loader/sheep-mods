#!/usr/bin/env bash
# Build Sheep FontFix, run unit tests, write release jar + sha256 and optionally install into ../../sheep-mod.
set -euo pipefail
HERE="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)"
ROOT="$(cd -- "$HERE/../.." && pwd)"
VERSION="0.1.0"
JAR="$HERE/target/sheep-fontfix-$VERSION.jar"
RELEASE_DIR="$(cd -- "$HERE/.." && pwd)/release"
INSTALL=0
SKIP_TESTS=0
for arg in "$@"; do
  case "$arg" in
    --install) INSTALL=1 ;;
    --skip-tests) SKIP_TESTS=1 ;;
    *) echo "usage: $0 [--install] [--skip-tests]" >&2; exit 2 ;;
  esac
done

cd "$HERE"
if [[ -n "${SHEEP_AGENT_JAR:-}" ]]; then MVN_EXTRA="-Dsheep.agent.jar=$SHEEP_AGENT_JAR"; else MVN_EXTRA=""; fi
if [[ -n "${SHEEP_MIXIN_JAR:-}" ]]; then MVN_EXTRA="$MVN_EXTRA -Dsheep.mixin.jar=$SHEEP_MIXIN_JAR"; fi
if [[ "$SKIP_TESTS" == "1" ]]; then
  mvn -q clean package -DskipTests $MVN_EXTRA
else
  mvn -q clean package $MVN_EXTRA
fi

mkdir -p "$RELEASE_DIR"
cp "$JAR" "$RELEASE_DIR/sheep-fontfix-$VERSION.jar"
( cd "$RELEASE_DIR" && sha256sum "sheep-fontfix-$VERSION.jar" > "sheep-fontfix-$VERSION.jar.sha256" )
echo "Built $RELEASE_DIR/sheep-fontfix-$VERSION.jar"
cat "$RELEASE_DIR/sheep-fontfix-$VERSION.jar.sha256"

if [[ "$INSTALL" == "1" ]]; then
  cp "$JAR" "$ROOT/sheep-mod/sheep-fontfix.jar"
  echo "Installed $ROOT/sheep-mod/sheep-fontfix.jar"
  echo "Check with: java -jar \"$ROOT/sheep-mod/.sheep/bin/sheep-cli.jar\" check-mod \"$ROOT/sheep-mod/sheep-fontfix.jar\" --game-dir \"$ROOT\""
fi
