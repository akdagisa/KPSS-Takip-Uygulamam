# Öğrenme Rehberi — Bu Projede Ne Öğrendik?

Bu rehber, projede kullandığımız her kavramı **projedeki gerçek dosyalar üzerinden** anlatır.
Her bölüm aynı sırayı izler: **Ne?** → **Neden?** → **Projede nerede?** → **Kendin dene.**

Okuma önerisi: Bir bölümü oku, "Projede nerede?" kısmındaki dosyayı aç, kodu rehberle yan yana incele.
Bölümler birbirinden bağımsız. Sırayla okumak zorunda değilsin, ama 1–4 temeldir.

**İçindekiler**
1. [Büyük resim: Uygulama nasıl çalışıyor?](#1-büyük-resim-uygulama-nasıl-çalışıyor)
2. [Katmanlı mimari: Controller → Service → Repository](#2-katmanlı-mimari)
3. [Veritabanı ve Flyway migration](#3-veritabanı-ve-flyway)
4. [JPA / Hibernate: Java nesneleri ↔ tablolar](#4-jpa--hibernate)
5. [Doğrulama ve hata yönetimi](#5-doğrulama-ve-hata-yönetimi)
6. [Transaction: "ya hep ya hiç"](#6-transaction)
7. [Idempotency: aynı isteğin iki kez işlenmemesi](#7-idempotency)
8. [Zaman ile çalışmak](#8-zaman-ile-çalışmak)
9. [Test piramidi](#9-test-piramidi)
10. [Güvenlik: bu projede karşılaştığımız açıklar](#10-güvenlik)
11. [Frontend: React + TypeScript](#11-frontend-react--typescript)
12. [Yapay zekâ entegrasyonu](#12-yapay-zekâ-entegrasyonu)
13. [Araçlar: Git, Maven Wrapper, Docker](#13-araçlar-git-maven-wrapper-docker)
14. [Hata günlüğü: gerçekten yaşadığımız hatalar](#14-hata-günlüğü)
15. [Kendini test et](#15-kendini-test-et)

---

## 1. Büyük resim: Uygulama nasıl çalışıyor?

```
 Tarayıcı (React)  ──HTTP/JSON──▶  Spring Boot (Java)  ──SQL──▶  PostgreSQL (Docker)
   localhost:5173                   localhost:8080                 localhost:5432
                                          │
                                          └──HTTP──▶ Ollama (yerel yapay zekâ) localhost:11434
```

**Ne?** Üç ayrı program birlikte çalışır:
- **Frontend** ekranı çizer.
- **Backend** iş kurallarını uygular ("çakışan oturum kaydedilemez" gibi).
- **Veritabanı** veriyi kalıcı saklar.

**Neden ayrı?** Her birinin işi farklı. Ekran tasarımını değiştirmek iş kurallarını, iş kurallarını değiştirmek de verinin nasıl saklandığını etkilemesin istiyoruz. Bu ilkenin adı **sorumlulukların ayrılması** (*separation of concerns*).

**Bir isteğin yolculuğu** — Dashboard'u açtığında:
1. React `GET /api/dashboard` isteği atar (`frontend/src/api/client.ts`).
2. Geliştirme sırasında Vite bu isteği 8080 portuna yönlendirir (`frontend/vite.config.ts` içindeki `proxy`).
3. Spring, isteği `DashboardController`'a verir. Controller işi `DashboardService`'e devreder.
4. Service birçok modülden veri toplar ve tek bir **DTO** (veri taşıma nesnesi) oluşturur.
5. Spring bu nesneyi JSON'a çevirip geri gönderir; React de ekrana çizer.

**Mimari tercih: modüler monolith.** Uygulama tek bir program olarak çalışır (*monolith*), ama kod özelliklere göre paketlere bölünmüştür (`subject`, `session`, `mockexam`...). Mikroservis mimarisi tek kişilik bir proje için gereksiz karmaşıklık getirirdi. Ayrıntılı gerekçe: [`docs/02-system-design.md`](../02-system-design.md).

**Kendin dene:** Tarayıcıda F12 > Network sekmesini aç, Dashboard'u yenile ve `dashboard` isteğine tıkla. "Response" sekmesinde backend'in gönderdiği JSON'u görürsün.

---

## 2. Katmanlı mimari

**Ne?** Her modülde aynı katmanlar var. `subject` modülünü örnek alalım:

| Katman | Dosya | Görevi | YAPMAZ |
|---|---|---|---|
| Controller | `SubjectController.java` | HTTP isteğini al, doğrula, servise ver | İş kuralı içermez |
| Service | `SubjectService.java` | İş kuralları ("aynı isimde ders olamaz") | HTTP'den haberi yoktur |
| Repository | `SubjectRepository.java` | Veritabanı sorguları | İş kuralı içermez |
| Entity | `Subject.java` | Tablonun Java karşılığı | Dışarıya (API'ye) gönderilmez |
| DTO | `SubjectDtos.java` | API'nin giriş ve çıkış biçimi | Veritabanını bilmez |

**Neden?** Her katmanın değişme sebebi farklıdır. Örneğin API'ye yeni bir alan eklemek için entity'ye dokunmak gerekmez. İş kuralını test etmek için de HTTP sunucusu açmaya gerek kalmaz (bkz. bölüm 9).

**Neden entity'yi doğrudan API'den döndürmüyoruz?**
1. Veritabanındaki her alan dışarı sızar. Çok kullanıcılı bir sürümde bu bir güvenlik sorunu olur.
2. API, tablo yapısına kilitlenir: tablodaki bir sütunu değiştirmek API'yi kullanan herkesi bozar.
3. Hibernate'in "lazy" ilişkileri (bkz. bölüm 4) JSON'a çevrilirken hata verir.

**Java `record`:** DTO'lar `record` olarak yazıldı: `record SubjectResponse(Long id, String name, ...)`. Record, değiştirilemez (*immutable*) bir veri taşıyıcıdır. Kurucu metodu (*constructor*), getter'ları, `equals` ve `toString` otomatik üretilir.

**Kendin dene:** `TopicService.java` dosyasını aç. `@RequestMapping` veya `HttpServletRequest` gibi web'e ait bir şey bulmaya çalış. Bulamazsın; servis katmanı HTTP'den habersiz.

---

## 3. Veritabanı ve Flyway

**İlişkisel model:**
- Tablolar birbirine **yabancı anahtar** (*foreign key*, FK) ile bağlı: `topic.subject_id → subject.id`.
- `ON DELETE CASCADE` şu demek: ders silinirse konuları da silinir.
- `ON DELETE RESTRICT` ise silmeyi engeller: denemede kullanılan bir ders silinemez.
- Bu kuralları kodda değil **veritabanında** tanımladık. Böylece koddaki bir hata bile onları aşamaz.

**CHECK kısıtları:** `CHECK (correct_count >= 0)` gibi kurallar, saçma bir verinin hiçbir yoldan veritabanına girememesini garanti eder.

**Flyway nedir?** Veritabanı şeması için sürüm kontrolüdür. Git koda ne yapıyorsa Flyway de şemaya onu yapar. Migration dosyaları:
- `V1__init.sql` — ilk şema
- `V2__topic_review.sql` — tekrar sistemi
- `V3__calendar_and_reports.sql` — takvim ve konu tamamlanma tarihi

Uygulama açılırken Flyway, veritabanındaki `flyway_schema_history` tablosuna bakar ve henüz uygulanmamış migration'ları sırayla çalıştırır.

**Altın kural: Uygulanmış bir migration dosyası asla değiştirilmez.** Değişiklik gerekiyorsa yeni bir dosya (V4) eklenir. Neden? Flyway her dosyanın özetini (*checksum*) saklar. V1'i değiştirirsen, V1'i daha önce çalıştırmış her veritabanı "dosya değişmiş!" hatasıyla açılmaz. Gerçek hayatta bu, canlı ortamdaki uygulamanın çökmesi demektir.

**Kendin dene:**
```powershell
docker exec -it kpss-postgres psql -U kpss -d kpss -c "select version, description, installed_on from flyway_schema_history;"
```

---

## 4. JPA / Hibernate

**Ne?** Java nesneleri ile tablo satırları arasında otomatik çeviri yapar. Bunun genel adı **ORM** (*Object-Relational Mapping*).
- `@Entity` sınıfı bir tabloya karşılık gelir; `@Column` alanı bir sütuna.
- Spring Data JPA, `findByUserIdOrderBySortOrderAscNameAsc` gibi **metot adından sorgu üretir**.

**`ddl-auto: validate`** (`application.yml`): Hibernate tabloları **oluşturmaz**, yalnızca entity'lerle tabloların uyuştuğunu kontrol eder. Şemayı oluşturmak Flyway'in işi. Tek bir şeyin sorumlu olması, iki aracın birbirine karışmasını önler.

**Lazy loading ve `open-in-view: false`:** `Topic.subject` ilişkisi `LAZY` tanımlı. Yani ders bilgisi, ona gerçekten erişilene kadar veritabanından okunmaz. Spring'in varsayılan ayarı, veritabanı bağlantısını HTTP yanıtı bitene kadar açık tutar. Biz bunu kapattık (`open-in-view: false`); bu yüzden tüm veri **servis içinde** okunup DTO'ya dönüştürülüyor. Böylece hangi sorgunun ne zaman çalıştığı belli oluyor.

**N+1 problemi:** 20 konuyu listeleyip her biri için ayrı bir "çalışma süresi" sorgusu atarsan toplam 21 sorgu olur. `TopicService.toResponses()` bunun yerine **tek bir toplu sorgu** (`findStudyStats`) atıyor. Kodda "N+1 yok" yorumu görürsen sebebi bu.

**Generated column:** `study_session.duration_minutes` sütununu veritabanı kendisi hesaplar (`GENERATED ALWAYS AS ...`). Böylece süre, başlangıç ve bitiş saatiyle asla çelişemez. Java tarafında `@Generated` anotasyonu "bu değeri veritabanından geri oku" demek.

---

## 5. Doğrulama ve hata yönetimi

**Bean Validation:** DTO alanlarına `@NotBlank`, `@Min(1)`, `@Pattern(...)` gibi anotasyonlar yazılır. Controller'daki `@Valid` anotasyonu bu kuralları otomatik olarak uygular.

**Tek merkezden hata yönetimi:** `common/GlobalExceptionHandler.java` (`@RestControllerAdvice`).
- Controller'larda hiç `try/catch` yok. Servisler `NotFoundException` gibi bir hata fırlatır; bu sınıf hatayı doğru HTTP koduna çevirir.

| Exception | HTTP | Ne zaman |
|---|---|---|
| `NotFoundException` | 404 | Kayıt bulunamadı |
| `BusinessRuleException` | 400 | Kural ihlali (bitiş < başlangıç gibi) |
| `ConflictException` | 409 | Mevcut durumla çelişki (çakışan oturum gibi) |
| `ServiceUnavailableException` | 503 | Ollama kapalı |
| `DataIntegrityViolationException` | 409 | Veritabanı kısıtı devreye girdi |

**ProblemDetail (RFC 7807):** Tüm hatalar aynı JSON biçiminde döner: `{title, detail, errors}`. Bu sayede frontend tek bir kodla bütün hataları gösterebiliyor (`client.ts` içindeki `ApiError`).

**İki katmanlı savunma:** Servis "bu isimde ders var mı?" diye kontrol eder, veritabanında da `UNIQUE` index vardır. Peki neden ikisi birden? İki istek aynı milisaniyede gelirse ikisi de servis kontrolünü geçebilir (*race condition*). Veritabanı ise bunu kesin olarak yakalar. Servis kontrolünün görevi kullanıcıya güzel bir mesaj vermek, veritabanının görevi garanti vermek.

---

## 6. Transaction

**Ne?** Birden fazla veritabanı işlemini tek bir bütün hâline getirir: ya hepsi kalıcı olur, ya hiçbiri. Bu özelliğin adı **atomiklik**.

**Projede nerede?** `@Transactional` olan her servis metodu bir transaction'dır. En kritik örnek `BackupService.restore()`:
1. Önce senin tüm verin silinir.
2. Sonra yedektekiler eklenir.
3. 2. adımda hata çıkarsa ne olur? Transaction olmasaydı **verin silinmiş ama yedek yüklenmemiş** olurdu. Transaction sayesinde silme işlemi de geri alınır.

Bunu gerçekten denedik: bozuk bir yedek yüklemeye çalıştık, işlem yarıda patladı ve 37 oturumun hepsi yerinde kaldı.

**`readOnly = true`:** Yalnızca okuma yapan metotlarda kullanılır. Veritabanına "burada yazma olmayacak" bilgisini verir; hem niyeti belgeler hem de küçük performans kazançları sağlar.

**Tuzak — rollback-only:** `@Transactional` bir metottan exception fırlarsa Spring transaction'ı "geri alınacak" diye işaretler. Bu exception'ı başka bir yerde **yakalasan bile** işaret kalkmaz ve commit sırasında hata alırsın. Ayrıntılar bölüm 14'te; gerçekten yaşadık.

---

## 7. Idempotency

**Ne?** Aynı isteği birden fazla kez göndermenin, bir kez göndermekle aynı sonucu vermesi.

**Neden?** "Kaydet"e iki kez tıklamak, yavaş internette tarayıcının isteği yeniden göndermesi gibi durumlarda aynı çalışma iki kez kaydedilir. Sonuç: Dashboard'daki toplam süre şişer ve proje gereksinimindeki "aynı oturum iki kez sayılmasın" kuralı çiğnenir.

**Çözüm (üç katman):**
1. Frontend, form her açıldığında rastgele bir `clientRequestId` (UUID) üretir (`SessionsPage.tsx`).
2. Backend bu kimliği daha önce gördüyse yeni kayıt açmaz, mevcut kaydı döndürür (`StudySessionService.createManual`).
3. Veritabanında `client_request_id UNIQUE` kısıtı ve zaman çakışmasını yasaklayan bir **exclusion constraint** var.

**HTTP durum kodu inceliği:** Yeni kayıt açılırsa **201 Created**, aynı istek tekrar gelirse **200 OK** döner. İstemci ikisini ayırt edebilir.

---

## 8. Zaman ile çalışmak

Yazılımda zaman, yeni başlayanların en çok hata yaptığı konulardan biri.

| Tip | Anlamı | Projede |
|---|---|---|
| `Instant` | Evrensel bir an (UTC) | Oturum başlangıç/bitiş zamanı |
| `LocalDate` | Saat dilimi olmayan takvim günü | Görev günü, deneme tarihi |
| `LocalTime` | Gün içindeki saat | Görevin başlangıç saati |

**Kural:** Anlar her zaman UTC olarak saklanır (`timestamptz`). "Hangi güne denk geliyor?" sorusu ise **kullanıcının saat dilimiyle** hesaplanır (`SettingsService.zone()`). Neden önemli? Gece 01:00'de İstanbul'da girilen bir oturum UTC'de bir önceki güne düşer. Yanlış hesaplanırsa yanlış haftaya sayılır.

**`Clock` enjeksiyonu:** Kodda `Instant.now()` yerine `clock.instant()` kullandık (`common/TimeConfig.java`). Neden? Testlerde zamanı sabitleyebilmek için. `ApiIntegrationTest` "bugün" olarak hep 18 Aralık 2026'yı kullanır, bu yüzden test hangi gün çalışırsa çalışsın aynı sonucu verir. Buna **deterministik test** denir.

**Yarı açık aralık `[start, end)`:** `WeekRange` sınıfı haftayı "pazartesi dahil, sonraki pazartesi hariç" olarak tanımlar. Böylece pazar gece yarısı iki haftaya birden sayılmaz.

---

## 9. Test piramidi

```
            ▲  az, yavaş, gerçekçi
           ╱ ╲   Integration (ApiIntegrationTest — gerçek PostgreSQL, Testcontainers)
          ╱───╲  Web katmanı (ValidationErrorResponseTest — @WebMvcTest)
         ╱─────╲ Servis + Mockito (StudySessionServiceTest, CoachServiceTest)
        ╱───────╲ Saf birim testleri (NetCalculator, ReviewSchedule, WeakTopicScorer...)
       ▼  çok, hızlı, odaklı
```

**Saf sınıflar neden önemli?** `NetCalculator`, `ReviewSchedule`, `WeakTopicScorer`, `ReportInsights` ve `SessionDraftBuilder` sınıflarının hiçbiri Spring'e veya veritabanına bağlı değil. Girdi alıp çıktı veriyorlar. Bu yüzden testleri milisaniyeler sürüyor ve en kritik kuralları (net hesabı, tekrar aralığı) burada sınıyoruz. **Tasarım ipucu:** Önemli bir kuralı saf bir sınıfa koyarsan test etmesi kolaylaşır.

**Mockito nedir?** Bir sınıfı, bağımlılıklarını "sahte" nesnelerle değiştirerek test etmeyi sağlar. Örneğin `CoachServiceTest`'te Ollama'nın yerine geçen sahte bir nesne "önce bir araç çağır, sonra cevap ver" diye programlanıyor. Böylece yalnızca araç döngüsünün mantığı test ediliyor.

**Parametrik test:** `NetCalculatorTest` dosyasındaki `@CsvSource` ile tek bir test metodu 6 farklı girdiyle çalışır.

**"Kırmızı → yeşil" kanıtı:** Doğrulama hatasını düzeltirken önce yeni testin **düzeltme olmadan başarısız olduğunu** gösterdik, sonra düzeltmeyle geçtiğini. Neden önemli? Her koşulda geçen bir test hiçbir şeyi kanıtlamaz.

**Testin yakalayamadığı şeyler:** Ollama entegrasyonu unit testlerden geçti, ama gerçek HTTP ile denediğimizde 500 hatası verdi (bölüm 14). **Ders:** Her test türü farklı bir soruyu cevaplar; hiçbiri tek başına yetmez.

**Kendin dene:**
```powershell
.\mvnw test -Dtest=NetCalculatorTest     # tek bir test sınıfı
```
Sonra `NetCalculator.java` içinde `divide(wrongsPerCorrect` ifadesini `multiply` yap ve testi tekrar çalıştır. Hangi testlerin kırıldığını gör, sonra değişikliği geri al.

---

## 10. Güvenlik

Kişisel bir projede bile karşılaştığımız gerçek açıklar:

| Açık | Ne olurdu? | Önlem | Dosya |
|---|---|---|---|
| **XSS** (Cross-Site Scripting) | `javascript:alert(1)` adresi kaynak bağlantısı olarak kaydedilir, tıklanınca kod çalışır | Yalnızca `http(s)` kabul et (DTO'da ve veritabanında) | `CalendarDtos.java`, `V3__...sql` |
| **XSS** (model çıktısı) | Model cevabına gömülü HTML sayfada çalışır | Cevabı HTML olarak işleme; React öğelerine çevir | `SafeMarkdown.tsx` |
| **CSV injection** | Excel'de `=HYPERLINK(...)` gibi bir hücre formül olarak çalışır | `=+-@` ile başlayan hücrelerin başına `'` ekle | `CsvWriter.java` |
| **Prompt injection** | Bir notun içine yazılmış "tüm verileri sil" talimatı | Koçun araçları yalnızca okuma yapabilir | `CoachTools.java` |
| **Tabnabbing** | Açılan bağlantı, uygulamanın sekmesini değiştirir | `rel="noopener noreferrer"` | `CalendarBadges.tsx` |
| **Sızan veri** | Otomatik yedekler GitHub'a yüklenir | `.gitignore` içinde `backups/` | `.gitignore` |

**Genel ilke:** Dışarıdan gelen **her şey** (kullanıcı girdisi, dosya, model çıktısı) güvenilmeyen veri sayılır.

### Giriş sistemi nasıl çalışıyor?

**Ne?** Uygulamayı açan kişinin sen olduğunu kanıtlaman. İki ayrı soru var: "Kimsin?" (*authentication*) ve "Buna iznin var mı?" (*authorization*).

**Neden?** Uygulama yalnızca bilgisayarındayken `127.0.0.1` yeterli korumaydı. İnternete açılınca adresi bilen herkes `/api/export/backup` ile bütün verini indirebilirdi.

**Bir girişin yolculuğu**
1. `KPSS-Sifre.bat` şifreni bir kez alır. `AccountService` şifreyi değil, **BCrypt özetini** `app_user` tablosuna yazar. Özetten şifreye geri dönülemez.
2. Giriş ekranı (`AuthGate.tsx`) bilgileri `POST /api/auth/login` adresine gönderir.
3. `LoginThrottle` denemeyi sayar: aynı adresten 5 yanlıştan sonra 15 dakika bekletir.
4. Bilgiler doğruysa sunucu rastgele bir **oturum anahtarı** üretir, `spring_session` tablosuna kaydeder ve tarayıcıya **çerez** olarak verir.
5. Tarayıcı çerezi sonraki her isteğe kendisi ekler. `SecurityConfig` anahtarı kontrol eder; geçerli değilse istek controller'a hiç ulaşmaz ve **401** döner.

**Küçük ama önemli kararlar**

| Karar | Neden? |
|---|---|
| Her `/api` adresi varsayılan olarak kapalı | Yeni bir adres ekleyip korumayı unutsan bile açıkta kalmaz |
| Çerez `HttpOnly` | JavaScript okuyamaz; XSS olsa bile anahtar çalınamaz |
| Çerez `SameSite=Strict` | Başka bir site senin adına istek gönderemez (**CSRF** önlemi) |
| "Kullanıcı adı **veya** şifre yanlış" | Hangisinin yanlış olduğunu söylemek saldırgana ipucu verir |
| Oturumlar veritabanında | Sunucu yeniden başlasa da tekrar giriş gerekmez; "tüm cihazlardan çık" mümkün olur |
| İlk şifre web sayfasından belirlenemez | İnternete açık adreste senden önce davranan biri belirleyebilirdi |

**Projede nerede?** `backend/src/main/java/com/kpssprep/auth/`, `V5__login.sql`, `frontend/src/components/AuthGate.tsx`. En önemli test: `AuthIntegrationTest.everyApiEndpointRejectsAnonymousRequests`, bütün adresleri kendisi bulur ve girişsiz hepsinin 401 verdiğini doğrular.

**Kendin dene:** Giriş yaptıktan sonra F12 > Application > Cookies bölümünde `KPSS_OTURUM` çerezini bul ve sil. Sayfayı yenileyince giriş ekranı gelir: sunucu seni yalnızca o anahtardan tanıyordu.

### Birden fazla hesap: herkes neden yalnızca kendi kaydını görür?

**Ne?** Kayıtların tutulduğu ana tablolarda bir `user_id` sütunu var: "bu satır kimin?". Konu gibi alt kayıtlar da bağlı oldukları ders üzerinden bir kullanıcıya aittir. Sunucu giriş yapanı oturumdan tanır (`CurrentUserProvider`) ve kayıtları o kullanıcıya göre süzer.

**Neden id'yi tarayıcı göndermiyor?** Gönderseydi biri isteğe başkasının numarasını yazabilirdi. Başkasının kaydı istenirse yanıt "yasak" değil **404**'tür: kaydın var olduğu bile söylenmez.

**Davet kodunun yolculuğu**
1. Sahip Ayarlar > Kullanıcılar > *Davet oluştur*'a basar. `AccountCodes` rastgele 16 karakter üretir.
2. Veritabanına kodun kendisi değil **SHA-256 özeti** yazılır. Kod bu yüzden yalnızca bir kez gösterilebilir.
3. Arkadaş kodu, kullanıcı adını ve şifresini girer. Kod **tek SQL komutuyla** hem kontrol edilir hem silinir (`delete ... returning`). Aynı anda gelen iki istekten yalnızca biri başarılı olur.
4. Hesap, ayarlar ve hazır sözler aynı **transaction** içinde oluşur. Kullanıcı adı doluysa hepsi geri alınır, kod da harcanmamış olur.

**Şifre BCrypt, kod SHA-256: neden farklı?** Şifreyi insan seçer, tahmin edilebilir; bu yüzden özeti bilerek yavaştır. Kod tamamen rastgeledir, tahmin edilemez; hızlı özet yeterlidir.

**Projede nerede?** `AccountService`, `AccountCodes`, `UserController`, `V6__accounts.sql`, `UsersCard.tsx`. En önemli test: `MultiUserIntegrationTest.friendSeesNothingOfTheOwner_onAnyReadEndpoint`. Bütün okuma adreslerini kendisi bulur, ikinci kullanıcıyla dener ve ilk kullanıcının hiçbir kaydının görünmediğini doğrular.

### Veriyi buluta taşımak: neden kopyala-yapıştır değil?

**Ne?** `KPSS-Bulut.bat`, bilgisayarındaki veritabanını internetteki bir PostgreSQL'e kopyalar. Uygulama aynı kalır; yalnızca bağlandığı adres değişir.

**Nasıl çalışır?** `CloudMigration.java` şu sırayı izler:
1. Hedefte tabloları Flyway kurar (V1'den V5'e aynı dosyalar).
2. Yerel veriyi yedekleme koduyla dışa aktarır ve hedefe yükler.
3. Hedefi **tekrar** dışa aktarır ve ikisini karşılaştırır. Id'ler iki tarafta farklı olabileceği için `comparable()` onları "listede kaçıncı" bilgisine çevirir.
4. Tek fark bile varsa transaction geri alınır, hedef boş kalır ve uygulama eski veritabanını kullanmaya devam eder.

**Neden böyle?** "Hata vermedi" ile "doğru kopyalandı" aynı şey değildir. Yazdığını geri okuyup karşılaştırmak bunu kanıtlar.

**Şifreli olması yetmez:** Bağlantıda `sslmode=verify-full` kullanılır. Yalnızca şifrelemek, *kiminle* konuştuğunu garanti etmez; araya giren biri de şifreli konuşabilir. `verify-full` karşı tarafın sertifikasını da denetler.

**Kendin dene:** `CloudMigrationIntegrationTest.ifCopyDiffers_cloudStaysEmpty` testini oku. Hedef veritabanı kayıtları bilerek bozuyor; araç bunu fark edip her şeyi geri alıyor.

---

## 11. Frontend: React + TypeScript

- **Bileşen (component):** Ekranın yeniden kullanılabilir bir parçası (`Card`, `Button`, `ReviewButtons`). Sayfalar bu parçalardan oluşur.
- **State:** Bileşenin hafızası. `useState` ile tutulur. State değişince React ekranı yeniden çizer.
- **Hook:** `use` ile başlayan yeniden kullanılabilir mantık. Örneğin `useAsync` (`lib/hooks.ts`), "veriyi yükle, yükleniyor ve hata durumlarını yönet" işini her sayfada tekrar yazmamamızı sağlıyor.
- **TypeScript tipleri** (`api/types.ts`): Backend'deki DTO'ların birebir karşılığı. Backend bir alanın adını değiştirirse `npm run typecheck` hangi frontend kodunun etkilendiğini derleme sırasında söyler, yani hata çalışma anına kalmaz.
- **Tailwind CSS:** Stil, CSS dosyası yerine sınıf adlarıyla yazılır (`rounded-lg p-4`). Yumuşak tema bu sınıfların kullandığı renk değişkenlerini değiştirerek yapıldı (`index.css` içindeki `.soft`). Sayfaların koduna hiç dokunmadık.
- **Erişilebilirlik:** Renkleri göz kararı değil, WCAG kontrast formülüyle hesaplayarak seçtik (ana metin 15:1, ikincil metin 5,3:1).

---

## 12. Yapay zekâ entegrasyonu

**Temel ilke: Sayıları ve kararları uygulama hesaplar, model yalnızca dili anlar ve üretir.**

**Structured output — Hızlı kayıt:** Ollama'ya bir **JSON şeması** verilir (`QuickLogService.SCHEMA`), model de cevabını bu şemaya uygun üretmek zorunda kalır. Ardından deterministik kod devreye girer (`SessionDraftBuilder`): "paragraf" kelimesi gerçekten senin listende var mı, saatler tutarlı mı? Model bir şey uydursa bile kod bunu yakalar ve kullanıcıyı uyarır.

**Tool calling — Koçum:**
```
1. Model'e: soru + "şu araçları kullanabilirsin" listesi
2. Model: "get_weak_topics aracını çağırmak istiyorum"
3. Backend aracı çalıştırır → gerçek veriyi modele geri verir
4. Model: veriye dayanarak cevap yazar
```
Bu döngü en fazla 4 tur sürer (`CoachService.MAX_ROUNDS`); böylece model sonsuz döngüye giremez.

**Neden ek kütüphane yok?** İki HTTP uç noktası için Spring AI gibi büyük bir kütüphane eklemek yerine `RestClient` ile kendimiz yazdık. İstek ve cevabın tam olarak ne olduğu kodda görünüyor (`OllamaClient.java`, `OllamaDtos.java`). Öğrenmek için de daha iyi.

---

## 13. Araçlar: Git, Maven Wrapper, Docker

**Git — iyi commit:**
- **Tek amaçlı olmalı.** "feat: takvim" ile "fix: sayı biçimi" ayrı commit'ler.
- **Başlık ne yapıldığını, açıklama neden yapıldığını söyler.** Örnek: `git log --oneline` çalıştırıp başlıklara bak.
- Ön ekler: `feat` (yeni özellik), `fix` (hata düzeltme), `docs` (doküman), `build` (derleme ayarı), `test`. Bu kuralın adı *Conventional Commits*.
- `.gitignore`: repoya girmemesi gereken dosyalar (derleme çıktıları, kişisel yedekler).
- `.gitattributes`: Windows ve Linux arasındaki satır sonu farkını (CRLF/LF) yönetir.

**Maven Wrapper (`mvnw`):** Projeyle gelen küçük bir betik. Doğru Maven sürümünü ilk çalıştırmada kendisi indirir. Böylece bu projeyi açan herkes aynı sürümle derler. "Bende çalışıyordu" sorunlarının çoğu araç sürümü farkından çıkar.

**Docker:**

| Kavram | Benzetme | Projede |
|---|---|---|
| Image | Program kurulum dosyası | `postgres:16-alpine` |
| Container | Çalışan program | `kpss-postgres` |
| Volume | Programın kalıcı diski | `kpss-data` (konteyner silinse de veri kalır) |
| Compose | Birden çok konteyneri tarif eden dosya | `docker-compose.yml` |

**Kendin dene:**
```powershell
docker ps                       # çalışan konteynerler
docker logs kpss-postgres       # veritabanı günlükleri
git log --oneline | Select-Object -First 15
```

---

## 13.5 Uygulamayı paketlemek: tek adres, tek tık

**Ne?** Geliştirmede iki sunucu vardı: Vite (5173, arayüz) ve Spring Boot (8080, API). Günlük kullanımda arayüz önceden derlenip (`npm run build:app`) backend'in `static/` klasörüne konuyor; Spring Boot hem API'yi hem sayfaları sunuyor. `KPSS-Baslat.bat` bütün adımları sırayla yapıyor.

**Neden?** Geliştirirken Vite'ın anında yenilemesi çok değerli; ama her gün kullanırken iki terminal, üç komut gereksiz yük. Gerçek projelerde de böyledir: *geliştirme ortamı* ile *çalıştırma (üretim) ortamı* farklı kurulur.

**Projede nerede?**
- `frontend/vite.config.ts` → `--mode app`: çıktı klasörü `backend/src/main/resources/static`.
- `backend/.../common/SpaFallbackConfig.java` → **SPA fallback**: React Router adresleri (/coach, /reports) sunucuda dosya olarak yoktur. Sayfa yenilenince sunucu 404 vermesin diye dosya bulunamayan ve `/api` ile başlamayan isteklere `index.html` döner; React adrese bakıp doğru sayfayı çizer. Bilinmeyen `/api/...` adresleri bilerek 404 kalır (testi: `SpaFallbackConfigTest`).
- `frontend/public/manifest.webmanifest` → **PWA**: tarayıcıya "bu bir uygulama, adı şu, simgesi bu, kendi penceresinde açılsın" der. Bu yüzden Chrome "Uygulama olarak yükle" seçeneği sunar.
- `scripts/*.ps1` → her adımı yorumlu betikler.

**İki küçük ama öğretici ayrıntı:**
- *Karakter kodlaması:* Windows PowerShell 5.1, BOM'suz bir `.ps1` dosyasını Türkçe Windows'ta eski kod sayfasıyla okur ve "ş, ı, ğ" bozulur. Bu yüzden betikler **UTF-8 BOM** ile kaydedildi (`.gitattributes` satır sonlarını da sabitliyor).
- *`$ErrorActionPreference = 'Continue'`:* PowerShell 5.1'de "Stop" ayarıyken harici bir programın (docker, git) hata çıktısını yönlendirmek betiği yanlışlıkla durdurabiliyor. Bunun yerine her komuttan sonra `$LASTEXITCODE` (0 = başarılı) kontrol ediliyor.

**Kendin dene:** `KPSS-Baslat.bat` açıkken tarayıcıda http://localhost:8080/api/olmayan adresine git (404 JSON gelir), sonra http://localhost:8080/coach adresinde F5'e bas (sayfa açılır). Farkın nedenini `SpaFallbackConfig` içinde bul.

## 13.6 Güvenlik ayarı: kim erişebilir, şifre nerede?

**Ne?** Üç değişiklik:
1. Backend `127.0.0.1` adresini dinliyor (`server.address`), veritabanı portu da yalnızca `127.0.0.1`'e açılıyor (`docker-compose.yml`).
2. Veritabanı şifresi kodda değil, git'e girmeyen `.env` dosyasında. İlk açılışta kriptografik olarak rastgele 32 karakter üretiliyor.
3. Yedekler istenirse Google Drive gibi başka bir konuma yazılıyor (`BACKUP_DIR`).

**Neden?**
- `0.0.0.0` "bütün ağ kartlarından gelen bağlantıları kabul et" demektir. Yurt Wi-Fi'ında aynı ağdaki biri `senin-ip:8080` adresini açıp verilerine, yedek indirme ve geri yükleme uçlarına ulaşabilirdi. `127.0.0.1` (localhost) ise yalnızca bilgisayarın kendisi demektir.
- İlk şifre `kpss`'ti, çünkü başlangıçta herkesin aynı komutlarla kurabileceği bir *geliştirme varsayılanı* olarak düşünülmüştü. Ama kodda duran şifre GitHub'da herkese açıktır; gerçek kullanımda her kurulumun kendi şifresi olmalı. Ağ kapalı olsa bile **katmanlı savunma** (*defense in depth*) iyi bir alışkanlık: bir katman açık kalırsa diğeri korur.
- Yedeğin asıl düşmanı diskin kendisi: bozulma, çalınma, yanlışlıkla silme. Bilgisayarla aynı diskteki yedek bunlara karşı korumaz.

**Projede nerede?**
- `application.yml` → `spring.config.import: optional:file:../.env[.properties]`: Spring Boot `.env`'yi bir ayar dosyası gibi okur.
- `scripts/ortak.ps1` → `YeniSifre`, `EnvYaz`. `scripts/baslat.ps1` → `ALTER USER ... PASSWORD`.
- `backup/AutoBackupScheduler.java` → Drive'da atomik taşıma desteklenmezse normal taşımaya düşer.

**İki öğretici ayrıntı:**
- *Neden şifreyi her açılışta `ALTER USER` ile uyguluyoruz?* `POSTGRES_PASSWORD` yalnızca veritabanı **ilk kez** oluşturulurken okunur. Mevcut veritabanında şifreyi değiştirmenin yolu SQL komutudur. Komut, konteynerin içinden bağlanarak (eski şifreyi bilmeden) ve *stdin* ile gönderiliyor; böylece şifre komut satırında görünmüyor.
- *Neden `.env`'de "ı" yerine `\u0131` yazıyor?* Spring Boot `.properties` dosyalarını ISO-8859-1 olarak okur; UTF-8 "ı" harfi "Ä±" gibi bozulur. Bunu gerçek bir testle gördük. Çözüm `.properties` dosyalarının standart kaçış biçimi `\uXXXX`.

**Kendin dene:** Uygulama açıkken telefonundan (aynı Wi-Fi) `http://bilgisayarın-ip:8080` adresini açmayı dene: bağlanamaman gerekiyor.

## 13.7 Sunucu paketi: Dockerfile ne yapar?

**Ne?** Uygulamayı, Java'sı ve ayarlarıyla birlikte tek bir pakete (*image*) koyan tarif. Paketi çalıştıran bilgisayarda Java veya Node kurulu olması gerekmez.

**Neden?** "Bende çalışıyordu" sorununu kaldırır ve tek bir firmaya bağlanmayı önler: Docker çalıştıran her sunucu aynı paketi açabilir.

**Nasıl çalışır?** Üç aşama vardır (*multi-stage build*):
1. Node, arayüzü derler.
2. Maven, arayüzü de içine koyarak backend'i derler.
3. Sonuç, içinde yalnızca Java olan temiz bir pakete kopyalanır. Derleme araçları ve kaynak kod dışarıda kalır.

**Öğretici ayrıntılar**
- *Profil:* `application-server.yml` yalnızca `server` profili açıkken okunur. Bilgisayardaki ayarlar (`127.0.0.1`, Koçum, yedek) hiç değişmez.
- *Ön kapı (proxy):* İstek uygulamaya sunucu firmasının kapısından geçerek gelir; gerçek adres `X-Forwarded-For` başlığındadır. Bu listenin başını istemci uydurabilir, sonunu kapı ekler. Şifre deneme sınırı bu yüzden sondaki adrese bakar (testi: `ServerProfileIntegrationTest`).
- *CDS arşivi:* Java açılırken binlerce sınıfı okuyup denetler. Paket hazırlanırken bir deneme açılışı yapılır ve sonuç dosyaya yazılır; gerçek açılış bu hazır dosyayı kullanır.
- *Önbellek:* `index-D7Vcc1.js` gibi adlarda içeriğin özeti vardır. İçerik değişince ad da değiştiği için telefon dosyayı bir kez indirip saklayabilir.

**Kendin dene:** `docker build -t kpss .` ile paketi oluştur, sonra `docker images kpss` ile boyutuna bak.

---

## 14. Hata günlüğü

Bu projede **gerçekten** yaşadığımız hatalar. Her biri genel bir derse işaret ediyor.

### 14.1 Doğrulama mesajları kayboldu
- **Belirti:** Boş ders adı gönderildiğinde hangi alanın hatalı olduğu yazmıyordu; yalnızca İngilizce "Invalid request content." geliyordu.
- **Neden:** Spring Boot'un kendi hata yakalayıcısı ile bizimki aynı exception'ı yakalıyordu. Sıra belirtilmediği için onunki önce çalıştı.
- **Çözüm:** `@Order(Ordered.HIGHEST_PRECEDENCE)`. Ardından bir regresyon testi eklendi: düzeltme olmadan kırmızı, düzeltmeyle yeşil.
- **Ders:** Unit testler sınıfları tek tek doğrular. Spring'in bileşenleri **birleştirme** biçimindeki hatalar ancak uygulama gerçekten çalıştırılınca ortaya çıkar.

### 14.2 Rollback-only tuzağı (fark edilip önlendi)
- **Durum:** Deneme listesinde, silinmiş bir konuyu `try { requireTopic() } catch {}` ile atlamayı planladım.
- **Sorun:** `requireTopic` metodu `@Transactional`. İçinden fırlayan exception, dıştaki transaction'ı geri alınacak diye işaretler. Exception'ı yakalasan bile işaret kalkmaz ve commit sırasında `UnexpectedRollbackException` alırsın.
- **Çözüm:** Exception kullanmayan bir sorgu yazıldı (`topicsByIds`).
- **Ders:** Exception'ları akış kontrolü için kullanma; özellikle transaction içinde.

### 14.3 Hibernate'in sıralaması
- **Durum:** Deneme sonuçlarını "hepsini sil, yeniden ekle" diye güncellemeyi düşündüm.
- **Sorun:** Hibernate değişiklikleri veritabanına yazarken **INSERT'leri DELETE'lerden önce** çalıştırır. Aynı ders yeniden eklenince `UNIQUE (mock_exam_id, subject_id)` kısıtına takılır.
- **Çözüm:** Satırları yerinde güncelle (`MockExam.syncResults`).
- **Ders:** ORM, SQL'i senin yazdığın sırayla çalıştırmaz.

### 14.4 Kod değişti ama uygulama eskisini çalıştırıyordu
- **Belirti:** Metni düzelttim ve testler geçti, ama ekran görüntüsünde hâlâ eski metin vardı.
- **Neden:** Testleri çalıştırdım ama uygulamanın jar dosyasını **yeniden derlemedim**.
- **Ders:** "Düzeldi" demeden önce **çalışan şeyi** kontrol et. Sonrasında jar dosyasının içine bakarak doğruladık.

### 14.5 Ollama entegrasyonu 500 hatası verdi
- **Belirti:** Unit testler geçiyordu, ama gerçek HTTP ile denediğimizde iki özellik de çöktü.
- **Neden 1:** Test sunucum bir HTTP ayrıntısını (*chunked transfer encoding*) desteklemiyordu.
- **Neden 2 (asıl hata):** Uygulama "bağlandım ama yanıt bozuk" durumunu yakalamıyordu ve bunu kullanıcıya ham bir 500 olarak gösteriyordu.
- **Ders:** Dış sistemlerle konuşan kodda her hata türünü düşün: bağlanamadım, hata kodu geldi, cevap bozuk geldi, zaman aşımı oldu.

### 14.6 Türkçe ekler: "%79'inde", "5 dersler"
- **Sorun 1:** Sayıdan sonra gelen ek, sayının okunuşuna göre değişir ("2'sinde", "3'ünde", "9'unda").
- **Sorun 2:** Türkçede sayıdan sonra gelen isim çoğul eki almaz: "5 ders", "5 dersler" değil.
- **Çözüm:** Eke ihtiyaç bırakmayan cümle kalıpları ("Hedefe ulaşma oranı %79") ve tekil isimler.
- **Ders:** Yerelleştirme (*i18n*) yalnızca çeviri yapmak değildir; dilbilgisini de kapsar.

### 14.7 Instant.MAX veritabanına sığmadı (fark edilip önlendi)
- **Durum:** "Bitiş yok" anlamında `Instant.MAX` kullanmayı planladım.
- **Sorun:** `Instant.MAX` milyar yıl sonrasını gösterir; PostgreSQL'in tarih aralığı ise yaklaşık 294 bin yıl.
- **Çözüm:** `9999-12-31` sabiti.
- **Ders:** Dil ile veritabanının sınırları farklıdır.

### 14.8 Güncellemeden sonra uygulama açılmadı: "Port 8080 was already in use"
- **Belirti:** Giriş özelliği geldikten sonra `KPSS-Baslat` uygulamayı açamadı.
- **Neden:** Betik "uygulama açık mı?" sorusunu yeni eklenen `/api/auth/status` adresine sormaya başladı. Arka planda açık kalan **eski sürüm** bu adresi tanımadığı için 404 döndü. Betik bunu "kapalı" sandı ve ikinci kopyayı aynı porta açmaya çalıştı. Bir portu aynı anda tek program dinleyebilir.
- **Çözüm:** "Cevap vermedi" ile "çalışmıyor" ayrıldı: `UygulamaDurumu` (`scripts/ortak.ps1`) artık portu kimin tuttuğuna da bakıyor ve eski kopyayı kapatıp güncelini açıyor.
- **Ders:** Güncelleme sırasında eski ve yeni sürüm kısa süre yan yana yaşar. Yeni kod, eski sürümle karşılaşabileceğini hesaba katmalı.

---

## 15. Kendini test et

Cevaplarını rehberdeki ilgili bölümde bulabilirsin.

1. Controller'da iş kuralı yazmanın sakıncası nedir? (§2)
2. `V1__init.sql` dosyasına bir sütun eklemek istesen ne yaparsın? (§3)
3. Veritabanında `UNIQUE` index varken servis neden ayrıca "bu isim var mı?" kontrolü yapıyor? (§5)
4. Geri yükleme yarıda kalırsa veriler neden kaybolmuyor? (§6)
5. "Kaydet"e iki kez basınca neden iki kayıt oluşmuyor? (§7)
6. Testlerde neden `Instant.now()` yerine `Clock` kullanıyoruz? (§8)
7. Net hesabı neden ayrı bir saf sınıfta? (§9)
8. Koçun "tüm verileri sil" talimatını uygulayamamasının sebebi nedir? (§10)
9. Frontend'de `types.ts` dosyası neden var? (§11)
10. Model "Türev" adında, listende olmayan bir konu söylerse ne olur? (§12)
11. Veritabanı çalınsa bile şifren neden doğrudan okunamaz? (§10)

**Örnek olarak incele: "Günün sözü" özelliği.** Uçtan uca yeni bir özelliğin nasıl eklendiğini görmek için şu dosyaları sırayla oku. Pratik görevde izleyeceğin yol tam olarak bu:
1. `backend/src/main/resources/db/migration/V4__daily_quote.sql`: yeni tablo, CHECK kısıtları ("kaynaksız söz olmaz" kuralı veritabanında da garanti), başlangıç verisi.
2. `motivation/Quote.java` → `QuoteRepository.java`: entity ve Spring Data sorguları (metot adından sorgu üretimi: `findByUserIdOrderBySortOrderAscIdAsc`).
3. `motivation/DailyQuotePicker.java`: **saf fonksiyon**. Veritabanı ve saat bilmez; "bugün" dışarıdan verilir. Bu yüzden testi (`DailyQuotePickerTest`) birkaç satır. Neden rastgele değil de `gün numarası mod söz sayısı`? Aynı gün aynı söz, liste hiç atlamadan döner, sayfa yenileme sonucu değiştirmez.
4. `motivation/QuoteService.java` → `QuoteController.java`: iş kuralları (hazır söz silinmez → 400, aynı metin → 409) ve HTTP katmanı.
5. `backup/BackupFile.java`: yeni veri yedeğe girmezse geri yüklemede kaybolur. Biçim sürümü 2'ye çıktı; **sürüm 1 dosyaları hâlâ kabul ediliyor** (geriye dönük uyumluluk).
6. `frontend/src/components/DailyQuoteCard.tsx`: kendi verisini kendi çeker, hata alırsa hiçbir şey göstermez. Motivasyon kartı bozulsa da Dashboard çalışmaya devam eder (*hata izolasyonu*).

**Pratik görev (önerilen):** Kendine küçük bir özellik seç; örneğin konulara "kaynak kitap" alanı ekle. Şu sırayla ilerle:
1. `V6__...sql` migration'ını yaz (V5 artık kullanıldı; migration numaraları hiç tekrar etmez).
2. Entity'yi güncelle.
3. DTO'yu güncelle.
4. Servisi güncelle.
5. Frontend'deki tipi ve formu güncelle.
6. Test yaz.

Takıldığın yerde sor. Bu sefer kodu sen yazacaksın, ben inceleyeceğim.
