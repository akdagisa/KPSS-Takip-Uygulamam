import { useState } from 'react'
import { api } from '../api/client'
import type { Topic } from '../api/types'
import { formatDate } from '../lib/format'

const OPTIONS = [
  { quality: 2, label: 'Zor', title: 'Zorlandım: döngü başa döner, yarın tekrar', cls: 'hover:bg-red-50 hover:text-red-700 dark:hover:bg-red-950' },
  { quality: 3, label: 'Orta', title: 'Orta: sonraki aralık yarıya iner', cls: 'hover:bg-amber-50 hover:text-amber-800 dark:hover:bg-amber-950' },
  { quality: 5, label: 'Kolay', title: 'Kolay: sonraki aşamaya geçer', cls: 'hover:bg-emerald-50 hover:text-emerald-700 dark:hover:bg-emerald-950' },
]

/** "Tekrar ettim" + değerlendirme. Sonraki tekrar tarihini backend'deki ReviewSchedule belirler. */
export function ReviewButtons({ topicId, onReviewed }: { topicId: number; onReviewed?: (t: Topic) => void }) {
  const [busy, setBusy] = useState(false)
  const [done, setDone] = useState<string | null>(null)
  const [error, setError] = useState<string | null>(null)

  async function review(q: number) {
    setBusy(true)
    try {
      const t = await api.reviewTopic(topicId, q)
      setDone(t.nextReviewOn ? `Sonraki tekrar: ${formatDate(t.nextReviewOn, { day: 'numeric', month: 'long' })}` : 'Kaydedildi')
      setError(null)
      onReviewed?.(t)
    } catch (e) {
      setError((e as Error).message)
    } finally {
      setBusy(false)
    }
  }

  if (done) return <span className="text-xs font-medium text-emerald-700 dark:text-emerald-400">✓ {done}</span>
  return (
    <div className="flex flex-col items-end gap-1">
      <div className="inline-flex overflow-hidden rounded-md border border-slate-200 text-xs dark:border-slate-700" role="group" aria-label="Tekrarı değerlendir">
        {OPTIONS.map((o) => (
          <button key={o.quality} disabled={busy} title={o.title} onClick={() => review(o.quality)}
            className={`px-2 py-1 font-medium text-slate-600 transition dark:text-slate-300 [&:not(:first-child)]:border-l [&:not(:first-child)]:border-slate-200 dark:[&:not(:first-child)]:border-slate-700 ${o.cls}`}>
            {o.label}
          </button>
        ))}
      </div>
      {error && <span className="text-xs text-red-600">{error}</span>}
    </div>
  )
}
