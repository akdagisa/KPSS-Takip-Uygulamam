# Ortak yardımcılar: baslat.ps1 ve guncelle.ps1 bu dosyayı yükler (dot-sourcing: ". ortak.ps1").
# Not: Bu dosyalar "UTF-8 BOM" ile kaydedilir; Windows PowerShell 5.1 BOM'suz dosyada Türkçe harfleri bozar.

$ErrorActionPreference = 'Continue'   # Hataları kendimiz $LASTEXITCODE ile kontrol ediyoruz (bkz. öğrenme rehberi)
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8

$Root    = Split-Path -Parent $PSScriptRoot          # repo kök klasörü (scripts klasörünün bir üstü)
$AppUrl  = 'http://localhost:8080'
$Static  = Join-Path $Root 'backend\src\main\resources\static'
$Isaret  = Join-Path $PSScriptRoot '.yeniden-baslatiliyor'   # guncelle.ps1 eski sürümü durdururken bırakır

function Adim([string]$no, [string]$metin) { Write-Host ""; Write-Host "[$no] $metin" -ForegroundColor Cyan }
function Tamam([string]$metin) { Write-Host "    ✓ $metin" -ForegroundColor Green }
function Bilgi([string]$metin) { Write-Host "    · $metin" -ForegroundColor Gray }
function Uyari([string]$metin) { Write-Host "    ! $metin" -ForegroundColor Yellow }
function Dur([string]$metin) {
    Write-Host ""
    Write-Host "    ✗ $metin" -ForegroundColor Red
    Read-Host "`nKapatmak için Enter'a bas"
    exit 1
}

# ---- .env: gizli yerel ayarlar (git'e girmez). Spring Boot bu dosyayı .properties olarak okur:
#      ters bölü kaçış karakteridir ve Türkçe harfler bozulur. Bu yüzden yazarken yollar "/" ile,
#      ASCII dışı harfler \uXXXX kaçış koduyla yazılır (ör. "Drive'ım" -> "Drive'\u0131m").
$EnvDosyasi = Join-Path $Root '.env'

function EnvOku {
    $sonuc = @{}
    if (Test-Path $EnvDosyasi) {
        foreach ($satir in Get-Content $EnvDosyasi) {
            if ($satir -match '^\s*([A-Z_]+)\s*=(.*)$') { $sonuc[$Matches[1]] = $Matches[2] }
        }
    }
    return $sonuc
}

function EnvKacisli([string]$deger) {
    $deger = $deger -replace '\\', '/'
    $sb = New-Object System.Text.StringBuilder
    foreach ($ch in $deger.ToCharArray()) {
        if ([int]$ch -lt 128) { [void]$sb.Append($ch) } else { [void]$sb.AppendFormat('\u{0:x4}', [int]$ch) }
    }
    return $sb.ToString()
}

function EnvYaz([string]$anahtar, [string]$deger) {
    $satirlar = @()
    if (Test-Path $EnvDosyasi) { $satirlar = @(Get-Content $EnvDosyasi | Where-Object { $_ -notmatch "^\s*$anahtar\s*=" }) }
    $satirlar += "$anahtar=$(EnvKacisli $deger)"
    [System.IO.File]::WriteAllLines($EnvDosyasi, [string[]]$satirlar, (New-Object System.Text.UTF8Encoding $false))
}

function EnvSil([string[]]$anahtarlar) {
    if (-not (Test-Path $EnvDosyasi)) { return }
    $satirlar = @(Get-Content $EnvDosyasi | Where-Object { ($_ -split '=', 2)[0].Trim() -notin $anahtarlar })
    [System.IO.File]::WriteAllLines($EnvDosyasi, [string[]]$satirlar, (New-Object System.Text.UTF8Encoding $false))
}

# Bulut veritabanı: .env'de CLOUD_DB_URL varsa uygulama onu kullanır, yoksa bu bilgisayardaki Docker veritabanını.
$BulutAnahtarlari = 'CLOUD_DB_URL', 'CLOUD_DB_USER', 'CLOUD_DB_PASSWORD'
function BulutSunucusu {
    if ((EnvOku)['CLOUD_DB_URL'] -match '//([^:/?]+)') { return $Matches[1] }
    return $null
}

# Buluta ağdan ulaşılabiliyor mu? Bazı yurt/okul ağları veritabanı kapısını (5432) kapatır.
function BulutaUlasiliyorMu([string]$sunucu) {
    $istemci = New-Object System.Net.Sockets.TcpClient
    try { return $istemci.ConnectAsync($sunucu, 5432).Wait(10000) }
    catch { return $false }
    finally { $istemci.Dispose() }
}

# Neon'un verdiği adresi (postgresql://kullanici:sifre@sunucu/veritabani?...) uygulamanın beklediği üç parçaya ayırır.
#  * "-pooler" kaldırılır: tablo kurulumu (Flyway) doğrudan bağlantı ister.
#  * verify-full: bağlantı şifrelenir VE karşıdakinin gerçekten o sunucu olduğu sertifikayla doğrulanır.
function BulutAdresiniCoz([string]$metin) {
    if ($metin -notmatch 'postgres(?:ql)?://([^:/@\s]+):([^@\s]+)@([^:/?\s]+)(?::\d+)?/([^?\s''"]+)') { return $null }
    $kullanici, $sifre, $sunucu, $veritabani = $Matches[1], $Matches[2], $Matches[3], $Matches[4]
    if ($sifre -match '^\*+$') { return $null }   # adres, şifre gizliyken kopyalanmış
    $sunucu = $sunucu -replace '^([^.]+)-pooler\.', '$1.'
    return @{
        Sunucu    = $sunucu
        Url       = "jdbc:postgresql://${sunucu}:5432/${veritabani}?sslmode=verify-full&sslfactory=org.postgresql.ssl.DefaultJavaSSLFactory"
        Kullanici = [Uri]::UnescapeDataString($kullanici)
        Sifre     = [Uri]::UnescapeDataString($sifre)
    }
}

# Yazılan karakterler ekranda görünmez.
function GizliOku([string]$soru) {
    $gizli = Read-Host $soru -AsSecureString
    return (New-Object System.Net.NetworkCredential('', $gizli)).Password
}

# Kriptografik rastgele, yalnızca harf ve rakam (SQL ve URL içinde kaçış gerektirmesin diye).
function YeniSifre([int]$uzunluk = 32) {
    $harfler = 'ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789'.ToCharArray()
    $bytes = New-Object byte[] $uzunluk
    [System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
    return -join ($bytes | ForEach-Object { $harfler[$_ % $harfler.Length] })
}

# Uygulama şu an açık mı? Backend'e küçük bir istek atıp cevap gelip gelmediğine bakar (bu adres girişsiz de açıktır).
# 127.0.0.1: "localhost" Windows'ta önce IPv6'yı dener ve bazen saniyelerce bekletir.
$KontrolUrl = 'http://127.0.0.1:8080'
function UygulamaAcikMi {
    try { Invoke-WebRequest "$KontrolUrl/api/auth/status" -UseBasicParsing -TimeoutSec 3 | Out-Null; return $true }
    catch { return $false }
}

# 8080 portunu dinleyen sürecin numarası; kimse dinlemiyorsa $null.
function PortSureci {
    return (Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue | Select-Object -First 1).OwningProcess
}

# Bizim backend süreçlerimiz (java). KPSS-Sifre ve KPSS-Bulut'un kısa süreli süreçleri (port 0) sayılmaz.
function KpssSurecleri {
    return @(Get-CimInstance Win32_Process -Filter "Name = 'java.exe'" -ErrorAction SilentlyContinue |
        Where-Object { $_.CommandLine -like '*KpssPrepApplication*' -and $_.CommandLine -notlike '*server.port=0*' } |
        ForEach-Object { $_.ProcessId })
}

# Portu tutan program bizim uygulama mı? Süreç adından anlaşılmazsa her sürümde bulunan tanıtım dosyasına bakılır.
function PortBizimMi($surec) {
    if ((KpssSurecleri) -contains $surec) { return $true }
    # 'kpss-prep': görünen addan bağımsız uygulama kodu. 'KPSS Takip': ad değişmeden önceki sürümler.
    try {
        $tanitim = (New-Object System.Net.WebClient).DownloadString("$KontrolUrl/manifest.webmanifest")
        return ($tanitim -like '*kpss-prep*') -or ($tanitim -like '*KPSS Takip*')
    }
    catch { return $false }
}

# acik     : güncel uygulama cevap veriyor
# eski     : bizim uygulama portu tutuyor ama cevap veremiyor (güncellemeden önceki sürüm ya da takılmış)
# aciliyor : başlatılmış, henüz hazır değil
# baska    : portu başka bir program kullanıyor
# kapali   : çalışan bir şey yok
function UygulamaDurumu {
    if (UygulamaAcikMi) { return 'acik' }
    $surec = PortSureci
    if ($surec) {
        if (PortBizimMi $surec) { return 'eski' } else { return 'baska' }
    }
    if ((KpssSurecleri).Count -gt 0) { return 'aciliyor' }
    return 'kapali'
}

# Yalnızca bizim uygulamayı durdurur. Kayıtlı veriler veritabanında olduğu için kaybolmaz.
function UygulamayiDurdur {
    $surecler = @(KpssSurecleri)
    $surec = PortSureci
    if ($surec -and (PortBizimMi $surec)) { $surecler += $surec }
    if ($surecler.Count -eq 0) { return }
    New-Item -ItemType File -Force $Isaret | Out-Null   # eski pencereye: 'bu bir hata değil', sessizce kapansın
    $surecler | Select-Object -Unique | ForEach-Object { Stop-Process -Id $_ -Force -ErrorAction SilentlyContinue }
    for ($i = 0; $i -lt 10 -and (PortSureci); $i++) { Start-Sleep -Seconds 1 }
    Start-Sleep -Seconds 2   # eski pencere işareti görüp kapansın
    Remove-Item $Isaret -Force -ErrorAction SilentlyContinue   # eski pencere yoksa işaret ortada kalmasın
}

# Uygulamayı ayrı bir pencerede açar. Chrome/Edge varsa "--app" ile: adres çubuğu olmayan, uygulama gibi bir pencere.
function TarayicidaAc {
    $adaylar = @(
        "$Env:ProgramFiles\Google\Chrome\Application\chrome.exe",
        "${Env:ProgramFiles(x86)}\Google\Chrome\Application\chrome.exe",
        "$Env:LocalAppData\Google\Chrome\Application\chrome.exe",
        "${Env:ProgramFiles(x86)}\Microsoft\Edge\Application\msedge.exe",
        "$Env:ProgramFiles\Microsoft\Edge\Application\msedge.exe"
    )
    $tarayici = $adaylar | Where-Object { $_ -and (Test-Path $_) } | Select-Object -First 1
    if ($tarayici) { Start-Process $tarayici "--app=$AppUrl" }
    else { Start-Process $AppUrl }   # varsayılan tarayıcıda normal sekme
}
