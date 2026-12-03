#!/usr/bin/env bash
# Pixel fonts from Google Fonts (SIL Open Font License), used by the app's theme.
set -euo pipefail
dir="composeApp/src/commonMain/composeResources/font"
mkdir -p "$dir"
[ -f "$dir/pixelify_sans.ttf" ] || curl -fsSL --retry 3 -o "$dir/pixelify_sans.ttf" "https://github.com/google/fonts/raw/main/ofl/pixelifysans/PixelifySans%5Bwght%5D.ttf"
[ -f "$dir/vt323.ttf" ] || curl -fsSL --retry 3 -o "$dir/vt323.ttf" "https://github.com/google/fonts/raw/main/ofl/vt323/VT323-Regular.ttf"
ls -la "$dir"
