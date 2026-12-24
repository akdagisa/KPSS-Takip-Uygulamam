import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'
import tailwindcss from '@tailwindcss/vite'
import { viteSingleFile } from 'vite-plugin-singlefile'

// Geliştirmede /api istekleri Spring Boot'a (8080) yönlendirilir: CORS ayarına gerek kalmaz.
// `--mode app`: üretim derlemesi doğrudan backend'in static klasörüne yazılır; Spring Boot
// arayüzü de kendisi sunar (tek program, tek adres: http://localhost:8080). Bu klasör git'e girmez.
// `--mode demo`: backend'siz, kayıtlı verilerle çalışan TEK HTML dosyası üretir (dist-demo/index.html).
// Demo sayfası için başlık ve kısa açıklama (yayınlanan sayfada arama/önizleme metni).
const demoHtml = {
  name: 'demo-html',
  transformIndexHtml: (html: string) => html
    .replace('<title>Sınav Hazırlık Takip</title>', '<title>Sınav Hazırlık Takip — Demo</title>\n    <meta name="claude:search" content="Sınav hazırlığını takip eden kişisel bir web uygulamasının tıklanabilir demosu. Dashboard, ders ve konu takibi, haftalık çalışma planı, kronometre, deneme netleri, eksik konu analizi, takvim, haftalık/aylık raporlar ve yerel yapay zekâ koçu içerir. Örnek verilerle çalışır, salt okunurdur." />'),
}

export default defineConfig(({ mode }) => ({
  plugins: [react(), tailwindcss(), ...(mode === 'demo' ? [viteSingleFile(), demoHtml] : [])],
  // Demo, GitHub Pages'te alt klasörde (/repo-adı/) durur: simge yolları göreli olmalı.
  base: mode === 'demo' ? './' : '/',
  define: mode === 'demo' ? { 'import.meta.env.VITE_DEMO': JSON.stringify('1') } : {},
  build: mode === 'demo' ? { outDir: 'dist-demo', target: 'es2022' }
    : mode === 'app' ? { outDir: '../backend/src/main/resources/static', emptyOutDir: true, target: 'es2022' }
    : { target: 'es2022' },
  server: {
    port: 5173,
    proxy: { '/api': 'http://localhost:8080' },
  },
}))
