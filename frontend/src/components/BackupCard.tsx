import { useRef, useState } from 'react'
import { AlertTriangle, CloudUpload, Download, FileSpreadsheet, FolderSync, Upload } from 'lucide-react'
import { api } from '../api/client'
import { formatDateTime, toISODate } from '../lib/format'
import { useAsync } from '../lib/hooks'
import { Button, Card, ErrorBanner, Modal } from './ui'
import { IS_DEMO } from '../lib/demo'

const CSV_SETS = [
  { key: 'sessions', label: 'Çalışma oturumları' },
  { key: 'mock-exams', label: 'Denemeler (ders bazında)' },
  { key: 'topics', label: 'Konular' },
]

const SECTION_LABEL: Record<string, string> = {
  subjects: 'ders', topics: 'konu', topicReviews: 'tekrar', tasks: 'görev', sessions: 'oturum',
  examTypes: 'sınav türü', mockExams: 'deneme', calendarEvents: 'takvim etkinliği', milestones: 'kilometre taşı',
  quotes: 'söz',
}

function saveJson(data: unknown, filename: string) {
  const blob = new Blob([JSON.stringify(data, null, 2)], { type: 'application/json' })
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = filename
  a.click()
  URL.revokeObjectURL(url)
}

/**
 * Yedekleme ve dışa aktarma. Geri yükleme yıkıcı bir işlem olduğu için:
 * dosya önce tarayıcıda okunup özetlenir, açık onay istenir ve mevcut veri önce yedeklenir.
 */
export function BackupCard() {
  const input = useRef<HTMLInputElement>(null)
  const [pending, setPending] = useState<{ name: string; data: Record<string, unknown>; summary: string[] } | null>(null)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [done, setDone] = useState<string | null>(null)

  async function onFile(e: React.ChangeEvent<HTMLInputElement>) {
    const file = e.target.files?.[0]
    e.target.value = ''
    if (!file) return
    setError(null)
    setDone(null)
    try {
      const data = JSON.parse(await file.text())
      if (data?.app !== 'kpss-prep') throw new Error('Bu dosya bir KPSS Hazırlık yedeği değil.')
      const summary = Object.entries(SECTION_LABEL)
        .filter(([k]) => Array.isArray(data[k]))
        .map(([k, label]) => `${data[k].length} ${label}`)
      setPending({ name: file.name, data, summary })
    } catch (err) {
      setError(err instanceof SyntaxError ? 'Dosya geçerli bir JSON değil.' : (err as Error).message)
    }
  }

  async function confirmRestore() {
    if (!pending) return
    setBusy(true)
    try {
      // 1) Güvenlik ağı: mevcut verinin yedeği önce indirilir.
      saveJson(await api.exportBackup(), `kpss-yedek-geri-yukleme-oncesi-${toISODate(new Date())}.json`)
      // 2) Geri yükleme (sunucuda tek transaction).
      const res = await api.restoreBackup(pending.data)
      setPending(null)
      setDone(`Geri yüklendi: ${Object.entries(res.restored).map(([k, v]) => `${v} ${k}`).join(', ')}. Sayfa yenileniyor…`)
      setTimeout(() => window.location.reload(), 1800)
    } catch (err) {
      setError((err as Error).message)
    } finally {
      setBusy(false)
    }
  }

  // Demoda indirme bağlantıları bir sunucuya gidemez.
  const demoBlock = (e: React.MouseEvent) => { if (IS_DEMO) { e.preventDefault(); setError('Demoda dosya indirme yok; kendi bilgisayarında çalıştırınca aktif olur.') } }

  return (
    <Card title="Veri ve yedekleme">
      <div className="flex flex-col gap-4 text-sm">
        {!IS_DEMO && <AutoBackupStatusBox />}
        <div>
          <a href="/api/export/backup" download onClick={demoBlock} className="inline-flex items-center gap-1.5 rounded-lg bg-blue-600 px-3.5 py-2 font-medium text-white hover:bg-blue-700">
            <Download size={15} /> Tam yedeği indir (JSON)
          </a>
          <p className="mt-1.5 text-xs text-slate-500">Tüm verilerin tek dosyada. Uygulama açıkken her gün otomatik bir yedek de <code>backups/</code> klasörüne yazılır (son 14 gün).</p>
        </div>

        <div>
          <div className="mb-1.5 font-medium">Excel için CSV</div>
          <div className="flex flex-wrap gap-2">
            {CSV_SETS.map((c) => (
              <a key={c.key} href={`/api/export/csv/${c.key}`} download onClick={demoBlock}
                className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-medium hover:bg-slate-50 dark:border-slate-700 dark:bg-slate-800">
                <FileSpreadsheet size={14} /> {c.label}
              </a>
            ))}
          </div>
        </div>

        <div className="border-t border-slate-200 pt-4 dark:border-slate-700">
          <div className="mb-1.5 font-medium">Yedekten geri yükle</div>
          <input ref={input} type="file" accept="application/json,.json" className="hidden" onChange={onFile} />
          <Button variant="secondary" size="sm" onClick={() => input.current?.click()}><Upload size={14} /> Yedek dosyası seç…</Button>
          <p className="mt-1.5 text-xs text-slate-500">Mevcut tüm verilerin yedektekilerle değiştirilir. Önce bir özet gösterilir ve onayın istenir.</p>
        </div>
        <ErrorBanner message={error} />
        {done && <div className="rounded-lg bg-emerald-50 px-3 py-2 text-sm text-emerald-800 dark:bg-emerald-950 dark:text-emerald-200">{done}</div>}
      </div>

      <Modal open={!!pending} title="Yedekten geri yükle" onClose={() => !busy && setPending(null)}>
        {pending && (
          <div className="flex flex-col gap-4 text-sm">
            <div className="flex gap-2 rounded-lg border border-red-200 bg-red-50 p-3 text-red-800 dark:border-red-900 dark:bg-red-950 dark:text-red-200">
              <AlertTriangle size={18} className="shrink-0" />
              <span><b>Mevcut tüm verilerin silinecek</b> ve <b>{pending.name}</b> dosyasındakilerle değiştirilecek.</span>
            </div>
            <div>
              <div className="mb-1 font-medium">Dosyadaki veriler</div>
              <p className="text-slate-600 dark:text-slate-300">{pending.summary.join(' · ')}</p>
              {typeof pending.data.exportedAt === 'string' && (
                <p className="mt-1 text-xs text-slate-500">Yedek tarihi: {new Date(pending.data.exportedAt).toLocaleString('tr-TR')}</p>
              )}
            </div>
            <p className="text-xs text-slate-500">Güvenlik için, geri yüklemeden hemen önce mevcut verinin yedeği bilgisayarına indirilecek. Bir hata olursa hiçbir veri değiştirilmez.</p>
            <ErrorBanner message={error} />
            <div className="flex justify-end gap-2">
              <Button variant="secondary" onClick={() => setPending(null)} disabled={busy}>Vazgeç</Button>
              <Button variant="danger" onClick={confirmRestore} disabled={busy}>{busy ? 'Geri yükleniyor…' : 'Verileri değiştir ve geri yükle'}</Button>
            </div>
          </div>
        )}
      </Modal>
    </Card>
  )
}

/** Otomatik günlük yedek: nereye yazılıyor, en son ne zaman alındı. Klasör KPSS-Yedek-Klasoru.bat ile değiştirilir. */
function AutoBackupStatusBox() {
  const status = useAsync(api.autoBackupStatus)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const s = status.data
  if (!s) return null
  const isDefault = /[\\/]backend[\\/]backups$/i.test(s.dir)

  async function runNow() {
    setBusy(true)
    try {
      status.setData(await api.runAutoBackup())
      setError(null)
    } catch (e) {
      setError((e as Error).message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="rounded-lg border border-slate-200 p-3 dark:border-slate-700">
      <div className="flex items-start gap-2">
        <FolderSync size={16} className="mt-0.5 shrink-0 text-slate-500" />
        <div className="min-w-0 flex-1">
          <div className="font-medium">Otomatik günlük yedek</div>
          <div className="mt-0.5 break-all text-xs text-slate-500">{s.dir}</div>
          <div className="mt-1 text-xs text-slate-500">
            {s.lastAt ? `Son yedek: ${formatDateTime(s.lastAt)} · klasörde ${s.count} yedek` : 'Henüz yedek alınmadı'}
          </div>
          {isDefault && (
            <div className="mt-1.5 text-xs text-amber-700 dark:text-amber-400">
              Yedekler bilgisayarınla aynı diskte. Google Drive gibi bir klasöre yönlendirmek için proje klasöründeki
              <b> KPSS-Yedek-Klasoru.bat</b> dosyasına çift tıkla.
            </div>
          )}
          {(error ?? s.lastError) && <div className="mt-1.5 text-xs text-red-600">{error ?? `Son deneme başarısız: ${s.lastError}`}</div>}
        </div>
        <Button size="sm" variant="secondary" onClick={runNow} disabled={busy}><CloudUpload size={14} /> Şimdi yedekle</Button>
      </div>
    </div>
  )
}
