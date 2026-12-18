import { useEffect, useState } from 'react'
import { CheckCircle2, Info } from 'lucide-react'
import { api } from '../api/client'
import type { CurriculumApplyResult, CurriculumPreview } from '../api/types'
import { Button, ErrorBanner, Loading, Modal } from './ui'

/**
 * Hazır konu şablonunu (ör. KPSS Lisans GY-GK) içe aktarma penceresi.
 * Akış: önizleme (hiçbir şey değişmez) → kullanıcı onayı → ekleme → özet.
 */
export function CurriculumImportModal({ open, templateId, onClose, onApplied }: {
  open: boolean; templateId: string; onClose: () => void; onApplied: () => void
}) {
  const [preview, setPreview] = useState<CurriculumPreview | null>(null)
  const [createMissing, setCreateMissing] = useState(true)
  const [result, setResult] = useState<CurriculumApplyResult | null>(null)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    if (!open) return
    setPreview(null); setResult(null); setError(null)
    api.curriculumPreview(templateId).then(setPreview).catch((e) => setError((e as Error).message))
  }, [open, templateId])

  const rows = preview?.subjects ?? []
  const toAdd = rows.reduce((n, r) => n + (r.matchedSubjectId || createMissing ? r.newTopics.length : 0), 0)
  const toCreate = createMissing ? rows.filter((r) => !r.matchedSubjectId && r.newTopics.length).length : 0

  async function apply() {
    setBusy(true)
    try {
      setResult(await api.applyCurriculum(templateId, createMissing))
      onApplied()
    } catch (e) {
      setError((e as Error).message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <Modal open={open} title={preview?.title ?? 'Hazır konular'} onClose={onClose} wide>
      <ErrorBanner message={error} />
      {!preview && !error && <Loading />}

      {preview && result && (
        <div className="flex flex-col items-center gap-3 py-6 text-center">
          <CheckCircle2 size={36} className="text-emerald-600" />
          <div className="text-lg font-semibold">{result.addedTopics} konu eklendi</div>
          <div className="text-sm text-slate-500">
            {result.createdSubjects > 0 && `${result.createdSubjects} yeni ders açıldı · `}
            {result.skippedTopics} konu zaten vardı ya da atlandı
          </div>
          <Button onClick={onClose}>Tamam</Button>
        </div>
      )}

      {preview && !result && (
        <div className="flex flex-col gap-4">
          <div className="flex gap-2 rounded-lg border border-blue-200 bg-blue-50 p-3 text-sm text-blue-900 dark:border-blue-900 dark:bg-blue-950/40 dark:text-blue-200">
            <Info size={16} className="mt-0.5 shrink-0" />
            <div>
              {preview.note}
              <div className="mt-1 text-xs opacity-80">
                Kaynaklar ({preview.checkedOn} tarihinde kontrol edildi):{' '}
                {preview.sources.map((s, i) => (
                  <span key={s}>{i > 0 && ', '}<a href={s} target="_blank" rel="noreferrer" className="underline">{new URL(s).hostname}</a></span>
                ))}
              </div>
            </div>
          </div>

          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead className="text-left text-xs text-slate-500">
                <tr><th className="py-1.5 pr-2">Ders</th><th className="pr-2">Soru</th><th className="pr-2">Senin dersin</th><th className="pr-2 text-right">Eklenecek</th><th className="text-right">Zaten var</th></tr>
              </thead>
              <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
                {rows.map((r) => {
                  const skipped = !r.matchedSubjectId && !createMissing
                  return (
                    <tr key={r.templateName} className={skipped ? 'opacity-50' : ''}>
                      <td className="py-2 pr-2 font-medium">{r.templateName}</td>
                      <td className="pr-2 tabular-nums text-slate-500">{r.questions}</td>
                      <td className="pr-2">
                        {r.matchedSubjectName ?? <span className="text-amber-700 dark:text-amber-400">{createMissing ? 'Yeni ders açılacak' : 'Atlanacak'}</span>}
                      </td>
                      <td className="pr-2 text-right tabular-nums" title={r.newTopics.join('\n')}>{skipped ? 0 : r.newTopics.length}</td>
                      <td className="text-right tabular-nums text-slate-500">{r.alreadyExisting}</td>
                    </tr>
                  )
                })}
              </tbody>
            </table>
          </div>

          <label className="flex items-center gap-2 text-sm">
            <input type="checkbox" checked={createMissing} onChange={(e) => setCreateMissing(e.target.checked)} />
            Bende olmayan dersleri yeni ders olarak aç (ör. Geometri, Güncel Bilgiler)
          </label>

          <p className="text-xs text-slate-500">
            Hiçbir dersin ya da konunun silinmez veya değiştirilmez; yalnızca eksik konular eklenir. Aynı adlı konu varsa atlanır,
            bu yüzden bunu sonra tekrar çalıştırmak güvenlidir. Paragraf, Problemler ve Sayısal Mantık en çok soru gelen konular
            olduğu için "Yüksek" öncelikle eklenir.
          </p>

          <div className="flex justify-end gap-2">
            <Button variant="secondary" onClick={onClose}>Vazgeç</Button>
            <Button onClick={apply} disabled={busy || toAdd === 0}>
              {toAdd === 0 ? 'Eklenecek konu yok' : `${toAdd} konuyu ekle${toCreate ? ` (${toCreate} yeni ders)` : ''}`}
            </Button>
          </div>
        </div>
      )}
    </Modal>
  )
}
