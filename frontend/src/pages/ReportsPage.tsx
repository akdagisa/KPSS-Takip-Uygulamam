import { useState } from 'react'
import { ArrowDownRight, ArrowUpRight, ChevronLeft, ChevronRight, Info, Lightbulb, Printer, TrendingDown, TrendingUp } from 'lucide-react'
import { api } from '../api/client'
import type { PeriodReport } from '../api/types'
import { useAsync } from '../lib/hooks'
import { addDays, formatDate, formatMinutes, formatNet, parseISODate, toISODate } from '../lib/format'
import { Badge, Button, Card, cx, EmptyState, ErrorBanner, Loading, PageHeader, ProgressBar, StatCard } from '../components/ui'
import { MinutesBarChart, SubjectCompareChart } from '../components/charts'
import { SubjectDot } from '../components/StatusBadges'

type Kind = 'weekly' | 'monthly'

const monthKey = (d: Date) => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}`

export default function ReportsPage() {
  const [kind, setKind] = useState<Kind>('weekly')
  const [anchor, setAnchor] = useState(() => new Date())
  const param = kind === 'weekly' ? toISODate(anchor) : monthKey(anchor)
  const report = useAsync(() => kind === 'weekly' ? api.weeklyReport(param) : api.monthlyReport(param), [kind, param])
  const r = report.data

  const shift = (dir: -1 | 1) => setAnchor(kind === 'weekly' ? addDays(anchor, 7 * dir) : new Date(anchor.getFullYear(), anchor.getMonth() + dir, 1))
  const isCurrent = kind === 'weekly' ? r?.inProgress : monthKey(anchor) === monthKey(new Date())

  return (
    <>
      <PageHeader title="Raporlar" subtitle="Kayıtlarından otomatik hesaplanır; geçmiş bir kaydı düzeltirsen rapor da güncellenir."
        actions={<>
          <div className="inline-flex rounded-lg border border-slate-200 bg-white p-0.5 dark:border-slate-700 dark:bg-slate-900" role="tablist">
            {(['weekly', 'monthly'] as Kind[]).map((k) => (
              <button key={k} role="tab" aria-selected={kind === k} onClick={() => { setKind(k); setAnchor(new Date()) }}
                className={cx('rounded-md px-3 py-1.5 text-sm font-medium', kind === k ? 'bg-blue-600 text-white' : 'text-slate-600 hover:bg-slate-100 dark:text-slate-300 dark:hover:bg-slate-800')}>
                {k === 'weekly' ? 'Haftalık' : 'Aylık'}
              </button>
            ))}
          </div>
          <Button variant="secondary" onClick={() => shift(-1)} aria-label="Önceki dönem"><ChevronLeft size={16} /></Button>
          <Button variant="secondary" onClick={() => setAnchor(new Date())} disabled={isCurrent}>Bu {kind === 'weekly' ? 'hafta' : 'ay'}</Button>
          <Button variant="secondary" onClick={() => shift(1)} disabled={isCurrent} aria-label="Sonraki dönem"><ChevronRight size={16} /></Button>
          <Button variant="secondary" onClick={() => window.print()} className="no-print"><Printer size={15} /> Yazdır</Button>
        </>} />
      <ErrorBanner message={report.error} />
      {report.loading && !r ? <Loading /> : r && <ReportView r={r} />}
    </>
  )
}

function Delta({ now, before, unit = 'min' }: { now: number; before: number; unit?: 'min' | 'pct' }) {
  const d = now - before
  if (d === 0) return <span className="text-slate-500">değişim yok</span>
  const up = d > 0
  const text = unit === 'min' ? formatMinutes(Math.abs(d)) : `${Math.abs(d)} puan`
  return (
    <span className={cx('inline-flex items-center gap-0.5 font-medium', up ? 'text-emerald-700 dark:text-emerald-400' : 'text-red-600')}>
      {up ? <ArrowUpRight size={13} /> : <ArrowDownRight size={13} />}{up ? '+' : '−'}{text}
    </span>
  )
}

function ReportView({ r }: { r: PeriodReport }) {
  const prevLabel = r.kind === 'WEEKLY' ? 'geçen haftaya göre' : 'geçen aya göre'
  // Grafikteki referans çizgisi: haftalıkta günlük ortalama hedef, aylıkta haftalık hedef.
  const days = daysBetween(r.from, r.toInclusive)
  const referenceGoal = r.kind === 'WEEKLY' ? Math.round(r.goalMinutes / 7) : Math.round((r.goalMinutes * 7) / days)
  const hasSubjects = r.subjects.some((s) => s.minutes > 0 || s.previousMinutes > 0)

  return (
    <div className="flex flex-col gap-4">
      <div className="flex flex-wrap items-center gap-2">
        <h2 className="text-lg font-semibold">{r.title}</h2>
        {r.inProgress && <Badge tone="blue">Devam ediyor</Badge>}
        <span className="text-sm text-slate-500">{formatDate(r.from, { day: 'numeric', month: 'long' })} – {formatDate(r.toInclusive, { day: 'numeric', month: 'long', year: 'numeric' })}</span>
      </div>

      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-4">
        <StatCard label="Çalışma süresi" value={<>{formatMinutes(r.actualMinutes)}<span className="text-sm font-normal text-slate-500"> / {formatMinutes(r.goalMinutes)}</span></>}
          hint={<span>Hedefe ulaşma %{r.goalPercent} · <Delta now={r.actualMinutes} before={r.previousMinutes} /> {prevLabel}</span>}>
          <div className="mt-3"><ProgressBar value={r.goalPercent} tone={r.goalPercent >= 100 ? 'green' : 'blue'} /></div>
        </StatCard>
        <StatCard label="Plan uyumu" value={r.tasksPlanned ? `${r.tasksDone} / ${r.tasksPlanned}` : '—'}
          hint={r.tasksPlanned ? `${r.tasksSkipped} atlandı · planlanan ${formatMinutes(r.plannedMinutes)}` : 'Bu dönem için plan yok'}>
          {r.tasksPlanned > 0 && <div className="mt-3"><ProgressBar value={(r.tasksDone / r.tasksPlanned) * 100} tone="green" /></div>}
        </StatCard>
        <StatCard label="Soru çözümü" value={r.questionsSolved ? `${r.questionsSolved} soru` : '—'}
          hint={r.accuracyPercent != null
            ? <span>Doğru oranı %{r.accuracyPercent}{r.previousAccuracyPercent != null && <> · <Delta now={r.accuracyPercent} before={r.previousAccuracyPercent} unit="pct" /></>}</span>
            : 'Doğru oranı için yeterli veri yok'} />
        <StatCard label="Konular ve tekrar" value={`${r.completedTopics.length} konu`}
          hint={`tamamlandı · ${r.reviewsDone} tekrar yapıldı`} />
      </div>

      <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
        <Card title={r.kind === 'WEEKLY' ? 'Günlere göre' : 'Haftalara göre'}>
          <MinutesBarChart
            goal={referenceGoal}
            goalLabel={r.kind === 'WEEKLY' ? 'Günlük ort. hedef' : 'Haftalık hedef'}
            data={r.breakdown.map((b) => ({ label: b.label, tooltip: r.kind === 'WEEKLY' ? formatDate(b.start, { weekday: 'long', day: 'numeric', month: 'long' }) : `${formatDate(b.start, { day: 'numeric', month: 'long' })} haftası (ayın içindeki günler)`, minutes: b.minutes }))} />
        </Card>
        <Card title="Derslere göre süre">
          {!hasSubjects ? <EmptyState title="Bu iki dönemde çalışma kaydı yok" /> : (
            <SubjectCompareChart format={formatMinutes} lastLabel="Bu dönem" previousLabel="Önceki dönem"
              yTick={(v) => `${(v / 60).toLocaleString('tr-TR', { maximumFractionDigits: 1 })} sa`}
              data={r.subjects.map((s) => ({ subject: s.subjectName, last: s.minutes, previous: s.previousMinutes }))} />
          )}
        </Card>
      </div>

      <div className="grid grid-cols-1 gap-4 lg:grid-cols-3">
        <Card title={<span className="inline-flex items-center gap-1.5 text-emerald-700 dark:text-emerald-400"><TrendingUp size={15} /> Gelişen alanlar</span>}>
          {r.improving.length === 0 ? <p className="text-sm text-slate-500">Yeterli veriyle tespit edilen gelişme yok.</p>
            : <ul className="flex flex-col gap-1.5 text-sm">{r.improving.map((i) => <li key={i.text}>{i.text}</li>)}</ul>}
        </Card>
        <Card title={<span className="inline-flex items-center gap-1.5 text-red-600"><TrendingDown size={15} /> Gerileme görülen alanlar</span>}>
          {r.declining.length === 0 ? <p className="text-sm text-slate-500">Yeterli veriyle tespit edilen gerileme yok.</p>
            : <ul className="flex flex-col gap-1.5 text-sm">{r.declining.map((i) => <li key={i.text}>{i.text}</li>)}</ul>}
        </Card>
        <Card title={<span className="inline-flex items-center gap-1.5"><Lightbulb size={15} /> {r.inProgress ? 'Bu dönem için öneriler' : 'Gelecek dönem için öneriler'}</span>}>
          {r.suggestions.length === 0 ? <p className="text-sm text-slate-500">Şu an öne çıkan bir öneri yok.</p>
            : <ul className="flex list-disc flex-col gap-1.5 pl-4 text-sm">{r.suggestions.map((s) => <li key={s}>{s}</li>)}</ul>}
        </Card>
      </div>

      <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
        <Card title="Tamamlanan konular">
          {r.completedTopics.length === 0 ? <p className="text-sm text-slate-500">Bu dönemde tamamlanan konu yok.</p> : (
            <ul className="divide-y divide-slate-100 text-sm dark:divide-slate-800">
              {r.completedTopics.map((t) => (
                <li key={t.id} className="flex justify-between py-2"><span><b className="font-medium">{t.name}</b> <span className="text-slate-500">· {t.subjectName}</span></span><span className="text-xs text-slate-500">{formatDate(t.completedOn)}</span></li>
              ))}
            </ul>
          )}
        </Card>
        <Card title="Denemeler">
          {r.exams.length === 0 ? <p className="text-sm text-slate-500">Bu dönemde deneme yok.</p> : (
            <ul className="divide-y divide-slate-100 text-sm dark:divide-slate-800">
              {r.exams.map((e) => (
                <li key={e.id} className="flex items-center justify-between py-2">
                  <span><b className="font-medium">{e.name}</b> <span className="text-slate-500">· {formatDate(e.date)}</span></span>
                  <span className="tabular-nums"><b>{formatNet(e.totalNet)}</b> net {e.changeFromPrevious != null && (
                    <span className={e.changeFromPrevious >= 0 ? 'text-emerald-700 dark:text-emerald-400' : 'text-red-600'}>({e.changeFromPrevious >= 0 ? '+' : ''}{formatNet(e.changeFromPrevious)})</span>)}</span>
                </li>
              ))}
            </ul>
          )}
        </Card>
      </div>

      {hasSubjects && (
        <Card title="Ders detayları">
          <div className="-mx-5 overflow-x-auto">
            <table className="w-full min-w-[560px] text-sm">
              <thead className="text-left text-xs text-slate-500"><tr className="border-b border-slate-100 dark:border-slate-800">
                <th className="px-5 py-2 font-medium">Ders</th><th className="px-2 py-2 text-right font-medium">Süre</th><th className="px-2 py-2 text-right font-medium">Önceki dönem</th>
                <th className="px-2 py-2 text-right font-medium">D / Y</th><th className="px-5 py-2 text-right font-medium">Doğru oranı</th></tr></thead>
              <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
                {r.subjects.map((s) => {
                  const n = s.correct + s.wrong
                  return (
                    <tr key={s.subjectId ?? 'none'}>
                      <td className="px-5 py-2"><span className="flex items-center gap-2"><SubjectDot color={s.subjectColor} />{s.subjectName}</span></td>
                      <td className="px-2 py-2 text-right tabular-nums">{formatMinutes(s.minutes)}</td>
                      <td className="px-2 py-2 text-right tabular-nums text-slate-500">{formatMinutes(s.previousMinutes)}</td>
                      <td className="px-2 py-2 text-right tabular-nums">{n ? `${s.correct} / ${s.wrong}` : '—'}</td>
                      <td className="px-5 py-2 text-right tabular-nums">{n >= 20 ? `%${Math.round(s.correct * 100 / n)}` : n ? <span className="text-xs text-slate-500">yetersiz veri</span> : '—'}</td>
                    </tr>
                  )
                })}
              </tbody>
            </table>
          </div>
        </Card>
      )}

      {r.dataNotes.length > 0 && (
        <div className="flex flex-col gap-1 rounded-lg bg-slate-100 px-3 py-2 text-xs text-slate-600 dark:bg-slate-800/60 dark:text-slate-300">
          {r.dataNotes.map((n) => <span key={n} className="flex gap-1.5"><Info size={13} className="mt-0.5 shrink-0" />{n}</span>)}
        </div>
      )}
    </div>
  )
}

/** İki ISO tarih arasındaki gün sayısı (iki uç dahil). */
function daysBetween(a: string, b: string) {
  return Math.round((parseISODate(b).getTime() - parseISODate(a).getTime()) / 86400000) + 1
}
