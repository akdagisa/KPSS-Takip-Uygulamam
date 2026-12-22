import { useState } from 'react'
import { Copy, KeyRound, Trash2, UserPlus } from 'lucide-react'
import { api } from '../api/client'
import type { IssuedCode, UserSummary } from '../api/types'
import { formatDateTime } from '../lib/format'
import { useAsync } from '../lib/hooks'
import { Badge, Button, Card, ErrorBanner, Loading, Modal } from './ui'

/** Yalnızca uygulamanın sahibine gösterilir; asıl yetki kontrolü sunucudadır (UserController). */
export function UsersCard() {
  const users = useAsync(api.users)
  const [error, setError] = useState<string | null>(null)
  const [issued, setIssued] = useState<{ title: string; steps: string; code: IssuedCode } | null>(null)
  const [copied, setCopied] = useState(false)

  async function run(action: () => Promise<void>) {
    try {
      setError(null)
      await action()
    } catch (e) {
      setError((e as Error).message)
    }
  }

  const invite = () => run(async () => {
    const code = await api.createInvite()
    setCopied(false)
    setIssued({ title: 'Davet kodu', steps: 'Uygulamanın internet adresini ve bu kodu arkadaşına gönder. Giriş ekranında "Davet kodum var" yazısına dokunup hesabını açar.', code })
  })

  const reset = (u: UserSummary) => run(async () => {
    const code = await api.createResetCode(u.id)
    setCopied(false)
    setIssued({ title: `${u.username} için yenileme kodu`, steps: 'Bu kodu ona gönder. Giriş ekranında "Şifremi unuttum" yazısına dokunup yeni şifresini belirler.', code })
  })

  const remove = (u: UserSummary) => run(async () => {
    if (!confirm(`"${u.username}" hesabı ve bu hesaptaki BÜTÜN kayıtlar kalıcı olarak silinsin mi? Bu işlem geri alınamaz.`)) return
    await api.deleteUser(u.id)
    await users.reload()
  })

  async function copy(code: string) {
    try {
      await navigator.clipboard.writeText(code)
      setCopied(true)
    } catch {
      setError('Kopyalanamadı; kodu seçip elle kopyala.')
    }
  }

  return (
    <Card title="Kullanıcılar" action={<Button size="sm" onClick={invite}><UserPlus size={14} /> Davet oluştur</Button>}>
      <ErrorBanner message={error ?? users.error} />
      {users.loading && !users.data ? <Loading /> : (
        <ul className="divide-y divide-slate-100 dark:divide-slate-800">
          {(users.data ?? []).map((u) => (
            <li key={u.id} className="flex flex-wrap items-center justify-between gap-2 py-2.5 text-sm">
              <div className="min-w-0">
                <div className="flex items-center gap-2 font-medium"><span className="break-all">{u.username}</span>{u.owner && <Badge tone="blue">Sahip</Badge>}</div>
                {!u.owner && <div className="text-xs text-slate-500">Katıldı: {formatDateTime(u.createdAt)}</div>}
              </div>
              {!u.owner && (
                <div className="flex gap-1">
                  <Button variant="ghost" size="sm" onClick={() => reset(u)}><KeyRound size={14} /> Yenileme kodu</Button>
                  <Button variant="ghost" size="sm" onClick={() => remove(u)} aria-label={`${u.username} hesabını sil`}><Trash2 size={14} /></Button>
                </div>
              )}
            </li>
          ))}
        </ul>
      )}
      <p className="mt-3 text-xs text-slate-500">Herkes yalnızca kendi kayıtlarını görür. Günlük otomatik yedek yalnızca senin kayıtlarını içerir; diğer kullanıcılar yedeklerini kendi Ayarlar sayfasından indirir.</p>

      <Modal open={!!issued} title={issued?.title ?? ''} onClose={() => { setIssued(null); void users.reload() }}>
        {issued && (
          <div className="flex flex-col gap-4 text-sm">
            <p>{issued.steps}</p>
            <div className="flex flex-wrap items-center justify-between gap-3 rounded-lg border border-slate-200 bg-slate-50 p-3 dark:border-slate-700 dark:bg-slate-800">
              <code className="select-all text-base font-semibold">{issued.code.code}</code>
              <Button size="sm" variant="secondary" onClick={() => copy(issued.code.code)}><Copy size={14} /> {copied ? 'Kopyalandı' : 'Kopyala'}</Button>
            </div>
            <p className="text-xs text-slate-500">Bir kez kullanılabilir, {formatDateTime(issued.code.expiresAt)} tarihine kadar geçerli. Bu pencereyi kapatınca kod bir daha gösterilmez; gerekirse yenisini oluşturursun.</p>
          </div>
        )}
      </Modal>
    </Card>
  )
}
