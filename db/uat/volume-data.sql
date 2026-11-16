-- =====================================================================
-- UAT volume dataset (OPS-1184)
--
-- Shaped from the March 2026 production profile: row counts, product mix,
-- activity distribution and the findings of the 2025 data audit (DQ-2025-03).
-- No production values are copied -- names, numbers and amounts are generated.
--
-- Loaded by ops/uat/refresh-uat-db.sh after schema-h2.sql and data.sql.
-- Not loaded by the dev profile.
--
-- Rough size: ~20k customers, ~30k accounts, ~1.4M ledger rows (history since the
-- Oct 2023 GL go-live; older history was archived to TXN_HIST by the DBA team),
-- ~1.7k loans, ~1.9k term deposits, ~8k cards, ~90k external payments.
-- Dates are relative to the day of the refresh.
--
-- H2 only (SYSTEM_RANGE, DATEADD, FORMATDATETIME).
-- =====================================================================

-- Lookup tables used only while loading ---------------------------------
CREATE TABLE VOL_FN (I INT PRIMARY KEY, N VARCHAR(40));
INSERT INTO VOL_FN VALUES
 (0,'James'),(1,'Mary'),(2,'Robert'),(3,'Patricia'),(4,'Michael'),(5,'Jennifer'),(6,'William'),(7,'Linda'),
 (8,'David'),(9,'Elizabeth'),(10,'Richard'),(11,'Barbara'),(12,'Joseph'),(13,'Susan'),(14,'Thomas'),(15,'Jessica'),
 (16,'Charles'),(17,'Sarah'),(18,'Kwame'),(19,'Ama'),(20,'Kofi'),(21,'Abena'),(22,'Yaw'),(23,'Akosua'),
 (24,'Daniel'),(25,'Karen'),(26,'Matthew'),(27,'Nancy'),(28,'Anthony'),(29,'Lisa'),(30,'Mark'),(31,'Betty'),
 (32,'José'),(33,'María José'),(34,'Zoë'),(35,'Chloé'),(36,'Siobhán'),(37,'Björn'),(38,'Thi Hoa'),(39,'Mohammed'),
 (40,'Fatima'),(41,'Priya'),(42,'Rahul'),(43,'Wei'),(44,'Mei'),(45,'Oluwaseun'),(46,'Chinedu'),(47,'Ngozi'),
 (48,'Andrew'),(49,'Emily'),(50,'Joshua'),(51,'Donna'),(52,'Kenneth'),(53,'Michelle'),(54,'Kevin'),(55,'Carol'),
 (56,'Brian'),(57,'Amanda'),(58,'Jean-Luc'),(59,'Anne-Marie');

CREATE TABLE VOL_LN (I INT PRIMARY KEY, N VARCHAR(40));
INSERT INTO VOL_LN VALUES
 (0,'Smith'),(1,'Johnson'),(2,'Williams'),(3,'Brown'),(4,'Jones'),(5,'Garcia'),(6,'Miller'),(7,'Davis'),
 (8,'Rodriguez'),(9,'Martinez'),(10,'Hernandez'),(11,'Lopez'),(12,'Gonzalez'),(13,'Wilson'),(14,'Anderson'),(15,'Thomas'),
 (16,'Taylor'),(17,'Moore'),(18,'Jackson'),(19,'Martin'),(20,'Mensah'),(21,'Owusu'),(22,'Boateng'),(23,'Asante'),
 (24,'Osei'),(25,'Appiah'),(26,'Lee'),(27,'Perez'),(28,'Thompson'),(29,'White'),(30,'Harris'),(31,'Sanchez'),
 (32,'O''Brien'),(33,'O''Connor'),(34,'Müller'),(35,'Nguyễn'),(36,'Ødegaard'),(37,'Fernández'),(38,'D''Souza'),(39,'van der Berg'),
 (40,'Okafor'),(41,'Adeyemi'),(42,'Patel'),(43,'Natarajan'),(44,'Chen'),(45,'Wang'),(46,'Kim'),(47,'Ali'),
 (48,'Clark'),(49,'Ramirez'),(50,'Lewis'),(51,'Robinson'),(52,'Walker'),(53,'Young'),(54,'Allen'),(55,'King'),
 (56,'Wright'),(57,'Scott'),(58,'Smith-Jones'),(59,'St. John');

CREATE TABLE VOL_CO (I INT PRIMARY KEY, N VARCHAR(60));
INSERT INTO VOL_CO VALUES
 (0,'Harborview Dental'),(1,'Northgate Freight'),(2,'Blue Fern Catering'),(3,'Keystone Plumbing'),(4,'Meridian Pharmacy'),
 (5,'Oakridge Builders'),(6,'Bright Path Tutoring'),(7,'Coastal Auto Repair'),(8,'Summit Accounting'),(9,'Golden Grain Bakery'),
 (10,'Pioneer Electrical'),(11,'Silverline Couriers'),(12,'Evergreen Landscaping'),(13,'Redwood Furniture'),(14,'Lakeside Vets'),
 (15,'Union Street Deli'),(16,'Ironclad Security'),(17,'Maple Leaf Daycare'),(18,'Cedar & Stone Realty'),(19,'Quayside Fisheries'),
 (20,'Brightwater Laundry'),(21,'Hilltop Physio'),(22,'Copperpot Kitchens'),(23,'Westend Printing'),(24,'Anchor Marine Supplies'),
 (25,'Sunrise Hardware'),(26,'Granite Haulage'),(27,'Willow Care Homes'),(28,'Beacon IT Services'),(29,'Old Mill Brewery'),
 (30,'Riverside Motors'),(31,'Kente Textiles'),(32,'Pinecrest Optometry'),(33,'Saltmarsh Farms'),(34,'Ferris Wheel Events'),
 (35,'Highland Timber'),(36,'Crescent Cleaning'),(37,'Lantern Books'),(38,'Tidewater Logistics'),(39,'Fourways Pharmacy');

CREATE TABLE VOL_MERCH (I INT PRIMARY KEY, N VARCHAR(40));
INSERT INTO VOL_MERCH VALUES
 (0,'FRESHMART #0142'),(1,'SHELL 0441'),(2,'AMZN Mktp'),(3,'STARBUCKS 8812'),(4,'UBER *TRIP'),(5,'NETFLIX.COM'),
 (6,'CITY PARKING'),(7,'HOMEBASE DIY'),(8,'PHARMA PLUS'),(9,'BURGER SHACK'),(10,'GREENGROCER CO'),(11,'SPOTIFY'),
 (12,'APPLE.COM/BILL'),(13,'WALMART 2231'),(14,'TARGET 0912'),(15,'COSTCO WHSE'),(16,'MCDONALDS 3381'),(17,'BP 1188'),
 (18,'HARBOR CINEMA'),(19,'PAYPAL *EBAY'),(20,'TRANSIT AUTH'),(21,'PIZZA PALACE'),(22,'BOOKNOOK'),(23,'TECHWORLD'),
 (24,'GYMFLEX MONTHLY'),(25,'AIRLINK AIR'),(26,'HOTEL BAYSIDE'),(27,'CORNER STORE'),(28,'PETCO 551'),(29,'DOLLAR DEPOT');

CREATE TABLE VOL_EMP (I INT PRIMARY KEY, N VARCHAR(40));
INSERT INTO VOL_EMP VALUES
 (0,'COUNTY SCHOOLS'),(1,'HARBOR GENERAL HOSP'),(2,'ATLAS LOGISTICS'),(3,'CITY COUNCIL'),(4,'PORT AUTHORITY'),
 (5,'NORTHGATE FREIGHT'),(6,'MERIDIAN PHARMACY'),(7,'STATE UNIVERSITY'),(8,'BEACON IT SVCS'),(9,'FRESHMART STORES'),
 (10,'SSA TREAS 310'),(11,'US NAVY DFAS'),(12,'OAKRIDGE BUILDERS'),(13,'HPB PAYROLL'),(14,'KEYSTONE PLUMBING');

-- Customers ---------------------------------------------------------------
-- 1..5200 came across in the mainframe migration weekend (Apr 2016). Every 16th
-- customer is a business. Every 97th record is a duplicate of the one before it
-- (same person onboarded twice) -- see DQ-2025-03 finding 4, never remediated.
INSERT INTO CUSTOMER (CUSTOMER_NO, FIRST_NAME, LAST_NAME, EMAIL, PHONE, USERNAME, DATE_OF_BIRTH, KYC_STATUS, CREATED_DATE)
SELECT
  CASE WHEN X <= 5200 THEN 'MF' || LPAD(CAST(X * 3 + 1000 AS VARCHAR), 7, '0')
       ELSE 'C' || CAST(104000 + X AS VARCHAR) END,
  CASE WHEN BIZ THEN (SELECT N FROM VOL_CO WHERE I = MOD(X / 16, 40)) || CASE WHEN MOD(X, 3) = 0 THEN ' LLC' WHEN MOD(X, 3) = 1 THEN ' Ltd' ELSE ' Inc.' END
       WHEN X <= 5200 THEN UPPER(FN) ELSE FN END,
  CASE WHEN BIZ THEN NULL
       WHEN X <= 5200 THEN UPPER(LN)
       WHEN MOD(X, 31) = 0 THEN LN || '  '
       ELSE LN END,
  CASE WHEN BIZ THEN 'accounts@' || LOWER(REPLACE(REPLACE((SELECT N FROM VOL_CO WHERE I = MOD(X / 16, 40)), ' ', ''), '&', 'and')) || '.example'
       WHEN X <= 5200 AND MOD(X, 3) <> 0 THEN NULL
       WHEN MOD(X, 41) = 0 THEN 'noemail@hpb.local'
       WHEN MOD(X, 59) = 0 THEN UPPER(REPLACE(FN, ' ', '')) || '.' || UPPER(REPLACE(LN, ' ', '')) || '@MAIL.EXAMPLE '
       ELSE LOWER(REPLACE(FN, ' ', '')) || '.' || LOWER(REPLACE(REPLACE(LN, ' ', ''), '''', '')) || MOD(Y, 97) || '@mail.example' END,
  CASE WHEN X <= 5200 AND MOD(X, 4) = 0 THEN NULL
       WHEN MOD(X, 5) = 0 THEN '+1-555-' || LPAD(CAST(MOD(Y * 7, 10000) AS VARCHAR), 4, '0')
       WHEN MOD(X, 5) = 1 THEN '(555) ' || LPAD(CAST(MOD(Y * 13, 1000) AS VARCHAR), 3, '0') || '-' || LPAD(CAST(MOD(Y * 7, 10000) AS VARCHAR), 4, '0')
       WHEN MOD(X, 5) = 2 THEN '555' || LPAD(CAST(MOD(Y * 7919, 10000000) AS VARCHAR), 7, '0')
       WHEN MOD(X, 5) = 3 THEN '+1 555 ' || LPAD(CAST(MOD(Y * 7, 10000) AS VARCHAR), 4, '0')
       ELSE '001-555-' || LPAD(CAST(MOD(Y * 31, 10000) AS VARCHAR), 4, '0') END,
  CASE WHEN NOT BIZ AND X > 5200 AND MOD(X, 5) < 2 THEN 'ob' || CAST(X AS VARCHAR) END,
  CASE WHEN BIZ THEN NULL
       WHEN X <= 5200 AND MOD(X, 37) = 0 THEN DATE '1900-01-01'
       ELSE DATEADD('DAY', -(6600 + MOD(Y * 7919, 21500)), DATE '2026-01-01') END,
  CASE WHEN BIZ THEN 'VERIFIED'
       WHEN MOD(X * 7, 100) < 4 THEN 'PENDING'
       WHEN MOD(X * 7, 100) < 10 THEN 'EXPIRED'
       WHEN MOD(X * 7, 100) < 11 THEN 'REJECTED'
       WHEN X <= 5200 AND MOD(X * 7, 100) < 24 THEN 'LEGACY'
       ELSE 'VERIFIED' END,
  CASE WHEN X <= 5200 THEN TIMESTAMP '2016-04-30 03:12:41'
       ELSE DATEADD('MINUTE', (X - 5200) * 372 + MOD(X * 37, 300), TIMESTAMP '2016-05-02 09:00:00') END
FROM (
  SELECT X, Y, MOD(X, 16) = 0 AS BIZ,
         (SELECT N FROM VOL_FN WHERE I = MOD(Y * 7, 60)) AS FN,
         (SELECT N FROM VOL_LN WHERE I = MOD(Y * 13 + Y / 60, 60)) AS LN
  FROM (SELECT X, CASE WHEN MOD(X, 97) = 0 AND MOD(X - 1, 16) <> 0 THEN X - 1 ELSE X END AS Y
        FROM SYSTEM_RANGE(1, 20000)) s
) c;

-- Accounts ----------------------------------------------------------------
-- 1-3 per customer. Branch prefix 101-105. Mainframe customers keep their original
-- open dates; DORMANT is the old mainframe flag (never mapped, see CBS-1702).
INSERT INTO ACCOUNT (ACCOUNT_NUMBER, ACCOUNT_TYPE, BALANCE, OVERDRAFT_LIMIT, INTEREST_RATE, CURRENCY, STATUS, OPENED_DATE, CUSTOMER_ID)
SELECT
  CAST(101 + MOD(c.ID, 5) AS VARCHAR) || LPAD(CAST(c.ID * 3 + r.X AS VARCHAR), 7, '0'),
  CASE WHEN r.X = 1 AND (c.LAST_NAME IS NULL OR MOD(c.ID, 3) <> 0) THEN 'CURRENT' ELSE 'SAVINGS' END,
  0,
  CASE WHEN NOT (r.X = 1 AND (c.LAST_NAME IS NULL OR MOD(c.ID, 3) <> 0)) THEN 0
       WHEN c.LAST_NAME IS NULL THEN 5000 * (1 + MOD(c.ID, 10))
       ELSE CASE MOD(c.ID, 4) WHEN 0 THEN 0 WHEN 1 THEN 250 WHEN 2 THEN 500 ELSE 1000 END END,
  CASE WHEN r.X = 1 AND (c.LAST_NAME IS NULL OR MOD(c.ID, 3) <> 0) THEN 0.0 ELSE 0.005 + MOD(c.ID * 3 + r.X, 8) * 0.005 END,
  'USD',
  CASE WHEN c.KYC_STATUS = 'REJECTED' THEN 'FROZEN'
       WHEN MOD(c.ID * 3 + r.X, 200) < 7 THEN 'CLOSED'
       WHEN MOD(c.ID * 3 + r.X, 200) < 10 THEN 'FROZEN'
       WHEN c.CUSTOMER_NO LIKE 'MF%' AND MOD(c.ID * 3 + r.X, 200) < 22 THEN 'DORMANT'
       ELSE 'ACTIVE' END,
  CASE WHEN c.CUSTOMER_NO LIKE 'MF%' AND r.X = 1 THEN DATEADD('DAY', -MOD(c.ID * 37, 6500), DATE '2016-04-29')
       ELSE CAST(DATEADD('DAY', MOD((r.X - 1) * MOD(c.ID * 13, 900), GREATEST(DATEDIFF('DAY', c.CREATED_DATE, DATEADD('DAY', -3, CURRENT_DATE)), 1)), c.CREATED_DATE) AS DATE) END,
  c.ID
FROM CUSTOMER c
JOIN SYSTEM_RANGE(1, 3) r
  ON r.X <= 1 + CASE WHEN c.LAST_NAME IS NULL THEN CASE WHEN MOD(c.ID, 3) = 0 THEN 1 ELSE 0 END
                     ELSE CASE WHEN MOD(c.ID * 7, 10) < 4 THEN 1 ELSE 0 END + CASE WHEN MOD(c.ID * 11, 10) < 1 THEN 1 ELSE 0 END END
WHERE c.CUSTOMER_NO LIKE 'MF%' OR c.CUSTOMER_NO >= 'C109201';

-- Activity profile per account --------------------------------------------
CREATE TABLE VOL_ACCT AS
SELECT a.ID, a.ACCOUNT_NUMBER, a.ACCOUNT_TYPE, a.OVERDRAFT_LIMIT, a.STATUS,
       c.LAST_NAME IS NULL AS BIZ,
       ROWNUM() AS RN,
       CASE WHEN c.LAST_NAME IS NULL AND a.ACCOUNT_TYPE = 'CURRENT' AND MOD(c.ID * 7 + a.ID, 5) = 0 AND MOD(c.ID / 16, 4) = 0 THEN 1500 + MOD(a.ID * 23, 4501)
            WHEN c.LAST_NAME IS NULL AND a.ACCOUNT_TYPE = 'CURRENT' THEN 120 + MOD(a.ID * 19, 381)
            WHEN a.STATUS IN ('DORMANT', 'CLOSED') THEN 2 + MOD(a.ID, 6)
            WHEN MOD(a.ID * 7919, 1000) < 700 THEN 3 + MOD(a.ID * 13, 18)
            WHEN MOD(a.ID * 7919, 1000) < 950 THEN 25 + MOD(a.ID * 17, 51)
            WHEN MOD(a.ID * 7919, 1000) < 997 THEN 100 + MOD(a.ID * 19, 201)
            ELSE 800 + MOD(a.ID * 23, 1201) END AS N,
       CASE WHEN c.LAST_NAME IS NULL AND a.ACCOUNT_TYPE = 'CURRENT' THEN 20000 + MOD(a.ID * 7919, 380000)
            WHEN a.ACCOUNT_TYPE = 'SAVINGS' THEN 300 + MOD(a.ID * 7919, 30000)
            ELSE 200 + MOD(a.ID * 104729, 6000) END AS BASE,
       GREATEST(CAST(a.OPENED_DATE AS TIMESTAMP), TIMESTAMP '2023-10-02 00:00:00') AS START_TS,
       CAST(a.OPENED_DATE AS TIMESTAMP) < TIMESTAMP '2023-10-02 00:00:00' AS BF,
       CASE WHEN a.STATUS = 'DORMANT' THEN TIMESTAMP '2024-03-01 00:00:00'
            WHEN a.STATUS = 'CLOSED' THEN DATEADD('DAY', -MOD(a.ID * 7, 700) - 30, CURRENT_TIMESTAMP)
            ELSE DATEADD('MINUTE', -MOD(a.ID * 31, 600) - 5, CURRENT_TIMESTAMP) END AS END_TS
FROM ACCOUNT a JOIN CUSTOMER c ON c.ID = a.CUSTOMER_ID
WHERE a.ACCOUNT_NUMBER NOT LIKE '100%';

UPDATE VOL_ACCT SET END_TS = LEAST(DATEADD('DAY', 20, START_TS), DATEADD('MINUTE', -5, CURRENT_TIMESTAMP)) WHERE END_TS <= START_TS;
ALTER TABLE VOL_ACCT ADD COLUMN SPAN_MIN BIGINT;
UPDATE VOL_ACCT SET SPAN_MIN = DATEDIFF('MINUTE', START_TS, END_TS);
CREATE UNIQUE INDEX VOL_ACCT_RN ON VOL_ACCT (RN);
CREATE UNIQUE INDEX VOL_ACCT_ID ON VOL_ACCT (ID);

-- Ledger --------------------------------------------------------------------
-- Balance path B(k) is generated per account; each row is the step from B(k-1).
-- Accounts opened before the archive cut-off start with a brought-forward row.
INSERT INTO ACCT_TXN (ACCOUNT_ID, TXN_TYPE, AMOUNT, BALANCE_AFTER, DESCRIPTION, REFERENCE, COUNTERPARTY_ACCOUNT_NUMBER,
                      CREATED_AT, CREATED_BY, CHANNEL, GL_POSTED_AT)
SELECT ID,
       TT,
       ABS(B - BP),
       B,
       CASE TT
         WHEN 'DEPOSIT' THEN CASE WHEN K = 1 AND BF THEN 'Balance b/f (history before 02/10/2023 archived)'
                                  WHEN K = 1 THEN 'Opening deposit'
                                  WHEN CLOSING THEN 'Account closure - overdraft repaid'
                                  WHEN M = 3 THEN 'ATM cash deposit ATM' || LPAD(CAST(MOD(ID, 60) AS VARCHAR), 3, '0')
                                  WHEN M = 9 THEN 'Cheque deposit chq ' || LPAD(CAST(MOD(ID * K * 7, 1000000) AS VARCHAR), 6, '0')
                                  WHEN BIZ THEN 'Cash lodgement - takings'
                                  ELSE 'Cash deposit' END
         WHEN 'INTEREST' THEN 'Interest ' || FORMATDATETIME(TS, 'yyyy-MM')
         WHEN 'TRANSFER_IN' THEN CASE WHEN M BETWEEN 4 AND 6 AND BIZ THEN 'Customer remittance INV-' || CAST(10000 + MOD(ID * K, 90000) AS VARCHAR)
                                      WHEN M BETWEEN 4 AND 6 THEN 'SALARY ' || (SELECT N FROM VOL_EMP WHERE I = MOD(ID, 15))
                                      ELSE 'Transfer from ' || CP END
         WHEN 'CARD' THEN CASE WHEN M IN (4, 5) THEN 'ATM withdrawal - ATM' || LPAD(CAST(MOD(ID + K, 60) AS VARCHAR), 3, '0')
                               ELSE 'Card purchase - ' || (SELECT N FROM VOL_MERCH WHERE I = MOD(ID * 3 + K * 7, 30)) END
         WHEN 'WITHDRAWAL' THEN CASE WHEN K = 1 AND BF THEN 'Balance b/f (history before 02/10/2023 archived)'
                                     WHEN K = 1 THEN 'Opening balance (overdrawn)'
                                     WHEN CLOSING THEN 'Account closure - balance paid out'
                                     WHEN M = 8 THEN 'Cash withdrawal'
                                     ELSE 'ATM withdrawal ATM' || LPAD(CAST(MOD(ID + K, 60) AS VARCHAR), 3, '0') END
         WHEN 'TRANSFER_OUT' THEN CASE WHEN BIZ THEN 'Supplier payment batch ' || CAST(MOD(ID * K, 9000) AS VARCHAR)
                                       ELSE 'Transfer to ' || CP END
         WHEN 'EXTERNAL_OUT' THEN 'Payment to ' || CASE WHEN BIZ THEN (SELECT N FROM VOL_CO WHERE I = MOD(ID + K, 40))
                                                         ELSE (SELECT N FROM VOL_MERCH WHERE I = MOD(ID + K, 30)) END
         WHEN 'FEE' THEN 'Monthly maintenance fee'
       END,
       CASE TT WHEN 'CARD' THEN 'CRD' WHEN 'EXTERNAL_OUT' THEN 'EXT' ELSE 'TXN' END
         || LPAD(CAST(ID AS VARCHAR), 8, '0') || LPAD(CAST(K AS VARCHAR), 5, '0'),
       CASE WHEN TT IN ('TRANSFER_IN', 'TRANSFER_OUT') AND NOT (M BETWEEN 4 AND 6) THEN CP END,
       TS,
       CASE CH WHEN 'BRANCH' THEN 'teller' || CAST(1 + MOD(ID + K, 9) AS VARCHAR)
               WHEN 'BATCH' THEN 'system'
               WHEN 'API' THEN CASE WHEN BIZ THEN 'corp-api' ELSE 'online' END
               WHEN 'ACH' THEN 'clearing'
               ELSE 'switch' END,
       CH,
       CASE WHEN TS < DATEADD('DAY', -7, CURRENT_TIMESTAMP) THEN TS END
FROM (
  SELECT q.*,
         CASE WHEN K = 1 OR CLOSING THEN CASE WHEN CLOSING THEN 'BRANCH' WHEN BF THEN 'BATCH' ELSE 'BRANCH' END
              WHEN TT = 'INTEREST' OR TT = 'FEE' THEN 'BATCH'
              WHEN TT = 'CARD' THEN 'API'
              WHEN TT = 'TRANSFER_IN' AND M BETWEEN 4 AND 6 THEN 'ACH'
              WHEN TT IN ('TRANSFER_IN', 'TRANSFER_OUT', 'EXTERNAL_OUT') THEN 'API'
              WHEN TT IN ('DEPOSIT', 'WITHDRAWAL') AND M IN (3, 4, 5) THEN 'ATM'
              ELSE 'BRANCH' END AS CH,
         CASE WHEN TT IN ('TRANSFER_IN', 'TRANSFER_OUT') AND NOT (M BETWEEN 4 AND 6) THEN
           (SELECT v2.ACCOUNT_NUMBER FROM VOL_ACCT v2 WHERE v2.RN = 1 + MOD(q.RN * 7 + K * 131, (SELECT MAX(RN) FROM VOL_ACCT))) END AS CP
  FROM (
    SELECT p.*,
           CASE WHEN K = 1 THEN CASE WHEN B < 0 THEN 'WITHDRAWAL' ELSE 'DEPOSIT' END
                WHEN CLOSING THEN CASE WHEN BP < 0 THEN 'DEPOSIT' ELSE 'WITHDRAWAL' END
                WHEN B > BP THEN CASE WHEN ACCOUNT_TYPE = 'SAVINGS' AND MOD(K, 6) = 0 THEN 'INTEREST'
                                      WHEN B - BP >= 9000 AND MOD(ID + K, 40) <> 0 THEN 'TRANSFER_IN'
                                      WHEN M IN (0, 1, 2, 3, 9) THEN 'DEPOSIT'
                                      ELSE 'TRANSFER_IN' END
                ELSE CASE WHEN BP - B >= 9000 AND MOD(ID + K, 40) <> 0 THEN CASE WHEN BIZ THEN 'EXTERNAL_OUT' ELSE 'TRANSFER_OUT' END
                          WHEN M IN (0, 1, 2, 3) THEN CASE WHEN BIZ THEN 'TRANSFER_OUT' ELSE 'CARD' END
                          WHEN M IN (4, 5) THEN CASE WHEN BIZ OR ACCOUNT_TYPE = 'SAVINGS' THEN 'WITHDRAWAL' ELSE 'CARD' END
                          WHEN M = 8 THEN 'WITHDRAWAL'
                          WHEN M = 6 THEN 'TRANSFER_OUT'
                          WHEN M = 7 THEN 'EXTERNAL_OUT'
                          WHEN BP - B < 40 THEN 'FEE'
                          ELSE CASE WHEN BIZ THEN 'EXTERNAL_OUT' ELSE 'CARD' END END END AS TT
    FROM (
      SELECT v.ID, v.RN, v.ACCOUNT_TYPE, v.BIZ, v.BF, r.X AS K,
             v.STATUS = 'CLOSED' AND r.X = v.N AS CLOSING,
             MOD(v.ID * 31 + r.X * 17, 10) AS M,
             DATEADD('MINUTE', v.SPAN_MIN * (r.X - 1) / v.N + MOD(v.ID * r.X * 31, GREATEST(v.SPAN_MIN / v.N / 2, 1)), v.START_TS) AS TS,
             CASE WHEN v.STATUS = 'CLOSED' AND r.X = v.N THEN 0
                  WHEN v.ACCOUNT_TYPE = 'SAVINGS'
                    THEN ROUND(v.BASE * (1 + 0.4 * SIN(r.X * 0.9 + v.ID * 0.37) + 0.2 * SIN(r.X * 0.23 + v.ID * 0.74)) + v.BASE * 0.002 * r.X, 2)
                  ELSE ROUND(v.BASE * ((CASE WHEN v.OVERDRAFT_LIMIT = 0 THEN 0.8 ELSE 0.6 END) + 0.5 * SIN(r.X * 1.3 + v.ID * 0.37) + 0.25 * SIN(r.X * 0.31 + v.ID * 1.11)), 2)
             END AS B,
             CASE WHEN r.X = 1 THEN 0
                  WHEN v.ACCOUNT_TYPE = 'SAVINGS'
                    THEN ROUND(v.BASE * (1 + 0.4 * SIN((r.X - 1) * 0.9 + v.ID * 0.37) + 0.2 * SIN((r.X - 1) * 0.23 + v.ID * 0.74)) + v.BASE * 0.002 * (r.X - 1), 2)
                  ELSE ROUND(v.BASE * ((CASE WHEN v.OVERDRAFT_LIMIT = 0 THEN 0.8 ELSE 0.6 END) + 0.5 * SIN((r.X - 1) * 1.3 + v.ID * 0.37) + 0.25 * SIN((r.X - 1) * 0.31 + v.ID * 1.11)), 2)
             END AS BP
      FROM VOL_ACCT v JOIN SYSTEM_RANGE(1, 6001) r ON r.X <= v.N
    ) p
    WHERE p.B <> p.BP
  ) q
) t;

-- Book balance = B(N), i.e. the balance after the last ledger row
UPDATE ACCOUNT a SET BALANCE = (
  SELECT CASE WHEN v.STATUS = 'CLOSED' THEN 0
              WHEN v.ACCOUNT_TYPE = 'SAVINGS'
                THEN ROUND(v.BASE * (1 + 0.4 * SIN(v.N * 0.9 + v.ID * 0.37) + 0.2 * SIN(v.N * 0.23 + v.ID * 0.74)) + v.BASE * 0.002 * v.N, 2)
              ELSE ROUND(v.BASE * ((CASE WHEN v.OVERDRAFT_LIMIT = 0 THEN 0.8 ELSE 0.6 END) + 0.5 * SIN(v.N * 1.3 + v.ID * 0.37) + 0.25 * SIN(v.N * 0.31 + v.ID * 1.11)), 2)
         END
  FROM VOL_ACCT v WHERE v.ID = a.ID)
WHERE a.ACCOUNT_NUMBER NOT LIKE '100%';

-- Customer helper -------------------------------------------------------------
CREATE TABLE VOL_CUST AS
SELECT c.ID, c.LAST_NAME IS NULL AS BIZ, c.KYC_STATUS, c.CREATED_DATE,
       UPPER(TRIM(c.FIRST_NAME || ' ' || COALESCE(c.LAST_NAME, ''))) AS EMBOSS,
       (SELECT MIN(a.ID) FROM ACCOUNT a WHERE a.CUSTOMER_ID = c.ID AND a.ACCOUNT_TYPE = 'CURRENT' AND a.STATUS = 'ACTIVE') AS CUR_ID,
       (SELECT MIN(a.ID) FROM ACCOUNT a WHERE a.CUSTOMER_ID = c.ID AND a.ACCOUNT_TYPE = 'SAVINGS' AND a.STATUS = 'ACTIVE') AS SAV_ID
FROM CUSTOMER c
WHERE c.CUSTOMER_NO LIKE 'MF%' OR c.CUSTOMER_NO >= 'C109201';
CREATE UNIQUE INDEX VOL_CUST_ID ON VOL_CUST (ID);

-- Loans ---------------------------------------------------------------------
-- RELIEF20 book was disbursed Jun-Sep 2020 (CBS-1781) and has run off.
INSERT INTO LOAN (LOAN_NUMBER, CUSTOMER_ID, PRODUCT_ID, ACCOUNT_ID, PRINCIPAL, ANNUAL_RATE, TERM_MONTHS, MONTHLY_INSTALLMENT,
                  OUTSTANDING_PRINCIPAL, STATUS, PURPOSE, APPLIED_DATE, APPROVED_BY, DISBURSED_DATE)
SELECT 'LN' || CAST(30000000 + ID AS VARCHAR), ID, (SELECT ID FROM LOAN_PRODUCT WHERE CODE = PC), CUR_ID, P, R, N,
       ROUND(P * (R / 12) * POWER(1 + R / 12, N) / (POWER(1 + R / 12, N) - 1), 2),
       P, 'ACTIVE',
       CASE PC WHEN 'AUTO' THEN 'Vehicle purchase'
               WHEN 'SME' THEN CASE MOD(ID, 4) WHEN 0 THEN 'Working capital' WHEN 1 THEN 'Equipment' WHEN 2 THEN 'Premises fit-out' ELSE 'Stock purchase' END
               WHEN 'RELIEF20' THEN 'COVID-19 business relief'
               ELSE CASE MOD(ID, 5) WHEN 0 THEN 'Debt consolidation' WHEN 1 THEN 'Home improvement' WHEN 2 THEN 'Wedding' WHEN 3 THEN 'Medical' ELSE NULL END END,
       CAST(DATEADD('DAY', -(3 + MOD(ID, 9)), D) AS TIMESTAMP),
       CASE MOD(ID, 4) WHEN 0 THEN 'mgr.osei' WHEN 1 THEN 'mgr.lopez' WHEN 2 THEN 'admin' ELSE 'credit.ops' END,
       D
FROM (
  SELECT ID, CUR_ID, PC,
         CASE PC WHEN 'PERSONAL' THEN 1000 * (2 + MOD(ID * 7, 48))
                 WHEN 'AUTO' THEN 1000 * (8 + MOD(ID * 11, 60))
                 WHEN 'SME' THEN 5000 * (4 + MOD(ID * 13, 46))
                 ELSE 2500 * (2 + MOD(ID, 19)) END AS P,
         CASE PC WHEN 'PERSONAL' THEN CASE WHEN MOD(ID, 11) = 0 THEN 0.0990 ELSE 0.1250 END
                 WHEN 'AUTO' THEN 0.0890 WHEN 'SME' THEN 0.1000 ELSE 0.0350 END AS R,
         CASE PC WHEN 'PERSONAL' THEN 12 + 12 * MOD(ID, 5)
                 WHEN 'AUTO' THEN 36 + 12 * MOD(ID, 4)
                 WHEN 'SME' THEN 24 + 12 * MOD(ID, 6)
                 ELSE 36 END AS N,
         CASE WHEN PC = 'RELIEF20' THEN DATEADD('DAY', MOD(ID, 110), DATE '2020-06-01')
              ELSE GREATEST(DATEADD('DAY', -(20 + MOD(ID * 37, 2150)), CURRENT_DATE), DATE '2020-05-11') END AS D
  FROM (
    SELECT ID, CUR_ID,
           CASE WHEN BIZ AND MOD(ID, 7) = 0 THEN 'RELIEF20' WHEN BIZ THEN 'SME'
                WHEN MOD(ID, 5) = 0 THEN 'AUTO' ELSE 'PERSONAL' END AS PC
    FROM VOL_CUST
    WHERE CUR_ID IS NOT NULL AND KYC_STATUS = 'VERIFIED'
      AND ((BIZ AND MOD(ID, 3) = 0) OR (NOT BIZ AND MOD(ID * 7, 8) = 0))
  ) x
) y;

INSERT INTO LOAN_INSTALLMENT (LOAN_ID, INSTALLMENT_NO, DUE_DATE, PRINCIPAL_DUE, INTEREST_DUE, TOTAL_DUE, LATE_FEE, PAID_AMOUNT, STATUS, PAID_DATE)
SELECT ID, K, DUE, EMI - INTR, INTR, EMI,
       CASE WHEN ST = 'OVERDUE' THEN FEE ELSE 0 END,
       CASE WHEN ST = 'PAID' THEN EMI ELSE 0 END,
       ST,
       CASE WHEN ST = 'PAID' THEN DATEADD('DAY', -MOD(ID + K, 4), DUE) END
FROM (
  SELECT l.ID, r.X AS K, l.MONTHLY_INSTALLMENT AS EMI, p.LATE_FEE AS FEE,
         DATEADD('MONTH', r.X, l.DISBURSED_DATE) AS DUE,
         ROUND((l.PRINCIPAL * POWER(1 + l.ANNUAL_RATE / 12, r.X - 1)
                - l.MONTHLY_INSTALLMENT * (POWER(1 + l.ANNUAL_RATE / 12, r.X - 1) - 1) / (l.ANNUAL_RATE / 12)) * (l.ANNUAL_RATE / 12), 2) AS INTR,
         CASE WHEN DATEADD('MONTH', r.X, l.DISBURSED_DATE) >= CURRENT_DATE THEN 'PENDING'
              WHEN MOD(l.ID, 13) = 0 AND DATEADD('MONTH', r.X, l.DISBURSED_DATE) >= DATEADD('DAY', -95, CURRENT_DATE) THEN 'OVERDUE'
              ELSE 'PAID' END AS ST
  FROM LOAN l
  JOIN LOAN_PRODUCT p ON p.ID = l.PRODUCT_ID
  JOIN SYSTEM_RANGE(1, 84) r ON r.X <= l.TERM_MONTHS
  WHERE l.LOAN_NUMBER LIKE 'LN3%' AND l.STATUS = 'ACTIVE'
) s;

UPDATE LOAN l SET OUTSTANDING_PRINCIPAL = l.PRINCIPAL - COALESCE(
    (SELECT SUM(i.PRINCIPAL_DUE) FROM LOAN_INSTALLMENT i WHERE i.LOAN_ID = l.ID AND i.STATUS = 'PAID'), 0)
WHERE l.LOAN_NUMBER LIKE 'LN3%';

UPDATE LOAN l SET STATUS = 'CLOSED',
    CLOSED_DATE = (SELECT MAX(i.PAID_DATE) FROM LOAN_INSTALLMENT i WHERE i.LOAN_ID = l.ID)
WHERE l.LOAN_NUMBER LIKE 'LN3%' AND l.OUTSTANDING_PRINCIPAL = 0
  AND NOT EXISTS (SELECT 1 FROM LOAN_INSTALLMENT i WHERE i.LOAN_ID = l.ID AND i.STATUS <> 'PAID');

-- Declined applications, and the current approval queue
INSERT INTO LOAN (LOAN_NUMBER, CUSTOMER_ID, PRODUCT_ID, ACCOUNT_ID, PRINCIPAL, ANNUAL_RATE, TERM_MONTHS, MONTHLY_INSTALLMENT,
                  OUTSTANDING_PRINCIPAL, STATUS, PURPOSE, APPLIED_DATE, APPROVED_BY)
SELECT 'LN' || CAST(31000000 + ID AS VARCHAR), ID, (SELECT ID FROM LOAN_PRODUCT WHERE CODE = 'PERSONAL'), CUR_ID,
       1000 * (5 + MOD(ID, 45)), 0.1250, 36,
       ROUND(1000 * (5 + MOD(ID, 45)) * (0.125 / 12) * POWER(1 + 0.125 / 12, 36) / (POWER(1 + 0.125 / 12, 36) - 1), 2),
       1000 * (5 + MOD(ID, 45)),
       CASE WHEN MOD(ID, 211) = 0 THEN 'APPLIED' ELSE 'REJECTED' END,
       CASE MOD(ID, 3) WHEN 0 THEN 'Car repairs' WHEN 1 THEN 'Holiday' ELSE 'Debt consolidation' END,
       CASE WHEN MOD(ID, 211) = 0 THEN DATEADD('HOUR', -MOD(ID, 200), CURRENT_TIMESTAMP)
            ELSE DATEADD('DAY', -MOD(ID * 3, 1500) - 10, CURRENT_TIMESTAMP) END,
       CASE WHEN MOD(ID, 211) = 0 THEN NULL ELSE 'credit.ops' END
FROM VOL_CUST
WHERE CUR_ID IS NOT NULL AND NOT BIZ AND MOD(ID * 7, 8) = 3 AND MOD(ID, 3) = 0;

INSERT INTO APPROVAL_REQUEST (REQUEST_TYPE, ACCOUNT_NUMBER, AMOUNT, PAYLOAD, SUMMARY, MAKER_USERNAME, STATUS, CREATED_AT)
SELECT 'LOAN', a.ACCOUNT_NUMBER, l.PRINCIPAL, '{"loanNumber":"' || l.LOAN_NUMBER || '"}',
       'Loan ' || l.LOAN_NUMBER || ' PERSONAL ' || l.PRINCIPAL,
       CASE MOD(l.ID, 3) WHEN 0 THEN 'teller1' WHEN 1 THEN 'teller2' ELSE 'teller4' END, 'PENDING', l.APPLIED_DATE
FROM LOAN l JOIN ACCOUNT a ON a.ID = l.ACCOUNT_ID
WHERE l.LOAN_NUMBER LIKE 'LN31%' AND l.STATUS = 'APPLIED';

-- Term deposits -------------------------------------------------------------
INSERT INTO TERM_DEPOSIT (DEPOSIT_NUMBER, CUSTOMER_ID, PAYOUT_ACCOUNT_ID, PRINCIPAL, ANNUAL_RATE, TERM_MONTHS, START_DATE,
                          MATURITY_DATE, STATUS, AUTO_RENEW, INTEREST_PAID, CLOSED_DATE)
SELECT 'TD' || CAST(20000000 + ID * 2 + K AS VARCHAR), ID, SAV_ID, P, R, N, S, MAT,
       CASE WHEN MAT >= CURRENT_DATE OR MAT IN (DATE '2023-10-05', DATE '2024-09-12', DATE '2025-11-04', DATE '2026-06-18')
                 OR MAT BETWEEN DATE '2026-09-12' AND DATE '2026-09-20' THEN 'ACTIVE'
            WHEN MOD(ID + K, 23) = 0 THEN 'BROKEN'
            ELSE 'MATURED' END,
       MOD(ID, 4) = 0,
       CASE WHEN MAT >= CURRENT_DATE OR MAT IN (DATE '2023-10-05', DATE '2024-09-12', DATE '2025-11-04', DATE '2026-06-18')
                 OR MAT BETWEEN DATE '2026-09-12' AND DATE '2026-09-20' THEN NULL
            WHEN MOD(ID + K, 23) = 0 THEN ROUND(P * 0.01 * N / 12, 2)
            ELSE ROUND(P * R * N / 12, 2) END,
       CASE WHEN MAT >= CURRENT_DATE OR MAT IN (DATE '2023-10-05', DATE '2024-09-12', DATE '2025-11-04', DATE '2026-06-18')
                 OR MAT BETWEEN DATE '2026-09-12' AND DATE '2026-09-20' THEN NULL
            WHEN MOD(ID + K, 23) = 0 THEN DATEADD('DAY', -MOD(ID, 40) - 1, MAT)
            ELSE MAT END
FROM (
  SELECT ID, SAV_ID, K, P, N,
         CASE N WHEN 3 THEN 0.0300 WHEN 6 THEN 0.0350 WHEN 12 THEN 0.0425 ELSE 0.0450 END AS R,
         S, DATEADD('MONTH', N, S) AS MAT
  FROM (
    SELECT c.ID, c.SAV_ID, r.X AS K,
           1000 * (1 + MOD(c.ID * 7 + r.X, 100)) AS P,
           CASE MOD(c.ID + r.X, 4) WHEN 0 THEN 3 WHEN 1 THEN 6 WHEN 2 THEN 12 ELSE 24 END AS N,
           DATEADD('DAY', -MOD(c.ID * 41 + r.X * 97, 1100), CURRENT_DATE) AS S
    FROM VOL_CUST c JOIN SYSTEM_RANGE(1, 2) r ON r.X <= 1 + CASE WHEN MOD(c.ID, 5) = 0 THEN 1 ELSE 0 END
    WHERE c.SAV_ID IS NOT NULL AND MOD(c.ID * 3, 7) = 0
  ) a
) b;

-- Cards ---------------------------------------------------------------------
INSERT INTO CARD (CARD_NUMBER, ACCOUNT_ID, CARDHOLDER_NAME, EXPIRY, STATUS, DAILY_LIMIT, BLOCK_REASON, ISSUED_DATE)
SELECT '4' || CAST(512000000000000 + ID * 7 AS VARCHAR), CUR_ID, EMBOSS,
       FORMATDATETIME(DATEADD('YEAR', 3, ISS), 'MM/yy'),
       CASE WHEN MOD(ID, 40) = 0 THEN 'BLOCKED' WHEN MOD(ID, 33) = 0 OR ISS > DATEADD('DAY', -10, CURRENT_DATE) THEN 'INACTIVE' ELSE 'ACTIVE' END,
       CASE MOD(ID, 5) WHEN 0 THEN 500 WHEN 4 THEN 2500 WHEN 3 THEN 1500 ELSE 1000 END,
       CASE WHEN MOD(ID, 40) = 0 THEN CASE MOD(ID / 40, 4) WHEN 0 THEN 'Customer: card lost' WHEN 1 THEN 'Customer: card stolen'
                                                          WHEN 2 THEN 'Fraud ops: suspicious activity' ELSE 'Retained by ATM' END END,
       ISS
FROM (
  SELECT ID, CUR_ID, EMBOSS, DATEADD('DAY', -MOD(ID * 53, 1094), CURRENT_DATE) AS ISS
  FROM VOL_CUST WHERE CUR_ID IS NOT NULL AND NOT BIZ AND MOD(ID * 7, 10) < 7
) c;

INSERT INTO CARD_TXN (CARD_ID, AMOUNT, MERCHANT, CHANNEL, RESULT, LEDGER_REFERENCE, CREATED_AT)
SELECT cd.ID, t.AMOUNT,
       CASE WHEN t.DESCRIPTION LIKE 'ATM%' THEN SUBSTRING(t.DESCRIPTION, 18) ELSE SUBSTRING(t.DESCRIPTION, 17) END,
       CASE WHEN t.DESCRIPTION LIKE 'ATM%' THEN 'ATM' ELSE 'POS' END,
       'APPROVED', t.REFERENCE, t.CREATED_AT
FROM ACCT_TXN t JOIN CARD cd ON cd.ACCOUNT_ID = t.ACCOUNT_ID
WHERE t.TXN_TYPE = 'CARD' AND t.CREATED_AT > DATEADD('DAY', -120, CURRENT_TIMESTAMP) AND cd.CARD_NUMBER LIKE '4512%';

INSERT INTO CARD_TXN (CARD_ID, AMOUNT, MERCHANT, CHANNEL, RESULT, DECLINE_REASON, CREATED_AT)
SELECT cd.ID, ROUND(5 + MOD(cd.ID * r.X * 7, 400) + MOD(cd.ID, 100) / 100.0, 2),
       (SELECT N FROM VOL_MERCH WHERE I = MOD(cd.ID + r.X, 30)),
       CASE WHEN MOD(cd.ID + r.X, 4) = 0 THEN 'ATM' ELSE 'POS' END,
       'DECLINED',
       CASE WHEN cd.STATUS <> 'ACTIVE' THEN 'Card not active'
            WHEN MOD(cd.ID + r.X, 3) = 0 THEN 'Daily limit exceeded'
            ELSE 'Insufficient funds' END,
       DATEADD('MINUTE', -MOD(cd.ID * r.X * 131, 172800), CURRENT_TIMESTAMP)
FROM CARD cd JOIN SYSTEM_RANGE(1, 3) r ON r.X <= 1 + MOD(cd.ID, 3)
WHERE cd.CARD_NUMBER LIKE '4512%' AND MOD(cd.ID, 6) = 0;

-- Cards that reached their expiry month have been declining since the 1st
INSERT INTO CARD_TXN (CARD_ID, AMOUNT, MERCHANT, CHANNEL, RESULT, DECLINE_REASON, CREATED_AT)
SELECT cd.ID, ROUND(8 + MOD(cd.ID * r.X * 11, 180) + MOD(cd.ID * 3, 100) / 100.0, 2),
       (SELECT N FROM VOL_MERCH WHERE I = MOD(cd.ID * 3 + r.X, 30)),
       'POS', 'DECLINED', 'Expired card',
       DATEADD('MINUTE', MOD(cd.ID * r.X * 97, GREATEST(DATEDIFF('MINUTE', DATEADD('DAY', 1 - DAY_OF_MONTH(CURRENT_DATE), CURRENT_DATE), CURRENT_TIMESTAMP), 1)),
               CAST(DATEADD('DAY', 1 - DAY_OF_MONTH(CURRENT_DATE), CURRENT_DATE) AS TIMESTAMP))
FROM CARD cd JOIN SYSTEM_RANGE(1, 4) r ON r.X <= 1 + MOD(cd.ID, 4)
WHERE cd.CARD_NUMBER LIKE '4512%' AND cd.STATUS = 'ACTIVE' AND cd.EXPIRY = FORMATDATETIME(CURRENT_DATE, 'MM/yy');

-- Beneficiaries, standing orders, external payments ---------------------------
CREATE TABLE VOL_BANK (I INT PRIMARY KEY, CODE VARCHAR(9));
INSERT INTO VOL_BANK VALUES (0,'123456780'),(1,'987654325'),(2,'526018152'),(3,'908301665'),(4,'131860915'),
 (5,'390996031'),(6,'082462815'),(7,'948219937'),(8,'518190936'),(9,'786579758');

INSERT INTO BENEFICIARY (CUSTOMER_ID, NICKNAME, BANK_CODE, ACCOUNT_NUMBER, ACCOUNT_NAME, CREATED_AT)
SELECT c.ID,
       CASE WHEN c.BIZ THEN 'Supplier ' || r.X ELSE CASE MOD(c.ID + r.X, 6) WHEN 0 THEN 'Landlord' WHEN 1 THEN 'Mum' WHEN 2 THEN 'Car finance'
                                                                    WHEN 3 THEN 'Electric' WHEN 4 THEN 'Savings (other bank)' ELSE NULL END END,
       (SELECT CODE FROM VOL_BANK WHERE I = MOD(c.ID * 3 + r.X, 10)),
       CASE WHEN MOD(c.ID + r.X, 97) = 0 THEN LPAD(CAST(MOD(c.ID * 7, 100000) AS VARCHAR), 5, '0') || '000'
            ELSE LPAD(CAST(MOD(c.ID * 7919 + r.X * 104729, 100000000) AS VARCHAR), 8, '0') END,
       CASE WHEN c.BIZ THEN (SELECT N FROM VOL_CO WHERE I = MOD(c.ID + r.X * 7, 40))
            ELSE (SELECT N FROM VOL_FN WHERE I = MOD(c.ID + r.X * 11, 60)) || ' ' || (SELECT N FROM VOL_LN WHERE I = MOD(c.ID * 3 + r.X, 60)) END,
       DATEADD('DAY', MOD(c.ID * r.X * 13, 900) + 1, c.CREATED_DATE)
FROM VOL_CUST c JOIN SYSTEM_RANGE(1, 6) r ON r.X <= CASE WHEN c.BIZ THEN 6 ELSE 1 + MOD(c.ID, 3) END
WHERE c.CUR_ID IS NOT NULL AND MOD(c.ID, 2) = 0;

UPDATE BENEFICIARY SET CREATED_AT = DATEADD('DAY', -1, CURRENT_TIMESTAMP) WHERE CREATED_AT > CURRENT_TIMESTAMP;

INSERT INTO STANDING_ORDER (FROM_ACCOUNT_ID, BENEFICIARY_ID, AMOUNT, REFERENCE, DAY_OF_MONTH, NEXT_RUN_DATE, LAST_RUN_DATE,
                            FAILURE_COUNT, STATUS, CREATED_BY)
SELECT c.CUR_ID, b.ID, 25 * (2 + MOD(b.ID, 60)),
       COALESCE(b.NICKNAME, 'SO') || ' ' || CAST(MOD(b.ID, 1000) AS VARCHAR),
       DOM,
       CASE WHEN DOM >= DAY_OF_MONTH(CURRENT_DATE) THEN DATEADD('DAY', DOM - DAY_OF_MONTH(CURRENT_DATE), CURRENT_DATE)
            ELSE DATEADD('MONTH', 1, DATEADD('DAY', DOM - DAY_OF_MONTH(CURRENT_DATE), CURRENT_DATE)) END,
       CASE WHEN DOM < DAY_OF_MONTH(CURRENT_DATE) THEN DATEADD('DAY', DOM - DAY_OF_MONTH(CURRENT_DATE), CURRENT_DATE)
            ELSE DATEADD('MONTH', -1, DATEADD('DAY', DOM - DAY_OF_MONTH(CURRENT_DATE), CURRENT_DATE)) END,
       CASE WHEN MOD(b.ID, 29) = 0 THEN 3 WHEN MOD(b.ID, 11) = 0 THEN 1 ELSE 0 END,
       CASE WHEN MOD(b.ID, 29) = 0 THEN 'FAILED' WHEN MOD(b.ID, 17) = 0 THEN 'CANCELLED' ELSE 'ACTIVE' END,
       'online'
FROM (SELECT b0.*, 1 + MOD(b0.ID * 7, 28) AS DOM FROM BENEFICIARY b0) b
JOIN VOL_CUST c ON c.ID = b.CUSTOMER_ID
WHERE MOD(b.ID, 3) = 0;

INSERT INTO EXTERNAL_PAYMENT (PAYMENT_REF, REQUEST_ID, ACCOUNT_ID, BANK_CODE, BENEFICIARY_ACCOUNT, BENEFICIARY_NAME, AMOUNT, FEE,
                              REFERENCE, STATUS, RETURN_REASON, CREATED_BY, CREATED_AT, SENT_AT, COMPLETED_AT)
SELECT 'EXP' || CAST(700000000000 + ID * 10 + K AS VARCHAR),
       CASE WHEN MOD(ID + K, 3) = 0 THEN NULL ELSE LOWER(CAST(RANDOM_UUID() AS VARCHAR)) END,
       CUR_ID, BANK_CODE, ACCOUNT_NUMBER, ACCOUNT_NAME,
       ROUND(20 + MOD(ID * K * 37, 2500) + MOD(ID + K, 100) / 100.0, 2), 1.50,
       CASE MOD(ID + K, 4) WHEN 0 THEN 'INV ' || CAST(1000 + MOD(ID * K, 9000) AS VARCHAR) WHEN 1 THEN 'Rent' WHEN 2 THEN NULL ELSE 'Thanks' END,
       CASE WHEN ACCOUNT_NUMBER LIKE '%000' THEN 'RETURNED' ELSE 'SETTLED' END,
       CASE WHEN ACCOUNT_NUMBER LIKE '%000' THEN 'R02 Account closed' END,
       CASE WHEN BIZ THEN 'corp-api' ELSE 'online' END,
       TS, DATEADD('MINUTE', 2, TS), DATEADD('MINUTE', 5, TS)
FROM (
  SELECT b.ID, r.X AS K, c.CUR_ID, c.BIZ, b.BANK_CODE, b.ACCOUNT_NUMBER, b.ACCOUNT_NAME,
         GREATEST(DATEADD('MINUTE', -MOD(b.ID * 7919 + r.X * 104729, 525600) - 30, CURRENT_TIMESTAMP),
                  DATEADD('HOUR', 1, b.CREATED_AT)) AS TS
  FROM BENEFICIARY b
  JOIN VOL_CUST c ON c.ID = b.CUSTOMER_ID
  JOIN SYSTEM_RANGE(1, 8) r ON r.X <= 1 + MOD(b.ID, 8)
) p
WHERE TS < DATEADD('MINUTE', -20, CURRENT_TIMESTAMP);

-- Retried API calls that went through twice (client re-sent while the first was in flight)
INSERT INTO EXTERNAL_PAYMENT (PAYMENT_REF, REQUEST_ID, ACCOUNT_ID, BANK_CODE, BENEFICIARY_ACCOUNT, BENEFICIARY_NAME, AMOUNT, FEE,
                              REFERENCE, STATUS, RETURN_REASON, CREATED_BY, CREATED_AT, SENT_AT, COMPLETED_AT)
SELECT 'EXP' || CAST(710000000000 + ID AS VARCHAR), REQUEST_ID, ACCOUNT_ID, BANK_CODE, BENEFICIARY_ACCOUNT, BENEFICIARY_NAME,
       AMOUNT, FEE, REFERENCE, STATUS, RETURN_REASON, CREATED_BY,
       DATEADD('SECOND', 20 + MOD(ID, 70), CREATED_AT), DATEADD('SECOND', 20 + MOD(ID, 70), SENT_AT), DATEADD('SECOND', 20 + MOD(ID, 70), COMPLETED_AT)
FROM EXTERNAL_PAYMENT
WHERE PAYMENT_REF LIKE 'EXP7%' AND REQUEST_ID IS NOT NULL AND CREATED_BY = 'corp-api' AND STATUS = 'SETTLED' AND MOD(ID, 157) = 0;

-- Holds -----------------------------------------------------------------------
INSERT INTO ACCOUNT_HOLD (ACCOUNT_ID, AMOUNT, HOLD_TYPE, REASON, STATUS, PLACED_BY, PLACED_AT, EXPIRY_DATE, RELEASED_BY, RELEASED_AT)
SELECT ID, AMT, HT, RSN, ST,
       CASE WHEN HT = 'LEGAL' THEN 'admin' ELSE 'teller' || CAST(1 + MOD(ID, 9) AS VARCHAR) END,
       PA,
       CASE WHEN HT = 'MANUAL' AND MOD(ID, 3) = 0 THEN CAST(DATEADD('DAY', 7, PA) AS DATE) END,
       CASE WHEN ST = 'RELEASED' THEN CASE WHEN HT = 'LEGAL' THEN 'admin' ELSE 'teller' || CAST(1 + MOD(ID * 3, 9) AS VARCHAR) END END,
       CASE WHEN ST = 'RELEASED' THEN DATEADD('DAY', 3 + MOD(ID, 60), PA) END
FROM (
  SELECT v.ID,
         ROUND(v.BASE * (0.25 + MOD(v.ID, 50) / 100.0), 2) AS AMT,
         CASE WHEN MOD(v.ID, 3) = 0 THEN 'LEGAL' ELSE 'MANUAL' END AS HT,
         CASE WHEN MOD(v.ID, 3) = 0 THEN CASE MOD(v.ID / 3, 3)
                   WHEN 0 THEN 'Garnishee order CV-' || CAST(2024 + MOD(v.ID, 3) AS VARCHAR) || '-' || LPAD(CAST(MOD(v.ID * 7, 10000) AS VARCHAR), 4, '0') || ' (County Court)'
                   WHEN 1 THEN 'Tax levy notice LV-' || LPAD(CAST(MOD(v.ID * 13, 100000) AS VARCHAR), 5, '0')
                   ELSE 'Child support order CS-' || LPAD(CAST(MOD(v.ID * 11, 100000) AS VARCHAR), 5, '0') END
              ELSE CASE MOD(v.ID, 4)
                   WHEN 0 THEN 'Cheque deposit - funds not yet cleared'
                   WHEN 1 THEN 'Fraud ops review FRD-' || CAST(2000 + MOD(v.ID, 900) AS VARCHAR)
                   WHEN 2 THEN 'Signature mismatch - branch to contact customer'
                   ELSE 'Deceased customer - awaiting probate documents' END END AS RSN,
         CASE WHEN MOD(v.ID * 7, 5) < 2 THEN 'ACTIVE' ELSE 'RELEASED' END AS ST,
         DATEADD('MINUTE', -MOD(v.ID * 7919, 576000) - 60, CURRENT_TIMESTAMP) AS PA
  FROM VOL_ACCT v
  WHERE MOD(v.ID, 37) = 0 AND v.STATUS = 'ACTIVE'
) h;

UPDATE ACCOUNT_HOLD SET RELEASED_AT = DATEADD('HOUR', -1, CURRENT_TIMESTAMP) WHERE RELEASED_AT > CURRENT_TIMESTAMP;

-- AML -------------------------------------------------------------------------
INSERT INTO AML_ALERT (ACCOUNT_NUMBER, RULE, AMOUNT, DETAILS, STATUS, REVIEWED_BY, CREATED_AT, REVIEWED_AT)
SELECT a.ACCOUNT_NUMBER, 'LARGE_CASH', t.AMOUNT,
       CASE WHEN t.TXN_TYPE = 'DEPOSIT' THEN 'Cash deposit ' ELSE 'Cash withdrawal ' END || t.REFERENCE || ' at or above reporting threshold',
       CASE WHEN t.CREATED_AT > DATEADD('DAY', -45, CURRENT_TIMESTAMP) THEN 'OPEN'
            WHEN MOD(t.ID, 9) = 0 THEN 'ESCALATED' ELSE 'CLEARED' END,
       CASE WHEN t.CREATED_AT > DATEADD('DAY', -45, CURRENT_TIMESTAMP) THEN NULL
            WHEN MOD(t.ID, 2) = 0 THEN 'compliance1' ELSE 'compliance2' END,
       t.CREATED_AT,
       CASE WHEN t.CREATED_AT > DATEADD('DAY', -45, CURRENT_TIMESTAMP) THEN NULL ELSE DATEADD('DAY', 1 + MOD(t.ID, 20), t.CREATED_AT) END
FROM ACCT_TXN t JOIN ACCOUNT a ON a.ID = t.ACCOUNT_ID
WHERE t.CHANNEL = 'BRANCH' AND t.TXN_TYPE IN ('DEPOSIT', 'WITHDRAWAL') AND t.AMOUNT >= 10000
  AND t.DESCRIPTION NOT LIKE 'Balance b/f%' AND t.DESCRIPTION NOT LIKE 'Opening%' AND a.ACCOUNT_NUMBER NOT LIKE '100%';

-- Maker-checker history and today's queue -------------------------------------
INSERT INTO APPROVAL_REQUEST (REQUEST_TYPE, ACCOUNT_NUMBER, AMOUNT, PAYLOAD, SUMMARY, MAKER_USERNAME, CHECKER_USERNAME, STATUS,
                              DECISION_COMMENT, CREATED_AT, DECIDED_AT)
SELECT CASE WHEN MOD(v.ID, 2) = 0 THEN 'LARGE_WITHDRAWAL' ELSE 'OVERDRAFT_CHANGE' END,
       v.ACCOUNT_NUMBER,
       CASE WHEN MOD(v.ID, 2) = 0 THEN 10000 + MOD(v.ID * 7, 40) * 500 ELSE 500 * (1 + MOD(v.ID, 20)) END,
       CASE WHEN MOD(v.ID, 2) = 0
            THEN '{"accountNumber":"' || v.ACCOUNT_NUMBER || '","amount":' || CAST(10000 + MOD(v.ID * 7, 40) * 500 AS VARCHAR) || '.0,"remarks":"Cash withdrawal","channel":"BRANCH"}'
            ELSE '{"accountNumber":"' || v.ACCOUNT_NUMBER || '","limit":' || CAST(500 * (1 + MOD(v.ID, 20)) AS VARCHAR) || '}' END,
       CASE WHEN MOD(v.ID, 2) = 0 THEN 'Withdrawal ' || CAST(10000 + MOD(v.ID * 7, 40) * 500 AS VARCHAR) || '.00 from ' || v.ACCOUNT_NUMBER
            ELSE 'Overdraft limit ' || v.ACCOUNT_NUMBER || ' -> ' || CAST(500 * (1 + MOD(v.ID, 20)) AS VARCHAR) END,
       'teller' || CAST(1 + MOD(v.ID, 9) AS VARCHAR),
       CASE WHEN v.LIVE THEN NULL WHEN MOD(v.ID, 3) = 0 THEN 'admin' ELSE 'mgr.osei' END,
       CASE WHEN v.LIVE THEN 'PENDING' WHEN MOD(v.ID, 7) = 0 THEN 'REJECTED' ELSE 'APPROVED' END,
       CASE WHEN v.LIVE THEN NULL WHEN MOD(v.ID, 7) = 0 THEN CASE MOD(v.ID, 3) WHEN 0 THEN 'ID not verified' WHEN 1 THEN 'Customer did not confirm' ELSE 'Exceeds policy' END END,
       v.TS,
       CASE WHEN v.LIVE THEN NULL ELSE DATEADD('MINUTE', 5 + MOD(v.ID, 240), v.TS) END
FROM (
  SELECT ID, ACCOUNT_NUMBER, MOD(ID, 427) = 0 AS LIVE,
         CASE WHEN MOD(ID, 427) = 0 THEN DATEADD('MINUTE', -MOD(ID, 2880) - 30, CURRENT_TIMESTAMP)
              ELSE DATEADD('MINUTE', -MOD(ID * 7919, 1500000) - 3000, CURRENT_TIMESTAMP) END AS TS
  FROM VOL_ACCT
  WHERE STATUS = 'ACTIVE' AND ((ACCOUNT_TYPE = 'CURRENT' AND MOD(ID, 11) = 0) OR MOD(ID, 61) = 0)
) v;

-- Audit trail (branch activity, last 180 days) ---------------------------------
INSERT INTO AUDIT_LOG (ACTION, ENTITY_TYPE, ENTITY_ID, USERNAME, DETAILS, TIMESTAMP)
SELECT t.TXN_TYPE, 'ACCOUNT', t.ACCOUNT_ID, t.CREATED_BY,
       CASE WHEN t.TXN_TYPE = 'DEPOSIT' THEN 'Deposit of ' || CAST(t.AMOUNT AS VARCHAR) || ' to ' ELSE 'Withdrawal of ' || CAST(t.AMOUNT AS VARCHAR) || ' from ' END
         || a.ACCOUNT_NUMBER || ' ref ' || t.REFERENCE,
       t.CREATED_AT
FROM ACCT_TXN t JOIN ACCOUNT a ON a.ID = t.ACCOUNT_ID
WHERE t.CHANNEL = 'BRANCH' AND t.TXN_TYPE IN ('DEPOSIT', 'WITHDRAWAL') AND t.CREATED_AT > DATEADD('DAY', -180, CURRENT_TIMESTAMP)
  AND a.ACCOUNT_NUMBER NOT LIKE '100%';

INSERT INTO AUDIT_LOG (ACTION, ENTITY_TYPE, ENTITY_ID, USERNAME, DETAILS, TIMESTAMP)
SELECT 'APPROVAL_' || r.STATUS, 'APPROVAL', r.ID, r.CHECKER_USERNAME,
       r.REQUEST_TYPE || CASE WHEN r.STATUS = 'APPROVED' THEN ' by ' || r.CHECKER_USERNAME ELSE ': ' || r.DECISION_COMMENT END,
       r.DECIDED_AT
FROM APPROVAL_REQUEST r WHERE r.STATUS IN ('APPROVED', 'REJECTED') AND r.DECIDED_AT IS NOT NULL;

-- Batch history -----------------------------------------------------------------
INSERT INTO EOD_RUN (BUSINESS_DATE, TRANSACTIONS_POSTED, TOTAL_DEBITS, TOTAL_CREDITS, STARTED_AT, COMPLETED_AT, RUN_BY)
SELECT D, CNT, AMT, AMT,
       DATEADD('MINUTE', 30, DATEADD('HOUR', 23, CAST(D AS TIMESTAMP))),
       DATEADD('SECOND', 40 + CNT / 12, DATEADD('MINUTE', 30, DATEADD('HOUR', 23, CAST(D AS TIMESTAMP)))),
       'system'
FROM (
  SELECT CAST(CREATED_AT AS DATE) AS D, COUNT(*) AS CNT, SUM(AMOUNT) AS AMT
  FROM ACCT_TXN
  WHERE GL_POSTED_AT IS NOT NULL AND CREATED_AT >= TIMESTAMP '2023-10-05 00:00:00'
  GROUP BY CAST(CREATED_AT AS DATE)
) d
WHERE D NOT BETWEEN DATE '2026-09-12' AND DATE '2026-09-20';

INSERT INTO INTEREST_RUN (PERIOD, STARTED_AT, COMPLETED_AT, ACCOUNTS_PROCESSED, TOTAL_INTEREST, TRIGGERED_BY)
SELECT FORMATDATETIME(DATEADD('MONTH', -1, M), 'yyyy-MM'),
       DATEADD('MINUTE', 5, CAST(M AS TIMESTAMP)),
       DATEADD('SECOND', 2 + N / 40, DATEADD('MINUTE', 5, CAST(M AS TIMESTAMP))),
       N, ROUND(N * (14.2 + MOD(DAY_OF_YEAR(M), 9) / 3.0), 2), 'system'
FROM (
  SELECT M, (SELECT COUNT(*) FROM ACCOUNT a WHERE a.ACCOUNT_TYPE = 'SAVINGS' AND a.OPENED_DATE < M) AS N
  FROM (SELECT DATEADD('MONTH', X, DATE '2016-06-01') AS M FROM SYSTEM_RANGE(0, 130)) s
  WHERE M <= CURRENT_DATE
) m
WHERE FORMATDATETIME(DATEADD('MONTH', -1, M), 'yyyy-MM') NOT IN ('2025-12', '2026-01');

-- Clean up ----------------------------------------------------------------------
DROP TABLE VOL_FN;
DROP TABLE VOL_LN;
DROP TABLE VOL_CO;
DROP TABLE VOL_MERCH;
DROP TABLE VOL_EMP;
DROP TABLE VOL_BANK;
DROP TABLE VOL_CUST;
DROP TABLE VOL_ACCT;
