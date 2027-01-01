#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
out=app/build/checks
mkdir -p "$out"
src=app/src/main/java/dev/goalpulse
javac --release 8 -encoding UTF-8 -d "$out" "$src"/{QuietHours,Inbox,Checklist,FocusDay,FocusReminder,DailyEntry,ReviewPrompt,DayReport,ReportLayout,Companion,Doom,Voldemort,Goal,WidgetState,WidgetArt,WidgetStyle,Mask}.java tests/*.java
java -cp "$out" dev.goalpulse.Checks
