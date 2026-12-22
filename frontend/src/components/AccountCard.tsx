import { useState, type FormEvent } from 'react'
import { KeyRound, LogOut } from 'lucide-react'
import { api, AUTH_EXPIRED_EVENT } from '../api/client'
import type { AuthStatus } from '../api/types'
import { Button, Card, ErrorBanner, Field, Modal } from './ui'

export function AccountCard({ status }: { status: AuthStatus }) {
  const [error, setError] = useState<string | null>(null)
  const [changing, setChanging] = useState(false)
  const [changed, setChanged] = useState(false)

  async function leave(action: () => Promise<void>) {
    try {
      await action()
      window.dispatchEvent(new Event(AUTH_EXPIRED_EVENT)) // AuthGate giriş ekranına döner
    } catch (e) {
      setError((e as Error).message)
    }
  }

  return (
    <Card title="Hesap ve güvenlik">
      <ErrorBanner message={error} />
      <p className="text-sm">Giriş yapan: <b>{status.username}</b></p>
      <div className="mt-3 flex flex-wrap gap-2">
        <Button variant="secondary" onClick={() => { setChanged(false); setChanging(true) }}><KeyRound size={16} /> Şifre değiştir</Button>
        <Button variant="secondary" onClick={() => leave(api.logout)}><LogOut size={16} /> Çıkış yap</Button>
        <Button variant="secondary" onClick={() => { if (confirm('Bu cihaz dahil tüm cihazlardan çıkılsın mı?')) void leave(api.logoutAll) }}>Tüm cihazlardan çık</Button>
      </div>
      {changed && <p className="mt-3 text-sm text-emerald-700 dark:text-emerald-400">Şifren değişti. Diğer cihazlardaki oturumların kapandı.</p>}
      <p className="mt-3 text-xs text-slate-500">Telefonunu kaybedersen "Tüm cihazlardan çık" oradaki oturumu da kapatır.</p>
      {changing && <ChangePasswordModal onClose={() => setChanging(false)} onDone={() => { setChanging(false); setChanged(true) }} />}
    </Card>
  )
}

function ChangePasswordModal({ onClose, onDone }: { onClose: () => void; onDone: () => void }) {
  const [current, setCurrent] = useState('')
  const [next, setNext] = useState('')
  const [again, setAgain] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)

  async function submit(e: FormEvent) {
    e.preventDefault()
    if (next !== again) { setError('Yeni şifreler aynı değil.'); return }
    setBusy(true)
    try {
      await api.changePassword(current, next)
      onDone()
    } catch (err) {
      setError((err as Error).message)
      setBusy(false)
    }
  }

  return (
    <Modal open title="Şifre değiştir" onClose={onClose}>
      <form onSubmit={submit} className="flex flex-col gap-4">
        <ErrorBanner message={error} />
        <Field label="Şu anki şifre"><input type="password" value={current} onChange={(e) => setCurrent(e.target.value)} autoComplete="current-password" required autoFocus /></Field>
        <Field label="Yeni şifre" hint="En az 12 karakter."><input type="password" value={next} onChange={(e) => setNext(e.target.value)} autoComplete="new-password" minLength={12} required /></Field>
        <Field label="Yeni şifre (tekrar)"><input type="password" value={again} onChange={(e) => setAgain(e.target.value)} autoComplete="new-password" required /></Field>
        <div className="flex justify-end gap-2">
          <Button type="button" variant="secondary" onClick={onClose}>Vazgeç</Button>
          <Button type="submit" disabled={busy}>{busy ? 'Kaydediliyor…' : 'Değiştir'}</Button>
        </div>
      </form>
    </Modal>
  )
}
