#!/bin/sh
set -eu
raw=app/src/main/res/raw
ffmpeg -v error -y -i "$raw/daily_english.mp4" \
    -vf "drawbox=x=63:y=282:w=843:h=62:color=0x0e4f45:t=fill:enable='lt(t,60)',drawbox=x=63:y=282:w=843:h=62:color=0x25405e:t=fill:enable='gte(t,60)'" \
    -c:v libx264 -crf 22 -pix_fmt yuv420p -c:a copy -movflags +faststart "$raw/solo_practice.mp4"
