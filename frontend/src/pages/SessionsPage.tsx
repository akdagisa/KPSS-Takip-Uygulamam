import { useEffect, useMemo, useState } from 'react'
import { Play, Plus, Square, Trash2, X } from 'lucide-react'
import { api } from '../api/client'
import type { Session, SessionDraft, StudyType } from '../api/types'
import { QuickLog } from '../components/QuickLog'
import { useAsync } from '../lib/hooks'
import {
  addDays, formatDate, formatMinutes, formatTime, localDateTimeToISO, newRequestId, STUDY_TYPE_LABEL, toISODate,
} from '../lib/format'
import { Badge, Button, Card, EmptyState, ErrorBanner, Field, Loading, Modal, PageHeader } from '../components/ui'
import { SubjectDot } from '../components/StatusBadges'
import { SubjectTopicSelect } from '../components/SubjectTopicSelect'
import { emptyOutcome, OutcomeFields, outcomePayload, type OutcomeForm } from '../components/OutcomeFields'

const RANGE_DAYS = 30

export default function SessionsPage() {
  const [range] = useState(() => {
    const now = new Date()
    return { from: addDays(new Date(now.getFullYear(), now.getMonth(), now.getDate()), -RANGE_DAYS + 1).toISOString(), to: addDays(now, 1).toISOString() }
  })
  const sessions = useAsync(() => api.sessions(range.from, range.to), [range])
  const active = useAsync(api.activeTimer)
  const subjects = useAsync(api.subjects)
  const topics = useAsync(() => api.topics())
  const [manualOpen, setManualOpen] = useState(false)
  const [draft, setDraft] = useState<SessionDraft | null>(null)
  const aiStatus = useAsync(api.aiStatus)
  const [error, setError] = useState<string | null>(null)

  const reloadAll = async () => { await Promise.all([sessions.reload(), active.reload()]) }

  const completed = (sessions.data ?? []).filter((s) => s.status === 'COMPLETED')
  const grouped = useMemo(() => {
    const m = new Map<string, Session[]>()
    for (const s of completed) {
      const d = toISODate(new Date(s.startedAt))
      m.set(d, [...(m.get(d) ?? []), s])
    }
    return [...m.entries()]
  }, [completed])

  async function remove(s: Session) {
    if (!confirm('Bu çalışma oturumu silinsin mi? Toplam sürelerden düşülecek.')) return
    try {
      await api.deleteSession(s.id)
      await reloadAll()
    } catch (e) {
      setError((e as Error).message)
    }
  }

  return (
    <>
      <PageHeader title="Çalışma Oturumları" subtitle={`Son ${RANGE_DAYS} gün · Dashboard'daki tüm süreler bu kayıtlardan hesaplanır.`}
        actions={<Button variant="secondary" onClick={() => setManualOpen(true)}><Plus size={16} /> Manuel kayıt</Button>} />
      <ErrorBanner message={error ?? sessions.error} />

      <div className="mb-4"><QuickLog status={aiStatus.data} onDraft={(d) => { setDraft(d); setManualOpen(true) }} /></div>

      <TimerCard active={active.data ?? null} subjects={subjects.data ?? []} topics={topics.data ?? []} onChanged={reloadAll} />

      <div className="mt-6 flex flex-col gap-4">
        {sessions.loading && !sessions.data ? <Loading /> : grouped.length === 0 ? (
          <EmptyState title="Bu aralıkta kayıt yok">Kronometreyi başlat ya da geçmiş bir çalışmayı manuel ekle.</EmptyState>
        ) : grouped.map(([day, list]) => (
          <Card key={day} title={`${formatDate(day, { weekday: 'long', day: 'numeric', month: 'long' })} · ${formatMinutes(list.reduce((a, s) => a + (s.durationMinutes ?? 0), 0))}`}>
            <ul className="divide-y divide-slate-100 dark:divide-slate-800">
              {list.map((s) => (
                <li key={s.id} className="flex flex-wrap items-center gap-x-4 gap-y-1 py-2.5 text-sm">
                  <span className="w-24 tabular-nums text-slate-500">{formatTime(s.startedAt)}–{s.endedAt ? formatTime(s.endedAt) : ''}</span>
                  <span className="flex min-w-40 flex-1 items-center gap-2">
                    <SubjectDot color={s.subjectColor} />
                    <span className="font-medium">{s.subjectName ?? 'Genel'}</span>
                    {s.topicName && <span className="truncate text-slate-500">· {s.topicName}</span>}
                  </span>
                  <Badge>{STUDY_TYPE_LABEL[s.studyType]}</Badge>
                  <span className="w-20 tabular-nums font-medium">{formatMinutes(s.durationMinutes)}</span>
                  <span className="w-36 text-xs tabular-nums text-slate-500">
                    {s.questionsSolved ? `${s.questionsSolved} soru · ${s.correctCount ?? 0}D ${s.wrongCount ?? 0}Y ${s.blankCount ?? 0}B` : ''}
                  </span>
                  <span className="text-xs text-slate-400">{s.source === 'TIMER' ? 'Kronometre' : 'Manuel'}</span>
                  <button onClick={() => remove(s)} className="ml-auto rounded p-1.5 text-slate-400 hover:bg-slate-100 hover:text-red-600 dark:hover:bg-slate-800" aria-label="Sil">
                    <Trash2 size={14} />
                  </button>
                </li>
              ))}
            </ul>
          </Card>
        ))}
      </div>

      <ManualModal open={manualOpen} draft={draft} subjects={subjects.data ?? []} topics={topics.data ?? []}
        onClose={() => { setManualOpen(false); setDraft(null) }} onSaved={async () => { setManualOpen(false); setDraft(null); await reloadAll() }} />
    </>
  )
}

function useElapsed(startedAt: string | undefined) {
  const [now, setNow] = useState(Date.now())
  useEffect(() => {
    if (!startedAt) return
    const id = setInterval(() => setNow(Date.now()), 1000)
    return () => clearInterval(id)
  }, [startedAt])
  if (!startedAt) return '00:00:00'
  const sec = Math.max(0, Math.floor((now - new Date(startedAt).getTime()) / 1000))
  const p = (n: number) => String(n).padStart(2, '0')
  return `${p(Math.floor(sec / 3600))}:${p(Math.floor((sec % 3600) / 60))}:${p(sec % 60)}`
}

function TimerCard({ active, subjects, topics, onChanged }: {
  active: Session | null; subjects: Parameters<typeof SubjectTopicSelect>[0]['subjects']
  topics: Parameters<typeof SubjectTopicSelect>[0]['topics']; onChanged: () => Promise<void>
}) {
  const [sel, setSel] = useState({ subjectId: null as number | null, topicId: null as number | null, studyType: 'PRACTICE' as StudyType })
  const [stopOpen, setStopOpen] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)
  const elapsed = useElapsed(active?.startedAt)

  async function start() {
    setBusy(true)
    try {
      // Kronometre zamanı sunucuda tutulur: sekme kapansa bile oturum kaybolmaz.
      await api.startTimer({ clientRequestId: newRequestId(), ...sel })
      setError(null)
      await onChanged()
    } catch (e) {
      setError((e as Error).message)
    } finally {
      setBusy(false)
    }
  }

  async function discard() {
    if (!active || !confirm('Kronometre kaydedilmeden iptal edilsin mi?')) return
    await api.deleteSession(active.id)
    await onChanged()
  }

  return (
    <Card title="Kronometre">
      <ErrorBanner message={error} />
      {active ? (
        <div className="flex flex-wrap items-center gap-6">
          <div className="font-mono text-4xl font-semibold tabular-nums tracking-tight">{elapsed}</div>
          <div className="text-sm">
            <div className="flex items-center gap-2 font-medium"><SubjectDot color={active.subjectColor} />{active.subjectName ?? 'Genel'}{active.topicName ? ` · ${active.topicName}` : ''}</div>
            <div className="text-slate-500">{STUDY_TYPE_LABEL[active.studyType]} · başlangıç {formatTime(active.startedAt)}</div>
          </div>
          <div className="ml-auto flex gap-2">
            <Button variant="ghost" onClick={discard}><X size={16} /> İptal</Button>
            <Button variant="danger" onClick={() => setStopOpen(true)}><Square size={14} /> Bitir</Button>
          </div>
        </div>
      ) : (
        <div className="grid grid-cols-1 items-end gap-3 sm:grid-cols-2 lg:grid-cols-4">
          <SubjectTopicSelect subjects={subjects} topics={topics} subjectId={sel.subjectId} topicId={sel.topicId}
            onChange={(subjectId, topicId) => setSel({ ...sel, subjectId, topicId })} />
          <Field label="Çalışma türü">
            <select value={sel.studyType} onChange={(e) => setSel({ ...sel, studyType: e.target.value as StudyType })}>
              {Object.entries(STUDY_TYPE_LABEL).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
            </select>
          </Field>
          <Button onClick={start} disabled={busy}><Play size={16} /> Başlat</Button>
        </div>
      )}
      {active && <StopModal open={stopOpen} session={active} onClose={() => setStopOpen(false)}
        onSaved={async () => { setStopOpen(false); await onChanged() }} />}
    </Card>
  )
}

function StopModal({ open, session, onClose, onSaved }: { open: boolean; session: Session; onClose: () => void; onSaved: () => void }) {
  const [f, setF] = useState<OutcomeForm>(emptyOutcome)
  const [markDone, setMarkDone] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  useEffect(() => { if (open) { setF(emptyOutcome); setError(null) } }, [open])

  async function submit(e: React.FormEvent) {
    e.preventDefault()
    setBusy(true)
    try {
      await api.stopTimer(session.id, { ...outcomePayload(f), markTaskDone: markDone })
      onSaved()
    } catch (err) {
      setError((err as Error).message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <Modal open={open} title="Oturumu bitir" onClose={onClose}>
      <form onSubmit={submit} className="grid grid-cols-2 gap-4">
        <div className="col-span-2"><ErrorBanner message={error} /></div>
        <OutcomeFields f={f} onChange={setF} />
        {session.taskId && (
          <label className="col-span-2 flex items-center gap-2 text-sm">
            <input type="checkbox" checked={markDone} onChange={(e) => setMarkDone(e.target.checked)} /> Bağlı görevi tamamlandı olarak işaretle
          </label>
        )}
        <div className="col-span-2 flex justify-end gap-2">
          <Button type="button" variant="secondary" onClick={onClose}>Vazgeç</Button>
          <Button type="submit" disabled={busy}>Kaydet</Button>
        </div>
      </form>
    </Modal>
  )
}

function ManualModal({ open, draft, subjects, topics, onClose, onSaved }: {
  open: boolean; draft?: SessionDraft | null; subjects: Parameters<typeof SubjectTopicSelect>[0]['subjects']
  topics: Parameters<typeof SubjectTopicSelect>[0]['topics']; onClose: () => void; onSaved: () => void
}) {
  const [f, setF] = useState({ subjectId: null as number | null, topicId: null as number | null, date: '', start: '', end: '', studyType: 'PRACTICE' as StudyType })
  const [o, setO] = useState<OutcomeForm>(emptyOutcome)
  // Modal her açıldığında yeni bir istek kimliği üretilir. Kaydet'e iki kez basılsa ya da ağ isteği
  // tekrarlansa bile backend aynı kimliği görür ve ikinci bir kayıt açmaz.
  const [requestId, setRequestId] = useState(newRequestId)
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    if (!open) return
    if (draft) {
      // Yapay zekâ taslağı: alanlar dolu gelir, kullanıcı kontrol eder.
      const s = (v: number | null) => (v == null ? '' : String(v))
      setF({ subjectId: draft.subjectId, topicId: draft.topicId, date: draft.date, start: draft.startTime?.slice(0, 5) ?? '',
        end: draft.endTime?.slice(0, 5) ?? '', studyType: draft.studyType })
      setO({ breakMinutes: String(draft.breakMinutes), questionsSolved: s(draft.questionsSolved), correctCount: s(draft.correctCount),
        wrongCount: s(draft.wrongCount), blankCount: s(draft.blankCount), selfRating: s(draft.selfRating), notes: draft.notes ?? '' })
    } else {
      setF({ subjectId: null, topicId: null, date: toISODate(new Date()), start: '', end: '', studyType: 'PRACTICE' })
      setO(emptyOutcome)
    }
    setRequestId(newRequestId())
    setError(null)
  }, [open, draft])

  async function submit(e: React.FormEvent) {
    e.preventDefault()
    setBusy(true)
    try {
      await api.createSession({
        clientRequestId: requestId, subjectId: f.subjectId, topicId: f.topicId, studyType: f.studyType,
        startedAt: localDateTimeToISO(f.date, f.start), endedAt: localDateTimeToISO(f.date, f.end), ...outcomePayload(o),
      })
      onSaved()
    } catch (err) {
      setError((err as Error).message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <Modal open={open} title={draft ? 'Taslağı kontrol et ve kaydet' : 'Manuel çalışma kaydı'} onClose={onClose}>
      <form onSubmit={submit} className="grid grid-cols-2 gap-4">
        <div className="col-span-2"><ErrorBanner message={error} /></div>
        {draft && (
          <div className="col-span-2 rounded-lg border border-blue-200 bg-blue-50 px-3 py-2 text-xs text-blue-900 dark:border-blue-900 dark:bg-blue-950/40 dark:text-blue-100">
            <b>Yapay zekâ taslağı:</b> alanları kontrol et, gerekirse düzelt ve kaydet.
            {draft.warnings.length > 0 && <ul className="mt-1 list-disc pl-4">{draft.warnings.map((w) => <li key={w}>{w}</li>)}</ul>}
          </div>
        )}
        <SubjectTopicSelect subjects={subjects} topics={topics} subjectId={f.subjectId} topicId={f.topicId}
          onChange={(subjectId, topicId) => setF({ ...f, subjectId, topicId })} />
        <Field label="Tarih"><input type="date" value={f.date} max={toISODate(new Date())} onChange={(e) => setF({ ...f, date: e.target.value })} required /></Field>
        <Field label="Çalışma türü">
          <select value={f.studyType} onChange={(e) => setF({ ...f, studyType: e.target.value as StudyType })}>
            {Object.entries(STUDY_TYPE_LABEL).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
          </select>
        </Field>
        <Field label="Başlangıç"><input type="time" value={f.start} onChange={(e) => setF({ ...f, start: e.target.value })} required /></Field>
        <Field label="Bitiş"><input type="time" value={f.end} onChange={(e) => setF({ ...f, end: e.target.value })} required /></Field>
        <OutcomeFields f={o} onChange={setO} />
        <div className="col-span-2 flex justify-end gap-2">
          <Button type="button" variant="secondary" onClick={onClose}>Vazgeç</Button>
          <Button type="submit" disabled={busy}>Kaydet</Button>
        </div>
      </form>
    </Modal>
  )
}
