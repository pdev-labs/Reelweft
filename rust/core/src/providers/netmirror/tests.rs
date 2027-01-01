use super::client::{
    media_id, parse_episode_number, parse_media_id, parse_season_number, poster_for_template,
    validate_base_url,
};
use super::models::*;

#[test]
fn search_deserializes_results_and_empty_response() {
    let raw = r#"{
        "ott": "nf",
        "imgcdn": "https://imgcdn.kim/poster/341/------------------.jpg",
        "status": "y",
        "searchResult": [
            { "id": "80237957", "t": "Avatar The Last Airbender" },
            { "id": "70142405", "t": "Avatar: The Last Airbender" }
        ],
        "error": ""
    }"#;
    let response: NetMirrorSearchResponse = serde_json::from_str(raw).unwrap();
    assert_eq!(response.search_result.len(), 2);
    assert_eq!(response.search_result[0].id, "80237957");

    let empty = r#"{"status":"y","error":"No Result Found!","searchResult":"No Result Found!"}"#;
    let response: NetMirrorSearchResponse = serde_json::from_str(empty).unwrap();
    assert!(response.search_result.is_empty());
    assert_eq!(response.error.as_deref(), Some("No Result Found!"));
}

#[test]
fn post_deserializes_series_metadata_and_pagination() {
    let raw = r#"{
        "status": "ok",
        "ott": "nf",
        "d_lang": "eng",
        "title": "Dark",
        "main_id": "80100172",
        "year": "2017",
        "runtime": "3 Seasons",
        "hdsd": "HD",
        "type": "t",
        "desc": "A missing child sets four families on a frantic hunt for answers.",
        "moredetails": [
            { "k": "Creator", "v": "Baran bo Odar, Jantje Friese" },
            { "k": "IMDB Rating", "v": "8.7" },
            { "k": "Genre", "v": "Sci-Fi, Mystery" }
        ],
        "season": [
            { "s": "Season 3 (8 EP)", "id": "81015509", "selected": true }
        ],
        "episodes": [
            { "id": "81183523", "t": "Deja-vu", "ep": "1", "ep_desc": "Jonas emerges.", "info": ["E1", "S3", "62m"] },
            null
        ],
        "nextPageShow": 1,
        "nextPage": 2,
        "nextPageSeason": "81015509",
        "lang": [{ "l": "English", "s": "eng" }],
        "error": null
    }"#;
    let post: NetMirrorPostResponse = serde_json::from_str(raw).unwrap();
    assert_eq!(post.title.as_deref(), Some("Dark"));
    assert_eq!(post.media_type.as_deref(), Some("t"));
    assert_eq!(post.season.as_ref().unwrap().len(), 1);
    assert_eq!(post.episodes.as_ref().unwrap().iter().flatten().count(), 1);
    assert_eq!(post.next_page_show, Some(1));
    assert_eq!(post.next_page, Some(2));
    let entries = post.moredetails.unwrap();
    assert_eq!(entries.len(), 3);
}

#[test]
fn episodes_and_player_responses_deserialize() {
    let episodes_raw = r#"{
        "ott": "nf",
        "episodes": [
            { "id": "81711748", "t": "Episode 1089", "s": "S38", "ep": 1089 },
            { "id": "81711749", "t": "Episode 1090", "s": "S38", "ep": "1090" }
        ],
        "nextPageShow": 1,
        "nextPage": 3,
        "nextPageSeason": "81750571"
    }"#;
    let episodes: NetMirrorEpisodesResponse = serde_json::from_str(episodes_raw).unwrap();
    let items: Vec<_> = episodes.episodes.unwrap().into_iter().flatten().collect();
    assert_eq!(items.len(), 2);
    assert_eq!(items[0].ep.as_deref(), Some("1089"));
    assert_eq!(items[1].ep.as_deref(), Some("1090"));
    assert_eq!(episodes.next_page, Some(3));

    let player_raw = r#"{
        "status": "ok",
        "ott": "nf",
        "video_link": "https://tv.imgcdn.kim/newtv/hls/nf/81183523.m3u8?in=abc::def::123::ni::t",
        "referer": "https://net90.cc",
        "title": "Dark",
        "ep": "E1 • S3",
        "ep_title": "Deja-vu"
    }"#;
    let player: NetMirrorPlayerResponse = serde_json::from_str(player_raw).unwrap();
    assert_eq!(player.status.as_deref(), Some("ok"));
    assert!(player.video_link.as_deref().unwrap().contains("?in="));
    assert_eq!(player.referer.as_deref(), Some("https://net90.cc"));

    let otp_raw = r#"{
        "status": "ok",
        "usertoken": "abc123::def456::1798818158::ni"
    }"#;
    let otp: NetMirrorOtpResponse = serde_json::from_str(otp_raw).unwrap();
    assert_eq!(
        otp.usertoken.as_deref(),
        Some("abc123::def456::1798818158::ni")
    );
}

#[test]
fn media_ids_keep_catalog_and_item() {
    let value = media_id("pv", "0KQI7X5NBHGYGBSQITKYQI018P");
    assert_eq!(value, "pv:0KQI7X5NBHGYGBSQITKYQI018P");
    assert_eq!(
        parse_media_id(&value),
        Some(("pv", "0KQI7X5NBHGYGBSQITKYQI018P"))
    );
    assert_eq!(parse_media_id("nf:80100172"), Some(("nf", "80100172")));
    assert_eq!(parse_media_id("nf:"), None);
    assert_eq!(parse_media_id("unknown:123"), None);
}

#[test]
fn poster_templates_map_to_portrait_artwork() {
    assert_eq!(
        poster_for_template(
            "https://imgcdn.kim/poster/341/------------------.jpg",
            "80100172",
            "nf"
        )
        .as_deref(),
        Some("https://imgcdn.kim/poster/v/80100172.jpg")
    );
    assert_eq!(
        poster_for_template(
            "https://imgcdn.kim/pv/341/------------------.jpg",
            "0KQI7X5NBHGYGBSQITKYQI018P",
            "pv"
        )
        .as_deref(),
        Some("https://imgcdn.kim/pv/v/0KQI7X5NBHGYGBSQITKYQI018P.jpg")
    );
    assert_eq!(
        poster_for_template(
            "https://imgcdn.kim/hs/v/166/------------------.jpg",
            "1770000948",
            "hs"
        )
        .as_deref(),
        Some("https://imgcdn.kim/hs/v/166/1770000948.jpg")
    );
}

#[test]
fn season_and_episode_numbers_parse_from_api_labels() {
    assert_eq!(parse_season_number("Season 3 (8 EP)", 0), 3);
    assert_eq!(parse_season_number("Season 38 (34 EP)", 0), 38);
    assert_eq!(parse_season_number("Special", 7), 7);
    assert_eq!(parse_episode_number("1123"), Some(1123));
    assert_eq!(parse_episode_number("E12"), Some(12));
    assert_eq!(parse_episode_number(""), None);
}

#[test]
fn custom_base_url_validation() {
    assert_eq!(
        validate_base_url(" https://tv.imgcdn.kim/ ").unwrap(),
        "https://tv.imgcdn.kim"
    );
    assert_eq!(
        validate_base_url("https://mirror.example.com/newtv/").unwrap(),
        "https://mirror.example.com"
    );
    assert!(validate_base_url("http://tv.imgcdn.kim").is_err());
    assert!(validate_base_url("https://tv.imgcdn.kim/newtv/search.php").is_err());
    assert!(validate_base_url("https://user:pass@tv.imgcdn.kim").is_err());
    assert!(validate_base_url("https://tv.imgcdn.kim/?x=1").is_err());
    assert!(validate_base_url("").is_err());
}
