interface ReleaseManifest {
  versionCode: number;
  versionName: string;
  apkFilename?: string;
  apkUrl?: string;
  sha256: string;
  sizeBytes: number;
  minSdk?: number;
  author?: string;
  releaseNotes?: string;
  publishedAt?: string;
}

const SAFE_APK_NAME_RE = /^[a-zA-Z0-9._-]+\.apk$/;
const SHA256_HEX_RE = /^[0-9a-fA-F]{64}$/;

function isSafeApkFilename(name: string): boolean {
  return SAFE_APK_NAME_RE.test(name) && !name.includes("..");
}

function escapeHtml(input: string): string {
  return input
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;")
    .replaceAll('"', "&quot;")
    .replaceAll("'", "&#39;");
}

function logEvent(event: string, extra: Record<string, unknown> = {}): void {
  console.log(JSON.stringify({ event, ts: new Date().toISOString(), ...extra }));
}

function jsonResponse(body: unknown, status = 200, cacheControl = "no-cache, max-age=60"): Response {
  return new Response(JSON.stringify(body, null, 2), {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      "Cache-Control": cacheControl,
      "X-Content-Type-Options": "nosniff",
    },
  });
}

function formatMb(bytes: number): string {
  if (!Number.isFinite(bytes) || bytes <= 0) return "—";
  return `${(bytes / (1024 * 1024)).toFixed(1).replace(".", ",")} MB`;
}

function extractFilenameFromManifest(m: ReleaseManifest): string | null {
  if (m.apkFilename && isSafeApkFilename(m.apkFilename)) {
    return m.apkFilename;
  }
  if (m.apkUrl) {
    try {
      const parsed = new URL(m.apkUrl);
      const last = parsed.pathname.split("/").pop() ?? "";
      if (isSafeApkFilename(last)) return last;
    } catch {
      return null;
    }
  }
  return null;
}

function resolveR2Range(range: R2Range, total: number): { start: number; length: number } | null {
  if (total <= 0) return null;
  if ("suffix" in range && typeof range.suffix === "number") {
    if (!Number.isFinite(range.suffix) || range.suffix <= 0) return null;
    const length = Math.min(Math.floor(range.suffix), total);
    return { start: Math.max(0, total - length), length };
  }
  if ("offset" in range && typeof range.offset === "number") {
    if (!Number.isFinite(range.offset) || range.offset < 0 || range.offset >= total) return null;
    const start = Math.floor(range.offset);
    const maxLen = total - start;
    if ("length" in range && typeof range.length === "number") {
      if (!Number.isFinite(range.length) || range.length <= 0) return null;
      return { start, length: Math.min(Math.floor(range.length), maxLen) };
    }
    return { start, length: maxLen };
  }
  if ("length" in range && typeof range.length === "number") {
    if (!Number.isFinite(range.length) || range.length <= 0) return null;
    return { start: 0, length: Math.min(Math.floor(range.length), total) };
  }
  return null;
}

async function readManifest(env: Env): Promise<ReleaseManifest | null> {
  const obj = await env.RELEASES.get("latest.json");
  if (!obj) return null;
  const text = await obj.text();
  const parsed = JSON.parse(text) as Partial<ReleaseManifest>;
  if (
    typeof parsed.versionCode !== "number" ||
    !Number.isInteger(parsed.versionCode) ||
    parsed.versionCode <= 0 ||
    typeof parsed.versionName !== "string" ||
    !parsed.versionName.trim() ||
    typeof parsed.sha256 !== "string" ||
    !SHA256_HEX_RE.test(parsed.sha256)
  ) {
    throw new Error("Invalid latest.json manifest schema in R2");
  }
  return {
    versionCode: parsed.versionCode,
    versionName: parsed.versionName.trim(),
    apkFilename: typeof parsed.apkFilename === "string" ? parsed.apkFilename.trim() : undefined,
    apkUrl: typeof parsed.apkUrl === "string" ? parsed.apkUrl.trim() : undefined,
    sha256: parsed.sha256.toLowerCase(),
    sizeBytes: typeof parsed.sizeBytes === "number" && parsed.sizeBytes > 0 ? parsed.sizeBytes : 0,
    minSdk: typeof parsed.minSdk === "number" && parsed.minSdk > 0 ? parsed.minSdk : 26,
    author: typeof parsed.author === "string" ? parsed.author.trim() : "DũngTQ - 0976202028",
    releaseNotes: typeof parsed.releaseNotes === "string" ? parsed.releaseNotes.trim() : "",
    publishedAt: typeof parsed.publishedAt === "string" ? parsed.publishedAt.trim() : "",
  };
}

function renderLandingHtml(manifest: ReleaseManifest | null): string {
  const verTitle = manifest ? `Sổ Họp v${escapeHtml(manifest.versionName)}` : "Sổ Họp — Đang cập nhật";
  const author = escapeHtml(manifest?.author || "DũngTQ - 0976202028");
  const sizeLabel = manifest ? escapeHtml(formatMb(manifest.sizeBytes)) : "—";
  const sha = manifest ? escapeHtml(manifest.sha256) : "Chưa có bản phát hành trên R2";
  const code = manifest ? String(manifest.versionCode) : "—";
  const minSdk = manifest ? String(manifest.minSdk ?? 26) : "26";
  const notesHtml = manifest?.releaseNotes
    ? `<div class="notes"><b>Ghi chú phiên bản</b><p>${escapeHtml(manifest.releaseNotes).replaceAll("\n", "<br />")}</p></div>`
    : "";
  const buttonHtml = manifest
    ? `<a class="btn" href="/latest.apk">Tải APK mới nhất (${sizeLabel})</a>`
    : `<div class="btn disabled">Chưa có tệp APK</div>`;

  return `<!DOCTYPE html>
<html lang="vi">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1" />
  <title>${verTitle} — Tải APK Android</title>
  <style>
    :root {
      color-scheme: dark;
      --canvas: #07090d;
      --surface: #101319;
      --surface-top: #161b23;
      --glass-top: rgba(29, 37, 50, 0.85);
      --glass-bottom: rgba(16, 21, 30, 0.92);
      --rim: rgba(255, 255, 255, 0.30);
      --line: rgba(255, 255, 255, 0.09);
      --ink: #f5f7fa;
      --muted: #a8b1c2;
      --brand: #38d9b9;
      --brand-ink: #051814;
      --ok: #52e5a8;
    }
    * { box-sizing: border-box; }
    body {
      margin: 0;
      min-height: 100svh;
      font-family: -apple-system, BlinkMacSystemFont, "SF Pro Text", "Segoe UI", Roboto, sans-serif;
      background:
        radial-gradient(640px 360px at 50% -6%, rgba(56, 217, 185, 0.16), transparent 65%),
        radial-gradient(520px 360px at 10% 42%, rgba(79, 134, 255, 0.14), transparent 65%),
        radial-gradient(500px 360px at 88% 92%, rgba(232, 184, 109, 0.15), transparent 65%),
        var(--canvas);
      color: var(--ink);
      display: grid;
      place-items: center;
      padding: 24px 16px;
    }
    main {
      width: 100%;
      max-width: 440px;
      background: linear-gradient(180deg, var(--surface-top), var(--surface));
      border: 1px solid var(--line);
      border-radius: 24px;
      padding: 24px;
      box-shadow: 0 28px 64px rgba(0, 0, 0, 0.55);
    }
    .badge {
      display: inline-flex;
      align-items: center;
      gap: 6px;
      padding: 5px 12px;
      border-radius: 999px;
      background: linear-gradient(180deg, var(--glass-top), var(--glass-bottom));
      border: 1px solid var(--rim);
      color: var(--ok);
      font-size: 12px;
      font-weight: 600;
    }
    h1 { margin: 14px 0 6px; font-size: 27px; letter-spacing: -0.02em; }
    .sub { margin: 0 0 20px; color: var(--muted); font-size: 14px; line-height: 1.55; }
    .sub strong { color: var(--ink); }
    .btn {
      display: flex;
      align-items: center;
      justify-content: center;
      width: 100%;
      min-height: 52px;
      padding: 14px 18px;
      border-radius: 999px;
      background: linear-gradient(180deg, #4ce5c7, var(--brand));
      border: 1px solid rgba(255, 255, 255, 0.34);
      color: var(--brand-ink);
      font-weight: 700;
      font-size: 15px;
      text-decoration: none;
      margin-bottom: 18px;
      box-shadow: 0 10px 28px rgba(56, 217, 185, 0.25);
    }
    .btn.disabled { opacity: 0.55; pointer-events: none; }
    .meta { display: grid; grid-template-columns: 1fr 1fr; gap: 10px; margin-bottom: 14px; }
    .cell { padding: 10px 12px; border-radius: 14px; background: rgba(255, 255, 255, 0.03); border: 1px solid var(--line); }
    .cell span { display: block; font-size: 11px; color: var(--muted); margin-bottom: 2px; }
    .cell strong { font-size: 13px; font-weight: 600; }
    .notes, .hash {
      padding: 12px;
      border-radius: 14px;
      background: rgba(0, 0, 0, 0.32);
      border: 1px solid var(--line);
      font-size: 12px;
      line-height: 1.55;
      color: var(--muted);
      margin-bottom: 14px;
    }
    .notes b, .hash b { color: var(--ink); font-weight: 600; }
    .notes p { margin: 6px 0 0; }
    .hash { font-family: ui-monospace, SFMono-Regular, Menlo, monospace; font-size: 11px; word-break: break-all; }
    .foot { color: var(--muted); font-size: 12px; line-height: 1.55; margin: 0; }
    .foot a { color: var(--brand); text-decoration: none; }
  </style>
</head>
<body>
  <main>
    <div class="badge">● Cloudflare R2 · Tự động cập nhật OTA</div>
    <h1>${verTitle}</h1>
    <p class="sub"><strong>Tác giả: ${author}</strong><br />Ghi âm cuộc họp, gỡ băng tiếng Việt ngoại tuyến và xuất tệp <code>.md</code> / <code>.docx</code>.</p>
    ${buttonHtml}
    <div class="meta">
      <div class="cell"><span>Mã phiên bản</span><strong>${code}</strong></div>
      <div class="cell"><span>Dung lượng</span><strong>${sizeLabel}</strong></div>
      <div class="cell"><span>Kiến trúc</span><strong>arm64-v8a</strong></div>
      <div class="cell"><span>Android tối thiểu</span><strong>API ${minSdk}</strong></div>
    </div>
    ${notesHtml}
    <div class="hash"><b>SHA-256</b><br />${sha}</div>
    <p class="foot">Từ bản này trở đi, ứng dụng tự kiểm tra bản mới qua <a href="/latest.json">/latest.json</a>, tải về và xác thực SHA-256 trước khi cài.</p>
  </main>
</body>
</html>`;
}

export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    const method = request.method.toUpperCase();
    if (method !== "GET" && method !== "HEAD") {
      return jsonResponse({ error: "Method not allowed" }, 405, "no-store");
    }

    const url = new URL(request.url);
    const pathname = url.pathname;

    try {
      if (pathname === "/" || pathname === "/index.html") {
        const manifest = await readManifest(env);
        const html = renderLandingHtml(manifest);
        logEvent("landing", { method, versionCode: manifest?.versionCode ?? null });
        return new Response(method === "HEAD" ? null : html, {
          status: 200,
          headers: {
            "Content-Type": "text/html; charset=utf-8",
            "Cache-Control": "no-cache, max-age=60",
            "X-Content-Type-Options": "nosniff",
          },
        });
      }

      if (pathname === "/latest.json") {
        const manifest = await readManifest(env);
        if (!manifest) {
          logEvent("manifest_missing", { method });
          return jsonResponse({ error: "No release published yet" }, 404, "no-store");
        }
        const filename = extractFilenameFromManifest(manifest);
        if (!filename) {
          logEvent("manifest_bad_filename", { versionCode: manifest.versionCode });
          return jsonResponse({ error: "Invalid release apk filename" }, 500, "no-store");
        }
        const resolvedApkUrl =
          manifest.apkUrl && manifest.apkUrl.startsWith("https://")
            ? manifest.apkUrl
            : `${url.origin}/releases/${filename}`;
        const payload = {
          ...manifest,
          apkFilename: filename,
          apkUrl: resolvedApkUrl,
        };
        logEvent("manifest_served", { method, versionCode: payload.versionCode });
        const resp = jsonResponse(payload, 200, "no-cache, max-age=60");
        return method === "HEAD" ? new Response(null, { status: resp.status, headers: resp.headers }) : resp;
      }

      if (pathname === "/latest.apk") {
        const manifest = await readManifest(env);
        const filename = manifest ? extractFilenameFromManifest(manifest) : null;
        if (!filename) {
          return jsonResponse({ error: "No release APK published yet" }, 404, "no-store");
        }
        logEvent("latest_apk_redirect", { method, filename });
        return new Response(null, {
          status: 302,
          headers: {
            Location: `${url.origin}/releases/${filename}`,
            "Cache-Control": "no-cache, max-age=0",
            "X-Content-Type-Options": "nosniff",
          },
        });
      }

      if (pathname.startsWith("/releases/")) {
        const rawName = pathname.slice("/releases/".length);
        let decodedName: string;
        try {
          decodedName = decodeURIComponent(rawName);
        } catch {
          return jsonResponse({ error: "Bad filename encoding" }, 400, "no-store");
        }
        if (!isSafeApkFilename(decodedName)) {
          logEvent("release_bad_name", { rawName });
          return jsonResponse({ error: "Invalid APK filename" }, 400, "no-store");
        }
        const key = `releases/${decodedName}`;
        const baseHeaders: Record<string, string> = {
          "Content-Type": "application/vnd.android.package-archive",
          "Content-Disposition": `attachment; filename="${decodedName}"`,
          "Accept-Ranges": "bytes",
          "Cache-Control": "public, max-age=31536000, immutable",
          "X-Content-Type-Options": "nosniff",
        };

        if (method === "HEAD") {
          const meta = await env.RELEASES.head(key);
          if (!meta) return jsonResponse({ error: "Not found" }, 404, "no-store");
          logEvent("release_head", { key, size: meta.size });
          return new Response(null, {
            status: 200,
            headers: {
              ...baseHeaders,
              "Content-Length": String(meta.size),
              ETag: meta.httpEtag,
            },
          });
        }

        const hasRangeHeader = request.headers.has("range");
        let obj: R2ObjectBody | null = null;
        try {
          obj = await env.RELEASES.get(key, hasRangeHeader ? { range: request.headers } : undefined);
        } catch (rangeErr) {
          const msg = rangeErr instanceof Error ? rangeErr.message : String(rangeErr);
          if (hasRangeHeader && (msg.includes("10039") || msg.toLowerCase().includes("range is not satisfiable"))) {
            const meta = await env.RELEASES.head(key);
            if (!meta) return jsonResponse({ error: "Not found" }, 404, "no-store");
            logEvent("release_range_unsatisfiable", { key, total: meta.size, range: request.headers.get("range") });
            return new Response(null, {
              status: 416,
              headers: {
                "Content-Range": `bytes */${meta.size}`,
                "Accept-Ranges": "bytes",
                "Cache-Control": "no-store",
                "X-Content-Type-Options": "nosniff",
              },
            });
          }
          throw rangeErr;
        }
        if (!obj) return jsonResponse({ error: "Not found" }, 404, "no-store");

        const headers = new Headers(baseHeaders);
        headers.set("ETag", obj.httpEtag);

        if (hasRangeHeader && obj.range) {
          const resolved = resolveR2Range(obj.range, obj.size);
          if (!resolved) {
            await obj.body.cancel();
            logEvent("release_range_invalid", { key, total: obj.size });
            return new Response(null, {
              status: 416,
              headers: {
                "Content-Range": `bytes */${obj.size}`,
                "Accept-Ranges": "bytes",
                "Cache-Control": "no-store",
                "X-Content-Type-Options": "nosniff",
              },
            });
          }
          const end = resolved.start + resolved.length - 1;
          headers.set("Content-Range", `bytes ${resolved.start}-${end}/${obj.size}`);
          headers.set("Content-Length", String(resolved.length));
          logEvent("release_range", { key, start: resolved.start, end, total: obj.size });
          return new Response(obj.body, { status: 206, headers });
        }

        headers.set("Content-Length", String(obj.size));
        logEvent("release_stream", { key, size: obj.size });
        return new Response(obj.body, { status: 200, headers });
      }

      return jsonResponse({ error: "Not found" }, 404, "no-store");
    } catch (err) {
      logEvent("worker_error", {
        pathname,
        method,
        message: err instanceof Error ? err.message : String(err),
      });
      return jsonResponse({ error: "Internal server error" }, 500, "no-store");
    }
  },
} satisfies ExportedHandler<Env>;
