import { NavLink, Outlet } from 'react-router-dom'
import { BarChart3, Bot, BookOpen, CalendarDays, CalendarRange, FileBarChart, ClipboardList, LayoutDashboard, Lightbulb, Menu, Moon, Palette, Settings, Sun, Timer } from 'lucide-react'
import { useState } from 'react'
import { THEME_LABEL, useTheme } from '../lib/hooks'
import { IS_DEMO } from '../lib/demo'
import { cx } from './ui'

const NAV = [
  { to: '/', label: 'Dashboard', icon: LayoutDashboard, end: true },
  { to: '/subjects', label: 'Dersler & Konular', icon: BookOpen },
  { to: '/planner', label: 'Çalışma Planı', icon: CalendarDays },
  { to: '/sessions', label: 'Çalışma Oturumları', icon: Timer },
  { to: '/exams', label: 'Denemeler', icon: ClipboardList },
  { to: '/analysis', label: 'Analiz', icon: Lightbulb },
  { to: '/coach', label: 'Koçum', icon: Bot },
  { to: '/reports', label: 'Raporlar', icon: FileBarChart },
  { to: '/calendar', label: 'Takvim', icon: CalendarRange },
  { to: '/settings', label: 'Ayarlar', icon: Settings },
]

export default function Layout() {
  const { mode, cycle } = useTheme()
  const ThemeIcon = mode === 'dark' ? Moon : mode === 'soft' ? Palette : Sun
  const [open, setOpen] = useState(false)

  const nav = (
    <nav className="flex flex-col gap-1">
      {NAV.map(({ to, label, icon: Icon, end }) => (
        <NavLink
          key={to} to={to} end={end} onClick={() => setOpen(false)}
          className={({ isActive }) => cx(
            'flex items-center gap-3 rounded-lg px-3 py-2 text-sm font-medium transition',
            isActive
              ? 'bg-blue-50 text-blue-700 dark:bg-blue-950/60 dark:text-blue-300'
              : 'text-slate-600 hover:bg-slate-100 dark:text-slate-400 dark:hover:bg-slate-800')}
        >
          <Icon size={18} /> {label}
        </NavLink>
      ))}
    </nav>
  )

  const brand = (
    <div className="flex items-center gap-2 px-2">
      <div className="flex h-8 w-8 items-center justify-center rounded-lg bg-blue-600 text-white"><BarChart3 size={18} /></div>
      <div>
        <div className="text-sm font-semibold leading-tight">KPSS 2028</div>
        <div className="text-xs text-slate-500">Hazırlık Merkezi</div>
      </div>
    </div>
  )

  return (
    <div className="min-h-screen lg:flex">
      <aside className="no-print hidden w-64 shrink-0 flex-col gap-6 border-r border-slate-200 bg-white p-4 lg:flex dark:border-slate-800 dark:bg-slate-900 lg:sticky lg:top-0 lg:h-screen">
        {brand}
        {nav}
        <button onClick={cycle} title="Temayı değiştir (Yumuşak → Açık → Koyu)" className="mt-auto flex items-center gap-2 rounded-lg px-3 py-2 text-sm text-slate-600 hover:bg-slate-100 dark:text-slate-400 dark:hover:bg-slate-800">
          <ThemeIcon size={16} /> Tema: {THEME_LABEL[mode]}
        </button>
      </aside>

      <header className="no-print sticky top-0 z-30 flex items-center justify-between border-b border-slate-200 bg-white/90 px-4 py-3 backdrop-blur lg:hidden dark:border-slate-800 dark:bg-slate-900/90">
        {brand}
        <div className="flex gap-1">
          <button onClick={cycle} className="rounded-lg p-2 hover:bg-slate-100 dark:hover:bg-slate-800" aria-label={`Tema: ${THEME_LABEL[mode]}`}>
            <ThemeIcon size={18} />
          </button>
          <button onClick={() => setOpen((o) => !o)} className="rounded-lg p-2 hover:bg-slate-100 dark:hover:bg-slate-800" aria-label="Menü">
            <Menu size={18} />
          </button>
        </div>
      </header>
      {open && <div className="border-b border-slate-200 bg-white p-3 lg:hidden dark:border-slate-800 dark:bg-slate-900">{nav}</div>}

      <main className="mx-auto w-full max-w-7xl flex-1 p-4 sm:p-6 lg:p-8">
        {IS_DEMO && (
          <div className="no-print mb-5 rounded-lg border border-blue-200 bg-blue-50 px-4 py-2.5 text-sm text-blue-900 dark:border-blue-900 dark:bg-blue-950/50 dark:text-blue-100">
            <b>Demo:</b> örnek (uydurma) verilerle, salt okunur. Değişiklikler kaydedilmez; koç yalnızca hazır soru önerilerini yanıtlar ve yanıtlar gerçek modelden değil test sunucusundan alınmıştır.
          </div>
        )}
        <Outlet />
      </main>
    </div>
  )
}
