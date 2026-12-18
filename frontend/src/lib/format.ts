import type { EventCategory, Priority, StudyType, TaskStatus, TopicStatus } from '../api/types'

export const STUDY_TYPE_LABEL: Record<StudyType, string> = {
  LEARNING: 'Konu Öğrenme',
  PRACTICE: 'Soru Çözümü',
  REVIEW: 'Tekrar',
  MOCK_EXAM: 'Deneme Sınavı',
  MISTAKE_ANALYSIS: 'Yanlış Analizi',
}

export const TOPIC_STATUS_LABEL: Record<TopicStatus, string> = {
  NOT_STARTED: 'Başlanmadı',
  IN_PROGRESS: 'Devam ediyor',
  COMPLETED: 'Tamamlandı',
  NEEDS_REVISION: 'Tekrar gerekli',
}

export const PRIORITY_LABEL: Record<Priority, string> = { LOW: 'Düşük', MEDIUM: 'Orta', HIGH: 'Yüksek' }

export const TASK_STATUS_LABEL: Record<TaskStatus, string> = {
  PLANNED: 'Planlandı',
  DONE: 'Tamamlandı',
  SKIPPED: 'Atlandı',
  CARRIED_OVER: 'Taşındı',
}

/** 135 -> "2 sa 15 dk" */
export function formatMinutes(min: number | null | undefined): string {
  const m = Math.max(0, Math.round(min ?? 0))
  const h = Math.floor(m / 60)
  const r = m % 60
  if (h === 0) return `${r} dk`
  return r === 0 ? `${h} sa` : `${h} sa ${r} dk`
}

export const formatHours = (min: number) => `${(min / 60).toLocaleString('tr-TR', { maximumFractionDigits: 1 })} sa`

/** Yerel takvim günü (UTC'ye çevirmeden) -> "2026-12-18" */
export function toISODate(d: Date): string {
  const y = d.getFullYear()
  const m = String(d.getMonth() + 1).padStart(2, '0')
  const day = String(d.getDate()).padStart(2, '0')
  return `${y}-${m}-${day}`
}

/** "2026-12-18" -> yerel gece yarısı Date */
export function parseISODate(s: string): Date {
  const [y, m, d] = s.split('-').map(Number)
  return new Date(y, m - 1, d)
}

export function addDays(d: Date, n: number): Date {
  const c = new Date(d)
  c.setDate(c.getDate() + n)
  return c
}

/** Pazartesi başlangıçlı hafta */
export function startOfWeek(d: Date): Date {
  const c = new Date(d.getFullYear(), d.getMonth(), d.getDate())
  const diff = (c.getDay() + 6) % 7
  return addDays(c, -diff)
}

export const formatDate = (iso: string, opts: Intl.DateTimeFormatOptions = { day: 'numeric', month: 'short' }) =>
  parseISODate(iso).toLocaleDateString('tr-TR', opts)

export const formatDateTime = (iso: string) =>
  new Date(iso).toLocaleString('tr-TR', { day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit' })

export const formatTime = (iso: string) =>
  new Date(iso).toLocaleTimeString('tr-TR', { hour: '2-digit', minute: '2-digit' })

export const weekdayShort = (iso: string) => parseISODate(iso).toLocaleDateString('tr-TR', { weekday: 'short' })

export const formatNet = (n: number | null | undefined) =>
  n == null ? '—' : Number(n).toLocaleString('tr-TR', { minimumFractionDigits: 2, maximumFractionDigits: 2 })

/** Yerel tarih + "HH:mm" -> ISO instant */
export function localDateTimeToISO(date: string, time: string): string {
  const [h, m] = time.split(':').map(Number)
  const d = parseISODate(date)
  d.setHours(h, m, 0, 0)
  return d.toISOString()
}

export function newRequestId(): string {
  return crypto.randomUUID()
}

export const CATEGORY_LABEL: Record<EventCategory, string> = {
  KPSS: 'KPSS',
  UNIVERSITY_EXAM: 'Üniversite sınavı',
  GRADUATION: 'Mezuniyet',
  PROJECT_DEADLINE: 'Proje teslimi',
  INTERNSHIP: 'Staj',
  APPLICATION: 'Başvuru',
  OFFICIAL_ANNOUNCEMENT: 'Resmî duyuru',
  OTHER: 'Diğer',
}

/** Kategori kimliği için doğrulanmış 8 renklik palet, sabit sırayla (renk kategoriye bağlı, sıraya değil). */
export const CATEGORY_COLOR: Record<EventCategory, string> = {
  KPSS: '#257de0',
  UNIVERSITY_EXAM: '#f47230',
  GRADUATION: '#00b894',
  PROJECT_DEADLINE: '#f2a600',
  INTERNSHIP: '#ee7fac',
  APPLICATION: '#008a17',
  OFFICIAL_ANNOUNCEMENT: '#6a4ce2',
  OTHER: '#ec4647',
}

/** 0 -> "bugün", 1 -> "yarın", 5 -> "5 gün kaldı", -3 -> "3 gün gecikti" */
export function daysLabel(n: number): string {
  if (n === 0) return 'bugün'
  if (n === 1) return 'yarın'
  if (n < 0) return `${-n} gün gecikti`
  return `${n} gün kaldı`
}
