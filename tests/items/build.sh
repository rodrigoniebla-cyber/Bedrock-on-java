S=@WORK@; J=/usr/lib/jvm/java-25-openjdk-amd64; cd @REPO@; rm -rf @WORK@/items/mod/out; mkdir -p @WORK@/items/mod/out
$J/bin/javac -proc:none -nowarn -d @WORK@/items/mod/out -cp "$(cat $S/fresh/cp-26.4.1.txt):$(ls $S/fresh/vb/*.jar $S/fresh/vb/META-INF/jars/*.jar 2>/dev/null | tr '\n' ':')bedrock/translator/build/classes/java/main" $(find @WORK@/items/mod/src -name '*.java') 2>&1 | grep -A3 "error" | head -20
cp @WORK@/items/mod/*.json @WORK@/items/mod/out/; $J/bin/jar cf @WORK@/items/meter.jar -C @WORK@/items/mod/out . 2>/dev/null
