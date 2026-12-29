use std::fs;
use std::path::{Path, PathBuf};
use std::process::Command;

use tinyasr_android::engine::{FileTranscriber, load_models, tinyasr_api_version};

fn temp_dir(name: &str) -> PathBuf {
    let dir = std::env::temp_dir().join(format!("tinyasr_test_{name}_{}", std::process::id()));
    let _ = fs::remove_dir_all(&dir);
    fs::create_dir_all(&dir).unwrap();
    dir
}

fn gunzip(src: &Path, dst: &Path) {
    let status = Command::new("gzip")
        .args(["-dc"])
        .arg(src)
        .stdout(fs::File::create(dst).unwrap())
        .status()
        .expect("gzip must exist");
    assert!(status.success(), "gzip failed for {}", src.display());
}

fn synthesize_vi_meeting_wav(out_wav: &Path) {
    let tmp_aiff = out_wav.with_extension("aiff");
    let script = "\
Chào mọi người, hôm nay chúng ta họp chốt tiến độ dự án CRM cho quý hai. \
Anh Minh sẽ phụ trách hoàn thành kiểm thử API và báo cáo trước thứ Sáu tuần này. \
Chị Lan chịu trách nhiệm cập nhật bảng KPI doanh số và gửi bản tổng hợp cho ban giám đốc. \
Mục tiêu quan trọng nhất là giảm tỷ lệ lỗi đồng bộ xuống dưới một phần trăm trước ngày phát hành. \
Cả nhóm thống nhất họp rà soát lại vào sáng thứ Hai lúc chín giờ tại phòng họp số hai. \
Mọi vấn đề phát sinh về tiến độ sẽ được ghi nhận trực tiếp trong biên bản họp.";
    let s1 = Command::new("say")
        .args(["-v", "Linh", "-r", "165", "-o"])
        .arg(&tmp_aiff)
        .arg(script)
        .status()
        .expect("say must exist on macOS");
    assert!(s1.success(), "say failed");

    let s2 = Command::new("ffmpeg")
        .args(["-y", "-i"])
        .arg(&tmp_aiff)
        .args(["-ar", "16000", "-ac", "1", "-c:a", "pcm_s16le"])
        .arg(out_wav)
        .status()
        .expect("ffmpeg must exist for test synthesis");
    assert!(s2.success(), "ffmpeg failed");
    let _ = fs::remove_file(&tmp_aiff);
}

fn read_wav_f32(path: &Path) -> Vec<f32> {
    let bytes = fs::read(path).expect("read wav");
    assert!(bytes.len() > 44, "wav too short");
    // Locate 'data' chunk robustly
    let mut pos = 12usize;
    while pos + 8 <= bytes.len() {
        let id = &bytes[pos..pos + 4];
        let size = u32::from_le_bytes(bytes[pos + 4..pos + 8].try_into().unwrap()) as usize;
        pos += 8;
        if id == b"data" {
            let end = (pos + size).min(bytes.len());
            let mut out = Vec::with_capacity((end - pos) / 2);
            for chunk in bytes[pos..end].chunks_exact(2) {
                let s = i16::from_le_bytes([chunk[0], chunk[1]]);
                out.push(s as f32 / 32768.0);
            }
            return out;
        }
        pos += size + (size % 2);
    }
    panic!("WAV data chunk not found");
}

#[test]
fn spike1_vietnamese_meeting_file_transcription() {
    assert_eq!(tinyasr_api_version(), 10);

    let repo_root = PathBuf::from(env!("CARGO_MANIFEST_DIR")).join("../..");
    let gz_dir = repo_root.join("app/src/main/assets/models");
    assert!(gz_dir.join("vi.tzf.gz").exists(), "run scripts/setup_models.sh first");

    let work = temp_dir("spike1");
    let asr_path = work.join("vi.tzf");
    let vad_path = work.join("silero_vad.onnx");
    let para_path = work.join("tinypar.tpar");
    gunzip(&gz_dir.join("vi.tzf.gz"), &asr_path);
    gunzip(&gz_dir.join("silero_vad.onnx.gz"), &vad_path);
    gunzip(&gz_dir.join("tinypar.tpar.gz"), &para_path);

    let wav_path = work.join("meeting_vi.wav");
    synthesize_vi_meeting_wav(&wav_path);
    let pcm = read_wav_f32(&wav_path);
    let audio_sec = pcm.len() as f32 / 16_000.0;
    assert!(audio_sec > 15.0, "expected >15s synthetic meeting audio, got {audio_sec}s");

    let models = load_models(&asr_path, &vad_path, Some(&para_path), 4).expect("load models");
    let mut tx = FileTranscriber::new(
        models.clone(),
        "vi",
        4,
        Some("Họp chốt tiến độ CRM quý hai"),
        Some("Minh, Lan"),
        Some("CRM, API, KPI"),
    )
    .expect("create transcriber");

    let started = std::time::Instant::now();
    let chunk_size = 16_000 * 5; // 5s chunks like Android decoder
    let mut all_words = Vec::new();
    for chunk in pcm.chunks(chunk_size) {
        tx.push(chunk);
        while let Some(piece) = tx.next_words() {
            all_words.extend(piece);
        }
    }
    tx.finish();
    while let Some(piece) = tx.next_words() {
        all_words.extend(piece);
    }
    let elapsed = started.elapsed().as_secs_f32();
    let progress = tx.progress();

    let mut full_text = String::new();
    let mut last_start = -1.0f32;
    for w in &all_words {
        assert!(w.end >= w.start, "invalid timestamp: {w:?}");
        assert!(w.start >= last_start - 0.05, "timestamp regressed: {w:?}");
        last_start = w.start;
        if !full_text.is_empty() && !w.join && !w.text.starts_with('\n') && !full_text.ends_with('\n') {
            full_text.push(' ');
        }
        full_text.push_str(&w.text);
    }

    println!("AUDIO_SEC={audio_sec:.2} DECODE_SEC={elapsed:.2} RTF={:.1}x PROGRESS={progress:.3}", audio_sec / elapsed.max(0.001));
    println!("WORDS={} TEXT=\n{full_text}", all_words.len());

    assert!(!all_words.is_empty(), "transcription returned no words");
    assert!(progress >= 0.90, "expected progress >= 0.90, got {progress}");
    let lower = full_text.to_lowercase();
    let expected_hits = ["minh", "lan", "crm", "kpi", "thứ sáu", "biên bản"]
        .iter()
        .filter(|kw| lower.contains(**kw))
        .count();
    assert!(
        expected_hits >= 4,
        "expected >=4/6 Vietnamese keywords in transcript, got {expected_hits}: {full_text}"
    );

    // Ensure dropping transcriber and models succeeds cleanly
    drop(tx);
    drop(models);
    let _ = fs::remove_dir_all(&work);
}
