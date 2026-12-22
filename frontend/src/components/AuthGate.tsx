import { useCallback, useEffect, useState, type FormEvent, type ReactNode } from 'react'
import { LogIn } from 'lucide-react'
import { api, ApiError, AUTH_EXPIRED_EVENT } from '../api/client'
import type { AuthStatus } from '../api/types'
import logoUrl from '../assets/logo.svg'
import { IS_DEMO } from '../lib/demo'
import { Button, ErrorBanner, Field, Loading } from './ui'

/** Giriş yapılmadıysa sayfaların yerine giriş ekranını gösterir. Asıl koruma sunucudadır (SecurityConfig). */
export default function AuthGate({ children }: { children: ReactNode }) {
  const [status, setStatus] = useState<AuthStatus | null>(null)
  const [error, setError] = useState<string | null>(null)

  const check = useCallback(async () => {
    setError(null)
    try {
      setStatus(await api.authStatus())
    } catch (e) {
      setError((e as Error).message)
    }
  }, [])

  useEffect(() => {
    if (IS_DEMO) return
    void check()
    // Oturum süresi dolarsa veya başka cihazdan "tümünden çık" denirse herhangi bir istek 401 alır.
    const expired = () => setStatus({ authenticated: false, configured: true, username: null })
    window.addEventListener(AUTH_EXPIRED_EVENT, expired)
    return () => window.removeEventListener(AUTH_EXPIRED_EVENT, expired)
  }, [check])

  if (IS_DEMO || status?.authenticated) return children
  return (
    <main className="flex min-h-screen items-center justify-center p-4">
      <div className="w-full max-w-sm rounded-xl border border-slate-200 bg-white p-6 shadow-sm dark:border-slate-800 dark:bg-slate-900">
        <div className="mb-6 flex flex-col items-center gap-2 text-center">
          <img src={logoUrl} alt="" width={56} height={56} />
          <h1 className="text-lg font-semibold">KPSS 2028 Hazırlık Merkezi</h1>
        </div>
        {status ? (status.configured ? <LoginForm onLogin={setStatus} /> : <NotConfigured onRetry={check} />)
          : error ? <div className="flex flex-col gap-4"><ErrorBanner message={error} /><Button onClick={check}>Tekrar dene</Button></div>
          : <Loading />}
      </div>
    </main>
  )
}

function LoginForm({ onLogin }: { onLogin: (s: AuthStatus) => void }) {
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [show, setShow] = useState(false)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)

  async function submit(e: FormEvent) {
    e.preventDefault()
    setBusy(true)
    setError(null)
    try {
      onLogin(await api.login(username, password))
    } catch (err) {
      if (err instanceof ApiError && err.status === 401) setPassword('')
      setError((err as Error).message)
      setBusy(false)
    }
  }

  return (
    <form onSubmit={submit} className="flex flex-col gap-4">
      <ErrorBanner message={error} />
      <Field label="Kullanıcı adı">
        <input value={username} onChange={(e) => setUsername(e.target.value)} name="username" autoComplete="username" autoCapitalize="none" autoCorrect="off" spellCheck={false} required autoFocus />
      </Field>
      <Field label="Şifre">
        <input type={show ? 'text' : 'password'} value={password} onChange={(e) => setPassword(e.target.value)} name="password" autoComplete="current-password" autoCapitalize="none" required />
      </Field>
      <label className="flex items-center gap-2 text-sm text-slate-600 dark:text-slate-300">
        <input type="checkbox" checked={show} onChange={(e) => setShow(e.target.checked)} /> Şifreyi göster
      </label>
      <Button type="submit" disabled={busy}><LogIn size={16} /> {busy ? 'Giriş yapılıyor…' : 'Giriş yap'}</Button>
      <p className="text-center text-xs text-slate-500">Bu cihaz 30 gün hatırlanır. Şifreni unuttuysan bilgisayarında <b>KPSS-Sifre.bat</b> ile yenileyebilirsin.</p>
    </form>
  )
}

function NotConfigured({ onRetry }: { onRetry: () => void }) {
  return (
    <div className="flex flex-col gap-4 text-sm">
      <p><b>Henüz giriş bilgisi belirlenmedi.</b> Verilerin duruyor, yalnızca bir kullanıcı adı ve şifre seçmen gerekiyor:</p>
      <ol className="list-decimal space-y-1 pl-5">
        <li>Bilgisayarındaki proje klasörünü aç.</li>
        <li><b>KPSS-Sifre.bat</b> dosyasına çift tıkla ve bilgileri gir.</li>
        <li>Buraya dönüp aşağıdaki düğmeye bas.</li>
      </ol>
      <Button onClick={onRetry}>Belirledim, devam et</Button>
    </div>
  )
}
