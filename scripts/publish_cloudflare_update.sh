#!/usr/bin/env bash
set -euo pipefail

# Publish a signed Sổ Họp APK to Cloudflare R2 (so-hop-releases) and update latest.json.
# Usage:
#   ./scripts/publish_cloudflare_update.sh <apk_path> [release_notes] [worker_base_url]

if [[ $# -lt 1 ]]; then
  echo "Usage: $0 <apk_path> [release_notes] [worker_base_url]" >&2
  exit 1
fi

APK_PATH="$1"
RELEASE_NOTES="${2:-}"
WORKER_BASE_URL="${3:-https://so-hop-updates.ngulongyquan.workers.dev}"
WORKER_BASE_URL="${WORKER_BASE_URL%/}"
if [[ ! "$WORKER_BASE_URL" =~ ^https:// ]]; then
  echo "WORKER_BASE_URL must use https:// (got: $WORKER_BASE_URL)" >&2
  exit 1
fi
BUCKET="so-hop-releases"
AAPT2="/Users/tqd/Library/Android/sdk/build-tools/34.0.0/aapt2"
AUTHOR="DũngTQ - 0976202028"

if [[ ! -f "$APK_PATH" ]]; then
  echo "APK not found: $APK_PATH" >&2
  exit 1
fi

if [[ ! -x "$AAPT2" ]]; then
  echo "aapt2 not found at $AAPT2" >&2
  exit 1
fi

APK_NAME="$(basename "$APK_PATH")"
if [[ ! "$APK_NAME" =~ ^[a-zA-Z0-9._-]+\.apk$ || "$APK_NAME" == *".."* ]]; then
  echo "Unsafe APK filename: $APK_NAME" >&2
  exit 1
fi

BADGING="$("$AAPT2" dump badging "$APK_PATH")"
PKG_LINE="$(echo "$BADGING" | grep "^package:" | head -n 1)"
VERSION_CODE="$(echo "$PKG_LINE" | sed -n "s/.*versionCode='\([0-9]*\)'.*/\1/p")"
VERSION_NAME="$(echo "$PKG_LINE" | sed -n "s/.*versionName='\([^']*\)'.*/\1/p")"
MIN_SDK="$(echo "$BADGING" | sed -n "s/^sdkVersion:'\([0-9]*\)'.*/\1/p")"
MIN_SDK="${MIN_SDK:-26}"

if [[ -z "$VERSION_CODE" || -z "$VERSION_NAME" ]]; then
  echo "Failed to parse versionCode/versionName from $APK_PATH" >&2
  exit 1
fi

SHA256="$(shasum -a 256 "$APK_PATH" | awk '{print tolower($1)}')"
SIZE_BYTES="$(stat -f "%z" "$APK_PATH")"
PUBLISHED_AT="$(date -u +"%Y-%m-%dT%H:%M:%SZ")"
APK_URL="${WORKER_BASE_URL}/releases/${APK_NAME}"

TMP_MANIFEST="$(mktemp -t sohop-latest.XXXXXX.json)"
trap 'rm -f "$TMP_MANIFEST"' EXIT

python3 - "$TMP_MANIFEST" "$VERSION_CODE" "$VERSION_NAME" "$APK_NAME" "$APK_URL" "$SHA256" "$SIZE_BYTES" "$MIN_SDK" "$AUTHOR" "$RELEASE_NOTES" "$PUBLISHED_AT" <<'PY'
import json, sys
out, vc, vn, fname, url, sha, size, min_sdk, author, notes, pub = sys.argv[1:]
payload = {
    "versionCode": int(vc),
    "versionName": vn,
    "apkFilename": fname,
    "apkUrl": url,
    "sha256": sha,
    "sizeBytes": int(size),
    "minSdk": int(min_sdk),
    "author": author,
    "releaseNotes": notes,
    "publishedAt": pub,
}
with open(out, "w", encoding="utf-8") as f:
    json.dump(payload, f, ensure_ascii=False, indent=2)
    f.write("\n")
PY

echo "=== Uploading APK: $BUCKET/releases/$APK_NAME ($SIZE_BYTES bytes) ==="
CI=1 WRANGLER_HIDE_BANNER=true wrangler r2 object put "$BUCKET/releases/$APK_NAME" \
  --file "$APK_PATH" \
  --remote \
  --content-type "application/vnd.android.package-archive" \
  --content-disposition "attachment; filename=\"$APK_NAME\"" \
  --cache-control "public, max-age=31536000, immutable" < /dev/null

echo "=== Uploading manifest: $BUCKET/latest.json ==="
CI=1 WRANGLER_HIDE_BANNER=true wrangler r2 object put "$BUCKET/latest.json" \
  --file "$TMP_MANIFEST" \
  --remote \
  --content-type "application/json; charset=utf-8" \
  --cache-control "no-cache, max-age=60" < /dev/null

echo "=== Verifying live endpoints ==="
curl -sf "$WORKER_BASE_URL/latest.json"
echo ""
curl -sI "$WORKER_BASE_URL/" | head -n 6
curl -sI "$WORKER_BASE_URL/latest.apk" | grep -iE "^(HTTP/|location:)"
curl -sI "$APK_URL" | grep -iE "^(HTTP/|content-type:|content-length:|accept-ranges:)"
echo "=== Published v$VERSION_NAME (code $VERSION_CODE) ==="
