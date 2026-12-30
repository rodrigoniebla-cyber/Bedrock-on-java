#!/bin/bash
# prepare.sh <empty work folder>: downloads Minecraft, Fabric and the newest official Bedrock server for run.sh
set -euo pipefail
HERE=$(cd "$(dirname "$0")" && pwd); W=$(mkdir -p "$1" && cd "$1" && pwd); export DEBIAN_FRONTEND=noninteractive
need="openjdk-25-jdk xvfb openbox xdotool imagemagick libglx-mesa0 libegl-mesa0 unzip curl"
dpkg -s $need >/dev/null 2>&1 || { apt-get update -qq || true; apt-get install -y -qq $need >"$W/apt.log" 2>&1; }
python3 -I "$HERE/fetch.py" "$W" "$HERE/../../download/latest.json"
[ -x "$W/bds/bedrock_server" ] || { mkdir -p "$W/bds"; curl -sS -m 300 -A Mozilla/5.0 -o "$W/bds.zip" "$(cat "$W/bds.url")"; unzip -q "$W/bds.zip" -d "$W/bds"; rm "$W/bds.zip"; }
chmod +x "$W/bds/bedrock_server"; mkdir -p "$W/bds/worlds"; unzip -qo "$HERE/world.zip" -d "$W/bds/worlds"
set_() { sed -i "s/^$1=.*/$1=$2/" "$W/bds/server.properties"; }
set_ force-gamemode true; set_ online-mode false; set_ allow-list false; set_ view-distance 8; set_ level-name "Skyblock Test"
mkdir -p "$W/run/mods" "$W/run/config"
printf 'onboardAccessibility:false\nguiScale:2\nskipMultiplayerWarning:true\nnarrator:0\nrenderDistance:4\nmaxFps:30\npauseOnLostFocus:false\ntutorialStep:none\nlang:en_us\n' > "$W/run/options.txt"
echo "ready: $W, Minecraft $(cat "$W/versions"), Bedrock server $(grep -oE '[0-9.]+[0-9]' <<<"$(basename "$(cat "$W/bds.url")")")"
