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

# Uygulama şu an açık mı? Backend'e küçük bir istek atıp cevap gelip gelmediğine bakar.
function UygulamaAcikMi {
    try { Invoke-WebRequest "$AppUrl/api/settings" -UseBasicParsing -TimeoutSec 2 | Out-Null; return $true }
    catch { return $false }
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
