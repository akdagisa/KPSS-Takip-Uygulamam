import { Link } from 'react-router-dom'
import { Quote as QuoteIcon, Settings2 } from 'lucide-react'
import { api } from '../api/client'
import type { QuoteCategory } from '../api/types'
import { useAsync } from '../lib/hooks'

export const QUOTE_CATEGORY_LABEL: Record<QuoteCategory, string> = {
  AYET: 'Ayet',
  SOZ: 'Söz',
  ATASOZU: 'Atasözü',
}

/**
 * Dashboard'un üstündeki "günün sözü" kartı. Söz backend'de tarihe göre seçilir:
 * gün boyu aynı kalır, gece yarısı değişir.
 *
 * Kendi isteğini kendisi yapar ve hata durumunda HİÇBİR ŞEY göstermez: motivasyon kartı
 * çalışmasa bile Dashboard'un geri kalanı etkilenmemeli (bağımsız, "kırılmaz" bileşen).
 */
export function DailyQuoteCard() {
  const { data } = useAsync(api.quoteToday)
  const q = data?.quote
  if (!q) return null

  return (
    <figure className="quote-card relative mb-4 overflow-hidden rounded-xl border border-amber-300/70 bg-gradient-to-br from-amber-50 via-white to-amber-50/60 px-5 py-4 shadow-sm dark:border-amber-500/30 dark:from-amber-400/10 dark:via-slate-900 dark:to-amber-400/5">
      {/* üstte ince altın şerit */}
      <div aria-hidden className="absolute inset-x-0 top-0 h-0.5 bg-gradient-to-r from-amber-300 via-amber-500 to-amber-300" />
      <div className="flex items-start gap-3">
        <QuoteIcon aria-hidden size={22} className="mt-0.5 shrink-0 text-amber-500" />
        <div className="min-w-0 flex-1">
          <blockquote className="font-serif text-[17px] leading-relaxed text-slate-800 dark:text-amber-50/90">
            {q.text}
          </blockquote>
          <figcaption className="mt-2 flex flex-wrap items-center gap-2 text-sm text-amber-800 dark:text-amber-300/90">
            {q.source !== QUOTE_CATEGORY_LABEL[q.category] && <span>{q.source}</span>}
            <span className="rounded-full border border-amber-300/80 px-2 py-0.5 text-[11px] font-medium uppercase tracking-wide text-amber-700 dark:border-amber-500/40 dark:text-amber-300">
              {QUOTE_CATEGORY_LABEL[q.category]}
            </span>
          </figcaption>
        </div>
        <Link to="/settings#gunun-sozu" title="Sözleri yönet" aria-label="Sözleri yönet"
          className="rounded-md p-1 text-amber-600/70 transition hover:bg-amber-100 hover:text-amber-700 dark:hover:bg-amber-400/10">
          <Settings2 size={16} />
        </Link>
      </div>
    </figure>
  )
}
