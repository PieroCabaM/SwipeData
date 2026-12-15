#!/bin/bash
set -eu
B=${B:-$ANDROID_HOME/build-tools/34.0.0}
A=${A:-$ANDROID_HOME/platforms/android-34/android.jar}
out=$(mktemp -d)
mkdir "$out/classes"
if [ -n "${ECJ:-}" ]; then
 java -jar "$ECJ" -8 -proc:none -classpath "$A" -d "$out/classes" Main.java Selection.java PixelArt.java ZoomPhoto.java
else
 javac -source 8 -target 8 -classpath "$A" -d "$out/classes" Main.java Selection.java PixelArt.java ZoomPhoto.java
fi
jarfile="$out/code.zip"
(cd "$out/classes" && zip -qr "$jarfile" .)
"$B/d8" --min-api 30 --lib "$A" --output "$out" "$jarfile"
"$B/aapt2" compile --dir res -o "$out/res.zip"
"$B/aapt2" link -A assets -I "$A" --manifest AndroidManifest.xml -o "$out/base.apk" "$out/res.zip"
(cd "$out" && zip -q base.apk classes.dex)
"$B/zipalign" 4 "$out/base.apk" "$out/ready.apk"
"$B/apksigner" sign --ks "$KEYSTORE" --ks-pass env:STOREPASS --out SwipeData.apk "$out/ready.apk"
"$B/apksigner" verify --verbose SwipeData.apk
