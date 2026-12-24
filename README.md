# Exam Preparation Tracker (Sınav Hazırlık Takip)

A full-stack web application for planning and tracking exam preparation: study plans, a study timer, topic progress, mock exam results, weak-topic analysis and automatic reports.

**[▶ Live demo](https://akdagisa.github.io/exam-prep-tracker/)** · read-only, sample data, no login · interface in Turkish

| Dashboard | Weak-topic analysis |
|---|---|
| ![Dashboard](docs/screenshots/dashboard-soft.png) | ![Weak-topic analysis](docs/screenshots/analysis-soft.png) |

<p>
  <img src="docs/screenshots/mobile-dashboard.png" alt="Dashboard at phone width" width="240">
  <img src="docs/screenshots/mobile-analysis.png" alt="Weak-topic analysis at phone width" width="240">
</p>

<sub>All screenshots use made-up sample data.</sub>

## Highlights

- **Backend:** Java 21, Spring Boot 3.5, Hibernate, PostgreSQL, with six versioned Flyway migrations
- **Frontend:** React 19, TypeScript, Tailwind CSS; works on desktop and phone, installable as a PWA
- **Security:** login with BCrypt-hashed passwords, login throttling, invite-only accounts, per-user data isolation
- **Local AI:** an optional study coach and free-text study logging through Ollama, using read-only tools
- **Tests:** 132 tests with JUnit 5, Mockito and Testcontainers
- **Deployment:** Docker image, deployed on Render

Personal learning project, developed with AI assistance. The first exam it supports is KPSS, the Turkish public personnel selection exam.

**Progress:** [CHANGELOG.md](CHANGELOG.md) · **Next:** a YDS (English exam) module, wider test coverage, Spring Boot 4 upgrade

---

# Türkçe

Sınav hazırlık sürecini **veriye dayalı** yöneten kişisel bir web uygulaması: çalışma planı, gerçek çalışma süreleri (kronometre + manuel), ders/konu ilerlemesi, deneme sınavı netleri ve haftalık hedef takibi. İlk desteklenen sınav KPSS'dir.

![Takvim](docs/screenshots/calendar-soft.png)
![Aylık rapor](docs/screenshots/monthly-report-soft.png)

## Öğrenme rehberi

Projede kullanılan kavramlar (katmanlı mimari, Flyway, transaction, idempotency, test piramidi, güvenlik, yapay zekâ entegrasyonu) ve gerçekten yaşanan hatalardan çıkan dersler, projedeki dosyalar üzerinden: **[docs/ogrenme/README.md](docs/ogrenme/README.md)**

## Demo

Canlı demo: **https://akdagisa.github.io/exam-prep-tracker/** (`main` dalına gelen her arayüz değişikliğinde `.github/workflows/demo.yml` ile yeniden yayınlanır).

Kendi bilgisayarında, backend kurmadan denemek için: `cd frontend && npm run build:demo` → `frontend/dist-demo/index.html` tek dosyasını tarayıcıda aç.
Örnek (uydurma) verilerle, salt okunur çalışır; veriler gerçek API'den kaydedilmiş yanıtlardır (`frontend/src/demo/`).

## Teknoloji

| Katman | Teknoloji |
|---|---|
| Backend | Java 21, Spring Boot 3.5 (Web, Data JPA, Validation), Hibernate, Maven |
| Veritabanı | PostgreSQL 16, Flyway migration |
| Frontend | React 19, TypeScript, Vite, Tailwind CSS 4, Recharts |
| Test | JUnit 5, Mockito, AssertJ, Testcontainers |

Mimari: **modüler monolith** (package-by-feature). Ayrıntılar: [docs/02-system-design.md](docs/02-system-design.md).

## Proje durumu

| Aşama | Durum |
|---|---|
| Phase 1 — Gereksinim analizi | ✅ [docs/01-requirement-analysis.md](docs/01-requirement-analysis.md) |
| Phase 2 — Sistem tasarımı | ✅ [docs/02-system-design.md](docs/02-system-design.md) |
| Phase 3 — MVP (dashboard, ders/konu, plan, oturum, haftalık analiz, deneme) | ✅ Tamamlandı ve test edildi |
| Phase 4a — Eksik konu analizi, aralıklı tekrar sistemi (Flyway V2), Yumuşak tema | ✅ Tamamlandı ve test edildi |
| Phase 4b — Takvim, resmî tarih doğrulaması, kilometre taşları (Flyway V3), haftalık/aylık raporlar | ✅ Tamamlandı ve test edildi |
| Phase 4c — Tam yedek / geri yükleme, CSV dışa aktarma, otomatik günlük yedek | ✅ Tamamlandı ve test edildi |
| Yapay zekâ — Hızlı kayıt + Koçum (yerel Ollama) | ✅ Entegrasyon test edildi (sahte Ollama ile) · ⚠️ gerçek modelle (qwen2.5:7b) deneme sürüyor: [docs/03-ai-setup.md](docs/03-ai-setup.md) |
| Günün sözü — ayet, kaynaklı özlü söz ve atasözleri (Flyway V4); kendi sözünü ekleme, tür seçimi; yedeğe dahil | ✅ Tamamlandı ve test edildi |
| Hazır konu şablonu — KPSS Lisans GY-GK (7 ders, 75 konu, kaynaklı); önizleme + yalnızca eksikleri ekleme | ✅ Tamamlandı ve test edildi |
| Giriş — kullanıcı adı + şifre, 30 gün hatırlama, deneme sınırı, tüm cihazlardan çıkış (Flyway V5) | ✅ Tamamlandı ve test edildi |
| Bulut veritabanına geçiş aracı — yedekle, kopyala, karşılaştır; doğrulanmış şifreli bağlantı | ✅ Araç test edildi (gerçek bulut hesabıyla henüz çalıştırılmadı) |
| Sunucu paketi (Docker) — internetten, telefonla kullanım için: [docs/04-sunucu-kurulumu.md](docs/04-sunucu-kurulumu.md) | ✅ Render'da yayınlandı, telefonda denendi |
| Birden fazla hesap — davet koduyla kayıt, şifre değiştirme ve yenileme kodu, hesap silme (Flyway V6) | ✅ Tamamlandı ve test edildi |
| Phase 5 — Test genişletme | ⏳ |

**Neler doğrulandı?**
- 22 Aralık 2026, birden fazla hesap: `mvn test` **132 test, 0 atlanan**. V5 → V6 geçişi verisi olan veritabanında denendi: kayıtlar ve açık oturum korundu. Davet, kayıt, şifre yenileme ve hesap silme gerçek tarayıcıda (bilgisayar ve telefon boyutu) denendi.
- 22 Aralık 2026: `mvn test` **121 test, 0 atlanan** (Testcontainers dahil). Sunucu paketi 0,1 işlemci ve 512 MB sınırıyla, telefon boyutunda gerçek tarayıcıda denendi (en yüksek bellek 228 MB). Bulut aracı, sertifika doğrulamalı bağlantıyla PostgreSQL 18'e karşı da denendi.
- Giriş: V4 → V5 geçişi verisi olan veritabanında ve giriş/çıkış telefon boyutunda gerçek tarayıcıda denendi.
- Aşağıdakiler 18 Aralık 2026 tarihlidir:
- `mvnw test`: **87 test, 0 atlanan** (Testcontainers integration testleri dahil, Windows + Docker Desktop üzerinde) (unit + web katmanı); Testcontainers integration testi Docker olmayan ortamda atlanır.
- Uygulama gerçek PostgreSQL 16'ya karşı çalıştırıldı: Flyway migration + Hibernate şema doğrulaması başarılı; **79 uçtan uca API kontrolü** geçti; V1 → V2 → V3 migration'ları verisi olan veritabanında veri kaybı olmadan uygulandı (çift kayıt engelleme, çakışma, kronometre, net snapshot'ı, görev taşıma, silme kısıtları, doğrulama mesajları).
- Frontend: `tsc` + `vite build` temiz; tüm sayfalar açık/koyu temada görsel olarak kontrol edildi.

## Günlük kullanım (Windows)

Kurulum bir kez yapıldıktan sonra (aşağıdaki **Kurulum** bölümü) komut yazmana gerek yok:

| Dosya | Ne yapar |
|---|---|
| **`KPSS-Baslat.bat`** | Docker'ı ve veritabanını açar, arayüz değiştiyse derler, backend'i başlatır ve uygulamayı kendi penceresinde açar (http://localhost:8080). Pencere açık kaldıkça uygulama çalışır. |
| **`KPSS-Sifre.bat`** | Senin (uygulama sahibinin) kullanıcı adını ve şifreni belirler; unutulan şifreyi yeniler. İlk açılıştan sonra bir kez çalıştırman gerekir. |
| **`KPSS-Bulut.bat`** | Verileri bulut veritabanına (Neon) kopyalar, iki tarafı karşılaştırır ve uygulamayı buluta geçirir. Yerel veritabanı silinmez; aynı dosyayla geri dönülür. |
| **`KPSS-Yedek-Klasoru.bat`** | Otomatik günlük yedeklerin yazılacağı klasörü seçer (Google Drive'ı kendisi bulur). Eski yedekleri yeni klasöre kopyalar. |
| **`KPSS-Guncelle.bat`** | GitHub'daki son sürümü indirir (`git pull`), gelen commit'leri ve değişen dosyaları gösterir, istersen uygulamayı yeni haliyle yeniden başlatır. Commit edilmemiş yerel değişikliğin varsa hiçbir şeye dokunmaz. |

**Güvenlik ve gizli ayarlar:** Uygulama ve veritabanı yalnızca bu bilgisayardan erişilebilir (`127.0.0.1`); aynı Wi-Fi'daki başkaları ulaşamaz. Veritabanı şifresi ilk açılışta rastgele üretilip repo kökündeki **`.env`** dosyasına yazılır; bu dosya git'e girmez. `.env` silinirse bir sonraki açılışta yeni şifre üretilip veritabanına uygulanır, veriler kaybolmaz.

İpucu: `KPSS-Baslat.bat` için masaüstüne kısayol oluşturabilir (sağ tık → *Kısayol oluştur*), açılan pencerede Chrome menüsünden **Yayınla, kaydet ve paylaş → Uygulama olarak yükle** ile Başlat menüsüne mor saat simgesiyle ekleyebilirsin.

Betiklerin her adımı açıklamalıdır: `scripts/baslat.ps1`, `scripts/guncelle.ps1`. Geliştirme yaparken (anında yenilenen arayüz) eski yöntem geçerli: backend `.\mvnw spring-boot:run` + frontend `npm run dev` → http://localhost:5173.

## Kurulum

Gerekenler: **Java 21**, (Maven gerekmez: projede Maven Wrapper var), **Node.js 20.19+** (veya 22+), **Docker Desktop**. Yapay zekâ özellikleri için opsiyonel: **Ollama** + `qwen2.5:7b` ([kurulum](docs/03-ai-setup.md)).

```bash
git clone https://github.com/akdagisa/exam-prep-tracker.git
cd exam-prep-tracker

# 1) Veritabanı
docker compose up -d

# 2) Backend  (http://localhost:8080) — Flyway şemayı ilk açılışta otomatik kurar
cd backend
./mvnw spring-boot:run        # Windows PowerShell: .\mvnw spring-boot:run

# 3) Frontend (http://localhost:5173) — yeni bir terminalde
cd frontend
npm install
npm run dev
```

Veritabanı bağlantısı ortam değişkenleriyle değiştirilebilir: `DB_URL`, `DB_USER`, `DB_PASSWORD`. `CLOUD_DB_URL`, `CLOUD_DB_USER`, `CLOUD_DB_PASSWORD` tanımlıysa onların yerine bulut veritabanı kullanılır.

## Testler

```bash
cd backend
./mvnw test       # (Windows: .\mvnw test) unit testler + (Docker açıksa) Testcontainers integration testleri

cd frontend
npm run typecheck
npm run build
```

- **Unit testler** (Docker gerekmez): `NetCalculatorTest`, `WeekRangeTest`, `StudySessionServiceTest`, `StudyTaskServiceTest`, `DashboardServiceTest`.
- **Integration testi** `ApiIntegrationTest`: gerçek bir PostgreSQL konteyneri açar, Flyway migration'ı çalıştırır ve uçtan uca API akışlarını test eder. Docker kapalıysa **atlanır** (başarısız sayılmaz). Bu yüzden Docker'ın açık olduğundan emin ol.

## Elle test (Postman / curl)

Tüm `/api` adresleri giriş ister. Önce giriş yap, sonraki komutlarda `-b cerez.txt` ile oturum çerezini gönder:

```bash
curl -c cerez.txt -X POST localhost:8080/api/auth/login -H 'Content-Type: application/json' -d '{"username":"...","password":"..."}'

# Ders ve konu
curl -b cerez.txt -X POST localhost:8080/api/subjects -H 'Content-Type: application/json' -d '{"name":"Matematik","color":"#f47230"}'
curl -b cerez.txt -X POST localhost:8080/api/subjects/1/topics -H 'Content-Type: application/json' -d '{"name":"Problemler","priority":"HIGH"}'

# Manuel çalışma kaydı (aynı clientRequestId ile ikinci istek yeni kayıt AÇMAZ -> 200 döner)
curl -b cerez.txt -X POST localhost:8080/api/sessions -H 'Content-Type: application/json' -d '{
  "clientRequestId":"7b1c1c2e-1111-4a8a-9c1a-000000000001","topicId":1,
  "startedAt":"2026-12-18T08:00:00Z","endedAt":"2026-12-18T09:30:00Z","breakMinutes":10,
  "studyType":"PRACTICE","correctCount":20,"wrongCount":5,"blankCount":0}'

curl -b cerez.txt localhost:8080/api/dashboard
```

Tüm endpoint listesi: [docs/02-system-design.md#3-api-endpoint-listesi-mvp](docs/02-system-design.md).

## Önemli tasarım kararları (kısa)

- **Gerçekleşen süre tek kaynaktan gelir:** konu süreleri ve dashboard toplamları `study_session` kayıtlarından hesaplanır, ayrıca saklanmaz.
- **Çift sayıma üç katmanlı koruma:** istemci üretimli `clientRequestId` (idempotency) → serviste çakışma kontrolü → DB'de exclusion constraint.
- **Net kuralı yapılandırılabilir** (varsayılan 4 yanlış = 1 doğru) ve denemeye *snapshot* olarak kaydedilir; kural değişse de eski netler değişmez.
- **Resmî bilgi sabit kodlanmaz:** KPSS ders listesi, puan hesabı ve sınav tarihleri uygulamaya gömülü değildir; kullanıcı girer ve doğrular. Uygulama puan değil, yalnızca net gösterir.
- **Şeffaf analiz:** her eksik konu önerisi hangi veriye dayandığını ve puan katkısını gösterir; 20 sorudan az veriyle doğru oranı yorumu yapılmaz.
- **Resmî tarihler doğrulanmadan resmî gösterilmez:** "Doğrulandı" için kaynak bağlantısı şart (servis + DB CHECK); kaynak bağlantısı sadece http(s) (XSS önlemi).
- **Raporlar otomatik:** kayıtlardan anlık hesaplanır; gelişen/gerileyen alan yorumu yalnızca yeterli veriyle yapılır.
- **Yedekleme:** Ayarlar > Veri ve yedekleme. Tam yedek (JSON) indirilir; geri yükleme önce dosyayı doğrular, mevcut veriyi otomatik yedekler ve tek transaction'da çalışır (hata olursa hiçbir şey değişmez). Gidiş-dönüş testi (dışa aktar → boş veritabanına yükle → tekrar dışa aktar) birebir aynı sonuç verir. Uygulama açıkken her gün 22:00'de `backend/backups/` klasörüne otomatik yedek alınır (son 14 gün, `BACKUP_DIR` ile değiştirilebilir).
- **CSV:** Türkçe Excel uyumlu (`;`, UTF-8, ondalık virgül); `=`, `+`, `-`, `@` ile başlayan metinler formül olarak çalışmasın diye etkisizleştirilir (CSV injection koruması).
- **Aralıklı tekrar:** 1 gün → 1 hafta → 1 ay → 3 ay; "Zor" döngüyü sıfırlar. Her tekrar `topic_review` tablosunda saklanır.
- **Birden fazla hesap:** Açık üyelik yoktur; sahip (ilk hesap) Ayarlar'dan tek kullanımlık davet kodu üretir. Herkes yalnızca kendi kayıtlarını görür; `MultiUserIntegrationTest` bütün okuma adreslerini tarayıp bunu doğrular. Günlük otomatik yedek yalnızca sahibin kayıtlarını içerir.
- **Giriş:** `/api` altındaki her adres varsayılan olarak kapalıdır. Şifrenin yalnızca BCrypt özeti saklanır; oturumlar veritabanındadır. Ayrıntı: [öğrenme rehberi §10](docs/ogrenme/README.md#giriş-sistemi-nasıl-çalışıyor).

## Bilinen sınırlamalar / sonraki adımlar

- Spring Boot 3.5 hattının açık kaynak desteği 2026 ortasında bitti; Phase 5'te **Spring Boot 4.x**'e geçiş planlanıyor.
- Haftalık hedefin geçmişi tutulmuyor; geçmiş haftalar mevcut hedefle karşılaştırılıyor.
- Gece yarısını geçen oturum, başladığı güne yazılıyor.
- Yapay zekâ özellikleri sahte bir Ollama sunucusuyla uçtan uca test edildi; gerçek modelle cevap kalitesi henüz ölçülmedi.
- Konu tamamlanma tarihi V3 ile tutulmaya başlandı; daha önce tamamlanan konular raporlarda "tarihi bilinmiyor" olarak not edilir.
