pub mod client;
pub mod models;

#[cfg(test)]
mod tests;

pub use client::{NetMirrorClient, NetMirrorError};

use crate::providers::models::ProviderKind;

crate::providers::delegate_provider!(
    NetMirrorClient,
    ProviderKind::NetMirror,
    search: search(query, page) with [query, page],
    details: with [id],
    streams: episode_streams(id, season, episode) with [id, season, episode]
);
