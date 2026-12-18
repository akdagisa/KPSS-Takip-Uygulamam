-- =====================================================================
-- V4: Günün sözü (motivasyon kartı)
-- Ayetler, kaynağı bilinen özlü sözler ve atasözleri. Kullanıcı kendi sözünü ekleyebilir,
-- hazır sözleri kapatabilir (silinmez), türleri ayarlardan açıp kapatabilir.
-- =====================================================================

CREATE TABLE quote (
    id          BIGSERIAL PRIMARY KEY,
    user_id     BIGINT       NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    sort_order  INT          NOT NULL,              -- günün sözü bu sırayla döner
    category    VARCHAR(20)  NOT NULL CHECK (category IN ('AYET', 'SOZ', 'ATASOZU')),
    text        VARCHAR(600) NOT NULL CHECK (length(trim(text)) > 0),
    source      VARCHAR(200) NOT NULL CHECK (length(trim(source)) > 0),  -- kaynaksız söz olmaz
    is_builtin  BOOLEAN      NOT NULL DEFAULT FALSE,  -- hazır söz: silinemez, yalnızca kapatılır
    active      BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_quote_user_text UNIQUE (user_id, text)
);
CREATE INDEX ix_quote_user_order ON quote (user_id, sort_order);

-- Hangi türler gösterilsin? Virgülle ayrılmış liste. Kod tarafında doğrulanır.
ALTER TABLE user_settings
    ADD COLUMN quote_categories VARCHAR(60) NOT NULL DEFAULT 'AYET,SOZ,ATASOZU';

INSERT INTO quote (user_id, sort_order, category, text, source, is_builtin) VALUES
    (1, 1, 'AYET', 'İnsan için ancak çalıştığının karşılığı vardır.', 'Necm, 53:39', TRUE),
    (1, 2, 'SOZ', 'Dünyada her şey için, medeniyet için, hayat için, başarı için en hakiki mürşit ilimdir, fendir.', 'Mustafa Kemal Atatürk — Samsun''da öğretmenlere konuşma (1924)', TRUE),
    (1, 3, 'AYET', 'Şüphesiz zorlukla beraber bir kolaylık vardır. Evet, zorlukla beraber bir kolaylık vardır.', 'İnşirah, 94:5–6', TRUE),
    (1, 4, 'ATASOZU', 'Damlaya damlaya göl olur.', 'Atasözü', TRUE),
    (1, 5, 'AYET', 'Biz Allah''a aitiz ve sonunda O''na döneceğiz.', 'Bakara, 2:156', TRUE),
    (1, 6, 'SOZ', 'Eğer daha ileriyi görebildiysem, bunu devlerin omuzlarında durarak başardım.', 'Isaac Newton — Robert Hooke''a mektup (1675)', TRUE),
    (1, 7, 'AYET', 'Rabbim, ilmimi artır.', 'Tâhâ, 20:114', TRUE),
    (1, 8, 'SOZ', 'İlim ilim bilmektir, ilim kendin bilmektir. Sen kendini bilmezsen, bu nice okumaktır.', 'Yunus Emre — Divan', TRUE),
    (1, 9, 'AYET', 'Biz insanı en güzel biçimde yarattık.', 'Tîn, 95:4', TRUE),
    (1, 10, 'SOZ', 'Deha yüzde bir ilham, yüzde doksan dokuz terdir.', 'Thomas Edison — Harper''s Monthly''de aktarılan söz (1932)', TRUE),
    (1, 11, 'AYET', 'Allah hiç kimseye gücünün yetmeyeceği bir yük yüklemez.', 'Bakara, 2:286', TRUE),
    (1, 12, 'ATASOZU', 'İşleyen demir pas tutmaz.', 'Atasözü', TRUE),
    (1, 13, 'AYET', 'Sizi boş yere yarattığımızı ve bize döndürülmeyeceğinizi mi sandınız?', 'Mü''minûn, 23:115', TRUE),
    (1, 14, 'SOZ', 'Bize kısa bir ömür verilmedi; biz onu kısa yaptık.', 'Seneca — Hayatın Kısalığı Üzerine', TRUE),
    (1, 15, 'AYET', 'Yaratan Rabbinin adıyla oku.', 'Alak, 96:1', TRUE),
    (1, 16, 'SOZ', 'Gözlem alanında şans, yalnızca hazırlıklı zihinlerden yanadır.', 'Louis Pasteur — Lille Üniversitesi konuşması (1854)', TRUE),
    (1, 17, 'AYET', 'Zamana yemin olsun ki insan ziyandadır; ancak iman edip iyi işler yapanlar, birbirine hakkı ve sabrı tavsiye edenler müstesna.', 'Asr, 103:1–3', TRUE),
    (1, 18, 'SOZ', 'Hayal gücü bilgiden daha önemlidir.', 'Albert Einstein — Saturday Evening Post röportajı (1929)', TRUE),
    (1, 19, 'AYET', 'Hiç bilenlerle bilmeyenler bir olur mu?', 'Zümer, 39:9', TRUE),
    (1, 20, 'ATASOZU', 'Sabır acıdır, meyvesi tatlıdır.', 'Atasözü', TRUE),
    (1, 21, 'AYET', 'Sizi topraktan yaratan ve orayı imar etmenizi isteyen O''dur.', 'Hûd, 11:61', TRUE),
    (1, 22, 'SOZ', 'İlk ilke, kendini kandırmamaktır; kandırması en kolay kişi de sensin.', 'Richard Feynman — Caltech mezuniyet konuşması (1974)', TRUE),
    (1, 23, 'AYET', 'Bir toplum kendi durumunu değiştirmedikçe Allah onların durumunu değiştirmez.', 'Ra''d, 13:11', TRUE),
    (1, 24, 'SOZ', 'İnsanlar öğretirken öğrenir.', 'Seneca — Lucilius''a Mektuplar, 7', TRUE),
    (1, 25, 'AYET', 'Her nefis ölümü tadacaktır.', 'Âl-i İmrân, 3:185', TRUE),
    (1, 26, 'SOZ', 'Bildiğim tek şey, hiçbir şey bilmediğimdir.', 'Sokrates — Platon''un Sokrates''in Savunması''ndaki düşüncenin yaygın ifadesi', TRUE),
    (1, 27, 'AYET', 'Allah, içinizden iman edenlerin ve kendilerine ilim verilenlerin derecelerini yükseltir.', 'Mücâdele, 58:11', TRUE),
    (1, 28, 'ATASOZU', 'Bugünün işini yarına bırakma.', 'Atasözü', TRUE),
    (1, 29, 'AYET', 'Ey insan! Sen Rabbine doğru çabalayıp durmaktasın ve sonunda O''na kavuşacaksın.', 'İnşikâk, 84:6', TRUE),
    (1, 30, 'AYET', 'Sabır ve namazla yardım dileyin. Şüphesiz Allah sabredenlerle beraberdir.', 'Bakara, 2:153', TRUE),
    (1, 31, 'ATASOZU', 'Emek olmadan yemek olmaz.', 'Atasözü', TRUE),
    (1, 32, 'ATASOZU', 'Bilmemek ayıp değil, öğrenmemek ayıptır.', 'Atasözü', TRUE),
    (1, 33, 'ATASOZU', 'Bin bilsen de bir bilene danış.', 'Atasözü', TRUE);
