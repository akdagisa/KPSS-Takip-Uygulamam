# Uygulamayı internetteki bir sunucuda çalıştırmak

Uygulama standart bir **Docker paketi** olarak hazırlanır (`Dockerfile`). Paket hiçbir firmaya özel değildir; aşağıda Render'ın ücretsiz planı anlatılıyor.

**Önkoşul:** `KPSS-Bulut.bat` ile buluta geçilmiş ve `KPSS-Sifre.bat` ile giriş bilgileri belirlenmiş olmalı. Sunucu aynı bulut veritabanını kullanır.

> **Şifre kuralı:** `.env` dosyasındaki değerler yalnızca sunucunun *Environment* bölümüne yazılır. Sohbete, ekran görüntüsüne veya GitHub'a konmaz.

## Render'da kurulum (bir kez)

1. [dashboard.render.com](https://dashboard.render.com) adresinde hesap aç.
2. **New > Web Service** seç, **Public Git Repository** bölümüne `https://github.com/akdagisa/KPSS-Takip-Uygulamam` yaz, **Connect**'e bas.
3. Alanları doldur:

   | Alan | Değer |
   |---|---|
   | Name | Tahmin edilmesi zor bir ad (adresin parçası olur) |
   | Region | **Frankfurt** (veritabanıyla aynı şehir olsun) |
   | Branch | `main` |
   | Language | **Docker** |
   | Plan | **Free** |

4. Ortam değişkenlerine bilgisayarındaki `.env` dosyasından **yalnızca** `CLOUD_DB_URL`, `CLOUD_DB_USER`, `CLOUD_DB_PASSWORD` değerlerini gir.
5. **Deploy web service**'e bas. İlk derleme birkaç dakika sürer.

## Bilmen gerekenler

- Ücretsiz sunucu 15 dakika istek gelmeyince uyur. Render'ın sınırlarıyla (0,1 işlemci, 512 MB) yapılan yerel denemede uygulamanın açılışı yaklaşık **85 saniye** sürdü; Render'ın kendi uyandırma süresi buna eklenir.
- **Koçum ve Hızlı kayıt** sunucuda kapalıdır; Ollama bilgisayarında çalışır.
- **Otomatik günlük yedek** sunucuda kapalıdır. Yedeği, bilgisayarındaki uygulama açıldığında alır.

## Arkadaşına hesap açmak

1. Ayarlar > **Kullanıcılar** > **Davet oluştur**'a bas ve kodu kopyala.
2. Uygulamanın internet adresini ve kodu arkadaşına gönder. Kod 48 saat geçerlidir ve bir kez kullanılır.
3. Arkadaşın giriş ekranında **Davet kodum var** yazısına dokunup kendi kullanıcı adını ve şifresini belirler.

Şifresini unutursa aynı karttaki **Yenileme kodu** ile yeni bir kod gönderirsin.

## Başka bir sunucuya geçmek

Veriler Neon'da kaldığı için taşınmaz. Yeni firmada aynı `Dockerfile` ve aynı üç değişkenle kurulum yapılır. Uygulamanın adresi değişir; telefonda yeniden giriş yapmak ve ana ekran simgesini yeniden eklemek gerekir.
