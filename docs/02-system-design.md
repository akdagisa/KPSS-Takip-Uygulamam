# PHASE 2 — System Design

## 1. Mimari: Modüler Monolith

```
┌──────────────────────────┐        HTTP/JSON         ┌──────────────────────────────────────────┐
│  React + TS (Vite :5173) │  ─────  /api/**  ──────▶ │ Spring Boot (:8080)                      │
│  pages → api client      │   (Vite dev proxy)       │  ┌─────────┐ ┌──────────┐ ┌────────────┐ │
└──────────────────────────┘                          │  │settings │ │ subject  │ │  planner   │ │
                                                      │  └─────────┘ └──────────┘ └────────────┘ │
                                                      │  ┌─────────┐ ┌──────────┐ ┌────────────┐ │
                                                      │  │ session │ │ mockexam │ │ dashboard  │ │
                                                      │  └─────────┘ └──────────┘ └────────────┘ │
                                                      │        common (errors, user, time)       │
                                                      └───────────────────┬──────────────────────┘
                                                                          │ JPA / Flyway
                                                                   ┌──────▼──────┐
                                                                   │ PostgreSQL  │
                                                                   └─────────────┘
```

**Neden modüler monolith?** Tek kişi, tek makine, tek veritabanı. Mikroservis; ağ çağrıları, dağıtık
transaction ve deployment karmaşıklığı getirir, karşılığında hiçbir şey kazandırmaz. Ama paketleri
**özelliğe göre** (package-by-feature) ayırıyoruz: `subject`, `session`, `mockexam`... Böylece bir modül
ileride ayrılmak istenirse sınırları zaten belli olur.

*Alternatif:* package-by-layer (`controllers/`, `services/`...). Küçük projede kolay, ama proje büyüdükçe
bir özelliğin dosyaları 4 klasöre dağılır. Feature paketleri daha sürdürülebilir.

**Katmanlar (her modülde):** `Controller` (HTTP, validasyon) → `Service` (iş kuralları, transaction)
→ `Repository` (Spring Data JPA) → `Entity`. Controller'lar entity döndürmez, **DTO (Java record)** döndürür.
Sebep: entity'yi dışarı açmak; lazy-loading hataları, istemeden alan sızdırma ve API'nin şemaya kilitlenmesi demek.

**Çok kullanıcıya hazırlık:** Kök tablolar `user_id` taşır. Şu an `CurrentUserProvider` sabit `1` döner.
Giriş V5 ile eklendi (Spring Security + veritabanında oturum); bu sınıf artık giriş yapan kullanıcıyı döndürür, sorgular zaten kullanıcıya göre filtreli.

## 2. ER Diyagramı

```mermaid
erDiagram
    APP_USER ||--|| USER_SETTINGS : has
    APP_USER ||--o{ SUBJECT : owns
    APP_USER ||--o{ EXAM_TYPE : owns
    SUBJECT ||--o{ TOPIC : contains
    SUBJECT ||--o{ STUDY_TASK : "planned for"
    TOPIC |o--o{ STUDY_TASK : "planned for"
    STUDY_TASK |o--o{ STUDY_TASK : "carried_from"
    SUBJECT |o--o{ STUDY_SESSION : "studied"
    TOPIC |o--o{ STUDY_SESSION : "studied"
    STUDY_TASK |o--o{ STUDY_SESSION : "fulfils"
    EXAM_TYPE ||--o{ MOCK_EXAM : "rules for"
    MOCK_EXAM ||--o{ MOCK_EXAM_RESULT : "per subject"
    SUBJECT ||--o{ MOCK_EXAM_RESULT : ""
    MOCK_EXAM ||--o{ MOCK_EXAM_WEAK_TOPIC : "flags"
    TOPIC ||--o{ MOCK_EXAM_WEAK_TOPIC : ""
    TOPIC ||--o{ TOPIC_REVIEW : "phase 4"
    APP_USER ||--o{ CALENDAR_EVENT : "phase 4"
    APP_USER ||--o{ MILESTONE : "phase 4"

    USER_SETTINGS { int target_exam_year int weekly_goal_minutes string timezone }
    SUBJECT { string name string color int sort_order }
    TOPIC { string name string status string priority int estimated_minutes int learning_level date last_reviewed_on date next_review_on text notes }
    STUDY_TASK { date task_date time start_time time end_time int planned_minutes string study_type string status }
    STUDY_SESSION { timestamptz started_at timestamptz ended_at int break_minutes int duration_minutes "generated" string status string source int questions_solved int correct_count int wrong_count int blank_count uuid client_request_id "unique" }
    EXAM_TYPE { string name numeric wrongs_per_correct }
    MOCK_EXAM { string name date exam_date numeric wrongs_per_correct "snapshot" text evaluation }
    MOCK_EXAM_RESULT { int correct_count int wrong_count int blank_count }
```

### Önemli tasarım kararları

| Karar | Neden | Alternatif |
|---|---|---|
| `Topic.actual_minutes` ve `last_studied_at` **saklanmaz**, session'lardan hesaplanır | Tek doğruluk kaynağı; session silinince/değişince tutarsızlık olmaz | Denormalize sütun + trigger: daha hızlı ama senkron problemi. Veri küçük, gerek yok. |
| `duration_minutes` = Postgres **generated column** | Süre hiçbir zaman başlangıç/bitişle çelişemez | Serviste hesaplamak: unutulabilir |
| Çift sayım: `client_request_id` UNIQUE + **exclusion constraint** (zaman çakışması) + tek RUNNING için partial unique index | Savunma derinliği: servis kontrolü kaçırırsa DB yakalar | Sadece servis kontrolü: race condition'a açık |
| `StudyPlan` ayrı tablo değil; plan = belirli tarih aralığındaki `study_task`'lar | MVP'de plan başlığı/meta verisi yok, ekstra join sadece karmaşıklık | Ayrı `study_plan` tablosu: şablon planlar gelirse (Phase 4+) eklenir |
| Taşınan görev: eski görev `CARRIED_OVER`, yeni görev `carried_from_task_id` | Geçmiş kaybolmaz, "kaç kez erteledim" ölçülebilir | Tarihi güncellemek: geçmiş silinir |
| Denemede `wrongs_per_correct` **snapshot** | Kural değişse de eski netler değişmez | Sınav türüne FK ile canlı okumak |
| Net saklanmaz, hesaplanır | D/Y/B ham veri, net türetilmiş veri | — |
| Enum'lar DB'de `varchar + CHECK` | Postgres native enum değiştirmek zor; JPA `EnumType.STRING` ile birebir | Postgres `CREATE TYPE ... AS ENUM` |

Phase 4 tabloları (`topic_review`, `calendar_event`, `milestone`) **V2 migration** ile gelecek — Flyway ile
şemayı adım adım evrimleştirmeyi böylece pratikte göreceksin.

## 3. API Endpoint Listesi (MVP)

Tümü `/api` altında, JSON. Hatalar RFC 7807 `ProblemDetail` formatında.

| Method | Path | Açıklama |
|---|---|---|
| GET / PUT | `/settings` | Hedef yıl, haftalık hedef, timezone |
| GET / POST | `/subjects` | Dersleri listele (konu sayılarıyla) / ekle |
| GET / PUT / DELETE | `/subjects/{id}` | |
| GET / POST | `/subjects/{id}/topics` | Dersin konuları (gerçekleşen süre dahil) / konu ekle |
| GET | `/topics?status=&subjectId=` | Filtreli konu listesi |
| GET / PUT / DELETE | `/topics/{id}` | |
| GET / POST | `/tasks?from=&to=` | Görevler (plan vs gerçekleşen dakika ile) |
| PUT / DELETE | `/tasks/{id}` | |
| PATCH | `/tasks/{id}/status` | PLANNED / DONE / SKIPPED |
| POST | `/tasks/{id}/carry-over` | `{ "targetDate": "2026-12-19" }` |
| GET | `/sessions?from=&to=` | Oturumlar |
| POST | `/sessions` | Manuel kayıt (idempotent: `clientRequestId`) |
| PUT / DELETE | `/sessions/{id}` | |
| POST | `/sessions/timer/start` | Kronometre başlat |
| GET | `/sessions/timer/active` | Aktif kronometre (yoksa 204) |
| POST | `/sessions/{id}/stop` | Kronometreyi bitir + sonuçları gir |
| GET / POST | `/exam-types` | Net kuralı tanımları |
| PUT / DELETE | `/exam-types/{id}` | |
| GET / POST | `/mock-exams` | Denemeler (ders bazlı sonuçlar + net) |
| GET / PUT / DELETE | `/mock-exams/{id}` | |
| GET | `/dashboard` | Tüm dashboard verisi tek çağrıda |
| GET | `/stats/weekly?weeks=8` | Haftalık süre serisi (plan / hedef / gerçekleşen) |
| GET | `/curriculum-templates/{id}/preview` | Hazır konu şablonu önizlemesi (hiçbir şey değiştirmez) |
| POST | `/curriculum-templates/{id}/apply` | `{ "createMissingSubjects": true }` — yalnızca eksik konuları ekler, tekrar çalıştırılabilir |
| GET | `/quotes/today` | Günün sözü (tarihe göre seçilir; uygun söz yoksa `quote: null`) — V4 |
| GET / POST | `/quotes` | Sözleri listele / kendi sözünü ekle (kaynak zorunlu, aynı metin 409) |
| PATCH / DELETE | `/quotes/{id}` | `{ "active": false }` ile kapat / sil (hazır sözler silinmez, 400) |
| GET / PUT | `/quotes/categories` | Gösterilecek türler: `AYET`, `SOZ`, `ATASOZU` |
| GET | `/auth/status` | Giriş yapılmış mı, şifre belirlenmiş mi (girişsiz açık) — V5 |
| POST | `/auth/login` | Giriş; yanlışta 401, 5 yanlıştan sonra 429 (girişsiz açık) — V5 |
| POST | `/auth/logout`, `/auth/logout-all` | Bu cihazdan / tüm cihazlardan çıkış — V5 |
| POST | `/auth/register` | `{ code, username, password }` — davet koduyla hesap açar (girişsiz açık, geçerli kod ister) — V6 |
| POST | `/auth/reset-password` | `{ code, password }` — yenileme koduyla yeni şifre (girişsiz açık, geçerli kod ister) — V6 |
| POST | `/auth/change-password` | Kendi şifresini değiştirir; diğer cihazlardaki oturumları kapatır — V6 |
| GET | `/users` | Hesap listesi (yalnızca sahip, diğerlerine 403) — V6 |
| POST | `/users/invites`, `/users/{id}/reset-code` | 48 saat geçerli, tek kullanımlık kod üretir (yalnızca sahip) — V6 |
| DELETE | `/users/{id}` | Hesabı ve bütün kayıtlarını siler (yalnızca sahip) — V6 |

## 4. Frontend Sayfa Yapısı

```
/                Dashboard (kartlar, haftalık grafik, net trendi, bugünün görevleri, tekrar bekleyenler)
/subjects        Dersler & Konular (sol: dersler, sağ: seçili dersin konu tablosu)
/planner         Çalışma Planı (hafta görünümü, görev ekle, durum, yarına taşı)
/sessions        Çalışma Oturumları (kronometre + manuel kayıt + liste)
/exams           Denemeler (liste, net trendi, ders bazlı grafik, yeni deneme formu)
/settings        Ayarlar (hedefler, sınav türleri / net kuralı, tema)
```

## 5. Klasör Yapısı

```
kpss-prep/
├── docker-compose.yml          # PostgreSQL
├── docs/                       # Bu dokümanlar
├── backend/
│   ├── pom.xml
│   └── src/main/java/com/kpssprep/
│       ├── common/             # hata yönetimi, CurrentUserProvider, zaman yardımcıları
│       ├── settings/
│       ├── subject/            # Subject + Topic
│       ├── planner/            # StudyTask
│       ├── session/            # StudySession
│       ├── mockexam/           # ExamType, MockExam, MockExamResult
│       └── dashboard/
│   └── src/main/resources/db/migration/V1__init.sql
└── frontend/
    └── src/
        ├── api/                # fetch client + tipler
        ├── components/         # Layout, Card, Modal, ...
        ├── pages/
        └── lib/                # format yardımcıları, tema
```

## 6. MVP Geliştirme Sırası

Bağımlılık sırasına göre (her adım bir öncekine dayanır):

1. **Şema + common** (V1 migration, hata yönetimi, CurrentUserProvider)
2. **Settings** (haftalık hedef, timezone — hafta hesapları buna bağlı)
3. **Subject & Topic**
4. **StudyTask** (plan)
5. **StudySession** (manuel + kronometre, çift sayım koruması)
6. **ExamType & MockExam** (net hesabı)
7. **Dashboard + haftalık analiz** (hepsini okur)
8. Frontend sayfaları aynı sırayla
