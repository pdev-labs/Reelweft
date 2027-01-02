pub mod adapter;
pub mod aggregator;
pub mod client;
pub mod models;

pub use adapter::{meta_detail_to_media_details, meta_to_catalog_item, stream_item_to_release};
pub use aggregator::aggregate_streams;
pub use client::AddonClient;
pub use models::{AddonManifest, InstalledAddon, MetaDetail, MetaItem, StreamItem};

use crate::providers::Provider;
use crate::providers::models::{CatalogItem, MediaDetails, ProviderError, ProviderKind, Release};

impl Provider for AddonClient {
    fn id(&self) -> ProviderKind {
        ProviderKind::Addons
    }

    async fn search(&self, query: &str, _page: usize) -> Result<Vec<CatalogItem>, ProviderError> {
        let addons = self.resolve_addons().await;
        let mut catalog_addons: Vec<_> = addons
            .iter()
            .filter(|a| a.enabled && (a.provides_meta || a.provides_catalog))
            .collect();

        if catalog_addons.is_empty() {
            return Err(ProviderError::Unavailable(
                "No catalog/metadata addon enabled. Open /config to configure one.".to_string(),
            ));
        }
        // Keep user-added providers ahead of the built-in Cinemeta extras.
        catalog_addons.sort_by_key(|addon| addon.is_core());

        let mut combined: Vec<(models::MetaItem, String)> = Vec::new();
        let deadline = std::time::Instant::now() + std::time::Duration::from_secs(8);
        for addon in catalog_addons {
            let remaining = deadline.saturating_duration_since(std::time::Instant::now());
            if remaining.is_zero() {
                break;
            }
            let addon_label = addon.display_label();
            let base_url = Self::base_addon_url(&addon.manifest_url);
            let combos: Vec<(String, String)> = if addon.catalogs.is_empty() {
                vec![
                    ("movie".to_string(), "top".to_string()),
                    ("series".to_string(), "top".to_string()),
                ]
            } else {
                addon
                    .catalogs
                    .iter()
                    .map(|c| (c.r#type.clone(), c.id.clone()))
                    .collect()
            };
            let this = self.clone();
            let query = query.to_string();
            let attempt = tokio::time::timeout(
                remaining.min(std::time::Duration::from_secs(5)),
                async move {
                    let futs: Vec<_> = combos
                        .into_iter()
                        .map(|(t, catalog_id)| {
                            let this = this.clone();
                            let base_url = base_url.clone();
                            let query = query.clone();
                            async move {
                                this.fetch_catalog_search(&base_url, &t, &catalog_id, &query)
                                    .await
                            }
                        })
                        .collect();
                    use futures::StreamExt;
                    let mut stream = futures::stream::iter(futs).buffer_unordered(6);
                    let mut items = Vec::new();
                    while let Some(metas) = stream.next().await {
                        if let Ok(metas) = metas {
                            items.extend(metas);
                        }
                    }
                    items
                },
            )
            .await;
            if let Ok(metas) = attempt {
                combined.extend(metas.into_iter().map(|m| (m, addon_label.clone())));
            }
        }

        let mut seen = std::collections::HashSet::new();
        Ok(combined
            .into_iter()
            .filter(|(m, _)| seen.insert(m.id.clone()))
            .map(|(m, label)| adapter::meta_to_catalog_item_with_source(&m, Some(&label)))
            .collect())
    }

    async fn details(&self, id: &str) -> Result<MediaDetails, ProviderError> {
        let (type_hint, clean_id) = match id.split_once(':') {
            Some((prefix, rest))
                if ["movie", "series", "tv", "anime", "other"]
                    .contains(&prefix.to_ascii_lowercase().as_str()) =>
            {
                (Some(prefix.to_ascii_lowercase()), rest)
            }
            _ => (None, id),
        };

        let addons = self.resolve_addons().await;
        let target_addons: Vec<_> = addons
            .iter()
            .filter(|a| a.enabled && a.provides_meta)
            .collect();

        let types_to_try: Vec<&str> = if let Some(hint) = &type_hint {
            let mut types = vec![hint.as_str()];
            for t in ["series", "movie", "tv", "anime", "other"] {
                if !types.contains(&t) {
                    types.push(t);
                }
            }
            types
        } else {
            vec!["series", "movie", "tv", "anime", "other"]
        };

        let mut best_detail: Option<models::MetaDetail> = None;
        let deadline = std::time::Instant::now() + std::time::Duration::from_secs(30);

        for addon in &target_addons {
            if std::time::Instant::now() > deadline {
                break;
            }
            let base_url = Self::base_addon_url(&addon.manifest_url);
            let candidate_types: Vec<&str> = if addon.types.is_empty() {
                types_to_try.clone()
            } else {
                types_to_try
                    .iter()
                    .filter(|t| addon.types.iter().any(|at| at.eq_ignore_ascii_case(t)))
                    .copied()
                    .collect()
            };
            for t in &candidate_types {
                if let Ok(d) = self.fetch_meta(&base_url, t, clean_id).await {
                    let has_valid_id = d.id == clean_id;
                    let has_title = !d.name.trim().is_empty()
                        || d.title.as_deref().is_some_and(|t| !t.trim().is_empty());
                    if has_valid_id && has_title {
                        if !d.videos.is_empty()
                            || d.r#type.eq_ignore_ascii_case("series")
                            || d.r#type.eq_ignore_ascii_case("tv")
                        {
                            let mut details = adapter::meta_detail_to_media_details(&d);
                            if let Some(hint) = &type_hint {
                                details.id.value = format!("{hint}:{clean_id}");
                            }
                            return Ok(details);
                        }
                        if type_hint.as_deref() == Some("movie")
                            && d.r#type.eq_ignore_ascii_case("movie")
                        {
                            let mut details = adapter::meta_detail_to_media_details(&d);
                            details.id.value = format!("movie:{clean_id}");
                            return Ok(details);
                        }
                        if best_detail.is_none() {
                            best_detail = Some(d);
                        }
                    }
                }
            }
        }

        if let Some(d) = best_detail {
            let mut details = adapter::meta_detail_to_media_details(&d);
            if let Some(hint) = &type_hint {
                details.id.value = format!("{hint}:{clean_id}");
            }
            return Ok(details);
        }

        Err(ProviderError::NotFound)
    }

    async fn episode_streams(
        &self,
        id: &str,
        season: usize,
        episode: usize,
    ) -> Result<Vec<Release>, ProviderError> {
        let addons = self.resolve_addons().await;
        let is_series = id.starts_with("series:") || season > 0 || episode > 0;
        let (releases, blocked) = aggregate_streams(self, &addons, id, season, episode, is_series)
            .await
            .map_err(ProviderError::Unavailable)?;
        if releases.is_empty() && !blocked.is_empty() {
            return Err(ProviderError::Unavailable(format!(
                "Custom provider refused the stream: {}",
                blocked.join(", ")
            )));
        }
        Ok(releases)
    }
}

impl AddonClient {
    /// Search a single custom provider by its stable id. Results keep the
    /// Addons provider kind so details and stream resolution continue to work.
    pub async fn search_specific(
        &self,
        addon_id: &str,
        query: &str,
    ) -> Result<Vec<CatalogItem>, ProviderError> {
        let addons = self.resolve_addons().await;
        let wanted = addon_id.trim();
        if wanted.is_empty() {
            return Err(ProviderError::Unavailable(
                "That custom provider is missing an id.".to_string(),
            ));
        }
        let addon = addons
            .iter()
            .find(|a| a.id.eq_ignore_ascii_case(wanted) || a.manifest_url == wanted)
            .ok_or_else(|| {
                ProviderError::Unavailable("That custom provider is not installed.".to_string())
            })?;
        if !addon.enabled {
            return Err(ProviderError::Unavailable(format!(
                "{} is turned off. Turn it on in Settings > Advanced.",
                addon.display_label()
            )));
        }
        if !(addon.provides_meta || addon.provides_catalog) {
            return Err(ProviderError::Unavailable(format!(
                "{} does not provide search catalogs.",
                addon.display_label()
            )));
        }

        let base_url = Self::base_addon_url(&addon.manifest_url);
        let combos: Vec<(String, String)> = if addon.catalogs.is_empty() {
            vec![
                ("movie".to_string(), "top".to_string()),
                ("series".to_string(), "top".to_string()),
            ]
        } else {
            addon
                .catalogs
                .iter()
                .map(|c| (c.r#type.clone(), c.id.clone()))
                .collect()
        };
        let addon_label = addon.display_label();
        let deadline = std::time::Instant::now() + std::time::Duration::from_secs(16);
        let futures: Vec<_> = combos
            .iter()
            .map(|(t, id)| {
                let this = self.clone();
                let base_url = base_url.clone();
                let t = t.clone();
                let id = id.clone();
                let query = query.to_string();
                async move {
                    let result = this.fetch_catalog_search(&base_url, &t, &id, &query).await;
                    result.unwrap_or_default()
                }
            })
            .collect();
        use futures::StreamExt;
        let mut combined = Vec::new();
        let mut stream = futures::stream::iter(futures).buffer_unordered(6);
        while let Some(metas) = stream.next().await {
            if std::time::Instant::now() > deadline {
                break;
            }
            combined.extend(metas);
        }
        let mut seen = std::collections::HashSet::new();
        Ok(combined
            .into_iter()
            .filter(|m| seen.insert(m.id.clone()))
            .map(|m| adapter::meta_to_catalog_item_with_source(&m, Some(&addon_label)))
            .collect())
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[tokio::test]
    async fn test_addon_client_with_addons_empty_returns_unavailable() {
        let client = AddonClient::new().with_addons(Vec::new());
        let err = client
            .search("matrix", 1)
            .await
            .expect_err("empty injected addons should return unavailable");
        assert!(matches!(err, ProviderError::Unavailable(_)));
    }
}
