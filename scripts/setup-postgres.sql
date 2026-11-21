-- =============================================================================
-- WinCRM — PostgreSQL (pgAdmin uchun)
-- =============================================================================
-- QADAM A — postgres (yoki superuser) bazasiga ulaning → Query Tool
-- CHANGE_ME_DB_PASSWORD ni o'zingizning kuchli parolingizga almashtiring
-- (shu parol VDS dagi .env → DB_PASSWORD bilan bir xil bo'lsin).
-- =============================================================================

DO $$
BEGIN
  IF NOT EXISTS (SELECT FROM pg_roles WHERE rolname = 'wincrm') THEN
    CREATE ROLE wincrm LOGIN PASSWORD 'CHANGE_ME_DB_PASSWORD';
  ELSE
    ALTER ROLE wincrm WITH LOGIN PASSWORD 'CHANGE_ME_DB_PASSWORD';
  END IF;
END
$$;

-- Bazani faqat bir marta yarating (agar allaqachon bo'lsa — xato chiqishi mumkin, e'tiborsiz qoldiring):
CREATE DATABASE wincrm_db
  WITH OWNER = wincrm
       ENCODING = 'UTF8'
       TEMPLATE = template0;

GRANT ALL PRIVILEGES ON DATABASE wincrm_db TO wincrm;

-- =============================================================================
-- QADAM B — pgAdmin da Databases → wincrm_db ni oching → Query Tool
-- (endi bog'lanish wincrm_db ga qaratilgan bo'lishi kerak)
-- =============================================================================

GRANT ALL ON SCHEMA public TO wincrm;
ALTER SCHEMA public OWNER TO wincrm;
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT ALL ON TABLES TO wincrm;
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT ALL ON SEQUENCES TO wincrm;

-- Tekshiruv:
-- SELECT current_database(), current_user;
-- JDBC URL: jdbc:postgresql://127.0.0.1:5432/wincrm_db
