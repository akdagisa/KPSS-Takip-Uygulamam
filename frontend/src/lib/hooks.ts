import { useCallback, useEffect, useState } from 'react'

/** Basit veri yükleme hook'u: { data, error, loading, reload }. */
export function useAsync<T>(fn: () => Promise<T>, deps: unknown[] = []) {
  const [data, setData] = useState<T | undefined>(undefined)
  const [error, setError] = useState<string | null>(null)
  const [loading, setLoading] = useState(true)

  // eslint-disable-next-line react-hooks/exhaustive-deps
  const load = useCallback(fn, deps)

  const reload = useCallback(async () => {
    setLoading(true)
    try {
      setData(await load())
      setError(null)
    } catch (e) {
      setError(e instanceof Error ? e.message : String(e))
    } finally {
      setLoading(false)
    }
  }, [load])

  useEffect(() => {
    void reload()
  }, [reload])

  return { data, error, loading, reload, setData }
}

export type ThemeMode = 'light' | 'soft' | 'dark'
export const THEME_LABEL: Record<ThemeMode, string> = { light: 'Açık', soft: 'Yumuşak', dark: 'Koyu' }
const THEME_EVENT = 'kpss-theme'

function readTheme(): ThemeMode {
  const c = document.documentElement.classList
  return c.contains('dark') ? 'dark' : c.contains('soft') ? 'soft' : 'light'
}

/** Üç modlu tema. Varsayılan "Yumuşak". Seçim tarayıcıda saklanır; tüm bileşenler senkron kalır. */
export function useTheme() {
  const [mode, setModeState] = useState<ThemeMode>(readTheme)

  useEffect(() => {
    const sync = () => setModeState(readTheme())
    window.addEventListener(THEME_EVENT, sync)
    return () => window.removeEventListener(THEME_EVENT, sync)
  }, [])

  const setMode = useCallback((m: ThemeMode) => {
    const c = document.documentElement.classList
    c.remove('dark', 'soft')
    if (m !== 'light') c.add(m)
    try { localStorage.setItem('theme', m) } catch { /* gizli mod */ }
    window.dispatchEvent(new Event(THEME_EVENT))
  }, [])

  const cycle = () => setMode(mode === 'soft' ? 'light' : mode === 'light' ? 'dark' : 'soft')
  return { mode, setMode, cycle }
}
