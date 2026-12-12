use axum::{
    async_trait,
    extract::FromRequestParts,
    http::{header::AUTHORIZATION, request::Parts},
};
use uuid::Uuid;

use super::jwt;
use crate::{error::AppError, models::Role, state::AppState};

/// Any logged-in user (from the `Authorization: Bearer <jwt>` header).
#[derive(Debug, Clone, Copy)]
pub struct AuthUser {
    pub id: Uuid,
    pub role: Role,
}

#[async_trait]
impl FromRequestParts<AppState> for AuthUser {
    type Rejection = AppError;

    async fn from_request_parts(parts: &mut Parts, state: &AppState) -> Result<Self, Self::Rejection> {
        let token = parts
            .headers
            .get(AUTHORIZATION)
            .and_then(|v| v.to_str().ok())
            .and_then(|v| v.strip_prefix("Bearer "))
            .ok_or_else(AppError::unauthorized)?;
        let claims = jwt::verify(&state.cfg.jwt_secret, token)?;
        Ok(AuthUser { id: claims.sub, role: claims.role })
    }
}

macro_rules! role_extractor {
    ($name:ident, $role:path) => {
        /// Logged-in user that must have this role, otherwise 403.
        #[derive(Debug, Clone, Copy)]
        pub struct $name(pub AuthUser);

        #[async_trait]
        impl FromRequestParts<AppState> for $name {
            type Rejection = AppError;

            async fn from_request_parts(parts: &mut Parts, state: &AppState) -> Result<Self, Self::Rejection> {
                let user = AuthUser::from_request_parts(parts, state).await?;
                if user.role != $role {
                    return Err(AppError::forbidden("WRONG_ROLE", "This action is not allowed for your account type"));
                }
                Ok($name(user))
            }
        }
    };
}

role_extractor!(CustomerUser, Role::Customer);
role_extractor!(WorkerUser, Role::Worker);
role_extractor!(AdminUser, Role::Admin);
