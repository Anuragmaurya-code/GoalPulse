#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
out=app/build/checks
mkdir -p "$out"
src=app/src/main/java/dev/goalpulse
javac --release 8 -encoding UTF-8 -d "$out" "$src"/{QuietHours,Checklist,DailyEntry,FocusDay,Companion,Doom,Voldemort,Goal,WidgetState,WidgetArt,WidgetStyle,Mask}.java tests/WidgetPreview.java
image_tool=magick
if ! command -v magick >/dev/null; then image_tool=convert; fi
"$image_tool" app/src/main/res/drawable-nodpi/portraits.webp "$out/portraits.png"
"$image_tool" app/src/main/res/drawable-nodpi/voldemort.webp "$out/voldemort.png"
java -Djava.awt.headless=true -cp "$out" dev.goalpulse.WidgetPreview "$out/portraits.png" "$out" "$out/voldemort.png"
