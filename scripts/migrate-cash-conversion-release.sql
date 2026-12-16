-- =============================================================================
-- WinCRM — cash conversion + investor → kassa o'tkazmalar
-- =============================================================================
-- Tavsiya: avval yangi JAR ni ishga tushiring (ddl-auto=update jadvallarni
-- yaratadi), keyin shu skriptni qayta ishga tushiring — ustun/index to'ldiradi.
-- Idempotent.
-- =============================================================================

-- 1) Import xarajat turi: visible (jadval bo'lsa)
DO $$
BEGIN
  IF to_regclass('public.import_expense_types') IS NOT NULL THEN
    ALTER TABLE import_expense_types
      ADD COLUMN IF NOT EXISTS visible boolean NOT NULL DEFAULT true;
    UPDATE import_expense_types SET visible = true WHERE visible IS NULL;
  ELSE
    RAISE NOTICE 'import_expense_types yo''q — ddl-auto dan keyin qayta ishga tushiring';
  END IF;
END $$;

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

-- 3) Investordan kassaga o'tkazma (faqat investor_incomes mavjud bo'lsa)
DO $$
BEGIN
  IF to_regclass('public.investor_incomes') IS NULL THEN
    RAISE NOTICE 'investor_incomes yo''q — avval JAR ni ishga tushiring (ddl-auto), keyin qayta';
    RETURN;
  END IF;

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
END $$;

-- 4) App DB useriga huquq (migratsiya postgres bilan ishlatilganda majburiy)
-- DB_USERNAME ni .env dan oling (odatda wincrm)
DO $$
DECLARE
  app_user text := 'wincrm';
BEGIN
  IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = app_user) THEN
    IF to_regclass('public.cash_conversions') IS NOT NULL THEN
      EXECUTE format('ALTER TABLE cash_conversions OWNER TO %I', app_user);
      EXECUTE format('GRANT ALL ON TABLE cash_conversions TO %I', app_user);
      EXECUTE format('GRANT USAGE, SELECT ON SEQUENCE cash_conversions_id_seq TO %I', app_user);
    END IF;
    IF to_regclass('public.investor_cash_releases') IS NOT NULL THEN
      EXECUTE format('ALTER TABLE investor_cash_releases OWNER TO %I', app_user);
      EXECUTE format('GRANT ALL ON TABLE investor_cash_releases TO %I', app_user);
      EXECUTE format('GRANT USAGE, SELECT ON SEQUENCE investor_cash_releases_id_seq TO %I', app_user);
    END IF;
  ELSE
    RAISE NOTICE 'DB role % topilmadi — GRANT ni qo''lda qiling', app_user;
  END IF;
END $$;
