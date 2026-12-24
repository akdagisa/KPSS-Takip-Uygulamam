# Sınav Hazırlık Takip — uygulamayı başlatır. KPSS-Baslat.bat'a çift tıklayınca çalışır.
# Sırayla: (1) zaten açık mı? (2) Docker + veritabanı (3) arayüz derlemesi (4) yapay zekâ kontrolü (5) backend.
. (Join-Path $PSScriptRoot 'ortak.ps1')
$Host.UI.RawUI.WindowTitle = 'Sınav Hazırlık Takip'
Set-Location $Root

Write-Host "Sınav Hazırlık Takip başlatılıyor..." -ForegroundColor Magenta

# 1) Zaten çalışıyorsa ikinci bir kopya açmaya gerek yok (8080 portu dolu olurdu).
Adim 1 'Uygulama zaten açık mı?'
$durum = UygulamaDurumu
if ($durum -eq 'aciliyor') {
    Bilgi 'Uygulama şu an başka bir pencerede açılıyor, hazır olmasını bekliyorum...'
    for ($i = 0; $i -lt 60 -and $durum -eq 'aciliyor'; $i++) { Start-Sleep -Seconds 1; $durum = UygulamaDurumu }
}
switch ($durum) {
    'acik' {
        Tamam 'Zaten çalışıyor, pencere açılıyor.'
        TarayicidaAc
        Start-Sleep -Seconds 2
        exit 0
    }
    'baska' {
        $ad = (Get-Process -Id (PortSureci) -ErrorAction SilentlyContinue).ProcessName
        Dur "8080 portunu başka bir program kullanıyor: $ad. O programı kapatıp KPSS-Baslat'ı tekrar çalıştır."
    }
    'kapali' { Bilgi 'Kapalı, başlatıyorum.' }
    default {   # eski ya da hâlâ açılamamış
        Uyari 'Eski ya da takılı kalmış bir kopya açık. Kapatıp güncel halini başlatıyorum (verilerin veritabanında, kaybolmaz).'
        UygulamayiDurdur
        if (PortSureci) { Dur 'Eski kopya kapatılamadı. Bilgisayarı yeniden başlatıp tekrar dene.' }
        Tamam 'Eski kopya kapatıldı.'
    }
}

# 2) Veritabanı ya buluttadır (KPSS-Bulut ile geçildiyse; Docker gerekmez) ya da bu bilgisayarda Docker içinde.
Adim 2 'Veritabanı'
$bulut = BulutSunucusu
if ($bulut) {
    if (-not (BulutaUlasiliyorMu $bulut)) {
        Dur 'Bulut veritabanına ulaşılamadı. İnternetini kontrol et; bağlıysan bu ağ veritabanı bağlantısını engelliyor olabilir (telefonunun internetiyle dene).'
    }
    Tamam 'Bulut veritabanı kullanılıyor.'
} else {
    # Docker Desktop kapalıysa açıp hazır olmasını bekleriz.
    docker info *> $null
    if ($LASTEXITCODE -ne 0) {
        $dockerExe = "$Env:ProgramFiles\Docker\Docker\Docker Desktop.exe"
        if (-not (Test-Path $dockerExe)) { Dur 'Docker Desktop bulunamadı. Kurulu olduğundan emin ol.' }
        Bilgi 'Docker Desktop kapalı, açıyorum (ilk açılış 1-2 dakika sürebilir)...'
        Start-Process $dockerExe
        $sure = 0
        do { Start-Sleep -Seconds 3; $sure += 3; docker info *> $null } while ($LASTEXITCODE -ne 0 -and $sure -lt 180)
        if ($LASTEXITCODE -ne 0) { Dur 'Docker 3 dakikada hazır olmadı. Docker Desktop penceresine bak, sonra tekrar dene.' }
    }
    Tamam 'Docker hazır.'

    # Veritabanı şifresi: ilk açılışta rastgele üretilip .env'ye yazılır. docker compose ve Spring Boot ikisi de oradan okur.
    $ayarlar = EnvOku
    if (-not $ayarlar['DB_PASSWORD']) {
        EnvYaz 'DB_PASSWORD' (YeniSifre)
        $ayarlar = EnvOku
        Bilgi 'Güçlü bir veritabanı şifresi üretildi ve .env dosyasına kaydedildi (GitHub''a gönderilmez).'
    }

    docker compose up -d *> $null       # postgres konteynerini başlatır; ayar değiştiyse yeniden oluşturur (veriler volume'da kalır)
    if ($LASTEXITCODE -ne 0) { Dur "Veritabanı konteyneri başlatılamadı. Elle denemek için: docker compose up -d" }
    $sure = 0
    do {
        $durum = docker inspect -f '{{.State.Health.Status}}' kpss-postgres 2>$null
        if ($durum -eq 'healthy') { break }
        Start-Sleep -Seconds 2; $sure += 2
    } while ($sure -lt 60)
    if ($durum -ne 'healthy') { Dur 'Veritabanı 60 saniyede hazır olmadı.' }
    # Şifreyi veritabanına uygula. POSTGRES_PASSWORD yalnızca İLK kurulumda kullanıldığı için mevcut veritabanında
    # şifreyi bu komut değiştirir. Konteynerin içinden bağlandığımız için eski şifreyi bilmek gerekmez.
    # Komut stdin ile gönderilir: şifre işlem listesinde (komut satırında) görünmez. Her açılışta güvenle tekrar edilebilir.
    "ALTER USER kpss WITH PASSWORD '$($ayarlar['DB_PASSWORD'])';" | docker exec -i kpss-postgres psql -q -U kpss -d kpss *> $null
    if ($LASTEXITCODE -ne 0) { Dur 'Veritabanı şifresi uygulanamadı.' }
    Tamam 'Veritabanı hazır (kpss-postgres, yalnızca bu bilgisayardan erişilebilir). Verilerin Docker "volume" içinde saklanıyor.'
}

# 3) Arayüz: React kodu derlenip backend'in static klasörüne yazılır; böylece tek adres yeter.
#    Sadece gerekirse derleriz: hiç derlenmemişse ya da frontend dosyaları son derlemeden yeniyse.
Adim 3 'Arayüz (frontend)'
$index = Join-Path $Static 'index.html'
$frontend = Join-Path $Root 'frontend'
$derle = $true
if (Test-Path $index) {
    $sonDerleme = (Get-Item $index).LastWriteTime
    $yeniDosya = Get-ChildItem (Join-Path $frontend 'src'), (Join-Path $frontend 'public'), (Join-Path $frontend 'index.html'), (Join-Path $frontend 'package.json') -Recurse -File |
        Where-Object { $_.LastWriteTime -gt $sonDerleme } | Select-Object -First 1
    $derle = [bool]$yeniDosya
}
if ($derle) {
    Push-Location $frontend
    if (-not (Test-Path 'node_modules')) {
        Bilgi 'Kütüphaneler ilk kez indiriliyor (npm install)...'
        npm install --no-audit --no-fund
        if ($LASTEXITCODE -ne 0) { Pop-Location; Dur 'npm install başarısız oldu.' }
    }
    Bilgi 'Arayüz derleniyor (npm run build:app)...'
    npm run build:app
    $kod = $LASTEXITCODE
    Pop-Location
    if ($kod -ne 0) { Dur 'Arayüz derlenemedi. Yukarıdaki hata mesajına bak.' }
    Tamam 'Arayüz derlendi.'
} else {
    Tamam 'Arayüz güncel, derlemeye gerek yok.'
}

# 4) Yapay zekâ (Ollama) zorunlu değil: kapalıysa uygulama çalışır, yalnızca Koçum ve Hızlı kayıt devre dışı kalır.
Adim 4 'Yapay zekâ (Ollama)'
try { Invoke-WebRequest 'http://localhost:11434/api/tags' -UseBasicParsing -TimeoutSec 2 | Out-Null; Tamam 'Ollama açık, Koçum kullanılabilir.' }
catch { Uyari 'Ollama kapalı görünüyor. Uygulama çalışır; Koçum için Ollama uygulamasını aç.' }

# 5) Backend hazır olunca pencereyi açacak küçük bir "bekçi" süreci başlatırız, sonra backend'i bu pencerede çalıştırırız.
Adim 5 'Backend başlatılıyor'
$ortak = Join-Path $PSScriptRoot 'ortak.ps1'
$bekci = ". '$ortak'; for (`$i = 0; `$i -lt 180; `$i++) { if (UygulamaAcikMi) { TarayicidaAc; break }; Start-Sleep -Seconds 1 }"
Start-Process powershell -WindowStyle Hidden -ArgumentList '-NoProfile', '-ExecutionPolicy', 'Bypass', '-Command', $bekci

Write-Host ""
Write-Host "    Hazır olunca uygulama penceresi kendiliğinden açılacak: $AppUrl" -ForegroundColor Magenta
Write-Host "    BU PENCERE AÇIK KALDIĞI SÜRECE UYGULAMA ÇALIŞIR. Kapatmak için bu pencereyi kapat." -ForegroundColor Magenta
Write-Host ""

Set-Location (Join-Path $Root 'backend')
.\mvnw.cmd -q spring-boot:run
if (Test-Path $Isaret) { Remove-Item $Isaret; exit 0 }   # güncelleme için durduruldu: sessizce kapan
if ($LASTEXITCODE -ne 0) {
    Write-Host ""
    Uyari "Backend durdu (çıkış kodu $LASTEXITCODE). Yukarıdaki mesajlar nedenini gösterir."
    Read-Host "Kapatmak için Enter'a bas"
}
