-- =====================================================================
-- V5: Giriş (kullanıcı adı + şifre) ve oturumlar
-- =====================================================================

-- Şifrenin kendisi hiçbir yerde saklanmaz; yalnızca geri çevrilemeyen BCrypt özeti.
-- NULL = henüz şifre belirlenmedi (KPSS-Sifre.bat ile belirlenir); bu durumda kimse giriş yapamaz.
ALTER TABLE app_user
    ADD COLUMN username      VARCHAR(50),
    ADD COLUMN password_hash VARCHAR(100);

ALTER TABLE app_user
    ADD CONSTRAINT ck_app_user_username CHECK (username ~ '^[a-z0-9._-]{3,50}$'),
    ADD CONSTRAINT ck_app_user_login CHECK ((username IS NULL) = (password_hash IS NULL));
CREATE UNIQUE INDEX ux_app_user_username ON app_user (username);

-- Açık oturumlar veritabanında durur: sunucu yeniden başlasa da tekrar giriş gerekmez.
-- Tablolar Spring Session 3.5'in resmî PostgreSQL şemasıdır (schema-postgresql.sql).
CREATE TABLE spring_session (
    primary_id            CHAR(36) NOT NULL,
    session_id            CHAR(36) NOT NULL,
    creation_time         BIGINT   NOT NULL,
    last_access_time      BIGINT   NOT NULL,
    max_inactive_interval INT      NOT NULL,
    expiry_time           BIGINT   NOT NULL,
    principal_name        VARCHAR(100),
    CONSTRAINT spring_session_pk PRIMARY KEY (primary_id)
);
CREATE UNIQUE INDEX spring_session_ix1 ON spring_session (session_id);
CREATE INDEX spring_session_ix2 ON spring_session (expiry_time);
CREATE INDEX spring_session_ix3 ON spring_session (principal_name);

CREATE TABLE spring_session_attributes (
    session_primary_id CHAR(36)     NOT NULL,
    attribute_name     VARCHAR(200) NOT NULL,
    attribute_bytes    BYTEA        NOT NULL,
    CONSTRAINT spring_session_attributes_pk PRIMARY KEY (session_primary_id, attribute_name),
    CONSTRAINT spring_session_attributes_fk FOREIGN KEY (session_primary_id)
        REFERENCES spring_session (primary_id) ON DELETE CASCADE
);
