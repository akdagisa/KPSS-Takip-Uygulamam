import { useEffect, useState } from 'react'
import { ListPlus, Pencil, Plus, Trash2 } from 'lucide-react'
import { api } from '../api/client'
import type { Priority, Subject, Topic, TopicInput, TopicStatus } from '../api/types'
import { useAsync } from '../lib/hooks'
import { formatDate, formatMinutes, PRIORITY_LABEL, TOPIC_STATUS_LABEL } from '../lib/format'
import { Button, Card, cx, EmptyState, ErrorBanner, Field, Loading, Modal, numOrNull, PageHeader, ProgressBar } from '../components/ui'
import { PriorityBadge, SubjectDot } from '../components/StatusBadges'
import { CurriculumImportModal } from '../components/CurriculumImportModal'

const COLORS = ['#257de0', '#f47230', '#00b894', '#f2a600', '#ee7fac', '#008a17', '#6a4ce2', '#ec4647']

export default function SubjectsPage() {
  const subjects = useAsync(api.subjects)
  const [selectedId, setSelectedId] = useState<number | null>(null)
  const [subjectModal, setSubjectModal] = useState<{ open: boolean; edit?: Subject }>({ open: false })
  const [error, setError] = useState<string | null>(null)
  const [importOpen, setImportOpen] = useState(false)
  const [topicsVersion, setTopicsVersion] = useState(0)   // içe aktarmadan sonra konu panelini yenilemek için

  const list = subjects.data ?? []
  const selected = list.find((s) => s.id === selectedId) ?? list[0]

  useEffect(() => {
    if (!selectedId && list.length) setSelectedId(list[0].id)
  }, [list, selectedId])

  async function removeSubject(s: Subject) {
    if (!confirm(`"${s.name}" dersi ve tüm konuları silinsin mi? Çalışma oturumların silinmez.`)) return
    try {
      await api.deleteSubject(s.id)
      setSelectedId(null)
      await subjects.reload()
    } catch (e) {
      setError((e as Error).message)
    }
  }

  return (
    <>
      <PageHeader title="Dersler & Konular" subtitle="Dersleri ve konuları kendin tanımlarsın; hiçbir sınav yapısı sabit değildir."
        actions={<>
          <Button variant="secondary" onClick={() => setImportOpen(true)}><ListPlus size={16} /> KPSS konularını ekle</Button>
          <Button onClick={() => setSubjectModal({ open: true })}><Plus size={16} /> Ders ekle</Button>
        </>} />
      <ErrorBanner message={error ?? subjects.error} />

      {subjects.loading && !subjects.data ? <Loading /> : list.length === 0 ? (
        <EmptyState title="Henüz ders yok">
          İlk dersini ekleyerek başla (ör. Türkçe, Matematik…) ya da <button className="font-medium text-blue-600 underline" onClick={() => setImportOpen(true)}>KPSS Lisans konularını hazır ekle</button>.
        </EmptyState>
      ) : (
        <div className="grid grid-cols-1 gap-4 lg:grid-cols-[280px_1fr]">
          <Card className="h-fit p-2!">
            <ul className="flex flex-col gap-0.5">
              {list.map((s) => (
                <li key={s.id}>
                  <button onClick={() => setSelectedId(s.id)}
                    className={cx('group flex w-full items-center gap-2 rounded-lg px-3 py-2 text-left text-sm',
                      selected?.id === s.id ? 'bg-slate-100 dark:bg-slate-800' : 'hover:bg-slate-50 dark:hover:bg-slate-800/50')}>
                    <SubjectDot color={s.color} />
                    <span className="flex-1 truncate font-medium">{s.name}</span>
                    <span className="text-xs tabular-nums text-slate-500">{s.completedTopicCount}/{s.topicCount}</span>
                  </button>
                </li>
              ))}
            </ul>
          </Card>
          {selected && (
            <TopicsPanel key={`${selected.id}-${topicsVersion}`} subject={selected} onChanged={subjects.reload}
              onEditSubject={() => setSubjectModal({ open: true, edit: selected })}
              onDeleteSubject={() => removeSubject(selected)} />
          )}
        </div>
      )}

      <CurriculumImportModal open={importOpen} templateId="kpss-lisans-gygk" onClose={() => setImportOpen(false)}
        onApplied={async () => { await subjects.reload(); setTopicsVersion((v) => v + 1) }} />

      <SubjectModal state={subjectModal} onClose={() => setSubjectModal({ open: false })}
        onSaved={async (s) => { setSubjectModal({ open: false }); await subjects.reload(); setSelectedId(s.id) }} />
    </>
  )
}

function SubjectModal({ state, onClose, onSaved }: {
  state: { open: boolean; edit?: Subject }; onClose: () => void; onSaved: (s: Subject) => void
}) {
  const [name, setName] = useState('')
  const [color, setColor] = useState(COLORS[0])
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    if (state.open) {
      setName(state.edit?.name ?? '')
      setColor(state.edit?.color ?? COLORS[0])
      setError(null)
    }
  }, [state])

  async function submit(e: React.FormEvent) {
    e.preventDefault()
    setBusy(true)
    try {
      const s = state.edit ? await api.updateSubject(state.edit.id, { name, color }) : await api.createSubject({ name, color })
      onSaved(s)
    } catch (err) {
      setError((err as Error).message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <Modal open={state.open} title={state.edit ? 'Dersi düzenle' : 'Yeni ders'} onClose={onClose}>
      <form onSubmit={submit} className="flex flex-col gap-4">
        <ErrorBanner message={error} />
        <Field label="Ders adı"><input value={name} onChange={(e) => setName(e.target.value)} required maxLength={100} autoFocus /></Field>
        <Field label="Renk">
          <div className="flex flex-wrap gap-2">
            {COLORS.map((c) => (
              <button type="button" key={c} onClick={() => setColor(c)} aria-label={c}
                className={cx('h-7 w-7 rounded-full ring-offset-2 dark:ring-offset-slate-900', color === c && 'ring-2 ring-slate-500')}
                style={{ backgroundColor: c }} />
            ))}
          </div>
        </Field>
        <div className="flex justify-end gap-2">
          <Button type="button" variant="secondary" onClick={onClose}>Vazgeç</Button>
          <Button type="submit" disabled={busy}>Kaydet</Button>
        </div>
      </form>
    </Modal>
  )
}

function TopicsPanel({ subject, onChanged, onEditSubject, onDeleteSubject }: {
  subject: Subject; onChanged: () => void; onEditSubject: () => void; onDeleteSubject: () => void
}) {
  const topics = useAsync(() => api.topics(subject.id), [subject.id])
  const [modal, setModal] = useState<{ open: boolean; edit?: Topic }>({ open: false })
  const [error, setError] = useState<string | null>(null)

  async function quickStatus(t: Topic, status: TopicStatus) {
    try {
      await api.updateTopic(t.id, { ...toInput(t), status })
      await topics.reload()
      onChanged()
    } catch (e) {
      setError((e as Error).message)
    }
  }

  async function remove(t: Topic) {
    if (!confirm(`"${t.name}" konusu silinsin mi?`)) return
    try {
      await api.deleteTopic(t.id)
      await topics.reload()
      onChanged()
    } catch (e) {
      setError((e as Error).message)
    }
  }

  return (
    <Card
      title={<span className="flex items-center gap-2 text-base"><SubjectDot color={subject.color} /> {subject.name}</span>}
      action={
        <div className="flex gap-1">
          <Button variant="ghost" size="sm" onClick={onEditSubject} aria-label="Dersi düzenle"><Pencil size={14} /></Button>
          <Button variant="ghost" size="sm" onClick={onDeleteSubject} aria-label="Dersi sil"><Trash2 size={14} /></Button>
          <Button size="sm" onClick={() => setModal({ open: true })}><Plus size={14} /> Konu</Button>
        </div>
      }>
      <ErrorBanner message={error ?? topics.error} />
      {topics.loading && !topics.data ? <Loading /> : (topics.data ?? []).length === 0 ? (
        <EmptyState title="Bu derste henüz konu yok" />
      ) : (
        <div className="-mx-5 overflow-x-auto">
          <table className="w-full min-w-[760px] text-sm">
            <thead className="text-left text-xs text-slate-500">
              <tr className="border-b border-slate-100 dark:border-slate-800">
                <th className="px-5 py-2 font-medium">Konu</th>
                <th className="px-2 py-2 font-medium">Durum</th>
                <th className="px-2 py-2 font-medium">Öncelik</th>
                <th className="px-2 py-2 font-medium">Süre (gerçek / tahmini)</th>
                <th className="px-2 py-2 font-medium">Seviye</th>
                <th className="px-2 py-2 font-medium">Son çalışma</th>
                <th className="px-2 py-2 font-medium">Sonraki tekrar</th>
                <th className="px-5 py-2" />
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
              {topics.data!.map((t) => (
                <tr key={t.id} className="hover:bg-slate-50 dark:hover:bg-slate-800/40">
                  <td className="px-5 py-2.5 font-medium">{t.name}</td>
                  <td className="px-2 py-2.5">
                    <select value={t.status} onChange={(e) => quickStatus(t, e.target.value as TopicStatus)}
                      className="py-1! text-xs" aria-label="Durum">
                      {Object.entries(TOPIC_STATUS_LABEL).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
                    </select>
                  </td>
                  <td className="px-2 py-2.5"><PriorityBadge p={t.priority} /></td>
                  <td className="px-2 py-2.5">
                    <div className="text-xs tabular-nums">{formatMinutes(t.actualMinutes)}{t.estimatedMinutes ? ` / ${formatMinutes(t.estimatedMinutes)}` : ''}</div>
                    {t.estimatedMinutes ? <div className="mt-1 w-28"><ProgressBar value={(t.actualMinutes / t.estimatedMinutes) * 100} /></div> : null}
                  </td>
                  <td className="px-2 py-2.5"><LevelDots level={t.learningLevel} /></td>
                  <td className="px-2 py-2.5 text-xs text-slate-500">{t.lastStudiedAt ? new Date(t.lastStudiedAt).toLocaleDateString('tr-TR') : '—'}</td>
                  <td className="px-2 py-2.5 text-xs text-slate-500">{t.nextReviewOn ? formatDate(t.nextReviewOn) : '—'}</td>
                  <td className="px-5 py-2.5 text-right whitespace-nowrap">
                    <Button variant="ghost" size="sm" onClick={() => setModal({ open: true, edit: t })} aria-label="Düzenle"><Pencil size={14} /></Button>
                    <Button variant="ghost" size="sm" onClick={() => remove(t)} aria-label="Sil"><Trash2 size={14} /></Button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      <TopicModal state={modal} subjectId={subject.id} onClose={() => setModal({ open: false })}
        onSaved={async () => { setModal({ open: false }); await topics.reload(); onChanged() }} />
    </Card>
  )
}

function LevelDots({ level }: { level: number | null }) {
  if (!level) return <span className="text-xs text-slate-400">—</span>
  return (
    <span className="inline-flex gap-0.5" aria-label={`Öğrenme seviyesi ${level}/5`} title={`${level}/5`}>
      {[1, 2, 3, 4, 5].map((i) => (
        <span key={i} className={cx('h-2 w-2 rounded-full', i <= level ? 'bg-blue-600' : 'bg-slate-200 dark:bg-slate-700')} />
      ))}
    </span>
  )
}

const toInput = (t: Topic): TopicInput => ({
  name: t.name, status: t.status, priority: t.priority, estimatedMinutes: t.estimatedMinutes,
  learningLevel: t.learningLevel, lastReviewedOn: t.lastReviewedOn, nextReviewOn: t.nextReviewOn, notes: t.notes,
})

function TopicModal({ state, subjectId, onClose, onSaved }: {
  state: { open: boolean; edit?: Topic }; subjectId: number; onClose: () => void; onSaved: () => void
}) {
  const empty = { name: '', status: 'NOT_STARTED' as TopicStatus, priority: 'MEDIUM' as Priority, estimated: '', level: '', lastReviewedOn: '', nextReviewOn: '', notes: '' }
  const [f, setF] = useState(empty)
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    if (!state.open) return
    const t = state.edit
    setF(t ? {
      name: t.name, status: t.status, priority: t.priority,
      estimated: t.estimatedMinutes ? String(t.estimatedMinutes / 60) : '', level: t.learningLevel ? String(t.learningLevel) : '',
      lastReviewedOn: t.lastReviewedOn ?? '', nextReviewOn: t.nextReviewOn ?? '', notes: t.notes ?? '',
    } : empty)
    setError(null)
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [state])

  const set = (k: keyof typeof f) => (e: React.ChangeEvent<HTMLInputElement | HTMLSelectElement | HTMLTextAreaElement>) => setF({ ...f, [k]: e.target.value })

  async function submit(e: React.FormEvent) {
    e.preventDefault()
    setBusy(true)
    const hours = numOrNull(f.estimated)
    const input: TopicInput = {
      name: f.name, status: f.status, priority: f.priority,
      estimatedMinutes: hours == null ? null : Math.round(hours * 60),
      learningLevel: numOrNull(f.level),
      lastReviewedOn: f.lastReviewedOn || null, nextReviewOn: f.nextReviewOn || null, notes: f.notes || null,
    }
    try {
      if (state.edit) await api.updateTopic(state.edit.id, input)
      else await api.createTopic(subjectId, input)
      onSaved()
    } catch (err) {
      setError((err as Error).message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <Modal open={state.open} title={state.edit ? 'Konuyu düzenle' : 'Yeni konu'} onClose={onClose}>
      <form onSubmit={submit} className="grid grid-cols-2 gap-4">
        <div className="col-span-2"><ErrorBanner message={error} /></div>
        <Field label="Konu adı" className="col-span-2"><input value={f.name} onChange={set('name')} required maxLength={200} autoFocus /></Field>
        <Field label="Durum">
          <select value={f.status} onChange={set('status')}>
            {Object.entries(TOPIC_STATUS_LABEL).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
          </select>
        </Field>
        <Field label="Öncelik">
          <select value={f.priority} onChange={set('priority')}>
            {Object.entries(PRIORITY_LABEL).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
          </select>
        </Field>
        <Field label="Tahmini süre (saat)"><input type="number" min="0.25" step="0.25" value={f.estimated} onChange={set('estimated')} /></Field>
        <Field label="Öğrenme seviyesi (1-5)">
          <select value={f.level} onChange={set('level')}>
            <option value="">Belirtilmedi</option>
            {[1, 2, 3, 4, 5].map((n) => <option key={n} value={n}>{n}</option>)}
          </select>
        </Field>
        <Field label="Son tekrar tarihi"><input type="date" value={f.lastReviewedOn} onChange={set('lastReviewedOn')} /></Field>
        <Field label="Sonraki tekrar tarihi"><input type="date" value={f.nextReviewOn} onChange={set('nextReviewOn')} /></Field>
        <Field label="Notlar" className="col-span-2"><textarea rows={3} value={f.notes} onChange={set('notes')} /></Field>
        <p className="col-span-2 text-xs text-slate-500">Gerçekleşen süre ve son çalışma tarihi, çalışma oturumlarından otomatik hesaplanır.</p>
        <div className="col-span-2 flex justify-end gap-2">
          <Button type="button" variant="secondary" onClick={onClose}>Vazgeç</Button>
          <Button type="submit" disabled={busy}>Kaydet</Button>
        </div>
      </form>
    </Modal>
  )
}
