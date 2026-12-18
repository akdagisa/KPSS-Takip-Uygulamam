import { Fragment, type ReactNode } from 'react'

/**
 * Model çıktısını GÜVENLİ biçimde gösterir: HTML olarak yorumlanmaz (dangerouslySetInnerHTML yok),
 * sadece **kalın**, madde (- / * / 1.) ve paragraf desteklenir. Model çıktısı da güvenilmeyen girdidir.
 */
export function SafeMarkdown({ text }: { text: string }) {
  const blocks: ReactNode[] = []
  let list: { ordered: boolean; items: string[] } | null = null
  const flush = () => {
    if (!list) return
    const items = list.items.map((it, i) => <li key={i}>{inline(it)}</li>)
    blocks.push(list.ordered ? <ol key={blocks.length} className="list-decimal space-y-1 pl-5">{items}</ol>
      : <ul key={blocks.length} className="list-disc space-y-1 pl-5">{items}</ul>)
    list = null
  }
  for (const raw of text.split('\n')) {
    const line = raw.trimEnd()
    const bullet = line.match(/^\s*[-*•]\s+(.*)$/)
    const numbered = line.match(/^\s*\d+[.)]\s+(.*)$/)
    if (bullet || numbered) {
      const ordered = !!numbered
      if (!list || list.ordered !== ordered) { flush(); list = { ordered, items: [] } }
      list.items.push((bullet ?? numbered)![1])
      continue
    }
    flush()
    if (line.trim() === '') continue
    const heading = line.match(/^#{1,4}\s+(.*)$/)
    blocks.push(<p key={blocks.length} className={heading ? 'font-semibold' : undefined}>{inline(heading ? heading[1] : line)}</p>)
  }
  flush()
  return <div className="flex flex-col gap-2">{blocks}</div>
}

function inline(s: string): ReactNode {
  return s.split(/(\*\*[^*]+\*\*)/g).map((part, i) =>
    part.startsWith('**') && part.endsWith('**') && part.length > 4
      ? <strong key={i}>{part.slice(2, -2)}</strong>
      : <Fragment key={i}>{part}</Fragment>)
}
