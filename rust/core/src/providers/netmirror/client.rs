use super::models::*;
use crate::providers::models::{
    CatalogItem, Episode, MediaDetails, MediaType, PlaybackSource, ProviderError, ProviderKind,
    ProviderMediaId, Release, Season, SourceMirror,
};
use base64::Engine as _;
use reqwest::{Client, RequestBuilder};
use std::collections::{HashMap, HashSet};
use std::sync::{Arc, Mutex};
use std::time::{Duration, Instant};

const DEFAULT_API_ROOT: &str = "https://tv.imgcdn.kim";
const BOOTSTRAP_URL: &str = "https://mobiledetect.app/checknewtv.php";
const API_USER_AGENT: &str = "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:136.0) Gecko/20100101 Firefox/136.0 /OS.GatuNewTV v1.0";
const API_REQUESTED_WITH: &str = "NetmirrorNewTV v1.0";
const DEFAULT_REFERER: &str = "https://net90.cc";
const OTP_CODE: &str = "111111";
const CATALOGS: [(&str, &str); 3] = [("nf", "Netflix"), ("pv", "Prime Video"), ("hs", "Hotstar")];
const BASE_TTL: Duration = Duration::from_secs(60 * 60);
const TOKEN_TTL: Duration = Duration::from_secs(10 * 60);
const META_TTL: Duration = Duration::from_secs(60);
const MAX_EPISODE_PAGES: usize = 50;
const MAX_JSON_BYTES: usize = 8 * 1024 * 1024;

#[derive(Debug, thiserror::Error)]
pub enum NetMirrorError {
    #[error("Network request failed: {0}")]
    Network(#[from] reqwest::Error),
    #[error("Failed to parse NetMirror response: {0}")]
    Parsing(String),
    #[error("NetMirror returned HTTP status {0}")]
    HttpStatus(u16),
    #[error("Item not found")]
    NotFound,
    #[error("{0}")]
    Unavailable(String),
}

impl From<NetMirrorError> for ProviderError {
    fn from(err: NetMirrorError) -> Self {
        match err {
            NetMirrorError::Network(e) => ProviderError::Network(e.to_string()),
            NetMirrorError::Parsing(e) => ProviderError::Parsing(e),
            NetMirrorError::HttpStatus(status) => {
                ProviderError::Unavailable(format!("HTTP status {status}"))
            }
            NetMirrorError::NotFound => ProviderError::NotFound,
            NetMirrorError::Unavailable(message) => ProviderError::Unavailable(message),
        }
    }
}

type PostCache = Arc<Mutex<HashMap<(String, String), (Instant, NetMirrorPostResponse)>>>;
type EpisodesCache = Arc<Mutex<HashMap<(String, String), (Instant, Vec<NetMirrorEpisode>)>>>;
type TokenCache = Arc<tokio::sync::Mutex<Option<(String, Instant)>>>;
type BaseCache = Arc<tokio::sync::Mutex<Option<(String, Instant)>>>;

#[derive(Clone)]
pub struct NetMirrorClient {
    client: Client,
    base_override: Arc<tokio::sync::Mutex<Option<String>>>,
    base_cache: BaseCache,
    token_cache: TokenCache,
    post_cache: PostCache,
    episodes_cache: EpisodesCache,
}

impl Default for NetMirrorClient {
    fn default() -> Self {
        Self::new()
    }
}

impl NetMirrorClient {
    pub fn new() -> Self {
        Self::from_parts(None)
    }

    pub fn with_base_url(base_url: impl Into<String>) -> Self {
        Self::from_parts(Some(base_url.into().trim_end_matches('/').to_string()))
    }

    fn from_parts(fixed_api_root: Option<String>) -> Self {
        let client = crate::net::build_http_client(|| {
            crate::net::http_client_builder().timeout(Duration::from_secs(15))
        });
        Self {
            client,
            base_override: Arc::new(tokio::sync::Mutex::new(fixed_api_root)),
            base_cache: Arc::new(tokio::sync::Mutex::new(None)),
            token_cache: Arc::new(tokio::sync::Mutex::new(None)),
            post_cache: Arc::new(Mutex::new(HashMap::new())),
            episodes_cache: Arc::new(Mutex::new(HashMap::new())),
        }
    }

    /// Replaces the NewTV API base URL for this client and every clone. Passing
    /// `None` or an empty string returns to automatic bootstrap discovery.
    pub async fn set_base_url(&self, base_url: Option<&str>) -> Result<String, String> {
        let normalized = match base_url.map(str::trim).filter(|value| !value.is_empty()) {
            Some(raw) => validate_base_url(raw)?,
            None => String::new(),
        };
        *self.base_override.lock().await = if normalized.is_empty() {
            None
        } else {
            Some(normalized.clone())
        };
        *self.base_cache.lock().await = None;
        *self.token_cache.lock().await = None;
        if let Ok(mut cache) = self.post_cache.lock() {
            cache.clear();
        }
        if let Ok(mut cache) = self.episodes_cache.lock() {
            cache.clear();
        }
        Ok(normalized)
    }

    async fn api_root(&self) -> String {
        if let Some(fixed) = self.base_override.lock().await.clone() {
            return fixed;
        }
        {
            let guard = self.base_cache.lock().await;
            if let Some((root, at)) = guard.as_ref()
                && at.elapsed() < BASE_TTL
            {
                return root.clone();
            }
        }
        let root = self.fetch_api_root().await.unwrap_or_else(|err| {
            log::warn!("NetMirror bootstrap failed: {err}");
            DEFAULT_API_ROOT.to_string()
        });
        let mut guard = self.base_cache.lock().await;
        *guard = Some((root.clone(), Instant::now()));
        root
    }

    async fn fetch_api_root(&self) -> Result<String, NetMirrorError> {
        let request = api_headers(self.client.get(BOOTSTRAP_URL), None, None);
        let response = request.send().await?;
        if !response.status().is_success() {
            return Err(NetMirrorError::HttpStatus(response.status().as_u16()));
        }
        let bytes = crate::net::read_capped(response, 64 * 1024)
            .await
            .map_err(NetMirrorError::Parsing)?;
        let payload: NetMirrorBootstrapResponse = serde_json::from_slice(&bytes)
            .map_err(|e| NetMirrorError::Parsing(format!("invalid bootstrap response: {e}")))?;
        let hash = payload
            .token_hash
            .as_deref()
            .map(str::trim)
            .filter(|value| !value.is_empty())
            .ok_or_else(|| NetMirrorError::Parsing("bootstrap token is missing".to_string()))?;
        let decoded = base64::engine::general_purpose::STANDARD
            .decode(hash)
            .or_else(|_| base64::engine::general_purpose::STANDARD_NO_PAD.decode(hash))
            .map_err(|e| NetMirrorError::Parsing(format!("invalid bootstrap token: {e}")))?;
        let root = String::from_utf8(decoded)
            .map_err(|e| NetMirrorError::Parsing(format!("invalid bootstrap encoding: {e}")))?
            .trim()
            .trim_end_matches('/')
            .to_string();
        let parsed = url::Url::parse(&root)
            .map_err(|e| NetMirrorError::Parsing(format!("invalid API base URL: {e}")))?;
        if parsed.scheme() != "https" || parsed.host_str().is_none() {
            return Err(NetMirrorError::Parsing(
                "bootstrap returned an unsafe API host".to_string(),
            ));
        }
        Ok(root)
    }

    async fn fetch_json<T: serde::de::DeserializeOwned>(
        &self,
        request: RequestBuilder,
    ) -> Result<T, NetMirrorError> {
        let response = request.send().await?;
        if !response.status().is_success() {
            return Err(NetMirrorError::HttpStatus(response.status().as_u16()));
        }
        let bytes = crate::net::read_capped(response, MAX_JSON_BYTES)
            .await
            .map_err(NetMirrorError::Parsing)?;
        serde_json::from_slice(&bytes)
            .map_err(|e| NetMirrorError::Parsing(format!("invalid JSON: {e}")))
    }

    async fn usertoken(&self, force_refresh: bool) -> Result<String, NetMirrorError> {
        let mut guard = self.token_cache.lock().await;
        if !force_refresh
            && let Some((token, at)) = guard.as_ref()
            && at.elapsed() < TOKEN_TTL
        {
            return Ok(token.clone());
        }
        let root = self.api_root().await;
        let url = endpoint(&root, "otp.php");
        let request = api_headers(self.client.get(&url), None, None).header("otp", OTP_CODE);
        let response: NetMirrorOtpResponse = self.fetch_json(request).await?;
        if response.status.as_deref() != Some("ok") {
            let message = response
                .error_msg
                .as_deref()
                .or(response.error.as_deref())
                .map(str::trim)
                .filter(|value| !value.is_empty())
                .unwrap_or("could not fetch a playback token");
            return Err(NetMirrorError::Unavailable(message.to_string()));
        }
        let token = response
            .usertoken
            .map(|value| value.trim().to_string())
            .filter(|value| !value.is_empty())
            .ok_or_else(|| NetMirrorError::Unavailable("empty playback token".to_string()))?;
        *guard = Some((token.clone(), Instant::now()));
        Ok(token)
    }

    async fn player_stream(
        &self,
        ott: &str,
        episode_id: &str,
    ) -> Result<NetMirrorPlayerResponse, NetMirrorError> {
        let root = self.api_root().await;
        let url = format!(
            "{}?id={}",
            endpoint(&root, "player.php"),
            encode_query(episode_id)
        );
        let mut force_refresh = false;
        for attempt in 0..2 {
            let token = self.usertoken(force_refresh).await?;
            let request = api_headers(self.client.get(&url), Some(ott), Some(&token));
            let response: NetMirrorPlayerResponse = self.fetch_json(request).await?;
            let status = response.status.as_deref().unwrap_or("");
            let tokenized = response
                .video_link
                .as_deref()
                .is_some_and(|link| link.contains("?in=") && link.contains("::"));
            if status == "ok" && tokenized {
                return Ok(response);
            }
            if attempt == 0 && (status == "otp" || (status == "ok" && !tokenized)) {
                force_refresh = true;
                continue;
            }
            if status == "otp" {
                return Err(NetMirrorError::Unavailable(
                    "playback token was rejected".to_string(),
                ));
            }
            if status == "ok" && !tokenized {
                return Err(NetMirrorError::Unavailable(
                    "playback link was not authorized".to_string(),
                ));
            }
            let message = response
                .error
                .as_deref()
                .or(response.error_msg.as_deref())
                .map(str::trim)
                .filter(|value| !value.is_empty())
                .unwrap_or("playback request failed");
            return Err(NetMirrorError::Unavailable(message.to_string()));
        }
        Err(NetMirrorError::Unavailable(
            "playback request failed".to_string(),
        ))
    }

    pub async fn search(
        &self,
        query: &str,
        page: usize,
    ) -> Result<Vec<CatalogItem>, NetMirrorError> {
        let trimmed = query.trim();
        if trimmed.is_empty() || page > 1 {
            return Ok(Vec::new());
        }
        let root = self.api_root().await;
        let url = format!(
            "{}?s={}",
            endpoint(&root, "search.php"),
            encode_query(trimmed)
        );
        let mut tasks = Vec::with_capacity(CATALOGS.len());
        for (ott, _) in CATALOGS {
            let client = self.clone();
            let url = url.clone();
            tasks.push(async move { client.search_catalog(&url, ott).await });
        }
        let results = futures::future::join_all(tasks).await;
        let mut items = Vec::new();
        let mut first_error = None;
        for result in results {
            match result {
                Ok(mut catalog_items) => items.append(&mut catalog_items),
                Err(error) => {
                    log::warn!("NetMirror catalog search failed: {error}");
                    if first_error.is_none() {
                        first_error = Some(error);
                    }
                }
            }
        }
        if items.is_empty()
            && let Some(error) = first_error
        {
            return Err(error);
        }
        Ok(items)
    }

    async fn search_catalog(
        &self,
        url: &str,
        ott: &str,
    ) -> Result<Vec<CatalogItem>, NetMirrorError> {
        let request = api_headers(self.client.get(url), Some(ott), None);
        let response: NetMirrorSearchResponse = self.fetch_json(request).await?;
        if let Some(error) = response
            .error
            .as_deref()
            .map(str::trim)
            .filter(|value| !value.is_empty())
        {
            if error.to_ascii_lowercase().contains("no result") {
                return Ok(Vec::new());
            }
            return Err(NetMirrorError::Unavailable(error.to_string()));
        }
        let template = response.imgcdn.as_deref().unwrap_or("");
        let mut items = Vec::with_capacity(response.search_result.len());
        for item in response.search_result {
            let id = item.id.trim();
            let title = item.t.trim();
            if id.is_empty() || title.is_empty() {
                continue;
            }
            items.push(CatalogItem {
                id: ProviderMediaId {
                    provider: ProviderKind::NetMirror,
                    value: media_id(ott, id),
                },
                title: title.to_string(),
                media_type: MediaType::Movie,
                year: None,
                poster_url: poster_for_template(template, id, ott),
                season_count: None,
                source_label: None,
            });
        }
        Ok(items)
    }

    pub async fn details(&self, id: &str) -> Result<MediaDetails, NetMirrorError> {
        let (ott, media_id_value) = parse_media_id(id).ok_or(NetMirrorError::NotFound)?;
        let post = self.fetch_post(ott, media_id_value).await?;
        if post.status.as_deref() == Some("error") {
            let message = post
                .error
                .as_deref()
                .map(str::trim)
                .filter(|value| !value.is_empty())
                .unwrap_or("details request failed");
            return Err(NetMirrorError::Unavailable(message.to_string()));
        }
        let title = post
            .title
            .as_deref()
            .map(str::trim)
            .filter(|value| !value.is_empty())
            .ok_or(NetMirrorError::NotFound)?;
        let canonical_id = post
            .main_id
            .as_deref()
            .map(str::trim)
            .filter(|value| !value.is_empty())
            .unwrap_or(media_id_value);
        let is_series = post.media_type.as_deref() == Some("t")
            || post.season.as_ref().is_some_and(|refs| !refs.is_empty());
        let media_type = if is_series {
            MediaType::Series
        } else {
            MediaType::Movie
        };
        let entries = post.moredetails.clone().unwrap_or_default();
        let mut genres = Vec::new();
        for key in ["Genre", "Genres", "IMDB Genres"] {
            if let Some(value) = detail_value(&entries, key) {
                for part in value.split(',') {
                    let genre = part.trim();
                    if !genre.is_empty()
                        && !genres
                            .iter()
                            .any(|existing: &String| existing.eq_ignore_ascii_case(genre))
                    {
                        genres.push(genre.to_string());
                    }
                }
            }
        }
        let poster_url = post
            .morelike_poster
            .as_deref()
            .and_then(|template| poster_for_template(template, canonical_id, ott))
            .or_else(|| default_poster_url(ott, canonical_id));
        let audios = post.lang.as_ref().and_then(|languages| {
            let labels: Vec<String> = languages
                .iter()
                .map(|language| language.l.trim().to_string())
                .filter(|label| !label.is_empty())
                .collect();
            if labels.is_empty() {
                None
            } else {
                Some(labels.join(", "))
            }
        });
        let seasons = if is_series {
            self.build_seasons(ott, &post).await?
        } else {
            Vec::new()
        };
        Ok(MediaDetails {
            id: ProviderMediaId {
                provider: ProviderKind::NetMirror,
                value: media_id(ott, canonical_id),
            },
            title: title.to_string(),
            media_type,
            year: post
                .year
                .as_deref()
                .map(str::trim)
                .filter(|value| !value.is_empty())
                .map(str::to_string),
            description: post
                .desc
                .as_deref()
                .map(str::trim)
                .filter(|value| !value.is_empty())
                .map(str::to_string),
            tagline: None,
            imdb_rating: detail_value(&entries, "IMDB Rating"),
            director: detail_value(&entries, "Director"),
            stars: detail_value(&entries, "Cast"),
            prints: post
                .hdsd
                .as_deref()
                .map(str::trim)
                .filter(|value| !value.is_empty())
                .map(str::to_string),
            audios,
            poster_url,
            duration: post
                .runtime
                .as_deref()
                .map(str::trim)
                .filter(|value| !value.is_empty())
                .map(str::to_string),
            genres,
            seasons,
            dubs: Vec::new(),
        })
    }

    async fn build_seasons(
        &self,
        ott: &str,
        post: &NetMirrorPostResponse,
    ) -> Result<Vec<Season>, NetMirrorError> {
        let mut season_refs = post.season.clone().unwrap_or_default();
        if season_refs.is_empty() {
            let fallback = episodes_from_post(post);
            if fallback.is_empty() {
                return Ok(Vec::new());
            }
            return Ok(vec![Season {
                number: 1,
                episodes: map_episodes(1, fallback),
            }]);
        }
        season_refs.sort_by_key(|season| parse_season_number(&season.s, usize::MAX));
        let mut tasks = Vec::with_capacity(season_refs.len());
        for (index, season_ref) in season_refs.into_iter().enumerate() {
            let client = self.clone();
            let ott = ott.to_string();
            tasks.push(async move {
                let parsed = parse_season_number(&season_ref.s, 0);
                let season_number = if parsed > 0 { parsed } else { index + 1 };
                let result = client
                    .fetch_season_episodes(&ott, season_ref.id.trim())
                    .await;
                (season_number, season_ref, result)
            });
        }
        let results = futures::future::join_all(tasks).await;
        let mut seasons = Vec::with_capacity(results.len());
        let mut first_error = None;
        let mut any_success = false;
        for (season_number, season_ref, result) in results {
            let mut raw_episodes = match result {
                Ok(list) => {
                    any_success = true;
                    list
                }
                Err(error) => {
                    log::warn!("NetMirror season {} fetch failed: {error}", season_ref.id);
                    if first_error.is_none() {
                        first_error = Some(error);
                    }
                    Vec::new()
                }
            };
            if raw_episodes.is_empty() && season_ref.selected {
                raw_episodes = episodes_from_post(post);
            }
            seasons.push(Season {
                number: season_number,
                episodes: map_episodes(season_number, raw_episodes),
            });
        }
        seasons.sort_by_key(|season| season.number);
        if !any_success
            && seasons.iter().all(|season| season.episodes.is_empty())
            && let Some(error) = first_error
        {
            return Err(error);
        }
        Ok(seasons)
    }

    async fn fetch_post(
        &self,
        ott: &str,
        id: &str,
    ) -> Result<NetMirrorPostResponse, NetMirrorError> {
        let key = (ott.to_string(), id.to_string());
        if let Ok(lock) = self.post_cache.lock()
            && let Some((at, data)) = lock.get(&key)
            && at.elapsed() < META_TTL
        {
            return Ok(data.clone());
        }
        let root = self.api_root().await;
        let url = format!("{}?id={}", endpoint(&root, "post.php"), encode_query(id));
        let request = api_headers(self.client.get(&url), Some(ott), None);
        let data: NetMirrorPostResponse = self.fetch_json(request).await?;
        if let Ok(mut lock) = self.post_cache.lock() {
            if lock.len() >= 64 {
                lock.clear();
            }
            lock.insert(key, (Instant::now(), data.clone()));
        }
        Ok(data)
    }

    async fn fetch_season_episodes(
        &self,
        ott: &str,
        season_id: &str,
    ) -> Result<Vec<NetMirrorEpisode>, NetMirrorError> {
        let key = (ott.to_string(), season_id.to_string());
        if let Ok(lock) = self.episodes_cache.lock()
            && let Some((at, data)) = lock.get(&key)
            && at.elapsed() < META_TTL
        {
            return Ok(data.clone());
        }
        let root = self.api_root().await;
        let mut all = Vec::new();
        let mut seen = HashSet::new();
        let mut page = 1usize;
        for _ in 0..MAX_EPISODE_PAGES {
            let url = format!(
                "{}?id={}&page={}",
                endpoint(&root, "episodes.php"),
                encode_query(season_id),
                page
            );
            let request = api_headers(self.client.get(&url), Some(ott), None);
            let response: NetMirrorEpisodesResponse = self.fetch_json(request).await?;
            let before = all.len();
            for episode in response.episodes.unwrap_or_default().into_iter().flatten() {
                let episode_id = episode.id.trim();
                if !episode_id.is_empty() && seen.insert(episode_id.to_string()) {
                    all.push(episode);
                }
            }
            let show_more = response.next_page_show.unwrap_or(0) != 0;
            let next_page = response.next_page.unwrap_or(0);
            if !show_more || next_page <= page || all.len() == before {
                break;
            }
            page = next_page;
        }
        if let Ok(mut lock) = self.episodes_cache.lock() {
            if lock.len() >= 64 {
                lock.clear();
            }
            lock.insert(key, (Instant::now(), all.clone()));
        }
        Ok(all)
    }

    pub async fn episode_streams(
        &self,
        id: &str,
        season: usize,
        episode: usize,
    ) -> Result<Vec<Release>, NetMirrorError> {
        let (ott, media_id_value) = parse_media_id(id).ok_or(NetMirrorError::NotFound)?;
        let post = self.fetch_post(ott, media_id_value).await?;
        let title = post
            .title
            .as_deref()
            .map(str::trim)
            .filter(|value| !value.is_empty())
            .map(str::to_string)
            .unwrap_or_else(|| media_id_value.to_string());
        let is_series = post.media_type.as_deref() == Some("t")
            || post.season.as_ref().is_some_and(|refs| !refs.is_empty());
        let (episode_id, resolved_season, resolved_episode, filename) = if is_series {
            let season_refs = post.season.clone().unwrap_or_default();
            let target_season = if season == 0 { 1 } else { season };
            if season_refs.is_empty() && target_season > 1 {
                return Ok(Vec::new());
            }
            let season_ref = if season_refs.is_empty() {
                None
            } else {
                season_refs
                    .iter()
                    .find(|item| parse_season_number(&item.s, usize::MAX) == target_season)
            };
            if !season_refs.is_empty() && season_ref.is_none() {
                return Ok(Vec::new());
            }
            let raw_episodes = if let Some(season_ref) = season_ref {
                match self.fetch_season_episodes(ott, season_ref.id.trim()).await {
                    Ok(list) if !list.is_empty() || !season_ref.selected => list,
                    Ok(_) => episodes_from_post(&post),
                    Err(error) if season_ref.selected => {
                        let fallback = episodes_from_post(&post);
                        if fallback.is_empty() {
                            return Err(error);
                        }
                        log::warn!(
                            "NetMirror selected season fetch failed, using post episodes: {error}"
                        );
                        fallback
                    }
                    Err(error) => return Err(error),
                }
            } else {
                episodes_from_post(&post)
            };
            let target_episode = if episode == 0 { 1 } else { episode };
            let found = raw_episodes.iter().enumerate().find_map(|(index, item)| {
                let number = item
                    .ep
                    .as_deref()
                    .and_then(parse_episode_number)
                    .unwrap_or(index + 1);
                if number == target_episode && !item.id.trim().is_empty() {
                    Some((item, number))
                } else {
                    None
                }
            });
            let Some((episode_item, number)) = found else {
                return Ok(Vec::new());
            };
            let resolved_season = if season == 0 { target_season } else { season };
            (
                episode_item.id.trim().to_string(),
                Some(resolved_season),
                Some(number),
                format!("{title} S{resolved_season:02}E{number:02}.mp4"),
            )
        } else {
            let movie_id = post
                .main_id
                .as_deref()
                .map(str::trim)
                .filter(|value| !value.is_empty())
                .unwrap_or(media_id_value)
                .to_string();
            (movie_id, None, None, format!("{title}.mp4"))
        };
        let root = self.api_root().await;
        let language = post
            .d_lang
            .as_deref()
            .and_then(|code| {
                post.lang.as_ref().and_then(|languages| {
                    languages
                        .iter()
                        .find(|language| language.s.eq_ignore_ascii_case(code))
                        .map(|language| language.l.trim().to_string())
                })
            })
            .filter(|value| !value.is_empty())
            .or_else(|| {
                post.d_lang
                    .as_deref()
                    .map(str::trim)
                    .filter(|value| !value.is_empty())
                    .map(str::to_string)
            });
        Ok(vec![Release {
            provider: ProviderKind::NetMirror,
            filename,
            quality: None,
            codec: None,
            language,
            size_bytes: None,
            season: resolved_season,
            episode: resolved_episode,
            mirrors: vec![SourceMirror {
                label: format!("NetMirror · {}", catalog_label(ott)),
                resolver_url: format!(
                    "{}?id={}",
                    endpoint(&root, "player.php"),
                    encode_query(&episode_id)
                ),
                headers: Vec::new(),
                direct_file: false,
            }],
            resource_id: Some(media_id(ott, &episode_id)),
        }])
    }

    pub async fn resolve_release(
        &self,
        release: &Release,
    ) -> Result<PlaybackSource, NetMirrorError> {
        let stream_key = release
            .resource_id
            .as_deref()
            .ok_or_else(|| NetMirrorError::Parsing("missing NetMirror stream id".to_string()))?;
        let (ott, episode_id) = parse_media_id(stream_key).ok_or(NetMirrorError::NotFound)?;
        let player = self.player_stream(ott, episode_id).await?;
        let video_link = player
            .video_link
            .as_deref()
            .map(str::trim)
            .filter(|value| !value.is_empty())
            .ok_or_else(|| NetMirrorError::Unavailable("missing stream link".to_string()))?;
        if !crate::proxy::is_safe_proxy_url(video_link) {
            return Err(NetMirrorError::Parsing(
                "NetMirror returned an unsafe stream host".to_string(),
            ));
        }
        let referer = player
            .referer
            .as_deref()
            .map(str::trim)
            .filter(|value| !value.is_empty())
            .unwrap_or(DEFAULT_REFERER)
            .to_string();
        let source_label = release
            .mirrors
            .first()
            .map(|mirror| mirror.label.clone())
            .filter(|label| !label.is_empty())
            .unwrap_or_else(|| format!("NetMirror · {}", catalog_label(ott)));
        Ok(PlaybackSource {
            provider: ProviderKind::NetMirror,
            url: video_link.to_string(),
            headers: vec![
                ("User-Agent".to_string(), API_USER_AGENT.to_string()),
                ("Referer".to_string(), referer),
            ],
            subtitle: None,
            source_label,
            max_height: None,
        })
    }
}

fn api_headers(
    mut request: RequestBuilder,
    ott: Option<&str>,
    usertoken: Option<&str>,
) -> RequestBuilder {
    request = request
        .header("User-Agent", API_USER_AGENT)
        .header("X-Requested-With", API_REQUESTED_WITH)
        .header("Accept", "application/json, text/plain, */*")
        .header("Cache-Control", "no-cache, no-store, must-revalidate")
        .header("Pragma", "no-cache")
        .header("Expires", "0");
    if let Some(ott) = ott {
        request = request.header("Ott", ott);
    }
    if let Some(token) = usertoken {
        request = request.header("Usertoken", token);
    }
    request
}

pub(crate) fn validate_base_url(raw: &str) -> Result<String, String> {
    let mut candidate = raw.trim().trim_end_matches('/').to_string();
    if candidate.is_empty() {
        return Err("Enter a NetMirror server URL.".to_string());
    }
    if candidate.to_ascii_lowercase().ends_with("/newtv") {
        let cut = candidate.len() - "/newtv".len();
        candidate.truncate(cut);
        while candidate.ends_with('/') {
            candidate.pop();
        }
    }
    let parsed = url::Url::parse(&candidate)
        .map_err(|_| "Enter a full URL that starts with https://.".to_string())?;
    if parsed.scheme() != "https" {
        return Err("The NetMirror URL must start with https://.".to_string());
    }
    let host = parsed
        .host_str()
        .ok_or_else(|| "The URL needs a host name.".to_string())?;
    if !parsed.username().is_empty() || parsed.password().is_some() {
        return Err("The URL must not include a username or password.".to_string());
    }
    if parsed.query().is_some() || parsed.fragment().is_some() {
        return Err("Remove the query string or fragment from the URL.".to_string());
    }
    if !parsed.path().trim_matches('/').is_empty() {
        return Err("Enter only the base address, such as https://tv.imgcdn.kim.".to_string());
    }
    let port = parsed
        .port()
        .map(|value| format!(":{value}"))
        .unwrap_or_default();
    Ok(format!("https://{host}{port}"))
}

fn endpoint(root: &str, path: &str) -> String {
    format!(
        "{}/newtv/{}",
        root.trim_end_matches('/'),
        path.trim_start_matches('/')
    )
}

fn encode_query(value: &str) -> String {
    percent_encoding::utf8_percent_encode(value, percent_encoding::NON_ALPHANUMERIC).to_string()
}

fn catalog_label(ott: &str) -> &'static str {
    match ott {
        "nf" => "Netflix",
        "pv" => "Prime Video",
        "hs" => "Hotstar",
        _ => "NetMirror",
    }
}

pub(super) fn media_id(ott: &str, value: &str) -> String {
    format!("{ott}:{}", value.trim())
}

pub(super) fn parse_media_id(raw: &str) -> Option<(&str, &str)> {
    let (ott, value) = raw.trim().split_once(':')?;
    let ott = ott.trim();
    let value = value.trim();
    if value.is_empty() || !CATALOGS.iter().any(|(code, _)| *code == ott) {
        return None;
    }
    Some((ott, value))
}

pub(super) fn poster_for_template(template: &str, id: &str, ott: &str) -> Option<String> {
    let trimmed = template.trim();
    if trimmed.is_empty() {
        return None;
    }
    let shaped = if matches!(ott, "nf" | "pv") {
        trimmed.replacen("/341/", "/v/", 1)
    } else {
        trimmed.to_string()
    };
    if !shaped.contains("------------------") {
        return None;
    }
    let replaced = shaped.replace("------------------", id);
    if replaced.starts_with("https://") || replaced.starts_with("http://") {
        Some(replaced)
    } else if replaced.starts_with("//") {
        Some(format!("https:{replaced}"))
    } else {
        None
    }
}

fn default_poster_url(ott: &str, id: &str) -> Option<String> {
    let template = match ott {
        "nf" => "https://imgcdn.kim/poster/341/------------------.jpg",
        "pv" => "https://imgcdn.kim/pv/341/------------------.jpg",
        "hs" => "https://imgcdn.kim/hs/v/166/------------------.jpg",
        _ => return None,
    };
    poster_for_template(template, id, ott)
}

pub(super) fn parse_season_number(label: &str, fallback: usize) -> usize {
    let lower = label.to_ascii_lowercase();
    if let Some(position) = lower.find("season") {
        let digits: String = lower[position + "season".len()..]
            .trim_start()
            .chars()
            .take_while(|character| character.is_ascii_digit())
            .collect();
        if let Ok(number) = digits.parse::<usize>()
            && number > 0
        {
            return number;
        }
    }
    let digits: String = lower
        .chars()
        .skip_while(|character| !character.is_ascii_digit())
        .take_while(|character| character.is_ascii_digit())
        .collect();
    digits
        .parse::<usize>()
        .ok()
        .filter(|number| *number > 0)
        .unwrap_or(fallback)
}

pub(super) fn parse_episode_number(raw: &str) -> Option<usize> {
    let trimmed = raw.trim();
    if let Ok(number) = trimmed.parse::<usize>()
        && number > 0
    {
        return Some(number);
    }
    let digits: String = trimmed
        .chars()
        .filter(|character| character.is_ascii_digit())
        .collect();
    digits.parse::<usize>().ok().filter(|number| *number > 0)
}

fn episodes_from_post(post: &NetMirrorPostResponse) -> Vec<NetMirrorEpisode> {
    post.episodes
        .clone()
        .unwrap_or_default()
        .into_iter()
        .flatten()
        .filter(|episode| !episode.id.trim().is_empty())
        .collect()
}

fn map_episodes(season: usize, episodes: Vec<NetMirrorEpisode>) -> Vec<Episode> {
    let mut mapped = Vec::new();
    let mut seen = HashSet::new();
    for (index, item) in episodes.iter().enumerate() {
        let number = item
            .ep
            .as_deref()
            .and_then(parse_episode_number)
            .unwrap_or(index + 1);
        if !seen.insert(number) {
            continue;
        }
        let title = item.t.trim();
        let overview = item
            .ep_desc
            .as_deref()
            .map(str::trim)
            .filter(|value| !value.is_empty());
        mapped.push(Episode {
            season,
            number,
            title: if title.is_empty() {
                None
            } else {
                Some(title.to_string())
            },
            overview: overview.map(str::to_string),
        });
    }
    mapped.sort_by_key(|episode| episode.number);
    mapped
}

fn detail_value(entries: &[NetMirrorDetailEntry], key: &str) -> Option<String> {
    entries
        .iter()
        .find(|entry| entry.k.eq_ignore_ascii_case(key))
        .and_then(|entry| match &entry.v {
            serde_json::Value::String(value) => {
                Some(value.trim().to_string()).filter(|value| !value.is_empty())
            }
            serde_json::Value::Number(value) => Some(value.to_string()),
            _ => None,
        })
}
