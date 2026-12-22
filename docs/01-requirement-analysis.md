# PHASE 1 — Requirement Analysis

## 1. Problem tanımı

Tek kullanıcılı (ileride çok kullanıcılı olabilecek) bir KPSS hazırlık ve performans yönetim paneli.
Temel soru: **"Planladığım kadar çalışıyor muyum, çalıştığım şey denemelere yansıyor mu?"**
Bu yüzden sistemin kalbi iki veri kaynağıdır:

1. **StudySession**: Gerçekleşen çalışma (tek doğruluk kaynağı / single source of truth).
2. **MockExam**: Ölçülen performans.

Plan (StudyTask), konu ilerlemesi ve raporlar bu iki kaynağın üzerine kurulur.

## 2. Fonksiyonel gereksinimler → MVP ayrımı

| # | Gereksinim | MVP (Phase 3) | Phase 4 |
|---|---|---|---|
| F1 | Ders CRUD | ✅ | |
| F2 | Konu CRUD (durum, öncelik, tahmini süre, öğrenme seviyesi, notlar) | ✅ | |
| F3 | Konu bazında gerçekleşen süre ve son çalışma tarihi | ✅ (session'lardan hesaplanır) | |
| F4 | Günlük/haftalık görev planı (gün, ders, konu, saat, tür, durum) | ✅ | |
| F5 | Tamamlanmayan görevleri ertesi güne taşıma | ✅ | |
| F6 | Plan vs gerçekleşen karşılaştırma | ✅ (görev bazında) | Haftalık rapor |
| F7 | Çalışma oturumu: manuel kayıt | ✅ | |
| F8 | Çalışma oturumu: kronometre | ✅ (sunucu tarafında başlat/durdur) | |
| F9 | Çift sayımı engelleme | ✅ | |
| F10 | Deneme kaydı (ders bazında D/Y/B, net) | ✅ | |
| F11 | Yapılandırılabilir net kuralı (varsayılan 4Y=1D) | ✅ | |
| F12 | Dashboard: kartlar + haftalık grafik + son deneme | ✅ | |
| F13 | Haftalık hedef (uygulamadan değiştirilebilir) | ✅ | |
| F14 | Eksik konu analizi (şeffaf, veri yetersizse çıkarım yok) | | ✅ |
| F15 | Tekrar sistemi (TopicReview, sonraki tekrar tarihi) | Alanlar var | ✅ |
| F16 | Takvim & milestone (doğrulama durumu ile) | | ✅ |
| F17 | Haftalık/aylık rapor | | ✅ |
| F18 | Dışa aktarma / yedekleme | | ✅ |

## 3. Fonksiyonel olmayan gereksinimler

- **Localhost'ta çalışmalı**, kimlik doğrulama yok (Flyway V5 ile sonradan eklendi), ama veri modeli `user_id` taşır (çok kullanıcıya geçiş = auth eklemek + `CurrentUserProvider`'ı değiştirmek).
- **Türkçe arayüz**, kod ve API İngilizce (endüstri standardı, eğitim dilinle uyumlu).
- **Doğrulanmamış resmî bilgi yok**: KPSS ders listesi, net kuralı, puan hesabı kodda sabit değil. Seed verisi yalnızca kullanıcı onayıyla eklenecek bir örnek; sistem puan hesaplamaz, sadece net gösterir.
- **Veri bütünlüğü**: FK'ler, CHECK constraint'ler, Flyway ile versiyonlu şema.
- **Zaman dilimi**: Tüm zaman damgaları `timestamptz` (UTC) saklanır; "hafta" ve "gün" hesapları `UserSettings.timezone` (varsayılan `Europe/Istanbul`) ile yapılır. Hafta pazartesi başlar.

## 4. Kullanıcı akışları (MVP)

**A. İlk kurulum**: Uygulama açılır → Ayarlar'da varsayılanlar hazır (hedef yıl 2028, haftalık hedef 6 saat, 4Y=1D) → Dersler sayfasında ders ve konular eklenir.

**B. Günlük kullanım**:
1. Dashboard → bugünün görevleri.
2. Görevin yanındaki "Başlat" → kronometre (session RUNNING, görevle ilişkili).
3. "Bitir" → soru/doğru/yanlış/boş + değerlendirme girilir → session COMPLETED, görev DONE olarak işaretlenebilir.
4. Konu'nun gerçekleşen süresi ve son çalışma tarihi otomatik güncellenir (hesaplanır).

**C. Unutulan çalışma**: Oturumlar → "Manuel ekle" → başlangıç/bitiş girilir. Başka bir oturumla zaman çakışırsa **409 Conflict** döner.

**D. Gün sonu**: Plan sayfası → tamamlanmayan görevler → "Yarına taşı" (orijinal görev `CARRIED_OVER` olur, yeni görev oluşur; geçmiş kaybolmaz).

**E. Deneme**: Denemeler → yeni deneme → sınav türü seç → her ders için D/Y/B → net otomatik hesaplanır (o anki kural snapshot olarak denemeye kaydedilir).

## 5. Teknik riskler ve kararlar

| Risk | Etki | Önlem |
|---|---|---|
| Aynı oturumun iki kez sayılması (çift tık, network retry, kronometre + manuel) | Dashboard süreleri şişer | (1) İstemci üretimli `client_request_id` UNIQUE → idempotent POST, (2) servis katmanında zaman çakışması kontrolü, (3) DB'de partial unique index ile aynı anda tek RUNNING oturum |
| Net kuralının sonradan değişmesi | Eski denemelerin netleri "kayar" | Kural denemeye **snapshot** olarak kopyalanır (`wrongs_per_correct`) |
| Süreleri iki yerde tutmak (topic.actual_minutes + session) | Tutarsızlık | Gerçekleşen süre **saklanmaz, session'lardan hesaplanır** |
| Hafta sınırları / saat dilimi | Pazar gece kaydı yanlış haftaya düşer | Tek yerde (`WeekRange`) hesaplanır, timezone ayardan gelir |
| Kronometre tarayıcı kapanınca kaybolur | Veri kaybı | Başlangıç zamanı sunucuda saklanır, frontend sadece gösterir |
| Kapsam şişmesi | Hiçbir şeyin bitmemesi | Phase 3 / Phase 4 net ayrımı |
| Doğrulanmamış KPSS bilgisi | Yanlış karar | Hiçbir resmî kural sabit kodlanmaz; takvimde `verification_status` |
