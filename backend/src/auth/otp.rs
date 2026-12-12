use rand::Rng;
use sha2::{Digest, Sha256};

pub const OTP_TTL_MINUTES: i32 = 5;
pub const OTP_MAX_ATTEMPTS: i16 = 5;
pub const OTP_MAX_PER_15_MIN: i64 = 3;

pub fn generate_code() -> String {
    format!("{:06}", rand::thread_rng().gen_range(0..1_000_000u32))
}

/// SHA-256(value + pepper), hex. Used for OTP codes and refresh tokens.
pub fn hash(value: &str, pepper: &str) -> String {
    let mut h = Sha256::new();
    h.update(value.as_bytes());
    h.update(pepper.as_bytes());
    hex::encode(h.finalize())
}

/// 256-bit random token, hex encoded.
pub fn random_token() -> String {
    let mut b = [0u8; 32];
    rand::thread_rng().fill(&mut b);
    hex::encode(b)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn code_is_six_digits() {
        for _ in 0..100 {
            let c = generate_code();
            assert_eq!(c.len(), 6);
            assert!(c.chars().all(|ch| ch.is_ascii_digit()));
        }
    }

    #[test]
    fn hash_depends_on_pepper() {
        assert_ne!(hash("123456", "a-pepper-value-1"), hash("123456", "a-pepper-value-2"));
        assert_eq!(hash("123456", "p"), hash("123456", "p"));
    }
}
