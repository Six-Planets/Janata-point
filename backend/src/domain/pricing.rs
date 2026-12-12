//! Price validation at job completion (SRS UC-07) and commission maths (UC-16).

use rust_decimal::Decimal;

use crate::models::{CommissionType, PriceType};

/// Checks the final amount against the service's price rule.
/// The admin may override the range/fixed rules, but never enter a negative amount.
pub fn validate_amount(
    price_type: PriceType,
    min: Decimal,
    max: Option<Decimal>,
    amount: Decimal,
    admin_override: bool,
) -> Result<(), String> {
    if amount < Decimal::ZERO {
        return Err("Amount cannot be negative".into());
    }
    if admin_override {
        return Ok(());
    }
    match price_type {
        PriceType::Fixed if amount != min => Err(format!("This service has a fixed price of ৳{min}")),
        PriceType::Range => {
            let max = max.unwrap_or(min);
            if amount < min || amount > max {
                Err(format!("Amount must be between ৳{min} and ৳{max}. Ask the admin to change it."))
            } else {
                Ok(())
            }
        }
        PriceType::Inspection if amount < min => Err(format!("Amount must include the visit charge of ৳{min}")),
        _ => Ok(()),
    }
}

/// Commission for a completed job, rounded to 2 decimals. A flat fee never exceeds the amount.
pub fn commission(kind: CommissionType, value: Decimal, amount: Decimal) -> Decimal {
    match kind {
        CommissionType::Percent => (amount * value / Decimal::from(100))
            .round_dp_with_strategy(2, rust_decimal::RoundingStrategy::MidpointAwayFromZero),
        CommissionType::Flat => value.min(amount),
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use rust_decimal::Decimal;

    fn d(v: i64) -> Decimal {
        Decimal::from(v)
    }

    #[test]
    fn fixed_price() {
        assert!(validate_amount(PriceType::Fixed, d(500), None, d(500), false).is_ok());
        assert!(validate_amount(PriceType::Fixed, d(500), None, d(600), false).is_err());
        assert!(validate_amount(PriceType::Fixed, d(500), None, d(600), true).is_ok());
    }

    #[test]
    fn range_price() {
        assert!(validate_amount(PriceType::Range, d(300), Some(d(800)), d(300), false).is_ok());
        assert!(validate_amount(PriceType::Range, d(300), Some(d(800)), d(800), false).is_ok());
        assert!(validate_amount(PriceType::Range, d(300), Some(d(800)), d(801), false).is_err());
        assert!(validate_amount(PriceType::Range, d(300), Some(d(800)), d(299), false).is_err());
        assert!(validate_amount(PriceType::Range, d(300), Some(d(800)), d(1200), true).is_ok());
    }

    #[test]
    fn inspection_price() {
        assert!(validate_amount(PriceType::Inspection, d(200), None, d(200), false).is_ok());
        assert!(validate_amount(PriceType::Inspection, d(200), None, d(5000), false).is_ok());
        assert!(validate_amount(PriceType::Inspection, d(200), None, d(150), false).is_err());
    }

    #[test]
    fn negative_never_allowed() {
        assert!(validate_amount(PriceType::Inspection, d(0), None, d(-1), true).is_err());
    }

    #[test]
    fn commission_maths() {
        assert_eq!(commission(CommissionType::Percent, d(10), d(450)), d(45));
        assert_eq!(commission(CommissionType::Percent, d(15), Decimal::new(33333, 2)), Decimal::new(5000, 2)); // 333.33 * 15% = 49.9995 -> 50.00
        assert_eq!(commission(CommissionType::Flat, d(50), d(450)), d(50));
        assert_eq!(commission(CommissionType::Flat, d(50), d(30)), d(30));
    }
}
