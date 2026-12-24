# Sınav Hazırlık Takip — GitHub'daki son sürümü indirir, ne değiştiğini gösterir, gerekirse uygulamayı yeniden başlatır.
# KPSS-Guncelle.bat'a çift tıklayınca çalışır.
. (Join-Path $PSScriptRoot 'ortak.ps1')
$Host.UI.RawUI.WindowTitle = 'Sınav Hazırlık Takip — Güncelleme'
Set-Location $Root

Write-Host "Sınav Hazırlık Takip güncelleniyor..." -ForegroundColor Magenta

# 1) Senin elle yaptığın, henüz commit etmediğin değişiklik varsa dokunmayız; üzerine yazılmasın.
Adim 1 'Yerel değişiklik kontrolü'
$yerel = git status --porcelain --untracked-files=no
if ($LASTEXITCODE -ne 0) { Dur 'git çalışmadı. Bu klasör bir git deposu mu?' }
if ($yerel) {
    Uyari 'Bu dosyalarda senin yaptığın, kaydedilmemiş değişiklikler var:'
    $yerel | ForEach-Object { Bilgi $_ }
    Dur 'Güncellemeyi durdurdum ki değişikliklerin kaybolmasın. Ne yapacağımızı birlikte konuşalım.'
}
Tamam 'Yerel değişiklik yok.'

# 2) git pull: GitHub'daki yeni commit'leri indirir. --ff-only: sadece "ileri sar", birleştirme (merge) yapma.
Adim 2 "GitHub'dan son sürüm indiriliyor (git pull)"
$eski = git rev-parse HEAD
git pull --ff-only
if ($LASTEXITCODE -ne 0) { Dur 'git pull başarısız oldu. İnternet bağlantını kontrol et.' }
$yeni = git rev-parse HEAD

if ($eski -eq $yeni) {
    Tamam 'Zaten güncelsin, yeni bir şey yok.'
    Read-Host "`nKapatmak için Enter'a bas"
    exit 0
}

# 3) Ne geldi? Commit mesajları "ne ve neden", dosya listesi "nerede" sorusunu cevaplar.
Adim 3 'Gelen değişiklikler'
Write-Host '    Commit mesajları:' -ForegroundColor White
git log --format='      • %s' "$eski..$yeni"
Write-Host '    Değişen dosyalar:' -ForegroundColor White
git diff --stat=100 $eski $yeni | ForEach-Object { "      $_" }
$degisen = git diff --name-only $eski $yeni

# 4) Kütüphane listesi değiştiyse yeni kütüphaneleri indir. (Arayüz derlemesini baslat.ps1 gerekince kendisi yapar.)
if ($degisen | Where-Object { $_ -like 'frontend/package*.json' }) {
    Adim 4 'Yeni kütüphaneler indiriliyor (npm install)'
    Push-Location (Join-Path $Root 'frontend')
    npm install --no-audit --no-fund
    $kod = $LASTEXITCODE
    Pop-Location
    if ($kod -ne 0) { Dur 'npm install başarısız oldu.' }
    Tamam 'Kütüphaneler güncel.'
}

# 5) Çalışan program diskteki yeni kodu görmez; yeni hali için yeniden başlatmak gerekir.
Adim 5 'Uygulama'
if ((UygulamaDurumu) -in 'acik', 'eski', 'aciliyor') {
    $cevap = Read-Host '    Uygulama şu an açık. Yeni haliyle yeniden başlatayım mı? (E/H)'
    if ($cevap -notmatch '^[EeYy]') { Bilgi 'Tamam. Yeni hali için açık olan Sınav Hazırlık Takip penceresini kapatıp KPSS-Baslat ile aç.'; Read-Host "`nKapatmak için Enter'a bas"; exit 0 }
    UygulamayiDurdur   # KPSS-Baslat penceresi de kendiliğinden kapanır
    Bilgi 'Eski sürüm durduruldu.'
} else {
    $cevap = Read-Host '    Uygulamayı şimdi açayım mı? (E/H)'
    if ($cevap -notmatch '^[EeYy]') { Read-Host "`nKapatmak için Enter'a bas"; exit 0 }
}
Start-Process (Join-Path $Root 'KPSS-Baslat.bat')
Tamam 'Yeni sürüm ayrı bir pencerede başlatılıyor.'
Start-Sleep -Seconds 3
