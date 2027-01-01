use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, Deserialize, Serialize, Default)]
pub struct NetMirrorBootstrapResponse {
    #[serde(default, rename = "token_hash")]
    pub token_hash: Option<String>,
}

#[derive(Debug, Clone, Deserialize, Serialize, Default)]
pub struct NetMirrorSearchResponse {
    #[serde(default)]
    pub ott: Option<String>,
    #[serde(default)]
    pub imgcdn: Option<String>,
    #[serde(default)]
    pub detailsimgcdn: Option<String>,
    #[serde(default, rename = "img_referer")]
    pub img_referer: Option<String>,
    #[serde(default)]
    pub status: Option<String>,
    #[serde(default)]
    pub error: Option<String>,
    #[serde(
        default,
        rename = "searchResult",
        deserialize_with = "deserialize_search_results"
    )]
    pub search_result: Vec<NetMirrorSearchItem>,
}

fn deserialize_search_results<'de, D>(deserializer: D) -> Result<Vec<NetMirrorSearchItem>, D::Error>
where
    D: serde::Deserializer<'de>,
{
    let value = Option::<serde_json::Value>::deserialize(deserializer)?;
    match value {
        Some(serde_json::Value::Array(items)) => items
            .into_iter()
            .map(serde_json::from_value)
            .collect::<Result<Vec<_>, _>>()
            .map_err(serde::de::Error::custom),
        _ => Ok(Vec::new()),
    }
}

#[derive(Debug, Clone, Deserialize, Serialize)]
pub struct NetMirrorSearchItem {
    #[serde(default)]
    pub id: String,
    #[serde(default)]
    pub t: String,
}

#[derive(Debug, Clone, Deserialize, Serialize, Default)]
pub struct NetMirrorPostResponse {
    #[serde(default)]
    pub status: Option<String>,
    #[serde(default)]
    pub ott: Option<String>,
    #[serde(default, rename = "d_lang")]
    pub d_lang: Option<String>,
    #[serde(default)]
    pub title: Option<String>,
    #[serde(default, rename = "main_id")]
    pub main_id: Option<String>,
    #[serde(default)]
    pub year: Option<String>,
    #[serde(default)]
    pub ua: Option<String>,
    #[serde(default)]
    pub runtime: Option<String>,
    #[serde(default)]
    pub hdsd: Option<String>,
    #[serde(default, rename = "type")]
    pub media_type: Option<String>,
    #[serde(default)]
    pub desc: Option<String>,
    #[serde(default)]
    pub moredetails: Option<Vec<NetMirrorDetailEntry>>,
    #[serde(default)]
    pub season: Option<Vec<NetMirrorSeasonRef>>,
    #[serde(default)]
    pub episodes: Option<Vec<Option<NetMirrorEpisode>>>,
    #[serde(default, rename = "nextPageShow")]
    pub next_page_show: Option<i64>,
    #[serde(default, rename = "nextPage")]
    pub next_page: Option<usize>,
    #[serde(default, rename = "nextPageSeason")]
    pub next_page_season: Option<String>,
    #[serde(default)]
    pub lang: Option<Vec<NetMirrorLanguage>>,
    #[serde(default)]
    pub main_poster: Option<String>,
    #[serde(default)]
    pub ep_poster: Option<String>,
    #[serde(default)]
    pub morelike_poster: Option<String>,
    #[serde(default, rename = "img_referer")]
    pub img_referer: Option<String>,
    #[serde(default)]
    pub error: Option<String>,
}

#[derive(Debug, Clone, Deserialize, Serialize, Default)]
pub struct NetMirrorDetailEntry {
    #[serde(default)]
    pub k: String,
    #[serde(default)]
    pub v: serde_json::Value,
}

#[derive(Debug, Clone, Deserialize, Serialize, Default)]
pub struct NetMirrorSeasonRef {
    #[serde(default)]
    pub s: String,
    #[serde(default)]
    pub id: String,
    #[serde(default)]
    pub selected: bool,
}

#[derive(Debug, Clone, Deserialize, Serialize, Default)]
pub struct NetMirrorEpisode {
    #[serde(default)]
    pub id: String,
    #[serde(default)]
    pub t: String,
    #[serde(default)]
    pub s: Option<String>,
    #[serde(default, deserialize_with = "deserialize_opt_string")]
    pub ep: Option<String>,
    #[serde(default)]
    pub ep_desc: Option<String>,
    #[serde(default)]
    pub info: Option<Vec<String>>,
    #[serde(default)]
    pub complate: Option<String>,
}

#[derive(Debug, Clone, Deserialize, Serialize, Default)]
pub struct NetMirrorLanguage {
    #[serde(default)]
    pub l: String,
    #[serde(default)]
    pub s: String,
}

#[derive(Debug, Clone, Deserialize, Serialize, Default)]
pub struct NetMirrorEpisodesResponse {
    #[serde(default)]
    pub ott: Option<String>,
    #[serde(default)]
    pub episodes: Option<Vec<Option<NetMirrorEpisode>>>,
    #[serde(default, rename = "nextPageShow")]
    pub next_page_show: Option<i64>,
    #[serde(default, rename = "nextPage")]
    pub next_page: Option<usize>,
    #[serde(default, rename = "nextPageSeason")]
    pub next_page_season: Option<String>,
}

#[derive(Debug, Clone, Deserialize, Serialize, Default)]
pub struct NetMirrorPlayerResponse {
    #[serde(default)]
    pub status: Option<String>,
    #[serde(default)]
    pub ott: Option<String>,
    #[serde(default, rename = "video_link")]
    pub video_link: Option<String>,
    #[serde(default)]
    pub referer: Option<String>,
    #[serde(default)]
    pub title: Option<String>,
    #[serde(default)]
    pub ep: Option<String>,
    #[serde(default, rename = "ep_title")]
    pub ep_title: Option<String>,
    #[serde(default)]
    pub error: Option<String>,
    #[serde(default)]
    pub error_msg: Option<String>,
}

#[derive(Debug, Clone, Deserialize, Serialize, Default)]
pub struct NetMirrorOtpResponse {
    #[serde(default)]
    pub status: Option<String>,
    #[serde(default)]
    pub usertoken: Option<String>,
    #[serde(default)]
    pub otp: Option<String>,
    #[serde(default)]
    pub error_msg: Option<String>,
    #[serde(default)]
    pub error: Option<String>,
}

fn deserialize_opt_string<'de, D>(deserializer: D) -> Result<Option<String>, D::Error>
where
    D: serde::Deserializer<'de>,
{
    let value = Option::<serde_json::Value>::deserialize(deserializer)?;
    Ok(match value {
        Some(serde_json::Value::String(text)) => Some(text),
        Some(serde_json::Value::Number(number)) => Some(number.to_string()),
        Some(serde_json::Value::Bool(flag)) => Some(flag.to_string()),
        _ => None,
    })
}
