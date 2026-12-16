-- =============================================================================
-- WinCRM — cash conversion + investor → kassa o'tkazmalar
-- =============================================================================
-- Ishlatish (pgAdmin / psql, wincrm_db ga ulangan holda):
--   psql -U wincrm -d wincrm_db -f scripts/migrate-cash-conversion-release.sql
--
-- Eslatma: prodda ddl-auto=update ham jadvallarni yaratishi mumkin.
-- Bu skript idempotent (IF NOT EXISTS) — oldindan qo'lda ishlatish xavfsiz.
-- Oldin backup tavsiya etiladi:
--   sudo -u postgres pg_dump wincrm_db > /root/wincrm_db-$(date +%F).sql
-- =============================================================================

-- 1) Import xarajat turi: Faol (visible) — agar ustun yo'q bo'lsa
ALTER TABLE import_expense_types
  ADD COLUMN IF NOT EXISTS visible boolean NOT NULL DEFAULT true;

UPDATE import_expense_types SET visible = true WHERE visible IS NULL;

-- 2) Kassalar orasida konversiya
CREATE TABLE IF NOT EXISTS cash_conversions (
  id                  bigserial PRIMARY KEY,
  created_at          timestamp,
  updated_at          timestamp,
  status              varchar(255) NOT NULL,
  created_username    varchar(255),
  created_user_id     bigint,
  filial_id           bigint REFERENCES filials (id),
  from_payment_type_id bigint NOT NULL REFERENCES payment_types (id),
  to_payment_type_id   bigint NOT NULL REFERENCES payment_types (id),
  from_amount         numeric(38, 2) NOT NULL,
  to_amount           numeric(38, 2) NOT NULL,
  from_currency       varchar(3) NOT NULL DEFAULT 'UZS',
  to_currency         varchar(3) NOT NULL DEFAULT 'UZS',
  exchange_rate       numeric(19, 4),
  reason              varchar(500) NOT NULL,
  conversion_date     date NOT NULL,
  created_by_id       bigint REFERENCES _users (id),
  cash_source         varchar(20) NOT NULL DEFAULT 'OPERATIONAL'
);

CREATE INDEX IF NOT EXISTS idx_cash_conversions_filial_date
  ON cash_conversions (filial_id, conversion_date);

CREATE INDEX IF NOT EXISTS idx_cash_conversions_cash_source_date
  ON cash_conversions (cash_source, conversion_date);

-- 3) Investordan Operatsion / Rahbar kassaga o'tkazma
CREATE TABLE IF NOT EXISTS investor_cash_releases (
  id                  bigserial PRIMARY KEY,
  created_at          timestamp,
  updated_at          timestamp,
  status              varchar(255) NOT NULL,
  created_username    varchar(255),
  created_user_id     bigint,
  filial_id           bigint REFERENCES filials (id),
  investor_income_id  bigint NOT NULL REFERENCES investor_incomes (id),
  payment_type_id     bigint NOT NULL REFERENCES payment_types (id),
  amount              numeric(38, 2) NOT NULL,
  currency            varchar(3) NOT NULL DEFAULT 'UZS',
  target_cash_source  varchar(20) NOT NULL,
  release_date        date NOT NULL,
  note                varchar(500),
  created_by_id       bigint REFERENCES _users (id)
);

CREATE INDEX IF NOT EXISTS idx_investor_cash_releases_filial_date
  ON investor_cash_releases (filial_id, release_date);

CREATE INDEX IF NOT EXISTS idx_investor_cash_releases_income
  ON investor_cash_releases (investor_income_id);

-- Tekshiruv:
-- SELECT 'cash_conversions' AS t, count(*) FROM cash_conversions
-- UNION ALL
-- SELECT 'investor_cash_releases', count(*) FROM investor_cash_releases;
-- SELECT column_name FROM information_schema.columns
--   WHERE table_name = 'import_expense_types' AND column_name = 'visible';
