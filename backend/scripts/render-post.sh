#!/usr/bin/env bash
# Render on-brand social media creatives with ffmpeg (Pomelli-style content generator, prototype).
#
#   scripts/render-post.sh --photo a.jpg [--photo b.jpg --photo c.jpg] \
#       --badge "নতুন ডিল" --headline-bn "এসি সার্ভিসিং|ফোম ক্লিনিং সহ" \
#       --headline-en "AC servicing with foam wash" [--cta-bn ... --cta-en ...] \
#       [--music track.mp3] [--formats square,reel] --out-dir out/
#
# Outputs in --out-dir:
#   square.jpg  1080x1080  Facebook / Instagram feed post
#   reel.mp4    1080x1920  ~9-12 s vertical video (Reels / Stories): Ken Burns photos,
#               cross-fades, animated headline, branded end card. H.264 + AAC, +faststart.
#
# "|" in a headline starts a new line (drawtext does not wrap text).
# Brand colours, fonts and CTA come from content/brand.env.
# Needs ffmpeg built with libfreetype + libharfbuzz (Bangla shaping) and libx264.
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
CONTENT_DIR="${CONTENT_DIR:-$SCRIPT_DIR/../content}"
FFMPEG="${FFMPEG:-ffmpeg}"

PHOTOS=() BADGE="" HBN="" HEN="" OUT_DIR="" MUSIC="" FORMATS="square,reel" CTA_BN_ARG="" CTA_EN_ARG=""
while [[ $# -gt 0 ]]; do
  case "$1" in
    --photo) PHOTOS+=("$(cd "$(dirname "$2")" && pwd)/$(basename "$2")"); shift 2 ;;
    --badge) BADGE="$2"; shift 2 ;;
    --headline-bn) HBN="$2"; shift 2 ;;
    --headline-en) HEN="$2"; shift 2 ;;
    --cta-bn) CTA_BN_ARG="$2"; shift 2 ;;
    --cta-en) CTA_EN_ARG="$2"; shift 2 ;;
    --music) MUSIC="$(cd "$(dirname "$2")" && pwd)/$(basename "$2")"; shift 2 ;;
    --formats) FORMATS="$2"; shift 2 ;;
    --out-dir) mkdir -p "$2"; OUT_DIR="$(cd "$2" && pwd)"; shift 2 ;;
    -h|--help) sed -n '2,18p' "$0"; exit 0 ;;
    *) echo "unknown option: $1" >&2; exit 2 ;;
  esac
done
[[ ${#PHOTOS[@]} -ge 1 && -n "$HBN" && -n "$OUT_DIR" ]] || { echo "need --photo, --headline-bn and --out-dir (see --help)" >&2; exit 2; }
[[ ${#PHOTOS[@]} -le 4 ]] || { echo "at most 4 photos" >&2; exit 2; }

cd "$CONTENT_DIR"   # font and text paths in filters stay relative: no ':' escaping on Windows
# shellcheck disable=SC1091
source ./brand.env
CTA_BN="${CTA_BN_ARG:-$CTA_BN}"; CTA_EN="${CTA_EN_ARG:-$CTA_EN}"

WORK=".work-$$"; mkdir -p "$WORK"; trap 'rm -rf "$CONTENT_DIR/$WORK"' EXIT
txt() { printf '%s' "$2" | tr '|' '\n' > "$WORK/$1.txt"; }   # drawtext reads text from files: no escaping
txt hbn "$HBN"; txt hen "$HEN"; txt badge "$BADGE"; txt cta "$CTA_BN"; txt ctaen "$CTA_EN"
txt brandbn "$BRAND_NAME_BN"; txt branden "$BRAND_NAME_EN"; txt tag "$TAGLINE_BN"; txt contact "$CONTACT"
lines() { tr '|' '\n' <<<"$1" | wc -l | tr -d ' '; }
NBN=$(lines "$HBN")

dt() { # dt <textfile> <font> <size> <color> <x> <y> [extra drawtext options]
  printf "drawtext=fontfile=%s:textfile=%s/%s.txt:fontsize=%s:fontcolor=%s:x=%s:y=%s:line_spacing=10:text_shaping=1%s" \
    "$2" "$WORK" "$1" "$3" "$4" "$5" "$6" "${7:+:$7}"
}

# ---------- square.jpg (1080x1080) ----------
if [[ ",$FORMATS," == *",square,"* ]]; then
  HB=68; EN_H=0; [[ -n "$HEN" ]] && EN_H=70
  BLOCK_Y=$(( 1080 - 150 - NBN * 112 - EN_H ))
  (( BLOCK_Y < 420 )) && BLOCK_Y=420
  Y_HEAD=$(( BLOCK_Y + 44 )); Y_EN=$(( Y_HEAD + NBN * 112 - 6 ))
  F="scale=1080:1080:force_original_aspect_ratio=increase,crop=1080:1080,setsar=1"
  F+=",drawbox=x=0:y=$BLOCK_Y:w=iw:h=ih-$BLOCK_Y:color=$COLOR_FOREST@0.93:t=fill"
  F+=",drawbox=x=0:y=$BLOCK_Y:w=iw:h=8:color=$COLOR_LIME:t=fill"
  [[ -n "$BADGE" ]] && F+=",$(dt badge "$FONT_BN_BOLD" 40 "$COLOR_INK" 72 64 "box=1:boxcolor=$COLOR_LIME:boxborderw=18|28")"
  F+=",$(dt hbn "$FONT_BN_BOLD" $HB white 56 $Y_HEAD)"
  [[ -n "$HEN" ]] && F+=",$(dt hen "$FONT_EN" 36 "$COLOR_MINT" 58 $Y_EN)"
  F+=",$(dt cta "$FONT_BN_BOLD" 34 "$COLOR_INK" 74 970 "box=1:boxcolor=$COLOR_LIME:boxborderw=14|22")"
  F+=",$(dt brandbn "$FONT_BN" 30 white "w-tw-56" 978)"
  "$FFMPEG" -hide_banner -loglevel error -y -i "${PHOTOS[0]}" -vf "$F" -frames:v 1 -q:v 2 "$OUT_DIR/square.jpg"
  echo "wrote $OUT_DIR/square.jpg"
fi

# ---------- reel.mp4 (1080x1920) ----------
if [[ ",$FORMATS," == *",reel,"* ]]; then
  SCENE=3; XF=0.5; FPS=30; END=3
  N=${#PHOTOS[@]}
  INPUTS=() FC=""
  for i in "${!PHOTOS[@]}"; do
    INPUTS+=(-i "${PHOTOS[$i]}")
    # alternate zoom-in / zoom-out so consecutive scenes feel different
    if (( i % 2 == 0 )); then Z="min(1+0.0016*on,1.15)"; else Z="max(1.15-0.0016*on,1)"; fi
    FC+="[$i:v]scale=1620:2880:force_original_aspect_ratio=increase,crop=1620:2880,setsar=1,"
    FC+="zoompan=z='$Z':x='iw/2-(iw/zoom/2)':y='ih/2-(ih/zoom/2)':d=$((SCENE*FPS)):s=1080x1920:fps=$FPS,format=yuv420p[s$i];"
  done
  # chain photo scenes with cross-fades
  PREV="s0"; T=$SCENE
  for (( i=1; i<N; i++ )); do
    OFF=$(awk "BEGIN{print $T-$XF}")
    FC+="[$PREV][s$i]xfade=transition=fade:duration=$XF:offset=$OFF[x$i];"; PREV="x$i"
    T=$(awk "BEGIN{print $T+$SCENE-$XF}")
  done
  PHOTO_END=$T
  # headline panel over the photos, fading in after 0.4 s
  FADE="alpha='min(1,max(0,(t-0.4)/0.5))'"
  PY=$(( 1920 - 420 - NBN * 120 ))
  FC+="[$PREV]drawbox=x=0:y=$PY:w=iw:h=ih-$PY:color=$COLOR_FOREST@0.9:t=fill:enable='gte(t,0.4)',"
  FC+="drawbox=x=0:y=$PY:w=iw:h=10:color=$COLOR_LIME:t=fill:enable='gte(t,0.4)'"
  [[ -n "$BADGE" ]] && FC+=",$(dt badge "$FONT_BN_BOLD" 46 "$COLOR_INK" 80 150 "box=1:boxcolor=$COLOR_LIME:boxborderw=20|32")"
  FC+=",$(dt hbn "$FONT_BN_BOLD" 76 white 64 $((PY+60)) "$FADE")"
  [[ -n "$HEN" ]] && FC+=",$(dt hen "$FONT_EN" 40 "$COLOR_MINT" 66 $((PY+60+NBN*124)) "$FADE")"
  FC+=",$(dt brandbn "$FONT_BN" 34 white 66 1800 "$FADE")[photos];"
  # branded end card
  FC+="color=c=$COLOR_FOREST:s=1080x1920:r=$FPS:d=$END,format=yuv420p,"
  FC+="drawbox=x=0:y=0:w=iw:h=14:color=$COLOR_LIME:t=fill,"
  FC+="$(dt brandbn "$FONT_BN_BOLD" 84 white "(w-tw)/2" 700),"
  FC+="$(dt branden "$FONT_EN" 44 "$COLOR_MINT" "(w-tw)/2" 840)"
  [[ -n "$TAGLINE_BN" ]] && FC+=",$(dt tag "$FONT_BN" 44 white "(w-tw)/2" 940)"
  FC+=",$(dt cta "$FONT_BN_BOLD" 52 "$COLOR_INK" "(w-tw)/2" 1100 "box=1:boxcolor=$COLOR_LIME:boxborderw=26|44")"
  FC+=",$(dt ctaen "$FONT_EN" 36 "$COLOR_MINT" "(w-tw)/2" 1230)"
  [[ -n "$CONTACT" ]] && FC+=",$(dt contact "$FONT_EN" 40 white "(w-tw)/2" 1330)"
  FC+="[end];"
  FC+="[photos][end]xfade=transition=slideup:duration=$XF:offset=$(awk "BEGIN{print $PHOTO_END-$XF}")[v]"
  TOTAL=$(awk "BEGIN{print $PHOTO_END+$END-$XF}")

  if [[ -n "$MUSIC" ]]; then
    AUDIO=(-i "$MUSIC"); AMAP="[$N:a]atrim=0:$TOTAL,afade=t=in:d=0.5,afade=t=out:st=$(awk "BEGIN{print $TOTAL-1.2}"):d=1.2,volume=0.8[a]"
  else
    AUDIO=(-f lavfi -t "$TOTAL" -i anullsrc=r=44100:cl=stereo); AMAP="[$N:a]anull[a]"
  fi
  "$FFMPEG" -hide_banner -loglevel error -y "${INPUTS[@]}" "${AUDIO[@]}" \
    -filter_complex "$FC;$AMAP" -map "[v]" -map "[a]" -t "$TOTAL" \
    -c:v libx264 -preset medium -crf 21 -pix_fmt yuv420p -r $FPS \
    -c:a aac -b:a 128k -movflags +faststart "$OUT_DIR/reel.mp4"
  echo "wrote $OUT_DIR/reel.mp4 (${TOTAL}s)"
fi
