//! Booking state machine, SRS §4. Assignment (requested/assigned/on_the_way -> assigned)
//! is handled by the admin assign endpoint and is not part of this table.

use crate::models::{BookingStatus as S, Role};

pub fn can_transition(from: S, to: S, role: Role) -> bool {
    match (role, from, to) {
        (Role::Worker, S::Assigned, S::OnTheWay) => true,
        (Role::Worker, S::OnTheWay, S::InProgress) => true,
        (Role::Worker | Role::Admin, S::InProgress, S::Completed) => true,
        (Role::Customer | Role::Admin, S::Requested | S::Assigned, S::Cancelled) => true,
        (Role::Admin, S::OnTheWay | S::InProgress, S::Cancelled) => true,
        _ => false,
    }
}

/// Statuses from which the admin may (re)assign a worker.
pub fn can_assign(from: S) -> bool {
    matches!(from, S::Requested | S::Assigned | S::OnTheWay)
}

#[cfg(test)]
mod tests {
    use super::*;

    const ALL: [S; 6] = [S::Requested, S::Assigned, S::OnTheWay, S::InProgress, S::Completed, S::Cancelled];

    #[test]
    fn worker_moves_forward_only() {
        assert!(can_transition(S::Assigned, S::OnTheWay, Role::Worker));
        assert!(can_transition(S::OnTheWay, S::InProgress, Role::Worker));
        assert!(can_transition(S::InProgress, S::Completed, Role::Worker));
        assert!(!can_transition(S::Assigned, S::InProgress, Role::Worker)); // no skipping
        assert!(!can_transition(S::InProgress, S::OnTheWay, Role::Worker)); // no going back
        for from in ALL {
            assert!(!can_transition(from, S::Cancelled, Role::Worker), "worker cannot cancel");
        }
    }

    #[test]
    fn customer_cancels_only_before_trip() {
        assert!(can_transition(S::Requested, S::Cancelled, Role::Customer));
        assert!(can_transition(S::Assigned, S::Cancelled, Role::Customer));
        assert!(!can_transition(S::OnTheWay, S::Cancelled, Role::Customer));
        assert!(!can_transition(S::InProgress, S::Cancelled, Role::Customer));
        assert!(!can_transition(S::InProgress, S::Completed, Role::Customer));
    }

    #[test]
    fn admin_cancels_until_completed() {
        for from in [S::Requested, S::Assigned, S::OnTheWay, S::InProgress] {
            assert!(can_transition(from, S::Cancelled, Role::Admin));
        }
        assert!(!can_transition(S::Completed, S::Cancelled, Role::Admin));
        assert!(!can_transition(S::Cancelled, S::Cancelled, Role::Admin));
    }

    #[test]
    fn finished_jobs_are_final() {
        for role in [Role::Customer, Role::Worker, Role::Admin] {
            for to in ALL {
                assert!(!can_transition(S::Completed, to, role));
                assert!(!can_transition(S::Cancelled, to, role));
            }
        }
    }

    #[test]
    fn assignment_window() {
        assert!(can_assign(S::Requested));
        assert!(can_assign(S::Assigned));
        assert!(can_assign(S::OnTheWay));
        assert!(!can_assign(S::InProgress));
        assert!(!can_assign(S::Completed));
    }
}
