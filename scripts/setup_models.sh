#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
OUT_DIR="$ROOT/app/src/main/assets/models"
mkdir -p "$OUT_DIR"

LOCAL_MODELS="/Volumes/2/ESP32/voice-bridge/models"
BASE_URL="https://raw.githubusercontent.com/dkaraush/tinyasr/main/models"

for name in vi.tzf.gz silero_vad.onnx.gz tinypar.tpar.gz; do
  dst="$OUT_DIR/$name"
  if [[ -f "$dst" ]] && gzip -t "$dst" 2>/dev/null; then
    echo "OK (exists): $name ($(wc -c < "$dst" | tr -d ' ') bytes)"
    continue
  fi
  if [[ -f "$LOCAL_MODELS/$name" ]] && gzip -t "$LOCAL_MODELS/$name" 2>/dev/null; then
    cp "$LOCAL_MODELS/$name" "$dst"
    echo "OK (copied local): $name"
  else
    echo "Downloading $name..."
    curl -fsSL "$BASE_URL/$name" -o "$dst.tmp"
    gzip -t "$dst.tmp"
    mv "$dst.tmp" "$dst"
    echo "OK (downloaded): $name"
  fi
done

ls -lh "$OUT_DIR"
