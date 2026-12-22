import { Cpu } from 'lucide-react'
import type { AiStatus } from '../api/types'

/** Ollama hazır değilse ne yapılacağını adım adım gösterir. Hazırsa hiçbir şey göstermez. */
export function AiSetupNotice({ status, compact }: { status: AiStatus | undefined; compact?: boolean }) {
  if (!status || (status.reachable && status.modelAvailable)) return null
  if (!status.enabled) return (
    <p className="text-sm text-slate-500">Yapay zekâ bu adreste kapalı. Koçum ve Hızlı kayıt, uygulamayı bilgisayarında açtığında çalışır.</p>
  )
  return (
    <div className="flex gap-3 rounded-lg border border-amber-200 bg-amber-50 p-3 text-sm text-amber-900 dark:border-amber-900 dark:bg-amber-950/40 dark:text-amber-100">
      <Cpu size={18} className="mt-0.5 shrink-0" />
      <div className="flex flex-col gap-1.5">
        <b>Yerel yapay zekâ hazır değil.</b>
        <span>{status.message}</span>
        {!compact && (
          <ol className="list-decimal space-y-1 pl-5 text-xs">
            <li>Ollama'yı kur ve aç: <span className="font-mono">ollama.com</span> (Windows'ta saatin yanındaki lama simgesi).</li>
            <li>Modeli indir: <code className="rounded bg-amber-100 px-1 dark:bg-amber-900">ollama pull {status.model}</code></li>
            <li>8 GB RAM'de daha küçük model: <code className="rounded bg-amber-100 px-1 dark:bg-amber-900">ollama pull qwen2.5:3b</code> ve backend'i <code className="rounded bg-amber-100 px-1 dark:bg-amber-900">OLLAMA_MODEL=qwen2.5:3b</code> ile başlat.</li>
          </ol>
        )}
      </div>
    </div>
  )
}
