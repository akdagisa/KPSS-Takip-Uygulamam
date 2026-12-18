import { useEffect, useMemo, useState } from 'react'
import { ChevronLeft, ChevronRight, Flag, Plus, Trash2 } from 'lucide-react'
import { api } from '../api/client'
import type { CalendarEvent, CalendarEventInput, EventCategory, Milestone, VerificationStatus } from '../api/types'
import { useAsync } from '../lib/hooks'
import {
  addDays, CATEGORY_COLOR, CATEGORY_LABEL, daysLabel, formatDate, parseISODate, startOfWeek, toISODate,
} from '../lib/format'
import { Button, Card, cx, EmptyState, ErrorBanner, Field, Loading, Modal, PageHeader } from '../components/ui'
import { SourceLink, VerificationBadge } from '../components/CalendarBadges'

const WEEKDAYS = ['Pzt', 'Sal', 'Çar', 'Per', 'Cum', 'Cmt', 'Paz']

export default function CalendarPage() {
  const [month, setMonth] = useState(() => { const d = new Date(); return new Date(d.getFullYear(), d.getMonth(), 1) })
  const gridStart = startOfWeek(month)
  const lastOfMonth = new Date(month.getFullYear(), month.getMonth() + 1, 0)
  const gridEnd = addDays(startOfWeek(lastOfMonth), 6)
  const from = toISODate(gridStart)
  const to = toISODate(gridEnd)

  const events = useAsync(() => api.events(from, to), [from, to])
  const milestones = useAsync(api.milestones)
  const upcoming = useAsync(() => api.upcoming(120, 12))
  const [eventModal, setEventModal] = useState<{ open: boolean; date?: string; edit?: CalendarEvent }>({ open: false })
  const [msModal, setMsModal] = useState<{ open: boolean; edit?: Milestone }>({ open: false })
  const [error, setError] = useState<string | null>(null)
  const today = toISODate(new Date())

  const reloadAll = () => { events.reload(); milestones.reload(); upcoming.reload() }

  const days = useMemo(() => {
    const out: string[] = []
    for (let d = gridStart; d <= gridEnd; d = addDays(d, 1)) out.push(toISODate(d))
    return out
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [from, to])

  const eventsOn = (d: string) => (events.data ?? []).filter((e) => e.startDate <= d && (e.endDate ?? e.startDate) >= d)
  const milestonesOn = (d: string) => (milestones.data ?? []).filter((m) => m.targetDate === d)

  async function toggleMilestone(m: Milestone) {
    try {
      await api.completeMilestone(m.id, !m.completedOn)
      reloadAll()
    } catch (e) {
      setError((e as Error).message)
    }
  }

  const monthTitle = month.toLocaleDateString('tr-TR', { month: 'long', year: 'numeric' })

  return (
    <>
      <PageHeader title="Takvim" subtitle="Sınavlar, teslimler, staj ve başvuru tarihleri. Resmî tarihler kaynağıyla doğrulanmadıkça uyarıyla gösterilir."
        actions={<>
          <Button variant="secondary" onClick={() => setMsModal({ open: true })}><Flag size={15} /> Kilometre taşı</Button>
          <Button onClick={() => setEventModal({ open: true, date: today })}><Plus size={16} /> Etkinlik ekle</Button>
        </>} />
      <ErrorBanner message={error ?? events.error} />

      <div className="grid grid-cols-1 gap-4 xl:grid-cols-[1fr_340px]">
        <Card title={<span className="text-base capitalize">{monthTitle}</span>}
          action={<div className="flex gap-1">
            <Button variant="secondary" size="sm" onClick={() => setMonth(new Date(month.getFullYear(), month.getMonth() - 1, 1))} aria-label="Önceki ay"><ChevronLeft size={14} /></Button>
            <Button variant="secondary" size="sm" onClick={() => { const d = new Date(); setMonth(new Date(d.getFullYear(), d.getMonth(), 1)) }}>Bugün</Button>
            <Button variant="secondary" size="sm" onClick={() => setMonth(new Date(month.getFullYear(), month.getMonth() + 1, 1))} aria-label="Sonraki ay"><ChevronRight size={14} /></Button>
          </div>}>
          {events.loading && !events.data ? <Loading /> : (
            <div className="-mx-1 overflow-x-auto">
              <div className="grid min-w-[640px] grid-cols-7 gap-px overflow-hidden rounded-lg border border-slate-200 bg-slate-200 dark:border-slate-700 dark:bg-slate-700">
                {WEEKDAYS.map((w) => <div key={w} className="bg-slate-50 px-2 py-1.5 text-center text-xs font-medium text-slate-500 dark:bg-slate-800">{w}</div>)}
                {days.map((d) => {
                  const inMonth = parseISODate(d).getMonth() === month.getMonth()
                  return (
                    <div key={d} onClick={() => setEventModal({ open: true, date: d })}
                      className={cx('min-h-24 cursor-pointer bg-white p-1.5 transition hover:bg-slate-50 dark:bg-slate-900 dark:hover:bg-slate-800/70', !inMonth && 'opacity-45')}>
                      <div className={cx('mb-1 flex h-6 w-6 items-center justify-center rounded-full text-xs tabular-nums',
                        d === today ? 'bg-blue-600 font-semibold text-white' : 'text-slate-600 dark:text-slate-300')}>
                        {parseISODate(d).getDate()}
                      </div>
                      <div className="flex flex-col gap-0.5">
                        {eventsOn(d).map((e) => (
                          <button key={e.id} onClick={(ev) => { ev.stopPropagation(); setEventModal({ open: true, edit: e }) }}
                            title={`${e.title}${e.official && e.verificationStatus === 'UNVERIFIED' ? ' (doğrulanmadı)' : ''}`}
                            className="flex items-center gap-1 truncate rounded px-1 py-0.5 text-left text-[11px] font-medium text-slate-800 hover:ring-1 hover:ring-slate-300 dark:text-slate-100"
                            style={{ backgroundColor: CATEGORY_COLOR[e.category] + '26' }}>
                            <span className="h-1.5 w-1.5 shrink-0 rounded-full" style={{ backgroundColor: CATEGORY_COLOR[e.category] }} />
                            <span className="truncate">{e.title}</span>
                            {e.official && e.verificationStatus === 'UNVERIFIED' && <span className="text-amber-600" aria-label="doğrulanmadı">!</span>}
                          </button>
                        ))}
                        {milestonesOn(d).map((m) => (
                          <button key={'m' + m.id} onClick={(ev) => { ev.stopPropagation(); setMsModal({ open: true, edit: m }) }}
                            className={cx('flex items-center gap-1 truncate rounded border border-dashed border-slate-400 px-1 py-0.5 text-left text-[11px] text-slate-700 dark:text-slate-200', m.completedOn && 'line-through opacity-60')}>
                            <Flag size={10} className="shrink-0" /><span className="truncate">{m.title}</span>
                          </button>
                        ))}
                      </div>
                    </div>
                  )
                })}
              </div>
            </div>
          )}
          <div className="mt-3 flex flex-wrap gap-x-4 gap-y-1 text-xs text-slate-500">
            {(Object.keys(CATEGORY_LABEL) as EventCategory[]).map((c) => (
              <span key={c} className="inline-flex items-center gap-1.5"><span className="h-2 w-2 rounded-full" style={{ backgroundColor: CATEGORY_COLOR[c] }} />{CATEGORY_LABEL[c]}</span>
            ))}
            <span className="inline-flex items-center gap-1.5"><Flag size={11} />Kilometre taşı</span>
          </div>
        </Card>

        <div className="flex flex-col gap-4">
          <Card title="Yaklaşanlar (120 gün)">
            {upcoming.loading && !upcoming.data ? <Loading /> : (upcoming.data ?? []).length === 0 ? <EmptyState title="Yaklaşan tarih yok" /> : (
              <ul className="flex flex-col gap-2.5">
                {upcoming.data!.map((i) => (
                  <li key={i.kind + i.id} className="flex items-start justify-between gap-2 text-sm">
                    <div className="flex min-w-0 items-start gap-2">
                      {i.kind === 'MILESTONE' ? <Flag size={13} className="mt-1 shrink-0 text-slate-500" />
                        : <span className="mt-1.5 h-2 w-2 shrink-0 rounded-full" style={{ backgroundColor: CATEGORY_COLOR[i.category as EventCategory] }} />}
                      <div className="min-w-0">
                        <div className="truncate font-medium">{i.title}</div>
                        <div className="flex flex-wrap items-center gap-1.5 text-xs text-slate-500">
                          {formatDate(i.date, { day: 'numeric', month: 'short', year: 'numeric' })}
                          <VerificationBadge official={i.official} status={i.verificationStatus} />
                        </div>
                      </div>
                    </div>
                    <span className={cx('shrink-0 text-xs font-medium tabular-nums', i.daysUntil < 0 ? 'text-red-600' : 'text-slate-600 dark:text-slate-300')}>
                      {i.ongoing ? 'devam ediyor' : daysLabel(i.daysUntil)}
                    </span>
                  </li>
                ))}
              </ul>
            )}
          </Card>

          <Card title="Kilometre taşları">
            {(milestones.data ?? []).length === 0 ? <EmptyState title="Henüz kilometre taşı yok">Örn. "Matematik temel konularını bitir".</EmptyState> : (
              <ul className="flex flex-col gap-2">
                {milestones.data!.map((m) => (
                  <li key={m.id} className="flex items-center gap-2 text-sm">
                    <input type="checkbox" checked={!!m.completedOn} onChange={() => toggleMilestone(m)} aria-label={`${m.title} tamamlandı`} />
                    <button onClick={() => setMsModal({ open: true, edit: m })} className={cx('min-w-0 flex-1 truncate text-left', m.completedOn && 'text-slate-500 line-through')}>{m.title}</button>
                    <span className={cx('shrink-0 text-xs tabular-nums', !m.completedOn && m.daysUntil < 0 ? 'text-red-600' : 'text-slate-500')}>
                      {m.completedOn ? `✓ ${formatDate(m.completedOn)}` : formatDate(m.targetDate)}
                    </span>
                  </li>
                ))}
              </ul>
            )}
          </Card>
        </div>
      </div>

      <EventModal state={eventModal} onClose={() => setEventModal({ open: false })} onSaved={() => { setEventModal({ open: false }); reloadAll() }} />
      <MilestoneModal state={msModal} onClose={() => setMsModal({ open: false })} onSaved={() => { setMsModal({ open: false }); reloadAll() }} />
    </>
  )
}

function EventModal({ state, onClose, onSaved }: { state: { open: boolean; date?: string; edit?: CalendarEvent }; onClose: () => void; onSaved: () => void }) {
  const blank: CalendarEventInput = { title: '', category: 'UNIVERSITY_EXAM', startDate: '', endDate: null, startTime: null, description: null, official: false, sourceUrl: null, publishedOn: null, verificationStatus: 'UNVERIFIED' }
  const [f, setF] = useState<CalendarEventInput>(blank)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    if (!state.open) return
    const e = state.edit
    setF(e ? { ...e, startTime: e.startTime?.slice(0, 5) ?? null } : { ...blank, startDate: state.date ?? toISODate(new Date()) })
    setError(null)
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [state])

  const official = f.official || f.category === 'OFFICIAL_ANNOUNCEMENT' || f.category === 'KPSS'
  const set = <K extends keyof CalendarEventInput>(k: K, v: CalendarEventInput[K]) => setF({ ...f, [k]: v })

  async function submit(e: React.FormEvent) {
    e.preventDefault()
    const body = { ...f, official, endDate: f.endDate || null, startTime: f.startTime || null, sourceUrl: f.sourceUrl?.trim() || null, description: f.description || null, publishedOn: f.publishedOn || null }
    try {
      if (state.edit) await api.updateEvent(state.edit.id, body)
      else await api.createEvent(body)
      onSaved()
    } catch (err) {
      setError((err as Error).message)
    }
  }

  async function remove() {
    if (!state.edit || !confirm('Etkinlik silinsin mi?')) return
    await api.deleteEvent(state.edit.id)
    onSaved()
  }

  return (
    <Modal open={state.open} title={state.edit ? 'Etkinliği düzenle' : 'Yeni etkinlik'} onClose={onClose}>
      <form onSubmit={submit} className="grid grid-cols-2 gap-4">
        <div className="col-span-2"><ErrorBanner message={error} /></div>
        <Field label="Başlık" className="col-span-2"><input value={f.title} onChange={(e) => set('title', e.target.value)} required maxLength={200} autoFocus /></Field>
        <Field label="Kategori">
          <select value={f.category} onChange={(e) => set('category', e.target.value as EventCategory)}>
            {(Object.keys(CATEGORY_LABEL) as EventCategory[]).map((c) => <option key={c} value={c}>{CATEGORY_LABEL[c]}</option>)}
          </select>
        </Field>
        <Field label="Saat (opsiyonel)"><input type="time" value={f.startTime ?? ''} onChange={(e) => set('startTime', e.target.value)} /></Field>
        <Field label="Tarih"><input type="date" value={f.startDate} onChange={(e) => set('startDate', e.target.value)} required /></Field>
        <Field label="Bitiş tarihi (çok günlüyse)"><input type="date" value={f.endDate ?? ''} min={f.startDate} onChange={(e) => set('endDate', e.target.value)} /></Field>
        <Field label="Açıklama" className="col-span-2"><textarea rows={2} value={f.description ?? ''} onChange={(e) => set('description', e.target.value)} /></Field>

        <label className="col-span-2 flex items-center gap-2 text-sm">
          <input type="checkbox" checked={official} disabled={f.category === 'OFFICIAL_ANNOUNCEMENT' || f.category === 'KPSS'} onChange={(e) => set('official', e.target.checked)} />
          Resmî bir tarih (ÖSYM, kurum ilanı vb.)
        </label>
        {official && (
          <div className="col-span-2 grid grid-cols-2 gap-4 rounded-lg border border-amber-200 bg-amber-50/60 p-3 dark:border-amber-900 dark:bg-amber-950/30">
            <Field label="Resmî kaynak bağlantısı" className="col-span-2" hint="Tarihi kontrol ettiğin resmî sayfa (https://…).">
              <input type="url" placeholder="https://" value={f.sourceUrl ?? ''} onChange={(e) => set('sourceUrl', e.target.value)} />
            </Field>
            <Field label="Duyuru yayın tarihi"><input type="date" value={f.publishedOn ?? ''} onChange={(e) => set('publishedOn', e.target.value)} /></Field>
            <Field label="Doğrulama durumu">
              <select value={f.verificationStatus} onChange={(e) => set('verificationStatus', e.target.value as VerificationStatus)}>
                <option value="UNVERIFIED">Doğrulanmadı</option>
                <option value="VERIFIED" disabled={!f.sourceUrl?.trim()}>Doğrulandı (kaynak gerekli)</option>
              </select>
            </Field>
            <p className="col-span-2 text-xs text-slate-600 dark:text-slate-300">
              Doğrulanmamış tarihler uygulamanın her yerinde "Doğrulanmadı" etiketiyle gösterilir. Resmî tarihi kaynağından kontrol edince işaretle.
            </p>
          </div>
        )}
        <div className="col-span-2 flex items-center justify-between gap-2">
          {state.edit ? <Button type="button" variant="ghost" onClick={remove}><Trash2 size={14} /> Sil</Button> : <span />}
          <div className="flex items-center gap-2">
            {state.edit?.sourceUrl && <SourceLink url={state.edit.sourceUrl} />}
            <Button type="button" variant="secondary" onClick={onClose}>Vazgeç</Button>
            <Button type="submit">Kaydet</Button>
          </div>
        </div>
      </form>
    </Modal>
  )
}

function MilestoneModal({ state, onClose, onSaved }: { state: { open: boolean; edit?: Milestone }; onClose: () => void; onSaved: () => void }) {
  const [f, setF] = useState({ title: '', targetDate: '', description: '' })
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    if (!state.open) return
    const m = state.edit
    setF({ title: m?.title ?? '', targetDate: m?.targetDate ?? toISODate(addDays(new Date(), 14)), description: m?.description ?? '' })
    setError(null)
  }, [state])

  async function submit(e: React.FormEvent) {
    e.preventDefault()
    const body = { title: f.title, targetDate: f.targetDate, description: f.description || null }
    try {
      if (state.edit) await api.updateMilestone(state.edit.id, body)
      else await api.createMilestone(body)
      onSaved()
    } catch (err) {
      setError((err as Error).message)
    }
  }

  async function remove() {
    if (!state.edit || !confirm('Kilometre taşı silinsin mi?')) return
    await api.deleteMilestone(state.edit.id)
    onSaved()
  }

  return (
    <Modal open={state.open} title={state.edit ? 'Kilometre taşını düzenle' : 'Yeni kilometre taşı'} onClose={onClose}>
      <form onSubmit={submit} className="flex flex-col gap-4">
        <ErrorBanner message={error} />
        <Field label="Hedef"><input value={f.title} onChange={(e) => setF({ ...f, title: e.target.value })} required maxLength={200} placeholder="ör. Matematik temel konularını bitir" autoFocus /></Field>
        <Field label="Hedef tarih"><input type="date" value={f.targetDate} onChange={(e) => setF({ ...f, targetDate: e.target.value })} required /></Field>
        <Field label="Açıklama"><textarea rows={2} value={f.description} onChange={(e) => setF({ ...f, description: e.target.value })} /></Field>
        <div className="flex items-center justify-between">
          {state.edit ? <Button type="button" variant="ghost" onClick={remove}><Trash2 size={14} /> Sil</Button> : <span />}
          <div className="flex gap-2">
            <Button type="button" variant="secondary" onClick={onClose}>Vazgeç</Button>
            <Button type="submit">Kaydet</Button>
          </div>
        </div>
      </form>
    </Modal>
  )
}
