/**
 * DEMO MODU (yalnızca `npm run build:demo`): backend olmadan, kayıtlı gerçek API yanıtlarıyla çalışır.
 *  - window.fetch yakalanır; /api istekleri demoData.json'dan yanıtlanır.
 *  - Saat, verinin kaydedildiği güne sabitlenir (ileri tarihte açılsa da "bu hafta" aynı görünsün).
 *  - Değişiklikler kaydedilmez (salt okunur).
 * Normal derlemede bu dosya hiç yüklenmez.
 */
import data from './demoData.json'

type Json = unknown

// ---- saati kaydedilen güne sabitle (zaman yine akar, sadece başlangıç kayar)
const shift = new Date(data.capturedAt).getTime() - Date.now()
const RealDate = Date
class DemoDate extends RealDate {
  constructor(...args: ConstructorParameters<DateConstructor> | []) {
    if (args.length === 0) super(RealDate.now() + shift)
    else super(...(args as ConstructorParameters<DateConstructor>))
  }
  static now() {
    return RealDate.now() + shift
  }
}
globalThis.Date = DemoDate as unknown as DateConstructor

const json = (body: Json, status = 200) =>
  new Response(body === undefined ? null : JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } })

const readOnly = () => json({ status: 400, title: 'Demo', detail: 'Bu bir demo: değişiklikler kaydedilmez. Uygulamayı kendi bilgisayarında çalıştırınca tüm özellikler aktif olur.' }, 400)

const mondayOf = (iso: string) => {
  const d = new RealDate(iso + 'T12:00:00')
  d.setDate(d.getDate() - ((d.getDay() + 6) % 7))
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}

function handle(method: string, url: URL, body: string | null): Response {
  const p = url.pathname.replace(/^\/api/, '')
  const q = url.searchParams
  if (method !== 'GET') {
    if (p === '/ai/quick-log') return json(data.quickLog)
    if (p === '/ai/coach') {
      const msgs = JSON.parse(body ?? '{}').messages ?? []
      const last: string = msgs[msgs.length - 1]?.content ?? ''
      const canned = (data.coach as Record<string, Json>)[last]
      return json(canned ?? { reply: '[Demo yanıtı] Demoda yalnızca hazır soru önerileri yanıtlanır. Gerçek uygulamada koç bu soruyu verilerine bakarak yerel modelle cevaplar.', usedTools: [] })
    }
    return readOnly()
  }
  switch (p) {
    case '/dashboard': return json(data.dashboard)
    case '/settings': return json(data.settings)
    case '/subjects': return json(data.subjects)
    case '/topics': {
      const s = q.get('subjectId')
      return json(s ? data.topics.filter((t) => String(t.subjectId) === s) : data.topics)
    }
    case '/tasks': return json(data.tasks.filter((t) => t.taskDate >= (q.get('from') ?? '') && t.taskDate <= (q.get('to') ?? '9999')))
    case '/sessions': return json(data.sessions.filter((s) => s.startedAt >= (q.get('from') ?? '') && s.startedAt < (q.get('to') ?? '9999')))
    case '/sessions/timer/active': return json(undefined, 204)
    case '/mock-exams': return json(data.mockExams)
    case '/exam-types': return json(data.examTypes)
    case '/analysis/weak-topics': return json(data.weakTopics)
    case '/milestones': return json(data.milestones)
    case '/calendar/upcoming': return json(data.upcoming)
    case '/calendar/events': {
      const from = q.get('from') ?? '', to = q.get('to') ?? '9999'
      return json(data.events.filter((e) => e.startDate <= to && (e.endDate ?? e.startDate) >= from))
    }
    case '/reports/weekly': {
      const r = (data.weeklyReports as Record<string, Json>)[mondayOf(q.get('date') ?? data.today)]
      return r ? json(r) : json({ status: 404, detail: 'Demoda bu hafta için kayıtlı rapor yok.' }, 404)
    }
    case '/reports/monthly': {
      const r = (data.monthlyReports as Record<string, Json>)[q.get('month') ?? data.today.slice(0, 7)]
      return r ? json(r) : json({ status: 404, detail: 'Demoda bu ay için kayıtlı rapor yok.' }, 404)
    }
    case '/ai/status': return json(data.aiStatus)
    case '/quotes': return json(data.quotes)
    case '/quotes/categories': return json({ categories: ['AYET', 'SOZ', 'ATASOZU'] })
    case '/quotes/today': {
      // Backend'deki DailyQuotePicker ile aynı kural: gün numarası mod söz sayısı.
      const day = Math.floor(RealDate.UTC(+data.today.slice(0, 4), +data.today.slice(5, 7) - 1, +data.today.slice(8, 10)) / 86_400_000)
      return json({ date: data.today, quote: data.quotes[day % data.quotes.length] })
    }
    default: return json({ status: 404, detail: 'Demoda bulunmayan istek: ' + p }, 404)
  }
}

const realFetch = window.fetch.bind(window)
window.fetch = async (input: RequestInfo | URL, init?: RequestInit) => {
  const url = new URL(typeof input === 'string' ? input : input instanceof URL ? input.href : input.url, window.location.href)
  if (!url.pathname.startsWith('/api')) return realFetch(input, init)
  await new Promise((r) => setTimeout(r, url.pathname.includes('/ai/') ? 700 : 60)) // gerçekçi küçük gecikme
  return handle((init?.method ?? 'GET').toUpperCase(), url, (init?.body as string) ?? null)
}

export const DEMO_CAPTURED_ON = data.today
