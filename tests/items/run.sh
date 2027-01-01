# var.sh "<name>|<sed for server.properties>|<extra server command>" ...
S=@WORK@; W=$S/fresh; cd $W; export DISPLAY=:77 XDG_RUNTIME_DIR=$W/xdg LIBGL_ALWAYS_SOFTWARE=1 SDL_VIDEO_FORCE_EGL=1 SDL_VIDEO_X11_FORCE_EGL=1
V=26.4.1; J=$(ls -d /usr/lib/jvm/java-25-openjdk-*/bin|head -1); P=(); exec </dev/null
. $S/fns.sh
trap 'kill $G $B "${P[@]}" 2>/dev/null; true' EXIT
[ -f $S/sp.bak ] || cp bds/server.properties $S/sp.bak
sed -i 's/"edition": *"[A-Z]*"/"edition": "BEDROCK"/' run/config/edition-switch.json
K=${K:-3}
for n in $(seq $K); do D=$((79+n)); R=$S/items/run$n; rm -rf $R; mkdir -p $R; cp -r run/mods run/config run/options.txt $R/; sed -i 's/^renderDistance:.*/renderDistance:3/;s/^maxFps:.*/maxFps:20/;s/^simulationDistance:.*/simulationDistance:5/' $R/options.txt
 Xvfb :$D -screen 0 1280x720x24 >/dev/null 2>&1 & P+=($!); sleep .7; DISPLAY=:$D openbox >/dev/null 2>&1 & P+=($!)
 DISPLAY=:$D $J/java -Xmx2500M -Dmeter.delay=false $VMOPT --enable-native-access=ALL-UNNAMED --add-exports java.base/jdk.internal.misc=ALL-UNNAMED -cp "$(cat cp-$V.txt)" net.fabricmc.loader.impl.launch.knot.KnotClient --username T$n --version $V --gameDir $R --assetsDir $PWD/assets --assetIndex "$(cat assets-$V.txt)" --uuid 0000000000000000000000000000000$n --accessToken 0 --width 1280 --height 720 > $S/items/c$n.log 2>&1 & P+=($!)
done
G=
for n in $(seq $K); do for i in $(seq 80); do sleep 1; grep -q "Created: .*gui" $S/items/c$n.log && break; done; done; sleep 6
B_=$S/items/bds; cp $S/items/bds.properties $B_/server.properties; rm -f $B_/in $S/items/bds.log; mkfifo $B_/in; exec 3<>$B_/in; (cd $B_; LD_LIBRARY_PATH=. exec ./bedrock_server < in > $S/items/bds.log 2>&1) & B=$!
sleep 6
for n in $(seq $K); do export DISPLAY=:$((79+n)); clk 640 337 1 1.5; clk 640 361 1 6; clk 460 110; clk 637 665 1 2; for i in $(seq 20); do [ $(grep -c "Player Spawned" $S/items/bds.log) -ge $n ] && break; sleep 1; done; import -window root $S/items/j$n.png; done
srv "gamerule sendcommandfeedback false"; srv "gamerule domobspawning false"; srv "gamerule domobloot false"; srv "gamerule dodaylightcycle false"; srv "gamerule tntexplodes false"; srv "gamerule falldamage false"; srv "difficulty easy"; srv "time set 6000"; srv "gamemode survival @a"; sleep 1
. $S/items/${SC:-use.txt}
srv stop; sleep 3; kill $B 2>/dev/null; exec 3>&-
