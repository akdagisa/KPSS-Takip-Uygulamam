import { useMemo, useState } from 'react'
import { CalendarPlus, Check, Info, Lightbulb } from 'lucide-react'
import { api } from '../api/client'
import type { Topic, WeakTopicRecommendation } from '../api/types'
import { useAsync } from '../lib/hooks'
import { addDays, formatDate, parseISODate, toISODate } from '../lib/format'
import { Badge, Button, Card, EmptyState, ErrorBanner, Loading, PageHeader } from '../components/ui'
import { SubjectDot, TopicStatusBadge } from '../components/StatusBadges'
import { ReviewButtons } from '../components/ReviewButtons'

const STAGE_LABEL = ['İlk tekrar', '1 hafta', '1 ay', '3 ay']

export default function AnalysisPage() {
  const report = useAsync(api.weakTopics)
  const topics = useAsync(() => api.topics())
  const r = report.data
  const max = Math.max(1, ...(r?.recommendations.map((x) => x.score) ?? [1]))

  return (
    <>
      <PageHeader title="Analiz" subtitle="Eksik konular ve tekrar takvimi. Her öneri hangi veriye dayandığını gösterir." />
      <ErrorBanner message={report.error ?? topics.error} />

      <div className="grid grid-cols-1 gap-4 xl:grid-cols-[1fr_380px]">
        <Card title={<span className="inline-flex items-center gap-1.5"><Lightbulb size={15} /> Öncelikli konular</span>}
          action={r && <span className="text-xs text-slate-500">{r.topicsAnalyzed} konu · son {r.examsConsidered} deneme incelendi</span>}>
          {report.loading && !r ? <Loading /> : r && (
            <>
              {r.limitations.length > 0 && (
                <div className="mb-4 flex flex-col gap-1 rounded-lg bg-slate-100 px-3 py-2 text-xs text-slate-600 dark:bg-slate-800/60 dark:text-slate-300">
                  {r.limitations.map((l) => <span key={l} className="flex gap-1.5"><Info size={13} className="mt-0.5 shrink-0" />{l}</span>)}
                </div>
              )}
              {r.recommendations.length === 0 ? (
                <EmptyState title="Şu an öne çıkan eksik konu yok">
                  Bu "her şey yolunda" demek değil; yeterli veri birikmemiş olabilir. Deneme ve soru çözümü kayıtları arttıkça öneriler netleşir.
                </EmptyState>
              ) : (
                <ul className="flex flex-col gap-3">
                  {r.recommendations.map((rec) => <RecommendationItem key={rec.topicId} rec={rec} max={max} onChanged={() => { report.reload(); topics.reload() }} />)}
                </ul>
              )}
            </>
          )}
        </Card>

        <ReviewCalendar topics={topics.data ?? []} loading={topics.loading && !topics.data} onChanged={() => { topics.reload(); report.reload() }} />
      </div>

      <Card className="mt-4" title="Puan nasıl hesaplanıyor?">
        <ul className="grid gap-x-6 gap-y-1.5 text-sm text-slate-600 sm:grid-cols-2 dark:text-slate-300">
          <li>• Son 3 denemede eksik işaretlenmesi: her biri <b>+30</b></li>
          <li>• Son 30 gün doğru oranı %60 altı: <b>+10…+70</b> (en az 20 soru gerekir)</li>
          <li>• Geciken tekrar: <b>+5…+30</b></li>
          <li>• 21+ gün çalışılmaması: <b>en fazla +20</b></li>
          <li>• Öğrenme seviyesi 1–2: <b>+20 / +10</b></li>
          <li>• "Tekrar gerekli" durumu: <b>+15</b></li>
        </ul>
        <p className="mt-3 text-xs text-slate-500">Puan bir sıralama aracıdır, başarı tahmini değildir. Hiç çalışılmamış ya da verisi olmayan konular hakkında kesin çıkarım yapılmaz.</p>
      </Card>
    </>
  )
}

function RecommendationItem({ rec, max, onChanged }: { rec: WeakTopicRecommendation; max: number; onChanged: () => void }) {
  const [planned, setPlanned] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const tomorrow = toISODate(addDays(new Date(), 1))

  async function plan() {
    try {
      await api.createTask({ subjectId: rec.subjectId, topicId: rec.topicId, taskDate: tomorrow, startTime: null, endTime: null, plannedMinutes: 30, studyType: 'REVIEW', notes: 'Analiz önerisi' })
      setPlanned(true)
    } catch (e) {
      setError((e as Error).message)
    }
  }

  return (
    <li className="rounded-lg border border-slate-200 p-4 dark:border-slate-700">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div className="min-w-0">
          <div className="flex items-center gap-2 font-medium">
            <SubjectDot color={rec.subjectColor} />
            <span>{rec.subjectName} · {rec.topicName}</span>
            <TopicStatusBadge s={rec.status} />
          </div>
          <div className="mt-2 flex items-center gap-2">
            <div className="h-1.5 w-32 overflow-hidden rounded-full bg-slate-100 dark:bg-slate-800">
              <div className="h-full rounded-full bg-amber-500" style={{ width: `${(rec.score / max) * 100}%` }} />
            </div>
            <span className="text-xs tabular-nums text-slate-500">öncelik puanı {rec.score}</span>
          </div>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          {planned ? <span className="inline-flex items-center gap-1 text-xs font-medium text-emerald-700 dark:text-emerald-400"><Check size={14} /> Yarına eklendi</span>
            : <Button size="sm" variant="secondary" onClick={plan}><CalendarPlus size={14} /> Yarına tekrar planla</Button>}
          <ReviewButtons topicId={rec.topicId} onReviewed={onChanged} />
        </div>
      </div>
      <ul className="mt-3 flex flex-col gap-1 text-sm">
        {rec.reasons.map((x) => (
          <li key={x.code} className="flex items-start gap-2">
            <Badge tone="amber">+{x.weight}</Badge><span className="text-slate-700 dark:text-slate-200">{x.text}</span>
          </li>
        ))}
        {rec.dataNotes.map((n) => <li key={n} className="text-xs italic text-slate-500">{n}</li>)}
      </ul>
      {error && <div className="mt-2"><ErrorBanner message={error} /></div>}
    </li>
  )
}

function ReviewCalendar({ topics, loading, onChanged }: { topics: Topic[]; loading: boolean; onChanged: () => void }) {
  const today = toISODate(new Date())
  const horizon = toISODate(addDays(new Date(), 14))
  const groups = useMemo(() => {
    const due = topics.filter((t) => t.nextReviewOn && t.nextReviewOn <= horizon)
      .sort((a, b) => a.nextReviewOn!.localeCompare(b.nextReviewOn!))
    const m = new Map<string, Topic[]>()
    for (const t of due) {
      const key = t.nextReviewOn! < today ? 'overdue' : t.nextReviewOn!
      m.set(key, [...(m.get(key) ?? []), t])
    }
    return [...m.entries()]
  }, [topics, today, horizon])

  const label = (k: string) => k === 'overdue' ? 'Gecikmiş' : k === today ? 'Bugün'
    : k === toISODate(addDays(new Date(), 1)) ? 'Yarın' : parseISODate(k).toLocaleDateString('tr-TR', { weekday: 'long', day: 'numeric', month: 'short' })

  return (
    <Card title="Tekrar takvimi (14 gün)" className="h-fit">
      {loading ? <Loading /> : groups.length === 0 ? (
        <EmptyState title="Planlanmış tekrar yok">Bir konuyu "Tamamlandı" yaptığında ilk tekrarı otomatik olarak ertesi güne planlanır.</EmptyState>
      ) : (
        <div className="flex flex-col gap-4">
          {groups.map(([k, list]) => (
            <div key={k}>
              <div className={`mb-1.5 text-xs font-semibold uppercase tracking-wide ${k === 'overdue' ? 'text-red-600' : 'text-slate-500'}`}>{label(k)}</div>
              <ul className="flex flex-col gap-2">
                {list.map((t) => (
                  <li key={t.id} className="flex items-center justify-between gap-2 text-sm">
                    <div className="min-w-0">
                      <div className="truncate font-medium">{t.name}</div>
                      <div className="text-xs text-slate-500">
                        {t.subjectName} · {STAGE_LABEL[Math.min(t.reviewStage, 3)]}{k === 'overdue' ? ` · ${formatDate(t.nextReviewOn!)}` : ''}
                      </div>
                    </div>
                    {(k === 'overdue' || k === today) && <ReviewButtons topicId={t.id} onReviewed={onChanged} />}
                  </li>
                ))}
              </ul>
            </div>
          ))}
        </div>
      )}
    </Card>
  )
}
