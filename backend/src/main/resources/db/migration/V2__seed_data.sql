-- Demo data. All dates are relative to the moment this migration runs, so the
-- caseload always has a mix of overdue and upcoming claims on first start.
-- Six example markets (DESIGN.md section 3): GB, IE, FR, DE, IN, AU.

INSERT INTO policy (id, policy_number, line_of_business, market, currency, cover_limit, start_date, end_date) VALUES
 (1,  'GB-MOT-10001', 'MOTOR',    'GB', 'GBP',    50000.00, CURRENT_DATE - INTERVAL '200' DAY, CURRENT_DATE + INTERVAL '165' DAY),
 (2,  'GB-PRP-10002', 'PROPERTY', 'GB', 'GBP',   500000.00, CURRENT_DATE - INTERVAL '150' DAY, CURRENT_DATE + INTERVAL '215' DAY),
 (3,  'IE-MOT-20001', 'MOTOR',    'IE', 'EUR',    60000.00, CURRENT_DATE - INTERVAL '90'  DAY, CURRENT_DATE + INTERVAL '275' DAY),
 (4,  'IE-PRP-20002', 'PROPERTY', 'IE', 'EUR',   600000.00, CURRENT_DATE - INTERVAL '300' DAY, CURRENT_DATE + INTERVAL '65'  DAY),
 (5,  'FR-MOT-30001', 'MOTOR',    'FR', 'EUR',    60000.00, CURRENT_DATE - INTERVAL '120' DAY, CURRENT_DATE + INTERVAL '245' DAY),
 (6,  'FR-PRP-30002', 'PROPERTY', 'FR', 'EUR',   600000.00, CURRENT_DATE - INTERVAL '250' DAY, CURRENT_DATE + INTERVAL '115' DAY),
 (7,  'DE-MOT-40001', 'MOTOR',    'DE', 'EUR',    60000.00, CURRENT_DATE - INTERVAL '180' DAY, CURRENT_DATE + INTERVAL '185' DAY),
 (8,  'DE-PRP-40002', 'PROPERTY', 'DE', 'EUR',   600000.00, CURRENT_DATE - INTERVAL '60'  DAY, CURRENT_DATE + INTERVAL '305' DAY),
 (9,  'IN-MOT-50001', 'MOTOR',    'IN', 'INR',  1500000.00, CURRENT_DATE - INTERVAL '220' DAY, CURRENT_DATE + INTERVAL '145' DAY),
 (10, 'IN-PRP-50002', 'PROPERTY', 'IN', 'INR', 20000000.00, CURRENT_DATE - INTERVAL '100' DAY, CURRENT_DATE + INTERVAL '265' DAY),
 (11, 'AU-MOT-60001', 'MOTOR',    'AU', 'AUD',    80000.00, CURRENT_DATE - INTERVAL '160' DAY, CURRENT_DATE + INTERVAL '205' DAY),
 (12, 'AU-PRP-60002', 'PROPERTY', 'AU', 'AUD',   800000.00, CURRENT_DATE - INTERVAL '280' DAY, CURRENT_DATE + INTERVAL '85'  DAY);

INSERT INTO claimant (id, full_name, email, phone) VALUES
 (1,  'Oliver Bennett',   'oliver.bennett@example.com',   '+44 7700 900101'),
 (2,  'Priya Raghavan',   'priya.raghavan@example.com',   '+91 98450 00102'),
 (3,  'Liam Clarke',      'liam.clarke@example.com',      '+61 400 000 103'),
 (4,  'Anna Schneider',   'anna.schneider@example.com',   '+49 151 0000104'),
 (5,  'Grace Whitfield',  'grace.whitfield@example.com',  '+44 7700 900105'),
 (6,  'Camille Dubois',   'camille.dubois@example.com',   '+33 6 00 00 01 06'),
 (7,  'Sean Murphy',      'sean.murphy@example.com',      '+353 85 000 0107'),
 (8,  'Arjun Mehta',      'arjun.mehta@example.com',      '+91 98450 00108'),
 (9,  'Chloe Nguyen',     'chloe.nguyen@example.com',     '+61 400 000 109'),
 (10, 'Lukas Weber',      'lukas.weber@example.com',      '+49 151 0000110'),
 (11, 'Aoife Byrne',      'aoife.byrne@example.com',      '+353 85 000 0111'),
 (12, 'Hugo Martin',      'hugo.martin@example.com',      '+33 6 00 00 01 12'),
 (13, 'Emily Hughes',     'emily.hughes@example.com',     '+44 7700 900113'),
 (14, 'Jack Thompson',    'jack.thompson@example.com',    '+61 400 000 114'),
 (15, 'Sophie Fischer',   'sophie.fischer@example.com',   '+49 151 0000115'),
 (16, 'Julien Moreau',    'julien.moreau@example.com',    '+33 6 00 00 01 16'),
 (17, 'Kavya Iyer',       'kavya.iyer@example.com',       '+91 98450 00117'),
 (18, 'Harry Collins',    'harry.collins@example.com',    '+44 7700 900118'),
 (19, 'Ciara Walsh',      'ciara.walsh@example.com',      '+353 85 000 0119'),
 (20, 'Mia Robinson',     'mia.robinson@example.com',     '+61 400 000 120');

-- 20 claims: every status, both lines of business, all six markets.
-- Overdue (open and dueAt in the past): CLM-100002, 100005, 100007, 100010, 100014.
INSERT INTO claim (id, claim_number, policy_id, claimant_id, adjuster_name, status, incident_date, reported_at,
                   description, estimated_total_cost, paid_amount, due_at, updated_at, version) VALUES
 (1,  'CLM-100001', 1,  1,  'Jordan Lee', 'NEW',           CURRENT_DATE - INTERVAL '3' DAY,  CURRENT_TIMESTAMP - INTERVAL '2' DAY,
      'Rear-end collision at traffic lights. Bumper and boot lid damaged.',              3200.00,      0.00, CURRENT_TIMESTAMP + INTERVAL '2' DAY,  CURRENT_TIMESTAMP - INTERVAL '2' DAY,  0),
 (2,  'CLM-100002', 10, 2,  'Jordan Lee', 'NEW',           CURRENT_DATE - INTERVAL '8' DAY,  CURRENT_TIMESTAMP - INTERVAL '6' DAY,
      'Burst pipe in upstairs bathroom. Water damage to ceiling and flooring below.',  450000.00,      0.00, CURRENT_TIMESTAMP - INTERVAL '1' DAY,  CURRENT_TIMESTAMP - INTERVAL '6' DAY,  0),
 (3,  'CLM-100003', 11, 3,  'Jordan Lee', 'NEW',           CURRENT_DATE - INTERVAL '2' DAY,  CURRENT_TIMESTAMP - INTERVAL '1' DAY,
      'Hail damage to bonnet, roof and windscreen.',                                      6800.00,      0.00, CURRENT_TIMESTAMP + INTERVAL '4' DAY,  CURRENT_TIMESTAMP - INTERVAL '1' DAY,  0),
 (4,  'CLM-100004', 8,  4,  'Jordan Lee', 'NEW',           CURRENT_DATE - INTERVAL '1' DAY,  CURRENT_TIMESTAMP - INTERVAL '12' HOUR,
      'Kitchen fire. Smoke damage to kitchen and hallway.',                              18500.00,      0.00, CURRENT_TIMESTAMP + INTERVAL '6' DAY,  CURRENT_TIMESTAMP - INTERVAL '12' HOUR, 0),
 (5,  'CLM-100005', 2,  5,  'Jordan Lee', 'IN_REVIEW',     CURRENT_DATE - INTERVAL '14' DAY, CURRENT_TIMESTAMP - INTERVAL '13' DAY,
      'Storm damage to roof tiles and guttering. Water entering loft.',                  42000.00,      0.00, CURRENT_TIMESTAMP - INTERVAL '3' DAY,  CURRENT_TIMESTAMP - INTERVAL '9' DAY,  0),
 (6,  'CLM-100006', 5,  6,  'Jordan Lee', 'IN_REVIEW',     CURRENT_DATE - INTERVAL '6' DAY,  CURRENT_TIMESTAMP - INTERVAL '5' DAY,
      'Side swipe in car park. Driver door and wing mirror damaged.',                     7400.00,      0.00, CURRENT_TIMESTAMP + INTERVAL '1' DAY,  CURRENT_TIMESTAMP - INTERVAL '3' DAY,  0),
 (7,  'CLM-100007', 3,  7,  'Jordan Lee', 'IN_REVIEW',     CURRENT_DATE - INTERVAL '12' DAY, CURRENT_TIMESTAMP - INTERVAL '11' DAY,
      'Collision with a deer on a rural road. Front grille and headlight damaged.',       5100.00,      0.00, CURRENT_TIMESTAMP - INTERVAL '2' DAY,  CURRENT_TIMESTAMP - INTERVAL '7' DAY,  0),
 (8,  'CLM-100008', 9,  8,  'Jordan Lee', 'IN_REVIEW',     CURRENT_DATE - INTERVAL '5' DAY,  CURRENT_TIMESTAMP - INTERVAL '4' DAY,
      'Vehicle hit by a reversing truck. Rear quarter panel and tail light damaged.',   185000.00,      0.00, CURRENT_TIMESTAMP + INTERVAL '3' DAY,  CURRENT_TIMESTAMP - INTERVAL '2' DAY,  0),
 (9,  'CLM-100009', 12, 9,  'Jordan Lee', 'IN_REVIEW',     CURRENT_DATE - INTERVAL '4' DAY,  CURRENT_TIMESTAMP - INTERVAL '3' DAY,
      'Fallen tree damaged the garage roof and a boundary fence.',                       96000.00,      0.00, CURRENT_TIMESTAMP + INTERVAL '8' DAY,  CURRENT_TIMESTAMP - INTERVAL '1' DAY,  0),
 (10, 'CLM-100010', 7,  10, 'Jordan Lee', 'AWAITING_INFO', CURRENT_DATE - INTERVAL '20' DAY, CURRENT_TIMESTAMP - INTERVAL '18' DAY,
      'Theft of catalytic converter. Waiting for the police report.',                     9800.00,      0.00, CURRENT_TIMESTAMP - INTERVAL '5' DAY,  CURRENT_TIMESTAMP - INTERVAL '10' DAY, 0),
 (11, 'CLM-100011', 4,  11, 'Jordan Lee', 'AWAITING_INFO', CURRENT_DATE - INTERVAL '10' DAY, CURRENT_TIMESTAMP - INTERVAL '9' DAY,
      'Subsidence cracks in an external wall. Waiting for the surveyor''s report.',      27500.00,      0.00, CURRENT_TIMESTAMP + INTERVAL '5' DAY,  CURRENT_TIMESTAMP - INTERVAL '4' DAY,  0),
 (12, 'CLM-100012', 6,  12, 'Jordan Lee', 'AWAITING_INFO', CURRENT_DATE - INTERVAL '9' DAY,  CURRENT_TIMESTAMP - INTERVAL '8' DAY,
      'Flooding from a nearby river. Waiting for contents list and photos.',             61000.00,      0.00, CURRENT_TIMESTAMP + INTERVAL '10' DAY, CURRENT_TIMESTAMP - INTERVAL '2' DAY,  0),
 (13, 'CLM-100013', 1,  13, 'Jordan Lee', 'APPROVED',      CURRENT_DATE - INTERVAL '25' DAY, CURRENT_TIMESTAMP - INTERVAL '24' DAY,
      'Head-on collision at low speed. Front bumper, radiator and airbags.',               8900.00,   2500.00, CURRENT_TIMESTAMP + INTERVAL '2' DAY,  CURRENT_TIMESTAMP - INTERVAL '3' DAY,  0),
 (14, 'CLM-100014', 11, 14, 'Jordan Lee', 'APPROVED',      CURRENT_DATE - INTERVAL '18' DAY, CURRENT_TIMESTAMP - INTERVAL '17' DAY,
      'Windscreen shattered by a stone on the motorway.',                                 4300.00,      0.00, CURRENT_TIMESTAMP - INTERVAL '1' DAY,  CURRENT_TIMESTAMP - INTERVAL '5' DAY,  0),
 (15, 'CLM-100015', 8,  15, 'Jordan Lee', 'APPROVED',      CURRENT_DATE - INTERVAL '30' DAY, CURRENT_TIMESTAMP - INTERVAL '28' DAY,
      'Burglary with forced entry. Back door, window and stolen electronics.',           33000.00,  10000.00, CURRENT_TIMESTAMP + INTERVAL '7' DAY,  CURRENT_TIMESTAMP - INTERVAL '6' DAY,  0),
 (16, 'CLM-100016', 5,  16, 'Jordan Lee', 'REJECTED',      CURRENT_DATE - INTERVAL '40' DAY, CURRENT_TIMESTAMP - INTERVAL '38' DAY,
      'Scratches along the passenger side. Damage predates the policy.',                  3600.00,      0.00, CURRENT_TIMESTAMP - INTERVAL '20' DAY, CURRENT_TIMESTAMP - INTERVAL '22' DAY, 0),
 (17, 'CLM-100017', 10, 17, 'Jordan Lee', 'REJECTED',      CURRENT_DATE - INTERVAL '35' DAY, CURRENT_TIMESTAMP - INTERVAL '33' DAY,
      'Damp and mould in the basement. Gradual deterioration is not covered.',          220000.00,      0.00, CURRENT_TIMESTAMP - INTERVAL '12' DAY, CURRENT_TIMESTAMP - INTERVAL '15' DAY, 0),
 (18, 'CLM-100018', 2,  18, 'Jordan Lee', 'SETTLED',       CURRENT_DATE - INTERVAL '60' DAY, CURRENT_TIMESTAMP - INTERVAL '58' DAY,
      'Escape of water from a washing machine. Kitchen floor replaced.',                 15600.00,  15600.00, CURRENT_TIMESTAMP - INTERVAL '30' DAY, CURRENT_TIMESTAMP - INTERVAL '31' DAY, 0),
 (19, 'CLM-100019', 3,  19, 'Jordan Lee', 'SETTLED',       CURRENT_DATE - INTERVAL '45' DAY, CURRENT_TIMESTAMP - INTERVAL '44' DAY,
      'Rear bumper damaged by a third party while parked.',                               4750.00,   4750.00, CURRENT_TIMESTAMP - INTERVAL '15' DAY, CURRENT_TIMESTAMP - INTERVAL '16' DAY, 0),
 (20, 'CLM-100020', 12, 20, 'Jordan Lee', 'SETTLED',       CURRENT_DATE - INTERVAL '50' DAY, CURRENT_TIMESTAMP - INTERVAL '49' DAY,
      'Bushfire smoke damage to the exterior and garden structures.',                    52000.00,  51200.00, CURRENT_TIMESTAMP - INTERVAL '9' DAY,  CURRENT_TIMESTAMP - INTERVAL '10' DAY, 0);

-- Timeline: every claim was received from intake, and claims past NEW have a status change.
INSERT INTO claim_event (claim_id, type, actor, detail, occurred_at)
SELECT id, 'CLAIM_RECEIVED', 'Intake system', 'Claim received from intake', reported_at
FROM claim;

INSERT INTO claim_event (claim_id, type, actor, detail, occurred_at)
SELECT id, 'STATUS_CHANGED', adjuster_name, 'Status changed to ' || status, updated_at
FROM claim
WHERE status <> 'NEW';

-- Explicit ids were used above, so move each identity past them.
ALTER TABLE policy ALTER COLUMN id RESTART WITH 100;
ALTER TABLE claimant ALTER COLUMN id RESTART WITH 100;
ALTER TABLE claim ALTER COLUMN id RESTART WITH 100;
