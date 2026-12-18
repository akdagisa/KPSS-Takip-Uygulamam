import { useEffect, useRef, useState } from 'react'
import { useLocation } from 'react-router-dom'
import { Plus, Trash2 } from 'lucide-react'
import { api } from '../api/client'
import type { Quote, QuoteCategory } from '../api/types'
import { useAsync } from '../lib/hooks'
import { Button, Card, cx, ErrorBanner, Field, Loading } from './ui'
import { QUOTE_CATEGORY_LABEL } from './DailyQuoteCard'

const CATEGORIES: QuoteCategory[] = ['AYET', 'SOZ', 'ATASOZU']
type Filter = 'ALL' | 'MINE' | QuoteCategory

const SOURCE_HINT: Record<QuoteCategory, string> = {
  AYET: 'Örn. Necm, 53:39',
  SOZ: 'Söyleyen kişi ve mümkünse yeri/yılı',
  ATASOZU: 'Atasözü',
}

/** Ayarlar → Günün sözü: türleri aç/kapat, kendi sözünü ekle, sözleri tek tek kapat. */
export function QuotesCard() {
  const quotes = useAsync(api.quotes)
  const cats = useAsync(api.quoteCategories)
  const [filter, setFilter] = useState<Filter>('ALL')
  const [form, setForm] = useState<{ category: QuoteCategory; text: string; source: string }>({ category: 'SOZ', text: '', source: '' })
  const [error, setError] = useState<string | null>(null)
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({})
  const ref = useRef<HTMLDivElement>(null)
  const location = useLocation()

  // Dashboard'daki karttan "#gunun-sozu" ile gelindiyse bu bölüme kaydır.
  useEffect(() => {
    if (location.hash === '#gunun-sozu' && quotes.data) ref.current?.scrollIntoView({ behavior: 'smooth', block: 'start' })
  }, [location.hash, quotes.data])

  const enabled = new Set(cats.data?.categories ?? [])

  async function toggleCategory(c: QuoteCategory) {
    const next = new Set(enabled)
    if (next.has(c)) next.delete(c)
    else next.add(c)
    try {
      cats.setData(await api.updateQuoteCategories([...next]))
      setError(null)
    } catch (err) {
      setError((err as Error).message)
    }
  }

  async function add(e: React.FormEvent) {
    e.preventDefault()
    try {
      await api.createQuote(form)
      setForm({ ...form, text: '', source: form.category === 'ATASOZU' ? 'Atasözü' : '' })
      setError(null)
      setFieldErrors({})
      await quotes.reload()
    } catch (err) {
      setError((err as Error).message)
      setFieldErrors((err as { fieldErrors?: Record<string, string> }).fieldErrors ?? {})
    }
  }

  async function setActive(q: Quote, active: boolean) {
    try {
      const updated = await api.setQuoteActive(q.id, active)
      quotes.setData((quotes.data ?? []).map((x) => (x.id === q.id ? updated : x)))
    } catch (err) {
      setError((err as Error).message)
    }
  }

  async function remove(q: Quote) {
    if (!confirm('Bu söz silinsin mi?')) return
    try {
      await api.deleteQuote(q.id)
      quotes.setData((quotes.data ?? []).filter((x) => x.id !== q.id))
    } catch (err) {
      setError((err as Error).message)
    }
  }

  const all = quotes.data ?? []
  const shown = all.filter((q) => filter === 'ALL' || (filter === 'MINE' ? !q.builtin : q.category === filter))
  const count = (f: Filter) => all.filter((q) => f === 'ALL' || (f === 'MINE' ? !q.builtin : q.category === f)).length

  return (
    <div ref={ref} id="gunun-sozu" className="scroll-mt-4">
      <Card title="Günün sözü">
        <ErrorBanner message={error ?? quotes.error ?? cats.error} />

        <div className="mb-4">
          <div className="mb-2 text-sm font-medium">Hangi türler gösterilsin?</div>
          <div className="flex flex-wrap gap-2">
            {CATEGORIES.map((c) => (
              <label key={c} className={cx('flex cursor-pointer items-center gap-2 rounded-lg border px-3 py-1.5 text-sm transition',
                enabled.has(c) ? 'border-amber-400 bg-amber-50 text-amber-900 dark:bg-amber-400/10 dark:text-amber-200 quote-chip-on'
                  : 'border-slate-200 text-slate-500 dark:border-slate-700')}>
                <input type="checkbox" className="accent-amber-500" checked={enabled.has(c)} onChange={() => toggleCategory(c)} />
                {QUOTE_CATEGORY_LABEL[c]}
              </label>
            ))}
          </div>
          <p className="mt-2 text-xs text-slate-500">Söz her gün sırayla değişir; aynı gün içinde sayfayı yenilesen de aynı kalır.</p>
        </div>

        <form onSubmit={add} className="mb-4 grid grid-cols-1 gap-3 rounded-lg border border-dashed border-slate-200 p-3 dark:border-slate-700 sm:grid-cols-[140px_1fr]">
          <Field label="Tür">
            <select value={form.category} onChange={(e) => {
              const category = e.target.value as QuoteCategory
              setForm({ ...form, category, source: category === 'ATASOZU' && !form.source ? 'Atasözü' : form.source })
            }}>
              {CATEGORIES.map((c) => <option key={c} value={c}>{QUOTE_CATEGORY_LABEL[c]}</option>)}
            </select>
          </Field>
          <Field label="Kaynak" hint={fieldErrors.source ?? SOURCE_HINT[form.category]}>
            <input value={form.source} maxLength={200} onChange={(e) => setForm({ ...form, source: e.target.value })} required />
          </Field>
          <Field label="Söz" className="sm:col-span-2" hint={fieldErrors.text}>
            <textarea rows={2} value={form.text} maxLength={600} onChange={(e) => setForm({ ...form, text: e.target.value })} required />
          </Field>
          <div className="flex items-center justify-between gap-3 sm:col-span-2">
            <p className="text-xs text-slate-500">İnternette dolaşan sözlerin çoğu yanlış kişiye mal edilmiştir; kaynağını bildiğin sözleri ekle.</p>
            <Button type="submit" size="sm"><Plus size={14} /> Ekle</Button>
          </div>
        </form>

        <div className="mb-2 flex flex-wrap gap-1" role="tablist" aria-label="Sözleri süz">
          {(['ALL', 'AYET', 'SOZ', 'ATASOZU', 'MINE'] as Filter[]).map((f) => (
            <button key={f} role="tab" aria-selected={filter === f} onClick={() => setFilter(f)}
              className={cx('rounded-md px-2.5 py-1 text-xs font-medium transition',
                filter === f ? 'bg-blue-600 text-white' : 'text-slate-600 hover:bg-slate-100 dark:text-slate-300 dark:hover:bg-slate-800')}>
              {f === 'ALL' ? 'Tümü' : f === 'MINE' ? 'Eklediklerim' : QUOTE_CATEGORY_LABEL[f]} ({count(f)})
            </button>
          ))}
        </div>

        {quotes.loading && !quotes.data ? <Loading /> : (
          <ul className="max-h-[26rem] divide-y divide-slate-100 overflow-y-auto pr-1 dark:divide-slate-800">
            {shown.map((q) => (
              <li key={q.id} className={cx('flex items-start gap-3 py-2.5 text-sm', !q.active && 'opacity-55')}>
                <div className="min-w-0 flex-1">
                  <div className="font-serif leading-snug">{q.text}</div>
                  <div className="mt-0.5 text-xs text-slate-500">
                    {q.source === QUOTE_CATEGORY_LABEL[q.category] ? q.source : `${q.source} · ${QUOTE_CATEGORY_LABEL[q.category]}`}{!q.builtin && ' · eklediğin'}
                  </div>
                </div>
                <label className="flex shrink-0 cursor-pointer items-center gap-1.5 text-xs text-slate-500" title={q.active ? 'Gösteriliyor' : 'Kapalı'}>
                  <input type="checkbox" className="accent-amber-500" checked={q.active} onChange={(e) => setActive(q, e.target.checked)} />
                  {q.active ? 'Açık' : 'Kapalı'}
                </label>
                {!q.builtin && (
                  <Button variant="ghost" size="sm" onClick={() => remove(q)} aria-label="Sil"><Trash2 size={14} /></Button>
                )}
              </li>
            ))}
            {shown.length === 0 && <li className="py-4 text-center text-sm text-slate-500">Bu grupta söz yok.</li>}
          </ul>
        )}
      </Card>
    </div>
  )
}
