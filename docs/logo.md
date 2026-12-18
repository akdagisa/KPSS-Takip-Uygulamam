# Uygulama simgesi: "Zirve"

Dosyalar: `frontend/public/icons/` ve `frontend/public/favicon.ico`.

Basamak basamak yükselen üç çubuk ve tepede bayrak: hedefe adım adım ilerleme. Belirli bir sınava bağlı değil.

| Dosya | Nerede kullanılır |
|---|---|
| `zirve.svg` | Ana çizim (48 px ve üstü, PWA simgeleri, kenar çubuğu) |
| `zirve-32.svg`, `zirve-24.svg`, `zirve-16.svg` | Küçük boyutlar için **ayrı çizim**: koordinatlar o boyutun piksel ızgarasına oturur, kenarlar bulanıklaşmaz. 16 px'te bayrak sığmadığı için en yüksek basamağın tepesi amber "zirve" olur. |
| `icon-*.png`, `favicon.ico` | Yukarıdaki SVG'lerden üretilen hazır pikseller (ico: 16/24/32/48/64/256) |
| `icon-maskable-512.png`, `apple-touch-icon.png` | İşletim sisteminin kendi şekliyle (daire, yuvarlak kare) kırptığı simgeler: açık zemin + güvenli alan payı |

Renkler: çubuklar #4f46e5 → #a855f7 geçişi, bayrak #fbbf24. Bayrak bilerek açık renk: koyu görev çubuğunda kaybolmasın.
