import { useState } from 'react'
import { Sparkles } from 'lucide-react'
import { api } from '../api/client'
import type { AiStatus, SessionDraft } from '../api/types'
import { Button, Card, ErrorBanner } from './ui'
import { AiSetupNotice } from './AiSetupNotice'

const EXAMPLE = 'Bugün 45 dk paragraf soru çözdüm, 30 sorunun 24ü doğru'

/** Doğal dille kayıt: model sadece bir TASLAK üretir; kayıt formu açılır, kullanıcı kontrol edip kaydeder. */
export function QuickLog({ status, onDraft }: { status: AiStatus | undefined; onDraft: (d: SessionDraft) => void }) {
  const [text, setText] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const ready = status?.reachable && status?.modelAvailable

  async function submit(e: React.FormEvent) {
    e.preventDefault()
    if (!text.trim()) return
    setBusy(true)
    setError(null)
    try {
      onDraft(await api.quickLog(text))
      setText('')
    } catch (err) {
      setError((err as Error).message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <Card title={<span className="inline-flex items-center gap-1.5"><Sparkles size={15} /> Hızlı kayıt (yapay zekâ)</span>}>
      {!ready ? <AiSetupNotice status={status} compact /> : (
        <form onSubmit={submit} className="flex flex-col gap-2 sm:flex-row">
          <input value={text} onChange={(e) => setText(e.target.value)} maxLength={500} placeholder={`ör. "${EXAMPLE}"`}
            className="flex-1" aria-label="Çalışmanı bir cümleyle anlat" />
          <Button type="submit" disabled={busy || !text.trim()}>{busy ? 'Anlaşılıyor…' : 'Taslak oluştur'}</Button>
        </form>
      )}
      <ErrorBanner message={error} />
      {ready && <p className="mt-2 text-xs text-slate-500">Cümlen yerel modelde işlenir ve bilgisayarından çıkmaz. Kayıt formu dolu açılır; kontrol edip sen kaydedersin.</p>}
    </Card>
  )
}
