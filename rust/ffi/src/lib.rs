// SPDX-License-Identifier: GPL-3.0-only
//! Small JSON-over-JNI bridge for the Android client.
//!
//! Kotlin calls `nativeInit` once, then `nativeCall(method, argsJson)` from a background
//! dispatcher. Keeping one stable JNI surface makes the bridge cheap to compile and easy
//! to exercise through Rust unit tests.

use std::collections::HashMap;
use std::path::{Path, PathBuf};
use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::{Arc, Mutex, OnceLock};

use jni::JNIEnv;
use jni::objects::{JClass, JString};
use jni::sys::jstring;
use reelweft_core::config;
use reelweft_core::download::{DownloadError, DownloadOutcome, DownloadProgress};
use reelweft_core::providers::addons::InstalledAddon;
use reelweft_core::providers::models::{
    PlaybackSource, ProviderError, ProviderKind, Release, ResolutionIntent,
};
use reelweft_core::proxy::RelaySession;
use reelweft_core::service::{MovieBoxService, fetch_subtitle_bytes};
use serde::Deserialize;
use serde_json::{Value, json};

static RUNTIME: OnceLock<tokio::runtime::Runtime> = OnceLock::new();
static SERVICE: OnceLock<MovieBoxService> = OnceLock::new();
static RELAYS: OnceLock<Mutex<HashMap<String, RelaySession>>> = OnceLock::new();
static DOWNLOADS: OnceLock<Mutex<HashMap<String, DownloadJob>>> = OnceLock::new();

struct DownloadJob {
    id: String,
    destination: String,
    status: String,
    downloaded: u64,
    total: Option<u64>,
    bytes_per_second: f64,
    error: Option<String>,
    cancel: Arc<AtomicBool>,
    discard: Arc<AtomicBool>,
    generation: u64,
}

fn downloads() -> &'static Mutex<HashMap<String, DownloadJob>> {
    DOWNLOADS.get_or_init(|| Mutex::new(HashMap::new()))
}

fn job_json(job: &DownloadJob) -> Value {
    json!({
        "jobId": job.id,
        "state": job.status,
        "downloaded": job.downloaded,
        "total": job.total,
        "bytesPerSecond": job.bytes_per_second,
        "error": job.error,
        "destination": job.destination,
    })
}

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
struct PageArgs {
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

#[derive(Deserialize)]
#[serde(rename_all = "camelCase")]
struct NetMirrorBaseArgs {
    #[serde(default)]
    base_url: Option<String>,
}

#[derive(Deserialize)]
#[serde(rename_all = "camelCase")]
struct AddAddonArgs {
    manifest_url: String,
    #[serde(default)]
    name: Option<String>,
}

#[derive(Deserialize)]
#[serde(rename_all = "camelCase")]
struct UpdateAddonArgs {
    id: String,
    manifest_url: String,
    #[serde(default)]
    name: Option<String>,
}

#[derive(Deserialize)]
#[serde(rename_all = "camelCase")]
struct SetAddonEnabledArgs {
    #[serde(default)]
    id: String,
    #[serde(default)]
    manifest_url: String,
    enabled: bool,
}

#[derive(Deserialize)]
#[serde(rename_all = "camelCase")]
struct RemoveAddonArgs {
    #[serde(default)]
    id: String,
    #[serde(default)]
    manifest_url: String,
}

#[derive(Deserialize)]
#[serde(rename_all = "camelCase")]
struct DownloadStartArgs {
    job_id: String,
    url: String,
    #[serde(default)]
    headers: Vec<(String, String)>,
    destination: String,
    #[serde(default)]
    max_height: Option<u64>,
    #[serde(default)]
    ffmpeg_path: Option<String>,
}

#[derive(Deserialize)]
#[serde(rename_all = "camelCase")]
struct DownloadJobArgs {
    job_id: String,
}

#[derive(Deserialize)]
#[serde(rename_all = "camelCase")]
struct SaveSubtitleArgs {
    url: String,
    #[serde(default)]
    headers: Vec<(String, String)>,
    destination: String,
}

async fn cleanup_download_files(destination: &Path) {
    let _ = tokio::fs::remove_file(destination).await;
    for suffix in ["part", "part.json", "part.lock"] {
        let mut name = destination.as_os_str().to_os_string();
        name.push(".");
        name.push(suffix);
        let _ = tokio::fs::remove_file(PathBuf::from(name)).await;
    }
}

fn apply_download_progress(job_id: &str, generation: u64, progress: DownloadProgress) {
    if let Ok(mut guard) = downloads().lock()
        && let Some(job) = guard.get_mut(job_id)
        && job.generation == generation
        && job.status == "running"
    {
        job.downloaded = progress.downloaded;
        job.total = progress.total;
        job.bytes_per_second = progress.bytes_per_second;
    }
}

fn finish_download_job(
    job_id: &str,
    generation: u64,
    discarded: bool,
    outcome: Result<DownloadOutcome, DownloadError>,
) {
    if let Ok(mut guard) = downloads().lock()
        && let Some(job) = guard.get_mut(job_id)
        && job.generation == generation
    {
        if discarded {
            job.status = "cancelled".into();
            job.downloaded = 0;
            job.total = None;
            job.bytes_per_second = 0.0;
            job.error = None;
        } else {
            match outcome {
                Ok(DownloadOutcome::Completed { bytes }) => {
                    job.status = "completed".into();
                    job.downloaded = bytes;
                    job.total = Some(bytes);
                    job.bytes_per_second = 0.0;
                    job.error = None;
                }
                Ok(DownloadOutcome::Paused { bytes }) => {
                    job.status = "paused".into();
                    job.downloaded = bytes;
                    job.bytes_per_second = 0.0;
                }
                Err(error) => {
                    job.status = "failed".into();
                    job.bytes_per_second = 0.0;
                    job.error = Some(error.user_message());
                }
            }
        }
    }
}

fn spawn_download_job(
    job_id: String,
    url: String,
    destination: PathBuf,
    client: reqwest::Client,
    generation: u64,
    cancel: Arc<AtomicBool>,
    discard: Arc<AtomicBool>,
) {
    runtime().spawn(async move {
        let report_id = job_id.clone();
        let outcome = reelweft_core::download::download(
            &client,
            &url,
            destination.as_path(),
            Arc::clone(&cancel),
            move |progress| apply_download_progress(&report_id, generation, progress),
        )
        .await;
        let discarded = discard.load(Ordering::Relaxed);
        finish_download_job(&job_id, generation, discarded, outcome);
        if discarded {
            cleanup_download_files(&destination).await;
        }
    });
}

fn spawn_stream_download_job(
    job_id: String,
    url: String,
    headers: Vec<(String, String)>,
    max_height: Option<u64>,
    ffmpeg_path: String,
    destination: PathBuf,
    generation: u64,
    cancel: Arc<AtomicBool>,
    discard: Arc<AtomicBool>,
) {
    runtime().spawn(async move {
        let report_id = job_id.clone();
        let outcome = reelweft_core::download::download_stream(
            &url,
            &headers,
            destination.as_path(),
            Path::new(&ffmpeg_path),
            max_height,
            Arc::clone(&cancel),
            move |progress| apply_download_progress(&report_id, generation, progress),
        )
        .await;
        let discarded = discard.load(Ordering::Relaxed);
        finish_download_job(&job_id, generation, discarded, outcome);
        if discarded {
            cleanup_download_files(&destination).await;
        }
    });
}

fn start_download(a: DownloadStartArgs) -> Result<Value, String> {
    if !reelweft_core::net::is_http_url(&a.url) {
        return Err("This source does not have a downloadable HTTP address.".into());
    }
    let is_stream =
        reelweft_core::util::is_dash_url(&a.url) || reelweft_core::util::is_hls_url(&a.url);
    let needs_converter = is_stream || reelweft_core::util::is_non_mp4_media_url(&a.url);
    let ffmpeg_path = if needs_converter {
        let path = a
            .ffmpeg_path
            .clone()
            .filter(|value| !value.trim().is_empty())
            .ok_or_else(|| {
                "The MP4 converter is missing from this build. Reinstall Reelweft and try again."
                    .to_string()
            })?;
        if !Path::new(&path).is_file() {
            return Err(
                "The MP4 converter is missing from this build. Reinstall Reelweft and try again."
                    .into(),
            );
        }
        Some(path)
    } else {
        None
    };
    let destination = PathBuf::from(&a.destination);
    if destination.as_os_str().is_empty() {
        return Err("Download destination is missing.".into());
    }
    if let Some(parent) = destination.parent()
        && !parent.as_os_str().is_empty()
    {
        std::fs::create_dir_all(parent)
            .map_err(|e| format!("could not create download folder: {e}"))?;
    }
    let client = if needs_converter {
        None
    } else {
        Some(reelweft_core::download::build_download_client(&a.headers)?)
    };

    let (snapshot, generation, cancel, discard) = {
        let mut guard = downloads()
            .lock()
            .map_err(|_| "download registry is unavailable".to_string())?;
        if let Some(job) = guard.get_mut(&a.job_id) {
            if job.status == "running" {
                return Ok(job_json(job));
            }
            if job.status == "completed" && Path::new(&job.destination).is_file() {
                return Ok(job_json(job));
            }
            job.destination = a.destination.clone();
            job.status = "running".into();
            job.error = None;
            job.bytes_per_second = 0.0;
            job.generation = job.generation.wrapping_add(1);
            job.cancel = Arc::new(AtomicBool::new(false));
            job.discard = Arc::new(AtomicBool::new(false));
            let generation = job.generation;
            let cancel = Arc::clone(&job.cancel);
            let discard = Arc::clone(&job.discard);
            (job_json(job), generation, cancel, discard)
        } else {
            let cancel = Arc::new(AtomicBool::new(false));
            let discard = Arc::new(AtomicBool::new(false));
            let job = DownloadJob {
                id: a.job_id.clone(),
                destination: a.destination.clone(),
                status: "running".into(),
                downloaded: 0,
                total: None,
                bytes_per_second: 0.0,
                error: None,
                cancel: Arc::clone(&cancel),
                discard: Arc::clone(&discard),
                generation: 1,
            };
            let value = job_json(&job);
            guard.insert(a.job_id.clone(), job);
            (value, 1, cancel, discard)
        }
    };
    if let Some(ffmpeg_path) = ffmpeg_path {
        spawn_stream_download_job(
            a.job_id,
            a.url,
            a.headers,
            a.max_height,
            ffmpeg_path,
            destination,
            generation,
            cancel,
            discard,
        );
    } else if let Some(client) = client {
        spawn_download_job(
            a.job_id,
            a.url,
            destination,
            client,
            generation,
            cancel,
            discard,
        );
    }
    Ok(snapshot)
}

async fn save_subtitle_file(a: SaveSubtitleArgs) -> Result<Value, String> {
    let destination = PathBuf::from(&a.destination);
    let bytes = fetch_subtitle_bytes(service().http_client(), &a.url, &a.headers, 8).await?;
    if let Some(parent) = destination.parent()
        && !parent.as_os_str().is_empty()
    {
        tokio::fs::create_dir_all(parent)
            .await
            .map_err(|e| format!("could not create subtitle folder: {e}"))?;
    }
    tokio::fs::write(&destination, &bytes)
        .await
        .map_err(|e| format!("could not save subtitle: {e}"))?;
    Ok(json!({ "saved": true, "bytes": bytes.len() }))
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

fn addon_json(addon: &InstalledAddon) -> Value {
    json!({
        "id": addon.id.clone(),
        "manifestUrl": addon.manifest_url.clone(),
        "name": addon.name.clone(),
        "displayName": addon.display_name.clone(),
        "displayLabel": addon.display_label(),
        "version": addon.version.clone(),
        "description": addon.description.clone(),
        "enabled": addon.enabled,
        "isCore": addon.is_core(),
        "providesCatalog": addon.provides_catalog,
        "providesMeta": addon.provides_meta,
        "providesStream": addon.provides_stream,
        "types": addon.types.clone(),
    })
}

fn addon_matches(item: &InstalledAddon, id: &str, manifest_url: &str) -> bool {
    let wanted_id = id.trim();
    if !wanted_id.is_empty() && item.id.eq_ignore_ascii_case(wanted_id) {
        return true;
    }
    let raw = manifest_url.trim();
    if !raw.is_empty() {
        let normalized =
            reelweft_core::providers::addons::AddonClient::normalize_manifest_url(raw);
        let item_url = reelweft_core::providers::addons::AddonClient::normalize_manifest_url(
            &item.manifest_url,
        );
        if item_url == normalized {
            return true;
        }
    }
    false
}

fn addon_list_json(list: &[InstalledAddon]) -> Value {
    json!({ "items": list.iter().map(addon_json).collect::<Vec<_>>() })
}

async fn list_addons_value() -> Result<Value, String> {
    let list = tokio::task::spawn_blocking(reelweft_core::config::load_addons)
        .await
        .map_err(|e| format!("Could not read providers: {e}"))?;
    Ok(addon_list_json(&list))
}

async fn add_addon_value(a: AddAddonArgs) -> Result<Value, String> {
    let raw = a.manifest_url.trim();
    if raw.is_empty() {
        return Err("Enter a base URL or manifest URL.".to_string());
    }
    let normalized = reelweft_core::providers::addons::AddonClient::normalize_manifest_url(raw);
    if !reelweft_core::net::is_http_url(&normalized) {
        return Err("Use an http:// or https:// address.".to_string());
    }
    let manifest = service().fetch_addon_manifest(&normalized).await?;
    let mut installed = InstalledAddon::from_manifest(normalized.clone(), &manifest);
    installed.display_name = a
        .name
        .as_deref()
        .map(str::trim)
        .filter(|s| !s.is_empty())
        .map(str::to_string);
    let list = tokio::task::spawn_blocking(move || -> Result<Vec<InstalledAddon>, String> {
        let mut list = reelweft_core::config::load_addons();
        let existing_index = list.iter().position(|existing| {
            reelweft_core::providers::addons::AddonClient::normalize_manifest_url(
                &existing.manifest_url,
            ) == normalized
        });
        if let Some(index) = existing_index {
            if list[index].is_core() {
                return Err("Cinemeta is built in and stays enabled.".to_string());
            }
            if !list[index].id.trim().is_empty() {
                installed.id = list[index].id.clone();
            }
            installed.enabled = true;
            list[index] = installed;
        } else {
            list.push(installed);
        }
        reelweft_core::config::save_addons(&list);
        Ok(list)
    })
    .await
    .map_err(|e| format!("Could not save provider: {e}"))??;
    Ok(addon_list_json(&list))
}

async fn update_addon_value(a: UpdateAddonArgs) -> Result<Value, String> {
    let id = a.id.trim().to_string();
    if id.is_empty() {
        return Err("That provider is missing an id.".to_string());
    }
    let raw = a.manifest_url.trim();
    if raw.is_empty() {
        return Err("Enter a base URL or manifest URL.".to_string());
    }
    let normalized = reelweft_core::providers::addons::AddonClient::normalize_manifest_url(raw);
    if !reelweft_core::net::is_http_url(&normalized) {
        return Err("Use an http:// or https:// address.".to_string());
    }
    let lookup_id = id.clone();
    let existing = tokio::task::spawn_blocking(move || {
        reelweft_core::config::load_addons()
            .into_iter()
            .find(|item| item.id.eq_ignore_ascii_case(&lookup_id))
    })
    .await
    .map_err(|e| format!("Could not read providers: {e}"))?
    .ok_or_else(|| "That provider is not installed.".to_string())?;
    if existing.is_core() {
        return Err("Cinemeta is built in and cannot be edited.".to_string());
    }
    let display_name = a
        .name
        .as_deref()
        .map(str::trim)
        .filter(|s| !s.is_empty())
        .map(str::to_string);
    let current_url = reelweft_core::providers::addons::AddonClient::normalize_manifest_url(
        &existing.manifest_url,
    );
    let mut updated = existing.clone();
    if normalized != current_url {
        let manifest = service().fetch_addon_manifest(&normalized).await?;
        let mut fresh = InstalledAddon::from_manifest(normalized.clone(), &manifest);
        fresh.id = existing.id.clone();
        fresh.enabled = existing.enabled;
        updated = fresh;
    }
    updated.manifest_url = normalized.clone();
    updated.display_name = display_name;
    let list = tokio::task::spawn_blocking(move || -> Result<Vec<InstalledAddon>, String> {
        let mut list = reelweft_core::config::load_addons();
        let updated_url = reelweft_core::providers::addons::AddonClient::normalize_manifest_url(
            &updated.manifest_url,
        );
        if let Some(other) = list.iter().find(|item| {
            !item.id.eq_ignore_ascii_case(&updated.id)
                && reelweft_core::providers::addons::AddonClient::normalize_manifest_url(
                    &item.manifest_url,
                ) == updated_url
        }) {
            return Err(format!(
                "Another provider already uses that link: {}",
                other.display_label()
            ));
        }
        let Some(index) = list
            .iter()
            .position(|item| item.id.eq_ignore_ascii_case(&updated.id))
        else {
            return Err("That provider is not installed.".to_string());
        };
        list[index] = updated;
        reelweft_core::config::save_addons(&list);
        Ok(list)
    })
    .await
    .map_err(|e| format!("Could not save provider: {e}"))??;
    Ok(addon_list_json(&list))
}

async fn set_addon_enabled_value(a: SetAddonEnabledArgs) -> Result<Value, String> {
    let id = a.id;
    let manifest_url = a.manifest_url;
    let enabled = a.enabled;
    let list = tokio::task::spawn_blocking(
        move || -> Result<Vec<InstalledAddon>, String> {
            let mut list = reelweft_core::config::load_addons();
            let Some(item) = list
                .iter_mut()
                .find(|item| addon_matches(item, &id, &manifest_url))
            else {
                return Err("That provider is not installed.".to_string());
            };
            if item.is_core() && !enabled {
                return Err("Cinemeta is built in and stays enabled.".to_string());
            }
            item.enabled = enabled;
            reelweft_core::config::save_addons(&list);
            Ok(list)
        },
    )
    .await
    .map_err(|e| format!("Could not save providers: {e}"))??;
    Ok(addon_list_json(&list))
}

async fn remove_addon_value(a: RemoveAddonArgs) -> Result<Value, String> {
    let id = a.id;
    let manifest_url = a.manifest_url;
    let list = tokio::task::spawn_blocking(
        move || -> Result<Vec<InstalledAddon>, String> {
            let mut list = reelweft_core::config::load_addons();
            let Some(index) = list
                .iter()
                .position(|item| addon_matches(item, &id, &manifest_url))
            else {
                return Err("That provider is not installed.".to_string());
            };
            if list[index].is_core() {
                return Err("Cinemeta is built in and cannot be removed.".to_string());
            }
            list.remove(index);
            reelweft_core::config::save_addons(&list);
            Ok(list)
        },
    )
    .await
    .map_err(|e| format!("Could not save providers: {e}"))??;
    Ok(addon_list_json(&list))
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
        ProviderKind::NetMirror => service()
            .resolve_netmirror_release(&release)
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
            "engine": "reelweft-core",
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
        "homeAddons" => match parse_args::<PageArgs>(&args) {
            Ok(a) => serde_json::to_value(json!({ "items": service().home_addons(a.page).await }))
                .map_err(|e| e.to_string()),
            Err(e) => Err(e),
        },
        "search" => match parse_args::<SearchArgs>(&args) {
            Ok(a) => {
                let trimmed_provider = a.provider.trim();
                let addon_id = trimmed_provider
                    .get(..6)
                    .filter(|prefix| prefix.eq_ignore_ascii_case("addon:"))
                    .map(|_| &trimmed_provider[6..]);
                let search = if trimmed_provider.eq_ignore_ascii_case("all") {
                    service()
                        .search_all_typed(&a.query, a.page)
                        .await
                        .map_err(|e| format!("Could not search any provider. {e}"))
                } else if let Some(addon_id) = addon_id {
                    service()
                        .search_addon(addon_id, &a.query)
                        .await
                        .map_err(|e| provider_error(e, ProviderKind::Addons))
                } else {
                    match provider(&a.provider) {
                        Ok(p) => service()
                            .search_typed(p, &a.query, a.page)
                            .await
                            .map_err(|e| provider_error(e, p)),
                        Err(e) => Err(e),
                    }
                };
                search.and_then(|items| {
                    serde_json::to_value(json!({ "items": items })).map_err(|e| e.to_string())
                })
            }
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
                let result = reelweft_core::proxy::start_relay(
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
        "setNetMirrorBase" => match parse_args::<NetMirrorBaseArgs>(&args) {
            Ok(a) => service()
                .set_netmirror_base(a.base_url.as_deref())
                .await
                .map(|base_url| json!({ "baseUrl": base_url })),
            Err(e) => Err(e),
        },
        "addons" => list_addons_value().await,
        "addAddon" => match parse_args::<AddAddonArgs>(&args) {
            Ok(a) => add_addon_value(a).await,
            Err(e) => Err(e),
        },
        "updateAddon" => match parse_args::<UpdateAddonArgs>(&args) {
            Ok(a) => update_addon_value(a).await,
            Err(e) => Err(e),
        },
        "setAddonEnabled" => match parse_args::<SetAddonEnabledArgs>(&args) {
            Ok(a) => set_addon_enabled_value(a).await,
            Err(e) => Err(e),
        },
        "removeAddon" => match parse_args::<RemoveAddonArgs>(&args) {
            Ok(a) => remove_addon_value(a).await,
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
        "downloadStart" => match parse_args::<DownloadStartArgs>(&args) {
            Ok(a) => start_download(a),
            Err(e) => Err(e),
        },
        "downloadStatus" => {
            let items: Vec<Value> = match downloads().lock() {
                Ok(guard) => guard.values().map(job_json).collect(),
                Err(_) => return err("download registry is unavailable"),
            };
            Ok(json!({ "items": items }))
        }
        "downloadPause" => match parse_args::<DownloadJobArgs>(&args) {
            Ok(a) => (|| -> Result<Value, String> {
                let mut guard = downloads()
                    .lock()
                    .map_err(|_| "download registry is unavailable".to_string())?;
                let job = guard
                    .get_mut(&a.job_id)
                    .ok_or_else(|| "download job was not found".to_string())?;
                if job.status == "running" {
                    job.cancel.store(true, Ordering::Relaxed);
                }
                Ok(job_json(job))
            })(),
            Err(e) => Err(e),
        },
        "downloadCancel" => match parse_args::<DownloadJobArgs>(&args) {
            Ok(a) => {
                if let Ok(mut guard) = downloads().lock()
                    && let Some(job) = guard.get_mut(&a.job_id)
                {
                    job.cancel.store(true, Ordering::Relaxed);
                    job.discard.store(true, Ordering::Relaxed);
                    job.status = "cancelled".into();
                    job.bytes_per_second = 0.0;
                    job.downloaded = 0;
                    job.total = None;
                    job.error = None;
                }
                Ok(json!({ "cancelled": true }))
            }
            Err(e) => Err(e),
        },
        "downloadRemove" => match parse_args::<DownloadJobArgs>(&args) {
            Ok(a) => (|| -> Result<Value, String> {
                let mut guard = downloads()
                    .lock()
                    .map_err(|_| "download registry is unavailable".to_string())?;
                if let Some(job) = guard.get(&a.job_id)
                    && job.status == "running"
                {
                    return Err("Cancel the download before deleting it.".into());
                }
                guard.remove(&a.job_id);
                Ok(json!({ "removed": true }))
            })(),
            Err(e) => Err(e),
        },
        "saveSubtitle" => match parse_args::<SaveSubtitleArgs>(&args) {
            Ok(a) => save_subtitle_file(a).await,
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
                .with_tag("ReelweftCore"),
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
pub extern "system" fn Java_com_reelweft_core_NativeBridge_nativeInit(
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
pub extern "system" fn Java_com_reelweft_core_NativeBridge_nativeCall(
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
        assert_eq!(response["data"]["engine"], "reelweft-core");
    }

    #[test]
    fn all_is_not_a_concrete_provider() {
        assert!(provider("all").is_err());
        assert!(ProviderKind::parse("all").is_none());
    }
}
