# Sınav Hazırlık Takip — otomatik günlük yedeklerin yazılacağı klasörü seçer (ör. Google Drive).
# KPSS-Yedek-Klasoru.bat'a çift tıklayınca çalışır. Seçim .env dosyasına BACKUP_DIR olarak yazılır.
. (Join-Path $PSScriptRoot 'ortak.ps1')
$Host.UI.RawUI.WindowTitle = 'Sınav Hazırlık Takip — Yedek klasörü'
Set-Location $Root

Write-Host "Otomatik yedek klasörü ayarlanıyor..." -ForegroundColor Magenta

# 1) Google Drive masaüstü uygulaması bir sürücü harfi (genelde G:) altında "Drive'ım" / "My Drive" klasörü açar.
Adim 1 'Google Drive aranıyor'
$adaylar = @()
foreach ($surucu in Get-PSDrive -PSProvider FileSystem) {
    foreach ($ad in @("Drive'ım", 'My Drive', 'Mon Drive', 'Meine Ablage')) {
        $yol = Join-Path $surucu.Root $ad
        if (Test-Path $yol) { $adaylar += $yol }
    }
}
foreach ($yol in @("$HOME\Google Drive", "$HOME\My Drive", "$HOME\Drive'ım")) { if (Test-Path $yol) { $adaylar += $yol } }
$drive = $adaylar | Select-Object -First 1
if ($drive) {
    Tamam "Google Drive bulundu: $drive"
} else {
    Uyari 'Google Drive bulunamadı. "Google Drive masaüstü" uygulaması kurulu ve oturum açık olmalı.'
    Bilgi 'Kurulum dosyası büyük olduğu için iyi internetteyken kurmanı öneririm. Şimdilik başka bir klasör (USB, OneDrive) da seçebilirsin.'
}

# 2) Klasör seçme penceresi. Seçilen klasörün içinde "KPSS-Yedekleri" alt klasörü açılır.
Adim 2 'Klasör seç'
Add-Type -AssemblyName System.Windows.Forms
$pencere = New-Object System.Windows.Forms.FolderBrowserDialog
$pencere.Description = 'Yedeklerin kaydedileceği klasörü seç (içinde "KPSS-Yedekleri" klasörü açılacak)'
if ($drive) { $pencere.SelectedPath = $drive }
if ($pencere.ShowDialog() -ne [System.Windows.Forms.DialogResult]::OK) { Bilgi 'Vazgeçildi, hiçbir şey değişmedi.'; Read-Host "`nKapatmak için Enter'a bas"; exit 0 }
$hedef = Join-Path $pencere.SelectedPath 'KPSS-Yedekleri'
New-Item -ItemType Directory -Force $hedef | Out-Null
Tamam "Yedek klasörü: $hedef"

# 3) Eski klasördeki yedekleri yeni yere kopyala (taşımıyoruz: eski kopyalar silinmez).
$ayarlar = EnvOku
$eski = if ($ayarlar['BACKUP_DIR']) { [regex]::Unescape($ayarlar['BACKUP_DIR']) } else { Join-Path $Root 'backend\backups' }
if ((Test-Path $eski) -and ((Resolve-Path $eski).Path -ne (Resolve-Path $hedef).Path)) {
    $dosyalar = Get-ChildItem $eski -Filter 'kpss-yedek-*.json' -ErrorAction SilentlyContinue
    if ($dosyalar) {
        $dosyalar | Copy-Item -Destination $hedef -Force
        Tamam "$($dosyalar.Count) eski yedek yeni klasöre kopyalandı."
    }
}

EnvYaz 'BACKUP_DIR' $hedef
Tamam 'Ayar .env dosyasına kaydedildi.'

# 4) Ayar, uygulama açılırken okunur.
Adim 3 'Uygulama'
if (UygulamaAcikMi) {
    Uyari 'Uygulama açık: yeni klasör, uygulamayı kapatıp KPSS-Baslat ile yeniden açınca kullanılır.'
} else {
    Bilgi 'Uygulamayı KPSS-Baslat ile açtığında yedekler buraya yazılacak.'
}
Bilgi 'Kontrol: Ayarlar → Yedekleme bölümünde klasörü ve son yedeği görebilir, "Şimdi yedekle" ile deneyebilirsin.'
Read-Host "`nKapatmak için Enter'a bas"
