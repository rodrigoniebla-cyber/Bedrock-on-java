#!/bin/bash
# run.sh <work folder> <edition-switch jar> <Minecraft version>: installs the jar like a player would and joins a Java server.
# Then, without a restart, it switches to Bedrock, joins the Bedrock server from the same-network list, checks crafting, the chest, a bundle, the stonecutter,
# joining again, eating and
# movement under uneven lag, and switches back to the Java server. Ends with PASS or FAIL. Look at the pictures too.
# EXTRA_MODS="a.jar b.jar" adds more mods, and RULES='"some_mod":"BOTH"' sets when they are on.
HERE=$(cd "$(dirname "$0")" && pwd); W=$(cd "$1" && pwd); JAR=$(realpath "$2"); V=$3; cd "$W"; export DISPLAY=:77 XDG_RUNTIME_DIR="$W/xdg"; mkdir -p -m 700 xdg
J=$(ls -d /usr/lib/jvm/java-25-openjdk-*/bin | head -1); P=(); FAILED=0; exec </dev/null
stop() { [ -n "$G" ] && kill "$G" 2>/dev/null; for i in $(seq 30); do kill -0 "$G" 2>/dev/null || break; sleep .5; done; sleep 1; }
trap 'stop; exec 3>&-; kill "${P[@]}" 2>/dev/null' EXIT
check() { if [ "$2" = "$3" ]; then echo "ok    $1"; else echo "WRONG $1: $2, expected $3"; FAILED=1; fi; }
start() { $J/java -Xmx3G -Dmeter.delay=true --enable-native-access=ALL-UNNAMED --add-exports java.base/jdk.internal.misc=ALL-UNNAMED -cp "$(cat "cp-$V.txt")" \
    net.fabricmc.loader.impl.launch.knot.KnotClient --username Tester --version "$V" --gameDir "$W/run" --assetsDir "$W/assets" --assetIndex "$(cat "assets-$V.txt")" \
    --uuid 00000000000000000000000000000001 --accessToken 0 --width 1280 --height 720 > client.log 2>&1 & G=$!
  for i in $(seq 80); do sleep 1; grep -q "Created: .*gui" client.log && break; kill -0 $G 2>/dev/null || { echo "WRONG the game didn't start, see client.log"; exit 1; }; done; sleep 4; }
b() { xdotool mousedown $1; sleep .07; xdotool mouseup $1; }
clk() { xdotool mousemove $1 $2; sleep .25; b ${3:-1}; sleep ${4:-1}; }
srv() { echo "$*" >&3; }
has() { L=$(wc -l < bds.log); srv "testfor @a[hasitem={item=$1,quantity=$2}]"; sleep .5; tail -n +$((L+1)) bds.log | grep -q "Found Tester" && echo yes || echo no; }
export LIBGL_ALWAYS_SOFTWARE=1 SDL_VIDEO_FORCE_EGL=1 SDL_VIDEO_X11_FORCE_EGL=1
Xvfb :77 -screen 0 1280x720x24 >/dev/null 2>&1 & P+=($!); sleep 1; openbox >/dev/null 2>&1 & P+=($!)
rm -f bds/in; mkfifo bds/in; exec 3<>bds/in; (cd bds; LD_LIBRARY_PATH=. exec ./bedrock_server < in > ../bds.log 2>&1) & P+=($!)
rm -rf java; mkdir -p java; echo eula=true > java/eula.txt; printf 'online-mode=false\nwhite-list=false\ndifficulty=peaceful\ngamemode=creative\nforce-gamemode=true\nlevel-type=minecraft\\:flat\nview-distance=4\nspawn-protection=0\nenforce-secure-profile=false\n' > java/server.properties
(cd java; exec $J/java -Xmx1G -jar "../server-$V.jar" nogui > ../java.log 2>&1) & P+=($!)
rm -rf run/mods run/config; mkdir -p run/mods run/config; cp "$JAR" run/mods/; [ -n "$EXTRA_MODS" ] && cp $EXTRA_MODS run/mods/
echo '{"edition":"JAVA","rules":{'"$RULES"'},"contentMods":[],"turnedOff":[],"autoUpdate":false,"unproven":{},"unprovenVersions":{},"rejected":[]}' > run/config/edition-switch.json
start; import -window root home.png; stop; check "the Bedrock mod was installed" "$(ls run/mods | grep -c '^viafabricplus-.*jar$')" 1
rm -rf meter; mkdir -p meter/vb; unzip -qo run/mods/viafabricplus-*.jar 'META-INF/jars/*' -d meter/vb
cp -r "$HERE"/meter/*.json meter/; mkdir meter/out; cp meter/*.json meter/out/
$J/javac -proc:none -nowarn -d meter/out -cp "$(cat "cp-$V.txt"):$(ls meter/vb/META-INF/jars/*.jar | tr '\n' ':')" $(find "$HERE/meter/src" -name '*.java') 2>meter/javac.log || { cat meter/javac.log; exit 1; }
$J/jar cf run/mods/meter.jar -C meter/out .
edition() { kill -0 $G 2>/dev/null && grep -oE '"edition": *"[A-Z]+' run/config/edition-switch.json | grep -oE '[A-Z]+$' || echo closed; }
joinJava() { N=$(grep -c "Tester joined the game" java.log); clk 640 337 1 1.5; clk 637 612 1 1.5; xdotool key ctrl+a; xdotool type --delay 30 localhost; sleep .5; xdotool key Return
  for i in $(seq 20); do [ $(grep -c "Tester joined the game" java.log) -gt $N ] && break; sleep 1; done; sleep 4; import -window root "$1"; check "joined the Java server" $(( $(grep -c "Tester joined the game" java.log) - N )) 1; }
joinBedrock() { N=$(grep -c "Player Spawned" bds.log); clk 640 337; clk 640 361 1 7; import -window root list.png; clk 460 110; clk 637 665 1 3
  for i in $(seq 25); do [ $(grep -c "Player Spawned" bds.log) -gt $N ] && break; sleep 1; done; sleep 3; import -window root "$1"
  [ $(grep -c "Player Spawned" bds.log) -gt $N ] || { echo "WRONG couldn't join, see list.png and $1"; exit 1; }; echo "ok    $2"; }
leave() { xdotool key Escape; sleep 1; clk 640 401 1 3; xdotool key Escape; sleep 1.5; }
for i in $(seq 60); do grep -q "Done (" java.log && break; sleep 1; done
start; joinJava java1.png; leave; clk 740 241 1 2; import -window root switched.png; check "switched to Bedrock without a restart" "$(edition)" BEDROCK
joinBedrock joined.png joined
srv "clear Tester"; srv "setblock 2 101 3 air"; srv "setblock 2 101 3 chest"; srv "give Tester oak_log 8"; srv "tp Tester 0.5 101 1.2 0 25"; sleep 1.5
b 3; sleep 1; clk 494 484; clk 540 234; clk 724 266; clk 568 408; xdotool keydown shift; clk 724 266; xdotool keyup shift; sleep .8; import -window root craft.png
xdotool key Escape; sleep .6; check "crafted 32 planks" "$(has oak_planks 32)" yes; check "used all logs" "$(has oak_log 0)" yes
srv "tp Tester 2.5 101 1.2 0 25"; sleep 1.2; b 3; sleep 1.2; xdotool keydown shift; clk 568 408; for x in 494 530 566 602 638 674 710 746 782; do clk $x 484; done; xdotool keyup shift
import -window root chest.png; xdotool key Escape; sleep .6; check "stored them in the chest" "$(has oak_planks 0)" yes
b 3; sleep 1.2; xdotool keydown shift; clk 494 234; clk 530 234; xdotool keyup shift; xdotool key Escape; sleep .6; check "took them back" "$(has oak_planks 32)" yes
srv "clear Tester"; sleep .4; srv "give Tester diamond 5"; sleep .4; srv "give Tester bundle 1"; sleep .4; srv "give Tester dirt 3"; sleep .8; xdotool key e; sleep 1; for x in 496 532 568 532; do clk $x 494; done
import -window root bundle.png; check "put items in the bundle" "$(has diamond 0)$(has dirt 0)$(has bundle 1)" yesyesyes; clk 532 494 3; clk 640 494; check "took the newest one out" "$(has diamond 0)$(has dirt 3)" yesyes
clk 532 494 3; clk 676 494; check "took the other one out" "$(has diamond 5)" yes; xdotool key e; sleep .6
inSlot() { L=$(wc -l < bds.log); srv "testfor @a[hasitem={item=$1,quantity=$2,location=slot.hotbar,slot=$3}]"; sleep .5; tail -n +$((L+1)) bds.log | grep -q "Found Tester" && echo yes || echo no; }
srv "clear Tester"; sleep .4; srv "give Tester stone 9"; sleep .8; xdotool key e; sleep 1; clk 496 494; xdotool key e; sleep .8; check "closing the inventory put the held item back" "$(inSlot stone 9 0)" yes
srv "setblock 2 101 3 air"; sleep .3; srv "setblock 2 101 3 stonecutter_block"; sleep .8; b 3; sleep 1.2; xdotool keydown shift; clk 496 494; xdotool keyup shift; clk 584 240; import -window root stonecutter.png
clk 766 276; clk 532 494; xdotool key e; sleep .8; check "the stonecutter used one stone" "$(has stone 8)" yes
srv "clear Tester"; sleep .4; srv "give Tester bundle 1"; sleep .4; srv "give Tester diamond 5"; sleep .8; xdotool key e; sleep 1; clk 532 494; clk 496 494; xdotool key e; sleep .6
leave; joinBedrock rejoined.png "joined again"; xdotool key e; sleep 1; clk 496 494 3; clk 568 494; import -window root rejoinbundle.png; xdotool key e; sleep .6; check "the bundle kept its items" "$(inSlot diamond 5 2)" yes
srv "clear Tester"; srv "tp Tester 10.5 101 -49 0 0"; sleep .8; srv "give Tester golden_apple 9"; sleep 1; xdotool key 1; sleep .3; xdotool keydown w mousedown 3; sleep 6.2; xdotool mouseup 3 keyup w; sleep 1
import -window root eating.png; check "ate three apples in a row while walking" "$(has golden_apple 6)" yes
srv "tp Tester 10.5 101 -49 0 0"; sleep 2; L=$(wc -l < client.log); xdotool keydown Control_L keydown w keydown space; sleep 9; xdotool keyup space keyup w keyup Control_L; sleep 1.5
tail -n +$L client.log | grep METER > move.txt; check "times pulled back while moving" "$(grep -c pull move.txt)" 0
Z=$(grep ' at ' move.txt | tail -1 | grep -oE '[-0-9.E]+\)$' | tr -d ')'); check "actually moved" "$(python3 -I -c "print(float('${Z:--49}') > -30)")" True
leave; clk 536 241 1 2; check "switched back to Java without a restart" "$(edition)" JAVA; joinJava java2.png
[ $FAILED = 0 ] && echo "PASS $V" || { echo "FAIL $V"; exit 1; }
