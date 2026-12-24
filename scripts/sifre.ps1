# Sınav Hazırlık Takip — uygulama sahibinin giriş bilgilerini (kullanıcı adı ve şifre) belirler ya da unutulan şifreyi yeniler.
# KPSS-Sifre.bat'a çift tıklayınca çalışır. Şifre hiçbir dosyaya yazılmaz; veritabanına yalnızca özeti (BCrypt) girer.
. (Join-Path $PSScriptRoot 'ortak.ps1')
$Host.UI.RawUI.WindowTitle = 'Sınav Hazırlık Takip — Şifre belirle'

Write-Host "Giriş bilgileri belirleniyor..." -ForegroundColor Magenta

# 1) Bilgiler veritabanına yazılacağı için veritabanı açık olmalı.
Adim 1 'Veritabanı'
$bulut = BulutSunucusu
if ($bulut) {
    if (-not (BulutaUlasiliyorMu $bulut)) { Dur 'Bulut veritabanına ulaşılamadı. İnternet bağlantını kontrol et.' }
} else {
    $durum = docker inspect -f '{{.State.Health.Status}}' kpss-postgres 2>$null
    if ($durum -ne 'healthy') { Dur 'Veritabanı kapalı. Önce KPSS-Baslat ile uygulamayı aç, sonra bunu tekrar çalıştır.' }
}
Tamam 'Veritabanı açık.'

# 2) Şifre yazılırken ekranda görünmez; yazım hatasına karşı iki kez sorulur.
Adim 2 'Kullanıcı adı ve şifre'
do {
    $ad = (Read-Host '    Kullanıcı adı (İngilizce harf ve rakam, en az 3 karakter)').Trim()
    $uygun = $ad -match '^[A-Za-z0-9._-]{3,50}$'
    if (-not $uygun) { Uyari 'Yalnızca İngilizce harf, rakam, nokta, tire ve alt çizgi kullanabilirsin.' }
} while (-not $uygun)
Bilgi 'İpucu: birbiriyle ilgisiz 3-4 kelime, hem uzun hem hatırlaması kolay bir şifre olur.'
do {
    $sifre = GizliOku '    Şifre (en az 12 karakter)'
    $uygun = $false
    if ($sifre.Length -lt 12) { Uyari 'Şifre en az 12 karakter olmalı.'; continue }
    if ([System.Text.Encoding]::UTF8.GetByteCount($sifre) -gt 72) { Uyari 'Şifre çok uzun, biraz kısalt.'; continue }
    if ($sifre -cne (GizliOku '    Şifre (tekrar)')) { Uyari 'İki şifre aynı değil, baştan yaz.'; continue }
    $uygun = $true
} while (-not $uygun)

# 3) Uygulama kısa süreliğine "yalnızca giriş bilgisini kaydet" kipinde çalışır ve kapanır. Açık olan uygulamayı etkilemez.
#    Şifre komut satırına yazılmaz (işlem listesinde görünürdü); yalnızca bu pencerenin ortam değişkeniyle aktarılır.
Adim 3 'Kaydediliyor (yarım dakika sürebilir)'
$env:KPSS_KULLANICI = $ad
$env:KPSS_SIFRE_B64 = [Convert]::ToBase64String([System.Text.Encoding]::UTF8.GetBytes($sifre))   # Türkçe harfler bozulmasın
Push-Location (Join-Path $Root 'backend')
try {
    .\mvnw.cmd -q spring-boot:run "-Dspring-boot.run.arguments=--app.auth.setup=true --app.backup.enabled=false --server.port=0 --logging.level.root=WARN --spring.main.banner-mode=off"
    $kod = $LASTEXITCODE
} finally {
    Pop-Location
    Remove-Item Env:KPSS_KULLANICI, Env:KPSS_SIFRE_B64
}
if ($kod -ne 0) { Dur 'Giriş bilgileri kaydedilemedi. Yukarıdaki mesaj nedenini gösterir.' }
Tamam 'Kaydedildi. Senin hesabınla giriş yapılmış tüm cihazlardan çıkıldı.'
Bilgi 'Artık uygulamada bu bilgilerle giriş yapabilirsin.'
Read-Host "`nKapatmak için Enter'a bas"
