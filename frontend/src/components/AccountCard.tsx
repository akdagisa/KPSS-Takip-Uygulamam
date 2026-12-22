import { useState } from 'react'
import { LogOut } from 'lucide-react'
import { api, AUTH_EXPIRED_EVENT } from '../api/client'
import { IS_DEMO } from '../lib/demo'
import { useAsync } from '../lib/hooks'
import { Button, Card, ErrorBanner } from './ui'

export function AccountCard() {
  const status = useAsync(() => (IS_DEMO ? Promise.resolve(undefined) : api.authStatus()))
  const [error, setError] = useState<string | null>(null)
  if (IS_DEMO) return null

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
      <ErrorBanner message={error ?? status.error} />
      <p className="text-sm">Giriş yapan: <b>{status.data?.username ?? '…'}</b></p>
      <div className="mt-3 flex flex-wrap gap-2">
        <Button variant="secondary" onClick={() => leave(api.logout)}><LogOut size={16} /> Çıkış yap</Button>
        <Button variant="secondary" onClick={() => { if (confirm('Bu cihaz dahil tüm cihazlardan çıkılsın mı?')) void leave(api.logoutAll) }}>Tüm cihazlardan çık</Button>
      </div>
      <p className="mt-3 text-xs text-slate-500">Telefonunu kaybedersen "Tüm cihazlardan çık" oradaki oturumu da kapatır. Şifreyi değiştirmek için bilgisayarında KPSS-Sifre.bat dosyasını çalıştır.</p>
    </Card>
  )
}
