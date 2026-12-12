//! SMS sending. `log` prints messages (including OTP codes) to the server log for development.
//! TODO: add the chosen Bangladeshi gateway (e.g. SSL Wireless / BulkSMSBD) as a new variant.

#[derive(Clone)]
pub enum Sms {
    Log,
}

impl Sms {
    pub fn from_provider(provider: &str) -> anyhow::Result<Self> {
        match provider {
            "log" => Ok(Sms::Log),
            other => anyhow::bail!("unknown SMS_PROVIDER '{other}' (supported: log)"),
        }
    }

    /// True when no real SMS is sent (development). The OTP endpoint then returns the code.
    pub fn is_dev(&self) -> bool {
        matches!(self, Sms::Log)
    }

    pub async fn send(&self, phone: &str, text: &str) -> anyhow::Result<()> {
        match self {
            Sms::Log => {
                tracing::info!(target: "sms", %phone, %text, "SMS (log provider - not actually sent)");
                Ok(())
            }
        }
    }
}
