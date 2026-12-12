//! Photo uploads (NFR-07, architecture §3): images only, max 5 MB, resized to ≤1280 px and
//! re-encoded as JPEG, which also strips EXIF (including GPS). Stored in UPLOAD_DIR and served
//! at /v1/files/<uuid>.jpg.

use std::io::Cursor;

use axum::{
    extract::{Multipart, State},
    http::StatusCode,
    Json,
};
use image::{codecs::jpeg::JpegEncoder, imageops::FilterType, DynamicImage, ImageFormat, ImageReader, Limits};
use serde::Serialize;
use uuid::Uuid;

use crate::{
    auth::AuthUser,
    error::{AppError, AppResult},
    state::AppState,
};

pub const MAX_UPLOAD_BYTES: usize = 5 * 1024 * 1024;
const MAX_SIDE: u32 = 1280;

#[derive(Serialize)]
pub struct UploadOut {
    url: String,
}

fn process(bytes: Vec<u8>) -> Result<Vec<u8>, String> {
    let mut reader = ImageReader::new(Cursor::new(bytes)).with_guessed_format().map_err(|e| e.to_string())?;
    match reader.format() {
        Some(ImageFormat::Jpeg | ImageFormat::Png | ImageFormat::WebP) => {}
        _ => return Err("Only JPEG, PNG or WebP photos are allowed".into()),
    }
    let mut limits = Limits::default();
    limits.max_image_width = Some(10_000);
    limits.max_image_height = Some(10_000);
    limits.max_alloc = Some(300 * 1024 * 1024);
    reader.limits(limits);
    let img = reader.decode().map_err(|_| "This file is not a valid image".to_string())?;
    let img = if img.width() > MAX_SIDE || img.height() > MAX_SIDE {
        img.resize(MAX_SIDE, MAX_SIDE, FilterType::Triangle)
    } else {
        img
    };
    let mut out = Vec::new();
    DynamicImage::ImageRgb8(img.to_rgb8())
        .write_with_encoder(JpegEncoder::new_with_quality(&mut out, 80))
        .map_err(|e| e.to_string())?;
    Ok(out)
}

pub async fn upload(State(st): State<AppState>, _me: AuthUser, mut form: Multipart) -> AppResult<(StatusCode, Json<UploadOut>)> {
    let mut bytes = None;
    while let Some(field) = form
        .next_field()
        .await
        .map_err(|_| AppError::bad("VALIDATION_ERROR", "Could not read the upload"))?
    {
        if field.name() == Some("file") {
            let data = field
                .bytes()
                .await
                .map_err(|_| AppError::bad("FILE_TOO_LARGE", "Photo must be 5 MB or smaller"))?;
            bytes = Some(data.to_vec());
            break;
        }
    }
    let bytes = bytes.ok_or_else(|| AppError::bad("VALIDATION_ERROR", "Send the photo in a form field named 'file'"))?;
    if bytes.len() > MAX_UPLOAD_BYTES {
        return Err(AppError::bad("FILE_TOO_LARGE", "Photo must be 5 MB or smaller"));
    }
    let jpeg = tokio::task::spawn_blocking(move || process(bytes))
        .await
        .map_err(|e| AppError::Other(e.into()))?
        .map_err(|m| AppError::bad("INVALID_IMAGE", m))?;

    let name = format!("{}.jpg", Uuid::new_v4());
    tokio::fs::create_dir_all(&st.cfg.upload_dir).await.map_err(|e| AppError::Other(e.into()))?;
    tokio::fs::write(std::path::Path::new(&st.cfg.upload_dir).join(&name), jpeg)
        .await
        .map_err(|e| AppError::Other(e.into()))?;
    Ok((StatusCode::CREATED, Json(UploadOut { url: format!("/v1/files/{name}") })))
}
