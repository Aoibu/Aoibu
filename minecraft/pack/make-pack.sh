#!/usr/bin/env bash
# Builds AOIBU-pack.zip: every plugin and setting the server needs, ready to upload
# to a hosting panel (Falix, etc.) and unzip in the server's main folder.
# Usage: make-pack.sh <path to AoibuCore.jar> <output zip>
set -euo pipefail
JAR="$(realpath "$1")"; OUT="$(realpath -m "$2")"
HERE="$(cd "$(dirname "$0")" && pwd)"
WORK="$(mktemp -d)"; trap 'rm -rf "$WORK"' EXIT
cp -r "$HERE/files/." "$WORK/"
cd "$WORK/plugins"
cp "$JAR" AoibuCore.jar
for p in viaversion viabackwards viarewind; do
  url=$(curl -fsSL "https://api.modrinth.com/v2/project/$p/version?loaders=%5B%22paper%22%5D" |
    python3 -c 'import sys,json; v=[v for v in json.load(sys.stdin) if v["version_type"]=="release"][0]; print([f["url"] for f in v["files"] if f["primary"]][0])')
  curl -fsSL -o "$(basename "$url")" "$url"
done
curl -fsSL -o Geyser-Spigot.jar https://download.geysermc.org/v2/projects/geyser/versions/latest/builds/latest/downloads/spigot
curl -fsSL -o floodgate-spigot.jar https://download.geysermc.org/v2/projects/floodgate/versions/latest/builds/latest/downloads/spigot
cd "$WORK"
rm -f "$OUT"
zip -qr "$OUT" .
unzip -l "$OUT"
