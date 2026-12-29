use std::path::Path;
use std::sync::Arc;

use serde::Serialize;
use tinyasr::{Models, Transcription, Word};

#[derive(Debug, Clone, Serialize, PartialEq)]
pub struct WordJson {
    pub text: String,
    pub start: f32,
    pub end: f32,
    pub join: bool,
}

impl From<Word> for WordJson {
    fn from(w: Word) -> Self {
        Self {
            text: w.text,
            start: w.start,
            end: w.end,
            join: w.join,
        }
    }
}

/// Safe wrapper keeping `Arc<Models>` alive for the full lifetime of `Transcription`.
/// Drop order guarantees `transcription` is dropped before `models`.
pub struct FileTranscriber {
    transcription: Option<Transcription<'static>>,
    _models: Arc<Models>,
}

impl FileTranscriber {
    pub fn new(
        models: Arc<Models>,
        lang: &str,
        beam: usize,
        title: Option<&str>,
        participants: Option<&str>,
        terms: Option<&str>,
    ) -> Result<Self, String> {
        let models_ptr: *const Models = Arc::as_ptr(&models);
        // SAFETY: `_models` holds a strong `Arc<Models>` for the entire lifetime of
        // `FileTranscriber`, and `Drop` drops `transcription` before `_models` is dropped.
        // `Models` is immutable once loaded (threads/para are only set during load).
        let models_ref: &'static Models = unsafe { &*models_ptr };
        let mut tx = Transcription::new(models_ref, lang, beam)?;

        let mut sources: Vec<(&str, f32)> = Vec::new();
        if let Some(t) = title.map(str::trim).filter(|s| !s.is_empty()) {
            sources.push((t, 2.0));
        }
        if let Some(p) = participants.map(str::trim).filter(|s| !s.is_empty()) {
            sources.push((p, 1.5));
        }
        if let Some(k) = terms.map(str::trim).filter(|s| !s.is_empty()) {
            sources.push((k, 1.3));
        }
        if !sources.is_empty() {
            tx.set_context(&sources, 0.0);
        }

        Ok(Self {
            transcription: Some(tx),
            _models: models,
        })
    }

    pub fn push(&mut self, pcm: &[f32]) {
        if let Some(tx) = self.transcription.as_mut() {
            tx.push(pcm);
        }
    }

    pub fn finish(&mut self) {
        if let Some(tx) = self.transcription.as_mut() {
            tx.finish();
        }
    }

    pub fn next_words(&mut self) -> Option<Vec<WordJson>> {
        let tx = self.transcription.as_mut()?;
        let words = tx.next()?;
        Some(words.into_iter().map(WordJson::from).collect())
    }

    pub fn next_json(&mut self) -> Result<Option<String>, String> {
        match self.next_words() {
            Some(words) => serde_json::to_string(&words)
                .map(Some)
                .map_err(|e| format!("json encode error: {e}")),
            None => Ok(None),
        }
    }

    pub fn position(&self) -> f32 {
        self.transcription.as_ref().map_or(0.0, |tx| tx.position())
    }

    pub fn duration(&self) -> f32 {
        self.transcription.as_ref().map_or(0.0, |tx| tx.duration())
    }

    pub fn progress(&self) -> f32 {
        let dur = self.duration();
        if dur <= 0.0 {
            0.0
        } else {
            (self.position() / dur).clamp(0.0, 1.0)
        }
    }
}

impl Drop for FileTranscriber {
    fn drop(&mut self) {
        // Explicitly drop `transcription` before `_models` is decremented.
        let _ = self.transcription.take();
    }
}

pub fn load_models(
    asr_path: &Path,
    vad_path: &Path,
    para_path: Option<&Path>,
    threads: usize,
) -> Result<Arc<Models>, String> {
    let mut models = Models::load_file(asr_path, vad_path)
        .map_err(|e| format!("failed to load tinyasr models: {e}"))?;
    if let Some(para) = para_path {
        if para.as_os_str().is_empty() {
            // Leave paragraph model disabled.
        } else {
            models
                .set_para_file(Some(para))
                .map_err(|e| format!("failed to load tinypar model: {e}"))?;
        }
    }
    models.set_threads(threads.max(1));
    Ok(Arc::new(models))
}

/// Pins the current thread to Android/Linux big performance cores (`cpu_capacity >= 90% max`).
/// Returns the number of selected cores (fallback `1`).
pub fn pin_to_big_cores() -> i32 {
    #[cfg(target_os = "android")]
    {
        let mut caps: Vec<(usize, u32)> = Vec::new();
        let mut max_cap: u32 = 0;
        for cpu in 0..64 {
            let path = format!("/sys/devices/system/cpu/cpu{cpu}/cpu_capacity");
            let Ok(raw) = std::fs::read_to_string(path) else {
                if cpu > 0 && caps.is_empty() {
                    break;
                }
                continue;
            };
            if let Ok(cap) = raw.trim().parse::<u32>() {
                if cap > max_cap {
                    max_cap = cap;
                }
                caps.push((cpu, cap));
            }
        }
        if max_cap == 0 || caps.is_empty() {
            return 1;
        }
        // SAFETY: `cpu_set_t` is plain C data safe to zero-initialize.
        let mut set: libc::cpu_set_t = unsafe { std::mem::zeroed() };
        let mut big = 0i32;
        unsafe {
            libc::CPU_ZERO(&mut set);
            for (cpu, cap) in caps {
                if (cap as u64) * 10 >= (max_cap as u64) * 9 {
                    libc::CPU_SET(cpu, &mut set);
                    big += 1;
                }
            }
            if big > 0 {
                let rc = libc::sched_setaffinity(0, std::mem::size_of::<libc::cpu_set_t>(), &set);
                if rc == 0 {
                    return big;
                }
            }
        }
        1
    }
    #[cfg(not(target_os = "android"))]
    {
        std::thread::available_parallelism()
            .map(|n| n.get().min(4) as i32)
            .unwrap_or(1)
    }
}

pub fn tinyasr_api_version() -> u32 {
    tinyasr::version()
}
