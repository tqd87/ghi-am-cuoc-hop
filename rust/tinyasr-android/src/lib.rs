pub mod engine;

use std::path::PathBuf;
use std::sync::Arc;

use jni::JNIEnv;
use jni::objects::{JClass, JFloatArray, JString};
use jni::sys::{jfloat, jint, jlong, jstring};
use tinyasr::Models;

use crate::engine::{FileTranscriber, load_models, pin_to_big_cores, tinyasr_api_version};

fn throw_runtime(env: &mut JNIEnv, msg: &str) {
    let _ = env.throw_new("java/lang/RuntimeException", msg);
}

fn get_opt_string(env: &mut JNIEnv, s: &JString) -> Option<String> {
    if s.is_null() {
        return None;
    }
    env.get_string(s)
        .ok()
        .map(|js| js.to_string_lossy().into_owned())
        .filter(|v| !v.is_empty())
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_tqd_tinyasrmeeting_stt_TinyAsrNative_nativeVersion(
    _env: JNIEnv,
    _cls: JClass,
) -> jint {
    tinyasr_api_version() as jint
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_tqd_tinyasrmeeting_stt_TinyAsrNative_nativePinBigCores(
    _env: JNIEnv,
    _cls: JClass,
) -> jint {
    pin_to_big_cores() as jint
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_tqd_tinyasrmeeting_stt_TinyAsrNative_nativeLoadModels(
    mut env: JNIEnv,
    _cls: JClass,
    asr_path: JString,
    vad_path: JString,
    para_path: JString,
    threads: jint,
) -> jlong {
    let Some(asr) = get_opt_string(&mut env, &asr_path) else {
        throw_runtime(&mut env, "asrPath is empty");
        return 0;
    };
    let Some(vad) = get_opt_string(&mut env, &vad_path) else {
        throw_runtime(&mut env, "vadPath is empty");
        return 0;
    };
    let para = get_opt_string(&mut env, &para_path).map(PathBuf::from);
    let asr_p = PathBuf::from(asr);
    let vad_p = PathBuf::from(vad);
    let n_threads = threads.max(1) as usize;

    match load_models(&asr_p, &vad_p, para.as_deref(), n_threads) {
        Ok(models) => {
            let boxed = Box::new(models);
            Box::into_raw(boxed) as jlong
        }
        Err(e) => {
            throw_runtime(&mut env, &e);
            0
        }
    }
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_tqd_tinyasrmeeting_stt_TinyAsrNative_nativeFreeModels(
    _env: JNIEnv,
    _cls: JClass,
    models_handle: jlong,
) {
    if models_handle != 0 {
        // SAFETY: Handle originates from `Box::into_raw(Box::new(Arc<Models>))`.
        unsafe {
            let _ = Box::from_raw(models_handle as *mut Arc<Models>);
        }
    }
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_tqd_tinyasrmeeting_stt_TinyAsrNative_nativeFileNew(
    mut env: JNIEnv,
    _cls: JClass,
    models_handle: jlong,
    lang: JString,
    beam: jint,
    title: JString,
    participants: JString,
    terms: JString,
) -> jlong {
    if models_handle == 0 {
        throw_runtime(&mut env, "modelsHandle is null");
        return 0;
    }
    let Some(lang_str) = get_opt_string(&mut env, &lang) else {
        throw_runtime(&mut env, "lang is empty");
        return 0;
    };
    let title_str = get_opt_string(&mut env, &title);
    let participants_str = get_opt_string(&mut env, &participants);
    let terms_str = get_opt_string(&mut env, &terms);

    // SAFETY: Caller keeps `models_handle` valid while calling `nativeFileNew`.
    // Cloning the `Arc` guarantees the models remain alive until `FileTranscriber` drops.
    let models = unsafe { (*(models_handle as *const Arc<Models>)).clone() };
    let beam_usize = if beam <= 0 { 4 } else { beam as usize };

    match FileTranscriber::new(
        models,
        &lang_str,
        beam_usize,
        title_str.as_deref(),
        participants_str.as_deref(),
        terms_str.as_deref(),
    ) {
        Ok(tx) => Box::into_raw(Box::new(tx)) as jlong,
        Err(e) => {
            throw_runtime(&mut env, &e);
            0
        }
    }
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_tqd_tinyasrmeeting_stt_TinyAsrNative_nativeFilePush(
    env: JNIEnv,
    _cls: JClass,
    file_handle: jlong,
    pcm: JFloatArray,
    count: jint,
) {
    if file_handle == 0 || pcm.is_null() || count <= 0 {
        return;
    }
    let n = count as usize;
    let arr_len = match env.get_array_length(&pcm) {
        Ok(l) => l.max(0) as usize,
        Err(_) => return,
    };
    let to_read = n.min(arr_len);
    if to_read == 0 {
        return;
    }
    let mut buf = vec![0.0f32; to_read];
    if env.get_float_array_region(&pcm, 0, &mut buf).is_err() {
        return;
    }
    // SAFETY: Handle originates from `Box::into_raw(Box::new(FileTranscriber))`.
    let tx = unsafe { &mut *(file_handle as *mut FileTranscriber) };
    tx.push(&buf);
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_tqd_tinyasrmeeting_stt_TinyAsrNative_nativeFileFinish(
    _env: JNIEnv,
    _cls: JClass,
    file_handle: jlong,
) {
    if file_handle == 0 {
        return;
    }
    // SAFETY: Handle originates from `Box::into_raw(Box::new(FileTranscriber))`.
    let tx = unsafe { &mut *(file_handle as *mut FileTranscriber) };
    tx.finish();
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_tqd_tinyasrmeeting_stt_TinyAsrNative_nativeFileNextJson(
    mut env: JNIEnv,
    _cls: JClass,
    file_handle: jlong,
) -> jstring {
    if file_handle == 0 {
        return std::ptr::null_mut();
    }
    // SAFETY: Handle originates from `Box::into_raw(Box::new(FileTranscriber))`.
    let tx = unsafe { &mut *(file_handle as *mut FileTranscriber) };
    match tx.next_json() {
        Ok(Some(json)) => match env.new_string(json) {
            Ok(js) => js.into_raw(),
            Err(e) => {
                throw_runtime(&mut env, &format!("new_string error: {e}"));
                std::ptr::null_mut()
            }
        },
        Ok(None) => std::ptr::null_mut(),
        Err(e) => {
            throw_runtime(&mut env, &e);
            std::ptr::null_mut()
        }
    }
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_tqd_tinyasrmeeting_stt_TinyAsrNative_nativeFileProgress(
    _env: JNIEnv,
    _cls: JClass,
    file_handle: jlong,
) -> jfloat {
    if file_handle == 0 {
        return 0.0;
    }
    // SAFETY: Handle originates from `Box::into_raw(Box::new(FileTranscriber))`.
    let tx = unsafe { &*(file_handle as *const FileTranscriber) };
    tx.progress()
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_tqd_tinyasrmeeting_stt_TinyAsrNative_nativeFilePosition(
    _env: JNIEnv,
    _cls: JClass,
    file_handle: jlong,
) -> jfloat {
    if file_handle == 0 {
        return 0.0;
    }
    // SAFETY: Handle originates from `Box::into_raw(Box::new(FileTranscriber))`.
    let tx = unsafe { &*(file_handle as *const FileTranscriber) };
    tx.position()
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_tqd_tinyasrmeeting_stt_TinyAsrNative_nativeFileFree(
    _env: JNIEnv,
    _cls: JClass,
    file_handle: jlong,
) {
    if file_handle != 0 {
        // SAFETY: Handle originates from `Box::into_raw(Box::new(FileTranscriber))`.
        unsafe {
            let _ = Box::from_raw(file_handle as *mut FileTranscriber);
        }
    }
}
