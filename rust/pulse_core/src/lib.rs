use jni::objects::{JClass, JString};
use jni::sys::jstring;
use jni::JNIEnv;
use unicode_normalization::char::is_combining_mark;
use unicode_normalization::UnicodeNormalization;

#[no_mangle]
pub extern "system" fn Java_com_vinicius_pulsemp3_RustBridge_normalizeSearch(
    mut env: JNIEnv,
    _class: JClass,
    input: JString,
) -> jstring {
    let source: String = match env.get_string(&input) {
        Ok(value) => value.into(),
        Err(_) => String::new(),
    };

    let normalized: String = source
        .nfd()
        .filter(|character| !is_combining_mark(*character))
        .flat_map(char::to_lowercase)
        .collect();

    env.new_string(normalized)
        .map(|value| value.into_raw())
        .unwrap_or(std::ptr::null_mut())
}
