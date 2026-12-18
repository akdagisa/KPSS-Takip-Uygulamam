import type { Subject, Topic } from '../api/types'
import { Field } from './ui'

/** Ders seçilince konu listesi o derse göre filtrelenir. */
export function SubjectTopicSelect({ subjects, topics, subjectId, topicId, onChange }: {
  subjects: Subject[]; topics: Topic[]; subjectId: number | null; topicId: number | null
  onChange: (subjectId: number | null, topicId: number | null) => void
}) {
  const filtered = topics.filter((t) => t.subjectId === subjectId)
  return (
    <>
      <Field label="Ders">
        <select value={subjectId ?? ''} onChange={(e) => onChange(e.target.value ? Number(e.target.value) : null, null)}>
          <option value="">— Seçilmedi —</option>
          {subjects.map((s) => <option key={s.id} value={s.id}>{s.name}</option>)}
        </select>
      </Field>
      <Field label="Konu">
        <select value={topicId ?? ''} disabled={!subjectId}
          onChange={(e) => onChange(subjectId, e.target.value ? Number(e.target.value) : null)}>
          <option value="">— Seçilmedi —</option>
          {filtered.map((t) => <option key={t.id} value={t.id}>{t.name}</option>)}
        </select>
      </Field>
    </>
  )
}
