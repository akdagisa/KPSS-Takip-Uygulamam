import { Field } from './ui'

export interface OutcomeForm {
  breakMinutes: string; questionsSolved: string; correctCount: string; wrongCount: string; blankCount: string
  selfRating: string; notes: string
}

export const emptyOutcome: OutcomeForm = { breakMinutes: '0', questionsSolved: '', correctCount: '', wrongCount: '', blankCount: '', selfRating: '', notes: '' }

/** Soru sayıları, mola ve kişisel değerlendirme alanları (manuel kayıt + kronometre bitirme ortak). */
export function OutcomeFields({ f, onChange }: { f: OutcomeForm; onChange: (f: OutcomeForm) => void }) {
  const set = (k: keyof OutcomeForm) => (e: React.ChangeEvent<HTMLInputElement | HTMLSelectElement | HTMLTextAreaElement>) =>
    onChange({ ...f, [k]: e.target.value })
  return (
    <>
      <Field label="Mola (dk)"><input type="number" min={0} value={f.breakMinutes} onChange={set('breakMinutes')} /></Field>
      <Field label="Çözülen soru" hint="Boşsa D+Y+B toplamı alınır."><input type="number" min={0} value={f.questionsSolved} onChange={set('questionsSolved')} /></Field>
      <div className="col-span-2 grid grid-cols-3 gap-3">
        <Field label="Doğru"><input type="number" min={0} value={f.correctCount} onChange={set('correctCount')} /></Field>
        <Field label="Yanlış"><input type="number" min={0} value={f.wrongCount} onChange={set('wrongCount')} /></Field>
        <Field label="Boş"><input type="number" min={0} value={f.blankCount} onChange={set('blankCount')} /></Field>
      </div>
      <Field label="Kendimi değerlendirme" className="col-span-2">
        <select value={f.selfRating} onChange={set('selfRating')}>
          <option value="">Belirtilmedi</option>
          <option value="1">1 · Çok verimsiz</option>
          <option value="2">2 · Verimsiz</option>
          <option value="3">3 · Orta</option>
          <option value="4">4 · Verimli</option>
          <option value="5">5 · Çok verimli</option>
        </select>
      </Field>
      <Field label="Not" className="col-span-2"><textarea rows={2} value={f.notes} onChange={set('notes')} /></Field>
    </>
  )
}

export function outcomePayload(f: OutcomeForm) {
  const n = (v: string) => (v.trim() === '' ? null : Number(v))
  return {
    breakMinutes: n(f.breakMinutes) ?? 0,
    questionsSolved: n(f.questionsSolved),
    correctCount: n(f.correctCount),
    wrongCount: n(f.wrongCount),
    blankCount: n(f.blankCount),
    selfRating: n(f.selfRating),
    notes: f.notes.trim() || null,
  }
}
