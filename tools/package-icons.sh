#!/usr/bin/env bash
# Extract the same 12 tiles as WidgetCanvas.wizardBounds for Android's resource-only launcher.
# The checked-in resources need rebuilding only when the portrait sheet changes.
set -euo pipefail
cd "$(dirname "$0")/../app/src/main/res"
image_tool=magick
if ! command -v magick >/dev/null; then image_tool=convert; fi
for ((i=0; i<12; i++)); do
    x=$((i % 4 * 362 + 3))
    y=$((i / 4 * 362 + 1))
    "$image_tool" drawable-nodpi/voldemort.webp -crop "356x356+$x+$y" +repage \
        -resize 216x216 -quality 88 "drawable-nodpi/launcher_voldemort_$i.webp"
    cat > "mipmap-anydpi-v26/voldemort_$i.xml" <<XML
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@color/base"/>
    <foreground>
        <inset android:drawable="@drawable/launcher_voldemort_$i" android:inset="15%"/>
    </foreground>
</adaptive-icon>
XML
done
