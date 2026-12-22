-- =====================================================================
-- V6: Birden fazla hesap (davet ve şifre yenileme kodları)
-- Yalnızca yeni tablo eklenir; mevcut kayıtlara dokunulmaz.
-- =====================================================================

-- Kodun kendisi saklanmaz, yalnızca SHA-256 özeti. Kullanılan kod silinir (tek kullanımlık).
CREATE TABLE account_code (
    id         BIGSERIAL PRIMARY KEY,
    kind       VARCHAR(10) NOT NULL CHECK (kind IN ('INVITE', 'RESET')),
    code_hash  VARCHAR(64) NOT NULL UNIQUE,
    user_id    BIGINT REFERENCES app_user (id) ON DELETE CASCADE,   -- RESET: şifresi yenilenecek hesap
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_account_code_user CHECK ((kind = 'RESET') = (user_id IS NOT NULL))
);
