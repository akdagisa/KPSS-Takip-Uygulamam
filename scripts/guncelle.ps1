# KPSS Takip — GitHub'daki son sürümü indirir, ne değiştiğini gösterir, gerekirse uygulamayı yeniden başlatır.
# KPSS-Guncelle.bat'a çift tıklayınca çalışır.
. (Join-Path $PSScriptRoot 'ortak.ps1')
$Host.UI.RawUI.WindowTitle = 'KPSS Takip — Güncelleme'
Set-Location $Root

Write-Host "KPSS Takip güncelleniyor..." -ForegroundColor Magenta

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
if (UygulamaAcikMi) {
    $cevap = Read-Host '    Uygulama şu an açık. Yeni haliyle yeniden başlatayım mı? (E/H)'
    if ($cevap -notmatch '^[EeYy]') { Bilgi 'Tamam, sonra KPSS-Baslat ile açtığında yeni hali gelir.'; Read-Host "`nKapatmak için Enter'a bas"; exit 0 }
    # 8080 portunu dinleyen süreç = bizim backend (java). Onu durdururuz; KPSS-Baslat penceresi de kendiliğinden kapanır.
    $pid8080 = (Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue | Select-Object -First 1).OwningProcess
    if ($pid8080) {
        New-Item -ItemType File -Force $Isaret | Out-Null   # eski pencereye: 'bu bir hata değil, güncelleme'
        Stop-Process -Id $pid8080 -Force
        Bilgi "Eski sürüm durduruldu (süreç $pid8080)."
        Start-Sleep -Seconds 2
    }
} else {
    $cevap = Read-Host '    Uygulamayı şimdi açayım mı? (E/H)'
    if ($cevap -notmatch '^[EeYy]') { Read-Host "`nKapatmak için Enter'a bas"; exit 0 }
}
Start-Process (Join-Path $Root 'KPSS-Baslat.bat')
Tamam 'Yeni sürüm ayrı bir pencerede başlatılıyor.'
Start-Sleep -Seconds 3
