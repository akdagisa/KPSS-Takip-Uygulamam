-- =====================================================================
-- V3: Takvim, kilometre taşları ve raporlar için konu tamamlanma zamanı
-- =====================================================================

CREATE TABLE calendar_event (
    id                  BIGSERIAL PRIMARY KEY,
    user_id             BIGINT       NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    title               VARCHAR(200) NOT NULL,
    category            VARCHAR(30)  NOT NULL CHECK (category IN (
                            'KPSS', 'UNIVERSITY_EXAM', 'GRADUATION', 'PROJECT_DEADLINE',
                            'INTERNSHIP', 'APPLICATION', 'OFFICIAL_ANNOUNCEMENT', 'OTHER')),
    start_date          DATE         NOT NULL,
    end_date            DATE,                 -- çok günlü etkinlik (staj, başvuru dönemi)
    start_time          TIME,
    description         TEXT,
    -- Resmî bilgi alanları
    is_official         BOOLEAN      NOT NULL DEFAULT FALSE,
    source_url          VARCHAR(500),
    published_on        DATE,                 -- duyurunun yayın tarihi
    verification_status VARCHAR(20)  NOT NULL DEFAULT 'UNVERIFIED'
                        CHECK (verification_status IN ('UNVERIFIED', 'VERIFIED')),
    verified_on         DATE,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT ck_event_range CHECK (end_date IS NULL OR end_date >= start_date),
    -- Kaynağı olmayan bir tarih "doğrulandı" olamaz: kural DB seviyesinde de garanti.
    CONSTRAINT ck_event_verified_needs_source CHECK (
        verification_status = 'UNVERIFIED' OR (source_url IS NOT NULL AND verified_on IS NOT NULL)
    ),
    CONSTRAINT ck_event_source_url CHECK (source_url IS NULL OR source_url ~* '^https?://')
);
CREATE INDEX ix_event_user_date ON calendar_event (user_id, start_date);

CREATE TABLE milestone (
    id           BIGSERIAL PRIMARY KEY,
    user_id      BIGINT       NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    title        VARCHAR(200) NOT NULL,
    target_date  DATE         NOT NULL,
    description  TEXT,
    completed_on DATE,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX ix_milestone_user_date ON milestone (user_id, target_date);

-- Raporlardaki "bu dönem tamamlanan konular" için. Mevcut COMPLETED konular için tarih BİLİNMİYOR:
-- tahmin üretmek yerine NULL bırakıyoruz (rapor bunları "tarihi bilinmiyor" olarak ele alır).
ALTER TABLE topic ADD COLUMN completed_at TIMESTAMPTZ;
