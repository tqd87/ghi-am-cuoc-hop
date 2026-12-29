# Sổ Họp (`com.tqd.tinyasrmeeting`)

Internal-use native Android app (Kotlin + Jetpack Compose + Rust JNI) for offline Vietnamese meeting transcription using [`dkaraush/tinyasr`](https://github.com/dkaraush/tinyasr) (`vi.tzf`, `silero_vad.onnx`, `tinypar.tpar`, `beam=4`) and configurable OpenAI-compatible Cloud LLM rewriting (4 Vietnamese templates) with `.md` and `.docx` export.

## Design System
Built with **Qiaomu UI Learn** design tokens (`swiss-style` + `minimalism`, referencing `Cinnabar`, `Basalt`, and `Fieldnote`):
- 8dp spacing grid, 48dp minimum touch targets, `1dp` hairline borders, zero heavy drop shadows
- Light Warm Paper theme (`#FAF9F6` canvas, `#FFFFFF` card, `#111111` ink) + Dark Meeting Room theme (`#111214` canvas, `#1B1C20` card, `#F4F4F5` ink)
- Single Swiss Crimson accent (`#E30613`) reserved for recording controls and active recording indicator

## Local Build Prerequisites
- JDK 17 (`openjdk@17`)
- Android SDK 34 + NDK `28.2.13676358`
- `rustup` with `aarch64-linux-android` + `cargo-ndk`
- Run `./scripts/setup_models.sh` to fetch/verify model files in `app/src/main/assets/models/`.

## License
`third_party/tinyasr` and its models are licensed under GPL-3.0-or-later with app-store additional permission (`third_party/tinyasr/LICENSE`, `third_party/tinyasr/LICENSE-EXCEPTION.md`). Intended for personal/internal use; public/commercial redistribution must comply with GPL-3.0.
