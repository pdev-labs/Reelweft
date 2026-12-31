// SPDX-License-Identifier: GPL-3.0-only
//! Small JSON-over-JNI bridge for the Android client.
//!
//! Kotlin calls `nativeInit` once, then `nativeCall(method, argsJson)` from a background
//! dispatcher. Keeping one stable JNI surface makes the bridge cheap to compile and easy
//! to exercise through Rust unit tests.

use std::collections::HashMap;
use std::sync::{Mutex, OnceLock};

use jni::JNIEnv;
use jni::objects::{JClass, JString};
use jni::sys::jstring;
use moviebox_core::config;
use moviebox_core::providers::models::{
    MediaDetails, PlaybackSource, ProviderError, ProviderKind, Release, ResolutionIntent,
};
use moviebox_core::proxy::RelaySession;
use moviebox_core::service::MovieBoxService;
use serde::Deserialize;
use serde_json::{Value, json};

static RUNTIME: OnceLock<tokio::runtime::Runtime> = OnceLock::new();
static SERVICE: OnceLock<MovieBoxService> = OnceLock::new();
static RELAYS: OnceLock<Mutex<HashMap<String, RelaySession>>> = OnceLock::new();

fn runtime() -> &'static tokio::runtime::Runtime {
    RUNTIME.get_or_init(|| {
        tokio::runtime::Builder::new_multi_thread()
            .worker_threads(4)
            .enable_all()
            .build()
            .expect("build Tokio runtime")
    })
}

fn service() -> &'static MovieBoxService {
    SERVICE.get_or_init(MovieBoxService::new)
}

fn relays() -> &'static Mutex<HashMap<String, RelaySession>> {
    RELAYS.get_or_init(|| Mutex::new(HashMap::new()))
}

fn ok(data: Value) -> String {
    json!({ "ok": true, "data": data }).to_string()
}

fn err(message: impl Into<String>) -> String {
    json!({ "ok": false, "error": message.into() }).to_string()
}

#[derive(Deserialize)]
#[serde(rename_all = "camelCase")]
struct ProviderArgs {
    provider: String,
}

#[derive(Deserialize)]
#[serde(rename_all = "camelCase")]
struct SearchArgs {
    provider: String,
    query: String,
    #[serde(default = "one")]
    page: usize,
}

#[derive(Deserialize)]
#[serde(rename_all = "camelCase")]
struct HomeArgs {
    tab_id: String,
    #[serde(default = "one")]
    page: usize,
}

#[derive(Deserialize)]
#[serde(rename_all = "camelCase")]
struct DetailsArgs {
    provider: String,
    id: String,
}

#[derive(Deserialize)]
#[serde(rename_all = "camelCase")]
struct ReleasesArgs {
    provider: String,
    id: String,
    #[serde(default)]
    season: usize,
    #[serde(default)]
    episode: usize,
}

#[derive(Deserialize)]
#[serde(rename_all = "camelCase")]
struct CaptionsArgs {
    subject_id: String,
    resource_id: String,
    #[serde(default)]
    sibling_ids: Vec<String>,
    #[serde(default)]
    season: usize,
    #[serde(default)]
    episode: usize,
}

#[derive(Deserialize)]
#[serde(rename_all = "camelCase")]
struct ResolveArgs {
    release: Release,
    #[serde(default)]
    download: bool,
}

#[derive(Deserialize)]
#[serde(rename_all = "camelCase")]
struct RelayArgs {
    url: String,
    #[serde(default)]
    headers: Vec<(String, String)>,
    subtitle_url: Option<String>,
    max_height: Option<u64>,
}

#[derive(Deserialize)]
#[serde(rename_all = "camelCase")]
struct StopRelayArgs {
    #[serde(default)]
    session_id: Option<String>,
}

fn one() -> usize {
    1
}

fn provider(value: &str) -> Result<ProviderKind, String> {
    ProviderKind::parse(value).ok_or_else(|| format!("unknown provider: {value}"))
}

fn parse_args<T: for<'de> Deserialize<'de>>(args: &str) -> Result<T, String> {
    serde_json::from_str(args).map_err(|e| format!("invalid arguments: {e}"))
}

fn provider_error(e: ProviderError, p: ProviderKind) -> String {
    let message = e.user_message(p);
    format!("{message} [{}]", e)
}

async fn resolve_source(release: Release, download: bool) -> Result<PlaybackSource, String> {
    let mirror = release
        .mirrors
        .first()
        .cloned()
        .ok_or_else(|| "No playable mirrors were found for this release.".to_string())?;
    let max_height = Some(release.resolution_u64()).filter(|&h| h > 0);
    let intent = if download {
        ResolutionIntent::Download
    } else {
        ResolutionIntent::Playback
    };
    match release.provider {
        ProviderKind::FourKHdHub => service()
            .resolve_fourk_release(&release, intent)
            .await
            .map_err(|e| provider_error(e, release.provider)),
        _ => Ok(PlaybackSource {
            provider: release.provider,
            url: mirror.resolver_url,
            headers: mirror.headers,
            subtitle: None,
            source_label: mirror.label,
            max_height,
        }),
    }
}

async fn handle_call_blocking(method: String, args: String) -> String {
    let result: Result<Value, String> = match method.as_str() {
        "health" => Ok(json!({
            "engine": "moviebox-core",
            "version": env!("CARGO_PKG_VERSION"),
        })),
        "home" => match parse_args::<HomeArgs>(&args) {
            Ok(a) => match service().homepage(&a.tab_id, a.page).await {
                Ok((items, _metrics)) => {
                    serde_json::to_value(json!({ "items": items })).map_err(|e| e.to_string())
                }
                Err(e) => Err(e),
            },
            Err(e) => Err(e),
        },
        "search" => match parse_args::<SearchArgs>(&args) {
            Ok(a) => match provider(&a.provider) {
                Ok(p) => service()
                    .search_typed(p, &a.query, a.page)
                    .await
                    .map_err(|e| provider_error(e, p))
                    .and_then(|items| {
                        serde_json::to_value(json!({ "items": items })).map_err(|e| e.to_string())
                    }),
                Err(e) => Err(e),
            },
            Err(e) => Err(e),
        },
        "suggest" => match parse_args::<SearchArgs>(&args) {
            Ok(a) => service().suggest(&a.query).await.and_then(|items| {
                serde_json::to_value(json!({ "items": items })).map_err(|e| e.to_string())
            }),
            Err(e) => Err(e),
        },
        "details" => match parse_args::<DetailsArgs>(&args) {
            Ok(a) => match provider(&a.provider) {
                Ok(p) => service()
                    .details_typed(p, &a.id)
                    .await
                    .map_err(|e| provider_error(e, p))
                    .and_then(|d| serde_json::to_value(d).map_err(|e| e.to_string())),
                Err(e) => Err(e),
            },
            Err(e) => Err(e),
        },
        "releases" => match parse_args::<ReleasesArgs>(&args) {
            Ok(a) => match provider(&a.provider) {
                Ok(p) => service()
                    .episode_streams(p, &a.id, a.season, a.episode)
                    .await
                    .map_err(|e| provider_error(e, p))
                    .and_then(|r| {
                        serde_json::to_value(json!({ "items": r })).map_err(|e| e.to_string())
                    }),
                Err(e) => Err(e),
            },
            Err(e) => Err(e),
        },
        "captions" => match parse_args::<CaptionsArgs>(&args) {
            Ok(a) => service()
                .get_ext_captions(
                    &a.subject_id,
                    &a.resource_id,
                    &a.sibling_ids,
                    a.season,
                    a.episode,
                )
                .await
                .and_then(|c| {
                    serde_json::to_value(json!({ "items": c })).map_err(|e| e.to_string())
                }),
            Err(e) => Err(e),
        },
        "resolve" => match parse_args::<ResolveArgs>(&args) {
            Ok(a) => resolve_source(a.release, a.download)
                .await
                .and_then(|s| serde_json::to_value(s).map_err(|e| e.to_string())),
            Err(e) => Err(e),
        },
        "startRelay" => match parse_args::<RelayArgs>(&args) {
            Ok(a) => {
                let result = moviebox_core::proxy::start_relay(
                    &a.url,
                    a.headers,
                    a.subtitle_url,
                    a.max_height,
                )
                .await;
                match result {
                    Ok(session) => {
                        let id = format!("{:032x}", rand_id());
                        let value = json!({
                            "sessionId": id,
                            "url": session.url,
                            "subtitleUrl": session.subtitle_url,
                        });
                        if let Ok(mut guard) = relays().lock() {
                            guard.insert(id, session);
                        }
                        Ok(value)
                    }
                    Err(e) => Err(e),
                }
            }
            Err(e) => Err(e),
        },
        "stopRelay" => match parse_args::<StopRelayArgs>(&args) {
            Ok(a) => {
                let sessions: Vec<(String, RelaySession)> = match relays().lock() {
                    Ok(mut guard) => {
                        if let Some(id) = a.session_id {
                            guard.remove(&id).map(|s| vec![(id, s)]).unwrap_or_default()
                        } else {
                            guard.drain().collect()
                        }
                    }
                    Err(_) => {
                        return err("relay registry poisoned");
                    }
                };
                for (_, session) in sessions {
                    session.stop().await;
                }
                Ok(json!({ "stopped": true }))
            }
            Err(e) => Err(e),
        },
        other => Err(format!("unknown bridge method: {other}")),
    };
    match result {
        Ok(data) => ok(data),
        Err(e) => err(e),
    }
}

fn rand_id() -> u128 {
    use std::sync::atomic::{AtomicU64, Ordering};
    static COUNTER: AtomicU64 = AtomicU64::new(1);
    let now = std::time::SystemTime::now()
        .duration_since(std::time::UNIX_EPOCH)
        .unwrap_or_default()
        .as_nanos();
    now ^ ((COUNTER.fetch_add(1, Ordering::Relaxed) as u128) << 32)
}

async fn call_inner(method: String, args: String) -> String {
    handle_call_blocking(method, args).await
}

/// Blocking entry point used by both JNI and host-side Rust tests.
pub fn call(method: &str, args: &str) -> String {
    runtime().block_on(call_inner(method.to_string(), args.to_string()))
}

fn init_logging() {
    #[cfg(target_os = "android")]
    {
        let _ = android_logger::init_once(
            android_logger::Config::default()
                .with_max_level(log::LevelFilter::Info)
                .with_tag("MovieBoxCore"),
        );
    }
}

fn jstring_to_string(env: &mut JNIEnv, value: &JString) -> Result<String, String> {
    env.get_string(value)
        .map(|s| s.into())
        .map_err(|e| format!("JNI string conversion failed: {e}"))
}

fn to_jstring(env: &mut JNIEnv, value: String) -> jstring {
    match env.new_string(value) {
        Ok(s) => s.into_raw(),
        Err(_) => std::ptr::null_mut(),
    }
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_pdevlabs_moviebox_core_NativeBridge_nativeInit(
    mut env: JNIEnv,
    _class: JClass,
    config_dir: JString,
    data_dir: JString,
    cache_dir: JString,
) -> jstring {
    init_logging();
    let result = (|| -> Result<Value, String> {
        let config_dir = jstring_to_string(&mut env, &config_dir)?;
        let data_dir = jstring_to_string(&mut env, &data_dir)?;
        let cache_dir = jstring_to_string(&mut env, &cache_dir)?;
        config::configure_mobile_paths(config_dir.into(), data_dir.into(), cache_dir.into())?;
        Ok(json!({ "initialized": true }))
    })();
    let payload = match result {
        Ok(data) => ok(data),
        Err(e) => err(e),
    };
    to_jstring(&mut env, payload)
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_pdevlabs_moviebox_core_NativeBridge_nativeCall(
    mut env: JNIEnv,
    _class: JClass,
    method: JString,
    args: JString,
) -> jstring {
    let payload = match (
        jstring_to_string(&mut env, &method),
        jstring_to_string(&mut env, &args),
    ) {
        (Ok(method), Ok(args)) => call(&method, &args),
        (Err(e), _) | (_, Err(e)) => err(e),
    };
    to_jstring(&mut env, payload)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn rejects_unknown_methods() {
        let response: Value = serde_json::from_str(&call("nope", "{}")).unwrap();
        assert_eq!(response["ok"], false);
        assert!(
            response["error"]
                .as_str()
                .unwrap()
                .contains("unknown bridge method")
        );
    }

    #[test]
    fn health_reports_engine() {
        let response: Value = serde_json::from_str(&call("health", "{}")).unwrap();
        assert_eq!(response["ok"], true);
        assert_eq!(response["data"]["engine"], "moviebox-core");
    }
}
