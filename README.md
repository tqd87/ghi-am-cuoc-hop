# Sổ Họp (`com.tqd.tinyasrmeeting`)

**Tác giả:** DũngTQ - 0976202028

Ứng dụng Android gốc (Kotlin + Jetpack Compose + Rust JNI) phục vụ ghi âm cuộc họp nền và gỡ băng tiếng Việt ngoại tuyến bằng [`dkaraush/tinyasr`](https://github.com/dkaraush/tinyasr) (`vi.tzf`, `silero_vad.onnx`, `tinypar.tpar`, `beam=4`), ưu tiên xuất tệp `.md` thô nhanh gọn và hỗ trợ tùy chọn viết lại biên bản bằng Cloud LLM tương thích OpenAI (`.md` / `.docx`).

## Tải về & Cập nhật tự động (Cloudflare R2)
- **Trang tải chính (công khai):** https://so-hop-updates.ngulongyquan.workers.dev/
- **Tải thẳng APK mới nhất:** https://so-hop-updates.ngulongyquan.workers.dev/latest.apk
- **Manifest OTA:** https://so-hop-updates.ngulongyquan.workers.dev/latest.json
- **GitHub Releases:** https://github.com/tqd87/ghi-am-cuoc-hop/releases

Từ phiên bản **v1.3.1 (`versionCode = 5`)**, ứng dụng tự động kiểm tra bản mới qua HTTPS mỗi khi mở, tải APK từ Cloudflare R2, đối chiếu dung lượng + mã băm SHA-256 trước khi mở trình cài đặt Android.

## Giao diện & Tính năng (v1.3.1 · Liquid Glass)
- **Liquid Glass (Qiaomu UI Learn):** Lớp kính chỉ đặt trên tầng điều khiển nổi (nút tròn kính, thanh chuyển tab thấu kính trượt, thanh tìm kiếm pill, dock đáy đồng tâm); thẻ nội dung và văn bản đọc giữ nền êm tương phản cao (WCAG AA).
- **Chế độ màu & kính:** Hỗ trợ `Tối` / `Hệ thống` / `Sáng` và cường độ kính `Kính lỏng` / `Nhẹ` / `Tắt` (Reduced Transparency).
- **Ưu tiên xuất `.md` thô ngoại tuyến:** Trang chủ và màn Chi tiết không còn banner nhắc gắn API Key; tải nhanh `.md` 1 chạm ngay từ danh sách cuộc họp hoặc dock đáy.
- **Trợ lý AI viết lại (Tùy chọn):** Toàn bộ cấu hình nhà cung cấp AI và API Key được thu gọn trong Cài đặt (`OpenCode Go`, `Gemini`, `DeepSeek`, `OpenAI`, `OpenRouter`, `Groq` hoặc máy chủ riêng).

## Phát hành bản cập nhật OTA (1 lệnh)
Hạ tầng cập nhật gồm R2 bucket `so-hop-releases` (APAC) và Cloudflare Worker `so-hop-updates` (`cloudflare/update-worker/`). Sau khi tăng `versionCode`/`versionName` và build APK Release mới:

```bash
./scripts/publish_cloudflare_update.sh dist/so-hop-v1.3.2-arm64.apk "Ghi chú bản cập nhật"
```

## Yêu cầu build cục bộ
- JDK 17 (`openjdk@17`)
- Android SDK 34 + NDK `28.2.13676358`
- `rustup` với target `aarch64-linux-android` + `cargo-ndk`
- Chạy `./scripts/setup_models.sh` để tải/kiểm tra bộ mô hình trong `app/src/main/assets/models/`.

## Bản quyền
`third_party/tinyasr` và các mô hình đi kèm theo giấy phép **GPL-3.0-or-later** (`third_party/tinyasr/LICENSE`, `third_party/tinyasr/LICENSE-EXCEPTION.md`). Phát triển cho mục đích sử dụng cá nhân/nội bộ; phân phối công khai hoặc thương mại cần tuân thủ điều khoản GPL-3.0.
