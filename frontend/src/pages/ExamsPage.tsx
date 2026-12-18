import { useEffect, useMemo, useState } from 'react'
import { Info, Pencil, Plus, Trash2 } from 'lucide-react'
import { api } from '../api/client'
import type { ExamType, MockExam, MockExamInput, Subject, Topic } from '../api/types'
import { useAsync } from '../lib/hooks'
import { formatDate, formatNet, toISODate } from '../lib/format'
import { Badge, Button, Card, EmptyState, ErrorBanner, Field, Loading, Modal, PageHeader } from '../components/ui'
import { NetTrendChart, SubjectCompareChart } from '../components/charts'
import { SubjectDot } from '../components/StatusBadges'

/** İstemci tarafı önizleme; asıl hesap backend'de NetCalculator ile yapılır. */
const previewNet = (c: number, w: number, rule: number | null) => (rule ? c - w / rule : c)

export default function ExamsPage() {
  const exams = useAsync(api.mockExams)
  const subjects = useAsync(api.subjects)
  const topics = useAsync(() => api.topics())
  const types = useAsync(api.examTypes)
  const [modal, setModal] = useState<{ open: boolean; edit?: MockExam }>({ open: false })
  const [error, setError] = useState<string | null>(null)

  const list = exams.data ?? [] // yeniden eskiye
  const last = list[0]
  const prev = list[1]

  const compare = useMemo(() => {
    if (!last) return []
    return last.results.map((r) => ({
      subject: r.subjectName,
      last: Number(r.net),
      previous: prev?.results.find((p) => p.subjectId === r.subjectId)?.net ?? null,
    }))
  }, [last, prev])

  // En güçlü / en zayıf: son denemede ders başına net oranı (net / soru sayısı). Soru sayısı farklı dersleri adil karşılaştırır.
  const ranked = useMemo(() => {
    if (!last) return []
    return last.results
      .map((r) => {
        const total = r.correctCount + r.wrongCount + r.blankCount
        return { ...r, ratio: total ? Number(r.net) / total : 0, total }
      })
      .filter((r) => r.total > 0)
      .sort((a, b) => b.ratio - a.ratio)
  }, [last])

  async function remove(e: MockExam) {
    if (!confirm(`"${e.name}" silinsin mi?`)) return
    try {
      await api.deleteMockExam(e.id)
      await exams.reload()
    } catch (err) {
      setError((err as Error).message)
    }
  }

  return (
    <>
      <PageHeader title="Deneme Sınavları" subtitle="Netler, seçtiğin sınav türünün net kuralına göre hesaplanır."
        actions={<Button onClick={() => setModal({ open: true })} disabled={!subjects.data?.length}><Plus size={16} /> Deneme ekle</Button>} />
      <ErrorBanner message={error ?? exams.error} />
      <div className="mb-4 flex items-start gap-2 rounded-lg bg-slate-100 px-3 py-2 text-xs text-slate-600 dark:bg-slate-800/60 dark:text-slate-300">
        <Info size={14} className="mt-0.5 shrink-0" />
        Bu sayfa yalnızca deneme netlerini gösterir; resmî KPSS puanı hesaplamaz. Resmî puanlama ve ağırlıklandırma kurallarını ÖSYM kılavuzundan doğrula.
      </div>
      {!subjects.loading && !subjects.data?.length && <EmptyState title="Önce ders eklemelisin">Deneme sonuçları ders bazında girilir.</EmptyState>}

      {exams.loading && !exams.data ? <Loading /> : list.length > 0 && (
        <>
          <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
            <Card title="Toplam net gelişimi">
              {list.length < 2 ? <EmptyState title="Grafik için en az 2 deneme gerekli" /> : (
                <NetTrendChart data={[...list].reverse().map((e) => ({ label: formatDate(e.examDate), tooltip: `${e.name} · ${formatDate(e.examDate)}`, net: Number(e.totalNet) }))} />
              )}
            </Card>
            <Card title={prev ? 'Ders bazında: son deneme vs önceki' : 'Ders bazında net (son deneme)'}>
              <SubjectCompareChart data={compare} />
            </Card>
          </div>

          {ranked.length > 1 && (
            <div className="mt-4 grid grid-cols-1 gap-4 md:grid-cols-2">
              <RankCard title="En güçlü dersler (son deneme)" items={ranked.slice(0, 3)} />
              <RankCard title="En zayıf dersler (son deneme)" items={[...ranked].reverse().slice(0, 3)} />
            </div>
          )}

          <Card className="mt-4" title="Tüm denemeler">
            <div className="-mx-5 overflow-x-auto">
              <table className="w-full min-w-[700px] text-sm">
                <thead className="text-left text-xs text-slate-500">
                  <tr className="border-b border-slate-100 dark:border-slate-800">
                    <th className="px-5 py-2 font-medium">Deneme</th>
                    <th className="px-2 py-2 font-medium">Tarih</th>
                    <th className="px-2 py-2 font-medium">Tür</th>
                    <th className="px-2 py-2 text-right font-medium">D / Y / B</th>
                    <th className="px-2 py-2 text-right font-medium">Net</th>
                    <th className="px-2 py-2 text-right font-medium">Değişim</th>
                    <th className="px-2 py-2 font-medium">Eksik konular</th>
                    <th className="px-5 py-2" />
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
                  {list.map((e, i) => {
                    const older = list[i + 1]
                    const delta = older ? Number(e.totalNet) - Number(older.totalNet) : null
                    return (
                      <tr key={e.id} className="hover:bg-slate-50 dark:hover:bg-slate-800/40">
                        <td className="px-5 py-2.5 font-medium">{e.name}</td>
                        <td className="px-2 py-2.5 text-slate-500">{formatDate(e.examDate, { day: 'numeric', month: 'short', year: 'numeric' })}</td>
                        <td className="px-2 py-2.5 text-xs text-slate-500">{e.examTypeName}</td>
                        <td className="px-2 py-2.5 text-right tabular-nums">{e.totalCorrect} / {e.totalWrong} / {e.totalBlank}</td>
                        <td className="px-2 py-2.5 text-right font-semibold tabular-nums">{formatNet(e.totalNet)}</td>
                        <td className="px-2 py-2.5 text-right tabular-nums">
                          {delta == null ? '—' : <span className={delta >= 0 ? 'text-emerald-600' : 'text-red-600'}>{delta >= 0 ? '+' : ''}{formatNet(delta)}</span>}
                        </td>
                        <td className="px-2 py-2.5">
                          <div className="flex flex-wrap gap-1">{e.weakTopics.slice(0, 3).map((t) => <Badge key={t.id} tone="amber">{t.name}</Badge>)}
                            {e.weakTopics.length > 3 && <Badge>+{e.weakTopics.length - 3}</Badge>}</div>
                        </td>
                        <td className="px-5 py-2.5 text-right whitespace-nowrap">
                          <Button variant="ghost" size="sm" onClick={() => setModal({ open: true, edit: e })} aria-label="Düzenle"><Pencil size={14} /></Button>
                          <Button variant="ghost" size="sm" onClick={() => remove(e)} aria-label="Sil"><Trash2 size={14} /></Button>
                        </td>
                      </tr>
                    )
                  })}
                </tbody>
              </table>
            </div>
          </Card>
        </>
      )}
      {!exams.loading && list.length === 0 && !!subjects.data?.length && <EmptyState title="Henüz deneme yok">İlk deneme sonucunu ekleyerek gelişimini takip etmeye başla.</EmptyState>}

      <ExamModal state={modal} subjects={subjects.data ?? []} topics={topics.data ?? []} types={types.data ?? []}
        onClose={() => setModal({ open: false })} onSaved={async () => { setModal({ open: false }); await exams.reload() }} />
    </>
  )
}

function RankCard({ title, items }: { title: string; items: { subjectId: number; subjectName: string; subjectColor: string; net: number; total: number; ratio: number }[] }) {
  return (
    <Card title={title}>
      <ul className="flex flex-col gap-2">
        {items.map((r) => (
          <li key={r.subjectId} className="flex items-center gap-2 text-sm">
            <SubjectDot color={r.subjectColor} />
            <span className="flex-1">{r.subjectName}</span>
            <span className="tabular-nums text-slate-500">{formatNet(r.net)} / {r.total} soru</span>
            <span className="w-14 text-right font-medium tabular-nums">%{Math.round(r.ratio * 100)}</span>
          </li>
        ))}
      </ul>
    </Card>
  )
}

type Row = { c: string; w: string; b: string }

function ExamModal({ state, subjects, topics, types, onClose, onSaved }: {
  state: { open: boolean; edit?: MockExam }; subjects: Subject[]; topics: Topic[]; types: ExamType[]
  onClose: () => void; onSaved: () => void
}) {
  const [name, setName] = useState('')
  const [date, setDate] = useState('')
  const [typeId, setTypeId] = useState<number | null>(null)
  const [evaluation, setEvaluation] = useState('')
  const [rows, setRows] = useState<Record<number, Row>>({})
  const [weak, setWeak] = useState<Set<number>>(new Set())
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    if (!state.open) return
    const e = state.edit
    setName(e?.name ?? '')
    setDate(e?.examDate ?? toISODate(new Date()))
    setTypeId(e?.examTypeId ?? types[0]?.id ?? null)
    setEvaluation(e?.evaluation ?? '')
    const r: Record<number, Row> = {}
    e?.results.forEach((x) => { r[x.subjectId] = { c: String(x.correctCount), w: String(x.wrongCount), b: String(x.blankCount) } })
    setRows(r)
    setWeak(new Set(e?.weakTopics.map((t) => t.id) ?? []))
    setError(null)
  }, [state, types])

  // Düzenlemede kayıttaki kural (snapshot), yeni kayıtta seçilen türün kuralı gösterilir.
  const rule = state.edit && state.edit.examTypeId === typeId
    ? state.edit.wrongsPerCorrect
    : types.find((t) => t.id === typeId)?.wrongsPerCorrect ?? null
  const filled = Object.entries(rows).filter(([, r]) => r.c !== '' || r.w !== '' || r.b !== '')
  const totals = filled.reduce((a, [, r]) => ({ c: a.c + Number(r.c || 0), w: a.w + Number(r.w || 0) }), { c: 0, w: 0 })
  const resultSubjectIds = new Set(filled.map(([id]) => Number(id)))

  const setRow = (id: number, k: keyof Row, v: string) => setRows({ ...rows, [id]: { ...(rows[id] ?? { c: '', w: '', b: '' }), [k]: v } })

  async function submit(e: React.FormEvent) {
    e.preventDefault()
    if (!typeId) return setError('Sınav türü seçmelisin.')
    if (filled.length === 0) return setError('En az bir ders için sonuç girmelisin.')
    setBusy(true)
    const input: MockExamInput = {
      name, examDate: date, examTypeId: typeId, evaluation: evaluation || null,
      results: filled.map(([id, r]) => ({ subjectId: Number(id), correctCount: Number(r.c || 0), wrongCount: Number(r.w || 0), blankCount: Number(r.b || 0) })),
      weakTopicIds: [...weak].filter((id) => resultSubjectIds.has(topics.find((t) => t.id === id)?.subjectId ?? -1)),
    }
    try {
      if (state.edit) await api.updateMockExam(state.edit.id, input)
      else await api.createMockExam(input)
      onSaved()
    } catch (err) {
      setError((err as Error).message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <Modal open={state.open} title={state.edit ? 'Denemeyi düzenle' : 'Yeni deneme'} onClose={onClose} wide>
      <form onSubmit={submit} className="flex flex-col gap-4">
        <ErrorBanner message={error} />
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
          <Field label="Deneme adı"><input value={name} onChange={(e) => setName(e.target.value)} required maxLength={200} placeholder="ör. X Yayınları Deneme 3" /></Field>
          <Field label="Tarih"><input type="date" value={date} onChange={(e) => setDate(e.target.value)} required /></Field>
          <Field label="Sınav türü / net kuralı">
            <select value={typeId ?? ''} onChange={(e) => setTypeId(Number(e.target.value))} required>
              {types.map((t) => <option key={t.id} value={t.id}>{t.name}</option>)}
            </select>
          </Field>
        </div>

        <div>
          <div className="mb-2 flex items-center justify-between text-sm">
            <span className="font-medium">Ders sonuçları <span className="font-normal text-slate-500">(girmediğin dersler dahil edilmez)</span></span>
            <span className="tabular-nums">Önizleme: <b>{formatNet(previewNet(totals.c, totals.w, rule))}</b> net</span>
          </div>
          <div className="overflow-x-auto rounded-lg border border-slate-200 dark:border-slate-700">
            <table className="w-full text-sm">
              <thead className="bg-slate-50 text-left text-xs text-slate-500 dark:bg-slate-800/50">
                <tr><th className="px-3 py-2 font-medium">Ders</th><th className="px-2 py-2 font-medium">Doğru</th><th className="px-2 py-2 font-medium">Yanlış</th><th className="px-2 py-2 font-medium">Boş</th><th className="px-3 py-2 text-right font-medium">Net</th></tr>
              </thead>
              <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
                {subjects.map((s) => {
                  const r = rows[s.id] ?? { c: '', w: '', b: '' }
                  const any = r.c !== '' || r.w !== '' || r.b !== ''
                  return (
                    <tr key={s.id}>
                      <td className="px-3 py-1.5"><span className="flex items-center gap-2"><SubjectDot color={s.color} />{s.name}</span></td>
                      {(['c', 'w', 'b'] as const).map((k) => (
                        <td key={k} className="px-2 py-1.5"><input type="number" min={0} className="w-20" value={r[k]} onChange={(e) => setRow(s.id, k, e.target.value)} aria-label={`${s.name} ${k}`} /></td>
                      ))}
                      <td className="px-3 py-1.5 text-right tabular-nums">{any ? formatNet(previewNet(Number(r.c || 0), Number(r.w || 0), rule)) : '—'}</td>
                    </tr>
                  )
                })}
              </tbody>
            </table>
          </div>
        </div>

        {resultSubjectIds.size > 0 && (
          <div>
            <div className="mb-2 text-sm font-medium">Eksik çıkan konular</div>
            <div className="flex max-h-44 flex-wrap gap-2 overflow-y-auto">
              {topics.filter((t) => resultSubjectIds.has(t.subjectId)).map((t) => (
                <label key={t.id} className="flex items-center gap-1.5 rounded-md border border-slate-200 px-2 py-1 text-xs dark:border-slate-700">
                  <input type="checkbox" checked={weak.has(t.id)} onChange={(e) => {
                    const n = new Set(weak)
                    if (e.target.checked) n.add(t.id)
                    else n.delete(t.id)
                    setWeak(n)
                  }} />
                  <span className="text-slate-500">{t.subjectName} ·</span> {t.name}
                </label>
              ))}
            </div>
          </div>
        )}

        <Field label="Genel değerlendirme"><textarea rows={3} value={evaluation} onChange={(e) => setEvaluation(e.target.value)} /></Field>
        <div className="flex justify-end gap-2">
          <Button type="button" variant="secondary" onClick={onClose}>Vazgeç</Button>
          <Button type="submit" disabled={busy}>Kaydet</Button>
        </div>
      </form>
    </Modal>
  )
}
