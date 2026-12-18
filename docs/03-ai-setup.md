# Yapay Zekâ (Ollama) — Kurulum ve İlk Deneme

Uygulamadaki iki yapay zekâ özelliği **tamamen yerel** çalışır: verilerin bilgisayarından çıkmaz, ücret yoktur.

| Özellik | Nerede | Ne yapar | Veriye yazar mı? |
|---|---|---|---|
| **Hızlı kayıt** | Çalışma Oturumları | Cümleden kayıt formu taslağı üretir | Hayır — sen onaylayıp kaydedersin |
| **Koçum** | Koçum sayfası | Verine bakarak soruları yanıtlar | Hayır — araçları salt okunurdur |

## 1. Kurulum (bir kerelik)

1. Ollama'yı kur: <https://ollama.com> (Windows'ta kurulumdan sonra arka planda çalışır, saatin yanında lama simgesi görünür).
2. Modeli indir (terminal / PowerShell):
   ```bash
   ollama pull qwen2.5:7b      # ~4,7 GB, 16 GB RAM için önerilen
   # 8 GB RAM ise:
   ollama pull qwen2.5:3b
   ```
3. Küçük model kullanıyorsan backend'i bu ayarla başlat:
   ```bash
   # PowerShell
   $env:OLLAMA_MODEL="qwen2.5:3b"; .\mvnw spring-boot:run
   ```

Neden `qwen2.5`? Türkçesi iyi ve **araç çağırmayı (tool calling)** destekliyor; Koçum bu sayede verine erişir.
Başka bir model denemek için `OLLAMA_MODEL` değişkenini değiştirmen yeterli (araç çağırmayı desteklemeli, ör. `llama3.1:8b`).

## 2. Kontrol listesi

- [ ] `curl http://localhost:11434/api/tags` modeli listeliyor
- [ ] Uygulamada **Koçum** sayfasında sarı uyarı kutusu **görünmüyor** (görünüyorsa içindeki adımı uygula)
- [ ] Çalışma Oturumları > Hızlı kayıt: `Bugün 45 dk paragraf soru çözdüm, 30 sorunun 24ü doğru` → form doğru dolu açılıyor
- [ ] Koçum: "Bu hafta hedefimin neresindeyim?" → cevaptaki dakika Dashboard'daki "Bu hafta" ile **aynı**
- [ ] Koçum cevabının altında "Kullanılan veriler: …" yazıyor

> İlk soruda model belleğe yüklenir, **30–90 saniye** sürebilir; sonrakiler hızlıdır.

## 3. Nasıl çalışıyor?

```
Hızlı kayıt:  cümle ──▶ Ollama (JSON şeması ile) ──▶ ham alanlar ──▶ SessionDraftBuilder ──▶ taslak ──▶ [sen] ──▶ kayıt
                                                     (ders/konu eşleme, saat/süre ve soru tutarlılığı: deterministik Java kodu)

Koçum:        soru ──▶ Ollama + araç tanımları
                         │  model "get_weak_topics" ister
                         ▼
                      CoachTools (salt okunur) ──▶ gerçek veri ──▶ Ollama ──▶ cevap + "kullanılan veriler"
```

**Tasarım ilkeleri**
- **Sayılar uygulamadan, dil modelden gelir.** Model sayı hesaplamaz; araçlardan okur.
- **Model hiçbir şeyi kendisi kaydetmez.** Hızlı kayıt yalnızca taslaktır; koçun araçlarının hepsi okuma amaçlıdır. Bu, bir not içine gizlenmiş kötü niyetli talimatların (prompt injection) bile veri değiştirememesini sağlar.
- **Model çıktısı güvenilmeyen girdidir.** Arayüz cevabı HTML olarak işlemez (XSS'e karşı); yalnızca kalın yazı ve madde biçimlendirmesi desteklenir.
- **Belirsizlik saklanmaz.** Konu bulunamazsa uydurulmaz, uyarı gösterilir; varsayım yapıldıysa (ör. "şimdi bitti") söylenir.

## 4. Model olmadan deneme

`tools/fake_ollama.py` Ollama'nın HTTP biçimini taklit eden bir **test sunucusudur** (gerçek model değildir, cevapları `[SAHTE MODEL]` ile başlar). Entegrasyonu ve arayüzü model indirmeden denemek için:
```bash
python tools/fake_ollama.py
```

## 5. Sorun giderme

| Belirti | Çözüm |
|---|---|
| "Ollama'ya ulaşılamadı" | Ollama uygulamasını aç; `ollama serve` |
| "… modeli yüklü değil" | `ollama pull <model>` |
| Çok yavaş / bilgisayar kasıyor | Daha küçük model: `qwen2.5:3b` |
| Koç sayı uyduruyor gibi | Cevabın altındaki "Kullanılan veriler" boşsa model araç çağırmamıştır; soruyu daha somut sor veya `qwen2.5:7b` kullan |
