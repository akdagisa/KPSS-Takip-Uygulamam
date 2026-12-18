-- =====================================================================
-- V2: Tekrar sistemi (aralıklı tekrar / spaced repetition)
-- V1'i DEĞİŞTİRMİYORUZ: uygulanmış bir migration'ı düzenlemek, onu çalıştırmış her veritabanında
-- checksum hatasına yol açar. Şema değişikliği her zaman yeni bir versiyonla yapılır.
-- =====================================================================

-- Konunun tekrar döngüsünde kaçıncı aşamada olduğu (0 = henüz tekrar edilmedi).
ALTER TABLE topic ADD COLUMN review_stage INT NOT NULL DEFAULT 0 CHECK (review_stage >= 0);

CREATE TABLE topic_review (
    id          BIGSERIAL PRIMARY KEY,
    topic_id    BIGINT      NOT NULL REFERENCES topic (id) ON DELETE CASCADE,
    reviewed_on DATE        NOT NULL,
    -- 1-5: tekrar ne kadar kolaydı. <=2 ise döngü başa döner.
    quality     INT         NOT NULL CHECK (quality BETWEEN 1 AND 5),
    -- Tekrardan SONRA ulaşılan aşama ve planlanan sonraki tarih (geçmişi denetlenebilir kılmak için).
    stage_after INT         NOT NULL CHECK (stage_after >= 0),
    next_review_on DATE     NOT NULL,
    notes       TEXT,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX ix_topic_review_topic ON topic_review (topic_id, reviewed_on);
