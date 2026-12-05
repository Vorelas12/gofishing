#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"

grid_jar=${GRID_INVENTORY_JAR:?Set GRID_INVENTORY_JAR to the GridInventory 0.1.10 JAR for Hytale 0.7.7}
server_jar=${HYTALE_SERVER_JAR:-build/HytaleServer-0.7.7.jar}
java_tools=""
if [[ -n ${JAVA_HOME:-} ]]; then
    java_tools="$JAVA_HOME/bin/"
fi
mkdir -p build
if [[ ! -f $server_jar && -z ${HYTALE_SERVER_JAR:-} ]]; then
    curl -fsSL 'https://maven.hytale.com/release/com/hypixel/hytale/Server/0.7.7/Server-0.7.7.jar' -o "$server_jar.tmp"
    mv "$server_jar.tmp" "$server_jar"
fi
for dependency in "$server_jar" "$grid_jar"; do
    if [[ ! -f $dependency ]]; then
        printf 'Missing dependency: %s\n' "$dependency" >&2
        exit 1
    fi
done

staging=$(mktemp -d build/staging.XXXXXX)
trap 'rm -rf -- "$staging"' EXIT
mapfile -d '' sources < <(find src/main/java -name '*.java' -print0)
"${java_tools}javac" --release 25 -encoding UTF-8 -cp "$server_jar:$grid_jar" -d "$staging" "${sources[@]}"
cp -R src/main/resources/. "$staging"
version=$(sed -n 's/^[[:space:]]*"Version": "\([^"]*\)".*/\1/p' "$staging/manifest.json")
"${java_tools}jar" --create --file "build/gofishing-$version+hytale-0.7.7.jar" -C "$staging" .
