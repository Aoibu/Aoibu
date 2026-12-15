#!/usr/bin/env bash
# Builds AOIBU-pack.zip: every plugin and setting the server needs, ready to upload
# to a hosting panel (Falix, etc.) and unzip in the server's main folder.
# Usage: make-pack.sh <path to AoibuCore.jar> <output zip> [folder for the loose files]
set -euo pipefail
JAR="$(realpath "$1")"; OUT="$(realpath -m "$2")"; LOOSE="${3:+$(realpath -m "$3")}"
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
# The same files one by one, with fixed names, for file managers that cannot unzip.
if [ -n "$LOOSE" ]; then
  mkdir -p "$LOOSE"
  for f in plugins/*.jar; do
    n=$(basename "$f"); n=${n%%-[0-9]*}; n=${n%.jar}.jar
    cp "$f" "$LOOSE/$n"
  done
  cp plugins/Geyser-Spigot/config.yml "$LOOSE/config.yml"
  ls -la "$LOOSE"
fi
