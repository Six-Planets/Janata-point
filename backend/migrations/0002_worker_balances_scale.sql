-- Money in worker_balances always has 2 decimals (e.g. "0.00", not "0").
DROP VIEW worker_balances;
CREATE VIEW worker_balances AS
SELECT w.user_id AS worker_id,
       COALESCE(e.earned, 0)::numeric(10,2)  AS commission_earned,
       COALESCE(s.settled, 0)::numeric(10,2) AS settled,
       (COALESCE(e.earned, 0) - COALESCE(s.settled, 0))::numeric(10,2) AS due
FROM workers w
LEFT JOIN (SELECT worker_id, SUM(commission_amount) AS earned
           FROM bookings WHERE status = 'completed' AND payment_status = 'paid'
           GROUP BY worker_id) e ON e.worker_id = w.user_id
LEFT JOIN (SELECT worker_id, SUM(amount) AS settled
           FROM commission_settlements GROUP BY worker_id) s ON s.worker_id = w.user_id;
