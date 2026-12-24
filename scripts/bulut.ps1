# Sınav Hazırlık Takip — verileri bulut veritabanına (Neon) kopyalar ve uygulamayı buluta geçirir.
# KPSS-Bulut.bat'a çift tıklayınca çalışır. Bilgisayardaki veritabanı SİLİNMEZ; istenirse aynı dosyayla geri dönülür.
. (Join-Path $PSScriptRoot 'ortak.ps1')
$Host.UI.RawUI.WindowTitle = 'Sınav Hazırlık Takip — Bulut veritabanı'

# Zaten buluttaysa: geri dönme seçeneği.
if (BulutSunucusu) {
    Write-Host 'Uygulama şu an bulut veritabanını kullanıyor.' -ForegroundColor Magenta
    Uyari 'Geri dönersen buluta geçtikten sonra eklediğin kayıtlar burada görünmez (bulutta durmaya devam eder).'
    $cevap = Read-Host '    Bu bilgisayardaki veritabanına geri dönmek ister misin? (E/H)'
    if ($cevap -match '^[Ee]') {
        UygulamayiDurdur
        EnvSil $BulutAnahtarlari
        Tamam 'Geri dönüldü. KPSS-Baslat ile açabilirsin.'
    } else { Bilgi 'Hiçbir şey değişmedi.' }
    Read-Host "`nKapatmak için Enter'a bas"
    exit 0
}

Write-Host 'Verilerin buluta kopyalanacak...' -ForegroundColor Magenta

# 1) Kaynak: bu bilgisayardaki veritabanı açık olmalı.
Adim 1 'Bu bilgisayardaki veritabanı'
$durum = docker inspect -f '{{.State.Health.Status}}' kpss-postgres 2>$null
if ($durum -ne 'healthy') { Dur 'Veritabanı kapalı. Önce KPSS-Baslat ile uygulamayı aç, sonra bunu tekrar çalıştır.' }
Tamam 'Açık.'

# 2) Hedef: Neon'daki bağlantı adresi. İçinde şifre olduğu için ekranda gösterilmez.
Adim 2 'Neon bağlantı adresi'
Bilgi 'Neon panelinde Connect düğmesine bas, postgresql:// ile başlayan adresi kopyala.'
Bilgi 'Buraya yapıştır (Ctrl+V ya da sağ tık) ve Enter''a bas. Şifre içerdiği için yazı yerine yıldız görünür ya da hiçbir şey görünmez.'
do {
    $hedef = BulutAdresiniCoz (GizliOku '    Bağlantı adresi')
    if (-not $hedef) { Uyari 'Bu bir bağlantı adresine benzemiyor ya da şifre kısmı yıldızlı kopyalanmış. Neon''daki kopyalama düğmesini kullan.' }
} while (-not $hedef)
Tamam "Sunucu: $($hedef.Sunucu)"
if (-not (BulutaUlasiliyorMu $hedef.Sunucu)) {
    Dur 'Bu sunucuya ulaşılamadı. İnternetin varsa bu ağ veritabanı bağlantısını engelliyor olabilir; telefonunun internetiyle dene.'
}
Tamam 'Sunucuya ulaşılıyor.'

# 3) Son onay. Kopyalama sırasında yeni kayıt eklenmesin diye uygulama kapatılır.
Adim 3 'Onay'
Bilgi 'Yapılacaklar: uygulamayı kapat, yedek al, verileri buluta kopyala, iki tarafı karşılaştır, aynıysa buluta geç.'
Bilgi 'Bu bilgisayardaki veritabanı olduğu gibi kalır.'
$cevap = Read-Host '    Başlayayım mı? (E/H)'
if ($cevap -notmatch '^[Ee]') { Bilgi 'Vazgeçildi, hiçbir şey değişmedi.'; Read-Host "`nKapatmak için Enter'a bas"; exit 0 }
UygulamayiDurdur

# 4) Asıl iş Java tarafında (CloudMigration.java). Adres ve şifre komut satırına yazılmaz.
Adim 4 'Kopyalanıyor ve karşılaştırılıyor (birkaç dakika sürebilir)'
$env:KPSS_HEDEF_URL = $hedef.Url
$env:KPSS_HEDEF_KULLANICI = $hedef.Kullanici
$env:KPSS_HEDEF_SIFRE = $hedef.Sifre
Push-Location (Join-Path $Root 'backend')
try {
    .\mvnw.cmd -q spring-boot:run "-Dspring-boot.run.arguments=--app.cloud.migrate=true --server.port=0 --logging.level.root=WARN --logging.level.org.flywaydb=ERROR --spring.main.banner-mode=off"
    $kod = $LASTEXITCODE
} finally {
    Pop-Location
    Remove-Item Env:KPSS_HEDEF_URL, Env:KPSS_HEDEF_KULLANICI, Env:KPSS_HEDEF_SIFRE
}
if ($kod -ne 0) { Dur 'Buluta geçilmedi. Uygulama eskisi gibi bu bilgisayardaki veritabanını kullanmaya devam eder. Yukarıdaki HATA satırı nedenini gösterir.' }

# 5) Karşılaştırma başarılı: uygulama bundan sonra bulutu kullanır.
EnvYaz 'CLOUD_DB_USER' $hedef.Kullanici
EnvYaz 'CLOUD_DB_PASSWORD' $hedef.Sifre
EnvYaz 'CLOUD_DB_URL' $hedef.Url
Tamam 'Buluta geçildi. KPSS-Baslat ile uygulamayı açabilirsin; kullanıcı adın ve şifren aynı.'
Read-Host "`nKapatmak için Enter'a bas"
