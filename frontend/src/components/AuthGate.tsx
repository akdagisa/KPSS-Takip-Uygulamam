import { useCallback, useEffect, useState, type FormEvent, type ReactNode } from 'react'
import { LogIn } from 'lucide-react'
import { api, ApiError, AUTH_EXPIRED_EVENT } from '../api/client'
import type { AuthStatus } from '../api/types'
import logoUrl from '../assets/logo.svg'
import { COACH_STORAGE_KEY } from '../lib/coachStorage'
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
    const expired = () => setStatus({ authenticated: false, configured: true, username: null, owner: false })
    window.addEventListener(AUTH_EXPIRED_EVENT, expired)
    return () => window.removeEventListener(AUTH_EXPIRED_EVENT, expired)
  }, [check])

  // Aynı sekmeden başka biri girebilir: önceki kullanıcının Koçum sohbeti kalmasın.
  useEffect(() => {
    if (status && !status.authenticated) try { sessionStorage.removeItem(COACH_STORAGE_KEY) } catch { /* gizli mod */ }
  }, [status])

  if (IS_DEMO || status?.authenticated) return children
  return (
    <main className="flex min-h-screen items-center justify-center p-4">
      <div className="w-full max-w-sm rounded-xl border border-slate-200 bg-white p-6 shadow-sm dark:border-slate-800 dark:bg-slate-900">
        <div className="mb-6 flex flex-col items-center gap-2 text-center">
          <img src={logoUrl} alt="" width={56} height={56} />
          <h1 className="text-lg font-semibold">KPSS 2028 Hazırlık Merkezi</h1>
        </div>
        {status ? (status.configured ? <SignIn onLogin={setStatus} /> : <NotConfigured onRetry={check} />)
          : error ? <div className="flex flex-col gap-4"><ErrorBanner message={error} /><Button onClick={check}>Tekrar dene</Button></div>
          : <Loading />}
      </div>
    </main>
  )
}

type Mode = 'login' | 'invite' | 'reset'

const MODE_TEXT: Record<Mode, { intro?: string; code?: string; password: string; submit: string }> = {
  login: { password: 'Şifre', submit: 'Giriş yap' },
  invite: { intro: 'Sana gönderilen davet koduyla kendi hesabını aç. Kayıtlarını uygulamadaki diğer kullanıcılar görmez.', code: 'Davet kodu', password: 'Şifre belirle', submit: 'Hesabımı aç' },
  reset: { intro: 'Uygulamanın sahibinden bir yenileme kodu iste ve yeni şifreni belirle.', code: 'Yenileme kodu', password: 'Yeni şifre', submit: 'Şifremi yenile' },
}

/** Giriş, davetle hesap açma ve şifre yenileme aynı formu kullanır; üçü de girişle sonuçlanır. */
function SignIn({ onLogin }: { onLogin: (s: AuthStatus) => void }) {
  const [mode, setMode] = useState<Mode>('login')
  const [code, setCode] = useState('')
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [show, setShow] = useState(false)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const text = MODE_TEXT[mode]
  const isNew = mode !== 'login'

  function switchTo(m: Mode) {
    setMode(m)
    setCode('')
    setPassword('')
    setError(null)
  }

  async function submit(e: FormEvent) {
    e.preventDefault()
    setBusy(true)
    setError(null)
    try {
      onLogin(mode === 'login' ? await api.login(username, password)
        : mode === 'invite' ? await api.register(code, username, password)
        : await api.resetPassword(code, password))
    } catch (err) {
      if (err instanceof ApiError && err.status === 401) setPassword('')
      setError((err as Error).message)
      setBusy(false)
    }
  }

  return (
    <form onSubmit={submit} className="flex flex-col gap-4">
      {text.intro && <p className="text-sm text-slate-600 dark:text-slate-300">{text.intro}</p>}
      <ErrorBanner message={error} />
      {text.code && (
        <Field label={text.code}>
          <input key={mode} value={code} onChange={(e) => setCode(e.target.value)} name="code" placeholder="XXXX-XXXX-XXXX-XXXX" autoComplete="off" autoCapitalize="characters" autoCorrect="off" spellCheck={false} maxLength={50} required autoFocus />
        </Field>
      )}
      {mode !== 'reset' && (
        <Field label="Kullanıcı adı" hint={mode === 'invite' ? 'En az 3 karakter; İngilizce harf, rakam, nokta, tire, alt çizgi.' : undefined}>
          <input value={username} onChange={(e) => setUsername(e.target.value)} name="username" autoComplete="username" autoCapitalize="none" autoCorrect="off" spellCheck={false} required autoFocus={mode === 'login'} />
        </Field>
      )}
      <Field label={text.password} hint={isNew ? 'En az 12 karakter. İlgisiz 3-4 kelime hem güçlü hem kolaydır.' : undefined}>
        <input type={show ? 'text' : 'password'} value={password} onChange={(e) => setPassword(e.target.value)} name="password" autoComplete={isNew ? 'new-password' : 'current-password'} autoCapitalize="none" minLength={isNew ? 12 : undefined} required />
      </Field>
      <label className="flex items-center gap-2 text-sm text-slate-600 dark:text-slate-300">
        <input type="checkbox" checked={show} onChange={(e) => setShow(e.target.checked)} /> Şifreyi göster
      </label>
      <Button type="submit" disabled={busy}><LogIn size={16} /> {busy ? 'Bekle…' : text.submit}</Button>
      <div className="flex flex-wrap justify-center gap-x-4 gap-y-2 text-sm">
        {mode === 'login' ? (
          <>
            <ModeLink onClick={() => switchTo('invite')}>Davet kodum var</ModeLink>
            <ModeLink onClick={() => switchTo('reset')}>Şifremi unuttum</ModeLink>
          </>
        ) : <ModeLink onClick={() => switchTo('login')}>Girişe dön</ModeLink>}
      </div>
      <p className="text-center text-xs text-slate-500">
        {mode === 'reset' ? <>Uygulamanın sahibi sensen bilgisayarında <b>KPSS-Sifre.bat</b> ile yenileyebilirsin.</> : 'Bu cihaz 30 gün hatırlanır.'}
      </p>
    </form>
  )
}

function ModeLink({ onClick, children }: { onClick: () => void; children: ReactNode }) {
  return <button type="button" onClick={onClick} className="font-medium text-blue-700 hover:underline dark:text-blue-300">{children}</button>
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
