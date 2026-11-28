#!/bin/bash
# render.sh <dir> : convierte cada .svg del directorio a .png (escala 2x) con Edge headless
EDGE="/c/Program Files (x86)/Microsoft/Edge/Application/msedge.exe"
for f in "$1"/*.svg; do
  w=$(grep -o 'width="[0-9]*"' "$f" | head -1 | grep -o '[0-9]*')
  h=$(grep -o 'height="[0-9]*"' "$f" | head -1 | grep -o '[0-9]*')
  win=$(cygpath -w "$f"); png=$(cygpath -w "${f%.svg}.png")
  "$EDGE" --headless=new --disable-gpu --hide-scrollbars --force-device-scale-factor=2 \
    --window-size=$w,$h --screenshot="$png" "file:///${win//\//}" 2>/dev/null
done
