#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
out=app/build/checks
mkdir -p "$out"
src=app/src/main/java/dev/goalpulse
javac --release 8 -encoding UTF-8 -d "$out" "$src/FocusDay.java" "$src/Doom.java" "$src/Goal.java" "$src/WidgetState.java" "$src/WidgetArt.java" "$src/WidgetStyle.java" "$src/Mask.java" tests/*.java
java -cp "$out" dev.goalpulse.Checks
