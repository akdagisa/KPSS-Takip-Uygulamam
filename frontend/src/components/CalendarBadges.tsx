import { ExternalLink, ShieldAlert, ShieldCheck } from 'lucide-react'
import type { VerificationStatus } from '../api/types'
import { Badge } from './ui'

/** Resmî bir tarih doğrulanmamışsa her yerde açıkça uyarı gösterilir: resmî bilgi gibi sunulmaz. */
export function VerificationBadge({ official, status }: { official: boolean; status: VerificationStatus | null }) {
  if (!official) return null
  return status === 'VERIFIED'
    ? <Badge tone="green"><ShieldCheck size={12} className="mr-1" />Doğrulandı</Badge>
    : <Badge tone="amber"><ShieldAlert size={12} className="mr-1" />Doğrulanmadı</Badge>
}

export function SourceLink({ url }: { url: string | null }) {
  if (!url) return null
  // Backend yalnızca http(s) kabul ediyor; noopener/noreferrer açılan sayfanın bu sekmeye erişimini keser.
  return (
    <a href={url} target="_blank" rel="noopener noreferrer" className="inline-flex items-center gap-1 text-xs text-blue-600 hover:underline">
      Kaynak <ExternalLink size={11} />
    </a>
  )
}
