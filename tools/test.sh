#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
out=app/build/checks
mkdir -p "$out"
src=app/src/main/java/dev/goalpulse
javac --release 8 -encoding UTF-8 -d "$out" "$src/Goal.java" "$src/Board.java" tests/*.java
java -cp "$out" dev.goalpulse.Checks
java -Djava.awt.headless=true -cp "$out" dev.goalpulse.BoardPreview "$out"
