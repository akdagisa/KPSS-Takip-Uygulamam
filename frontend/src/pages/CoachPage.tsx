import { useEffect, useRef, useState } from 'react'
import { Bot, Database, Loader2, RotateCcw, Send, User } from 'lucide-react'
import { api } from '../api/client'
import type { ChatTurn, CoachReply } from '../api/types'
import { COACH_STORAGE_KEY } from '../lib/coachStorage'
import { useAsync } from '../lib/hooks'
import { Button, Card, cx, ErrorBanner, PageHeader } from '../components/ui'
import { AiSetupNotice } from '../components/AiSetupNotice'
import { SafeMarkdown } from '../components/SafeMarkdown'

type Turn = ChatTurn & { sources?: CoachReply['usedTools'] }

const SUGGESTIONS = [
  'Bu hafta hedefimin neresindeyim?',
  'Şu an hangi konulara öncelik vermeliyim?',
  'Geçen haftamı değerlendirir misin?',
  'Önümüzdeki günlerde önemli bir tarih var mı?',
]

function loadTurns(): Turn[] {
  try { return JSON.parse(sessionStorage.getItem(COACH_STORAGE_KEY) ?? '[]') } catch { return [] }
}

export default function CoachPage() {
  const status = useAsync(api.aiStatus)
  const [turns, setTurns] = useState<Turn[]>(loadTurns)
  const [input, setInput] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const bottom = useRef<HTMLDivElement>(null)
  const ready = status.data?.reachable && status.data?.modelAvailable

  useEffect(() => {
    try { sessionStorage.setItem(COACH_STORAGE_KEY, JSON.stringify(turns)) } catch { /* yok say */ }
    bottom.current?.scrollIntoView({ behavior: 'smooth', block: 'end' })
  }, [turns, busy])

  async function send(text: string) {
    const content = text.trim()
    if (!content || busy) return
    const next: Turn[] = [...turns, { role: 'user', content }]
    setTurns(next)
    setInput('')
    setBusy(true)
    setError(null)
    try {
      const res = await api.coach(next.map(({ role, content }) => ({ role, content })))
      setTurns([...next, { role: 'assistant', content: res.reply, sources: res.usedTools }])
    } catch (e) {
      setError((e as Error).message)
      setTurns(turns) // başarısız soruyu geri al, kullanıcı tekrar deneyebilsin
      setInput(content)
    } finally {
      setBusy(false)
    }
  }

  return (
    <>
      <PageHeader title="Koçum" subtitle={`Kendi verilerine bakarak cevap veren yerel yapay zekâ koçu${status.data ? ` · model: ${status.data.model}` : ''}`}
        actions={turns.length > 0 && <Button variant="secondary" onClick={() => setTurns([])}><RotateCcw size={15} /> Yeni sohbet</Button>} />
      <div className="mb-4"><AiSetupNotice status={status.data} /></div>

      <Card className="flex min-h-[60vh] flex-col">
        <div className="flex flex-1 flex-col gap-4">
          {turns.length === 0 && (
            <div className="flex flex-1 flex-col items-center justify-center gap-4 py-10 text-center">
              <div className="flex h-12 w-12 items-center justify-center rounded-full bg-blue-100 text-blue-700 dark:bg-blue-950 dark:text-blue-300"><Bot size={24} /></div>
              <div>
                <p className="font-medium">Çalışma verilerin hakkında soru sor.</p>
                <p className="mt-1 max-w-md text-sm text-slate-500">Koç sayıları raporlarından ve analizlerinden alır; verine bakabilir ama hiçbir şeyi değiştiremez. Yerel bir model olduğu için yanılabilir.</p>
              </div>
              <div className="flex max-w-xl flex-wrap justify-center gap-2">
                {SUGGESTIONS.map((s) => (
                  <button key={s} disabled={!ready || busy} onClick={() => send(s)}
                    className="rounded-full border border-slate-300 px-3 py-1.5 text-sm hover:bg-slate-100 disabled:opacity-50 dark:border-slate-700 dark:hover:bg-slate-800">{s}</button>
                ))}
              </div>
            </div>
          )}
          {turns.map((t, i) => (
            <div key={i} className={cx('flex gap-3', t.role === 'user' && 'flex-row-reverse')}>
              <div className={cx('flex h-8 w-8 shrink-0 items-center justify-center rounded-full',
                t.role === 'user' ? 'bg-slate-200 text-slate-700 dark:bg-slate-700 dark:text-slate-200' : 'bg-blue-100 text-blue-700 dark:bg-blue-950 dark:text-blue-300')}>
                {t.role === 'user' ? <User size={16} /> : <Bot size={16} />}
              </div>
              <div className={cx('max-w-[75ch] rounded-xl px-4 py-2.5 text-sm leading-relaxed',
                t.role === 'user' ? 'bg-blue-600 text-white' : 'bg-slate-100 dark:bg-slate-800')}>
                {t.role === 'user' ? <p className="whitespace-pre-wrap">{t.content}</p> : <SafeMarkdown text={t.content} />}
                {t.sources && t.sources.length > 0 && (
                  <div className="mt-2 flex flex-wrap items-center gap-1.5 border-t border-slate-200 pt-2 text-xs text-slate-500 dark:border-slate-700">
                    <Database size={12} /> Kullanılan veriler: {t.sources.map((s) => s.label).join(', ')}
                  </div>
                )}
                {t.role === 'assistant' && t.sources && t.sources.length === 0 && (
                  <div className="mt-2 border-t border-slate-200 pt-2 text-xs text-slate-500 dark:border-slate-700">Bu cevapta verilerine bakılmadı.</div>
                )}
              </div>
            </div>
          ))}
          {busy && (
            <div className="flex items-center gap-2 text-sm text-slate-500">
              <Loader2 size={16} className="animate-spin" /> Koçun verilerine bakıyor… (ilk soruda model belleğe yüklenirken bir dakika sürebilir)
            </div>
          )}
          <div ref={bottom} />
        </div>

        <ErrorBanner message={error} />
        <form className="mt-4 flex items-end gap-2" onSubmit={(e) => { e.preventDefault(); send(input) }}>
          <textarea rows={2} maxLength={2000} value={input} disabled={!ready} placeholder={ready ? 'Sorunu yaz… (Enter gönderir, Shift+Enter yeni satır)' : 'Önce yerel yapay zekâyı hazırla'}
            onChange={(e) => setInput(e.target.value)}
            onKeyDown={(e) => { if (e.key === 'Enter' && !e.shiftKey) { e.preventDefault(); send(input) } }}
            className="flex-1 resize-none" aria-label="Mesaj" />
          <Button type="submit" disabled={!ready || busy || !input.trim()}><Send size={15} /> Gönder</Button>
        </form>
      </Card>
    </>
  )
}
