import { useEffect, useState } from 'react'
import { Pencil, Plus, Trash2 } from 'lucide-react'
import { api } from '../api/client'
import type { ExamType } from '../api/types'
import { THEME_LABEL, useAsync, useTheme, type ThemeMode } from '../lib/hooks'
import { AccountCard } from '../components/AccountCard'
import { BackupCard } from '../components/BackupCard'
import { QuotesCard } from '../components/QuotesCard'
import { UsersCard } from '../components/UsersCard'
import { IS_DEMO } from '../lib/demo'
import { Button, Card, cx, ErrorBanner, Field, Loading, Modal, numOrNull, PageHeader } from '../components/ui'

export default function SettingsPage() {
  const settings = useAsync(api.settings)
  const types = useAsync(api.examTypes)
  const auth = useAsync(() => (IS_DEMO ? Promise.resolve(undefined) : api.authStatus()))
  const { mode, setMode } = useTheme()
  const [form, setForm] = useState({ year: '', hours: '', timezone: '' })
  const [saved, setSaved] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [typeModal, setTypeModal] = useState<{ open: boolean; edit?: ExamType }>({ open: false })

  useEffect(() => {
    if (settings.data) setForm({
      year: String(settings.data.targetExamYear),
      hours: String(settings.data.weeklyGoalMinutes / 60),
      timezone: settings.data.timezone,
    })
  }, [settings.data])

  async function save(e: React.FormEvent) {
    e.preventDefault()
    try {
      const s = await api.updateSettings({
        targetExamYear: Number(form.year),
        weeklyGoalMinutes: Math.round(Number(form.hours) * 60),
        timezone: form.timezone,
      })
      settings.setData(s)
      setError(null)
      setSaved(true)
      setTimeout(() => setSaved(false), 2000)
    } catch (err) {
      setError((err as Error).message)
    }
  }

  async function removeType(t: ExamType) {
    if (!confirm(`"${t.name}" silinsin mi?`)) return
    try {
      await api.deleteExamType(t.id)
      await types.reload()
    } catch (err) {
      setError((err as Error).message)
    }
  }

  if (settings.loading && !settings.data) return <Loading />

  return (
    <>
      <PageHeader title="Ayarlar" />
      <ErrorBanner message={error ?? settings.error ?? auth.error} />
      <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
        <Card title="Hedefler">
          <form onSubmit={save} className="flex flex-col gap-4">
            <Field label="Hedef KPSS yılı"><input type="number" min={2024} max={2100} value={form.year} onChange={(e) => setForm({ ...form, year: e.target.value })} required /></Field>
            <Field label="Haftalık çalışma hedefi (saat)" hint="Örn. 5–7 saat ile başlayıp zamanla artırabilirsin.">
              <input type="number" min={0.5} max={168} step={0.5} value={form.hours} onChange={(e) => setForm({ ...form, hours: e.target.value })} required />
            </Field>
            <Field label="Saat dilimi" hint="Gün ve hafta hesapları bu saat dilimine göre yapılır.">
              <input value={form.timezone} onChange={(e) => setForm({ ...form, timezone: e.target.value })} required />
            </Field>
            <div className="flex items-center gap-3">
              <Button type="submit">Kaydet</Button>
              {saved && <span className="text-sm text-emerald-600">Kaydedildi</span>}
            </div>
          </form>
        </Card>

        <div className="flex flex-col gap-4">
          <Card title="Sınav türleri ve net kuralı" action={<Button size="sm" onClick={() => setTypeModal({ open: true })}><Plus size={14} /> Ekle</Button>}>
            {types.loading && !types.data ? <Loading /> : (
              <ul className="divide-y divide-slate-100 dark:divide-slate-800">
                {(types.data ?? []).map((t) => (
                  <li key={t.id} className="flex items-center justify-between gap-2 py-2.5 text-sm">
                    <div>
                      <div className="font-medium">{t.name}</div>
                      <div className="text-xs text-slate-500">{t.wrongsPerCorrect ? `${Number(t.wrongsPerCorrect)} yanlış = 1 doğru` : 'Yanlış cezası yok'}</div>
                    </div>
                    <div className="flex gap-1">
                      <Button variant="ghost" size="sm" onClick={() => setTypeModal({ open: true, edit: t })} aria-label="Düzenle"><Pencil size={14} /></Button>
                      <Button variant="ghost" size="sm" onClick={() => removeType(t)} aria-label="Sil"><Trash2 size={14} /></Button>
                    </div>
                  </li>
                ))}
              </ul>
            )}
            <p className="mt-3 text-xs text-slate-500">Kuralı değiştirmek geçmiş denemelerin netini değiştirmez: her deneme kaydedildiği andaki kuralı saklar.</p>
          </Card>
          <Card title="Görünüm">
            <div className="flex items-center justify-between gap-3 text-sm">
              <span>Tema</span>
              <div className="inline-flex rounded-lg border border-slate-200 p-0.5 dark:border-slate-700" role="radiogroup" aria-label="Tema">
                {(['soft', 'light', 'dark'] as ThemeMode[]).map((m) => (
                  <button key={m} role="radio" aria-checked={mode === m} onClick={() => setMode(m)}
                    className={cx('rounded-md px-3 py-1 text-xs font-medium transition',
                      mode === m ? 'bg-blue-600 text-white' : 'text-slate-600 hover:bg-slate-100 dark:text-slate-300 dark:hover:bg-slate-800')}>
                    {THEME_LABEL[m]}
                  </button>
                ))}
              </div>
            </div>
            <p className="mt-2 text-xs text-slate-500">Yumuşak: göz yormayan gri-mavi tonlar (varsayılan).</p>
          </Card>
          {auth.data?.authenticated && <AccountCard status={auth.data} />}
          {auth.data?.owner && <UsersCard />}
          <BackupCard />
        </div>
        <div className="lg:col-span-2">
          <QuotesCard />
        </div>
      </div>

      <ExamTypeModal state={typeModal} onClose={() => setTypeModal({ open: false })}
        onSaved={async () => { setTypeModal({ open: false }); await types.reload() }} />
    </>
  )
}

function ExamTypeModal({ state, onClose, onSaved }: { state: { open: boolean; edit?: ExamType }; onClose: () => void; onSaved: () => void }) {
  const [f, setF] = useState({ name: '', rule: '4', description: '' })
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    if (!state.open) return
    const t = state.edit
    setF({ name: t?.name ?? '', rule: t ? (t.wrongsPerCorrect != null ? String(t.wrongsPerCorrect) : '') : '4', description: t?.description ?? '' })
    setError(null)
  }, [state])

  async function submit(e: React.FormEvent) {
    e.preventDefault()
    const body = { name: f.name, wrongsPerCorrect: numOrNull(f.rule), description: f.description || null }
    try {
      if (state.edit) await api.updateExamType(state.edit.id, body)
      else await api.createExamType(body)
      onSaved()
    } catch (err) {
      setError((err as Error).message)
    }
  }

  return (
    <Modal open={state.open} title={state.edit ? 'Sınav türünü düzenle' : 'Yeni sınav türü'} onClose={onClose}>
      <form onSubmit={submit} className="flex flex-col gap-4">
        <ErrorBanner message={error} />
        <Field label="Ad"><input value={f.name} onChange={(e) => setF({ ...f, name: e.target.value })} required maxLength={100} /></Field>
        <Field label="Kaç yanlış 1 doğruyu götürür?" hint="Boş bırakırsan yanlış cezası uygulanmaz.">
          <input type="number" min={0.01} step={0.01} value={f.rule} onChange={(e) => setF({ ...f, rule: e.target.value })} />
        </Field>
        <Field label="Açıklama / kaynak"><textarea rows={2} value={f.description} onChange={(e) => setF({ ...f, description: e.target.value })} /></Field>
        <div className="flex justify-end gap-2">
          <Button type="button" variant="secondary" onClick={onClose}>Vazgeç</Button>
          <Button type="submit">Kaydet</Button>
        </div>
      </form>
    </Modal>
  )
}
