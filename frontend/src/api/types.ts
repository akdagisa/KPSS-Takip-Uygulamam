// Backend DTO'larının birebir TypeScript karşılıkları.

export type StudyType = 'LEARNING' | 'PRACTICE' | 'REVIEW' | 'MOCK_EXAM' | 'MISTAKE_ANALYSIS'
export type TopicStatus = 'NOT_STARTED' | 'IN_PROGRESS' | 'COMPLETED' | 'NEEDS_REVISION'
export type Priority = 'LOW' | 'MEDIUM' | 'HIGH'
export type TaskStatus = 'PLANNED' | 'DONE' | 'SKIPPED' | 'CARRIED_OVER'
export type SessionStatus = 'RUNNING' | 'COMPLETED'

export interface Settings {
  targetExamYear: number
  weeklyGoalMinutes: number
  timezone: string
}

export interface Subject {
  id: number
  name: string
  color: string
  sortOrder: number
  topicCount: number
  completedTopicCount: number
}

export interface Topic {
  id: number
  subjectId: number
  subjectName: string
  name: string
  status: TopicStatus
  priority: Priority
  estimatedMinutes: number | null
  actualMinutes: number
  learningLevel: number | null
  lastStudiedAt: string | null
  lastReviewedOn: string | null
  nextReviewOn: string | null
  reviewStage: number
  notes: string | null
}

export interface TopicInput {
  name: string
  status?: TopicStatus
  priority?: Priority
  estimatedMinutes?: number | null
  learningLevel?: number | null
  lastReviewedOn?: string | null
  nextReviewOn?: string | null
  notes?: string | null
}

export interface Task {
  id: number
  taskDate: string
  startTime: string | null
  endTime: string | null
  subjectId: number | null
  subjectName: string | null
  subjectColor: string | null
  topicId: number | null
  topicName: string | null
  plannedMinutes: number
  actualMinutes: number
  studyType: StudyType
  status: TaskStatus
  carriedFromTaskId: number | null
  notes: string | null
}

export interface TaskInput {
  subjectId: number | null
  topicId: number | null
  taskDate: string
  startTime: string | null
  endTime: string | null
  plannedMinutes: number | null
  studyType: StudyType
  notes: string | null
}

export interface Session {
  id: number
  subjectId: number | null
  subjectName: string | null
  subjectColor: string | null
  topicId: number | null
  topicName: string | null
  taskId: number | null
  startedAt: string
  endedAt: string | null
  breakMinutes: number
  durationMinutes: number | null
  studyType: StudyType
  status: SessionStatus
  source: 'MANUAL' | 'TIMER'
  questionsSolved: number | null
  correctCount: number | null
  wrongCount: number | null
  blankCount: number | null
  selfRating: number | null
  notes: string | null
}

export interface SessionOutcome {
  breakMinutes?: number | null
  questionsSolved?: number | null
  correctCount?: number | null
  wrongCount?: number | null
  blankCount?: number | null
  selfRating?: number | null
  notes?: string | null
}

export interface ExamType {
  id: number
  name: string
  wrongsPerCorrect: number | null
  description: string | null
}

export interface ExamResult {
  subjectId: number
  subjectName: string
  subjectColor: string
  correctCount: number
  wrongCount: number
  blankCount: number
  net: number
}

export interface MockExam {
  id: number
  name: string
  examDate: string
  examTypeId: number
  examTypeName: string
  wrongsPerCorrect: number | null
  evaluation: string | null
  results: ExamResult[]
  totalCorrect: number
  totalWrong: number
  totalBlank: number
  totalNet: number
  weakTopics: { id: number; name: string; subjectId: number; subjectName: string }[]
}

export interface MockExamInput {
  name: string
  examDate: string
  examTypeId: number
  evaluation: string | null
  results: { subjectId: number; correctCount: number; wrongCount: number; blankCount: number }[]
  weakTopicIds: number[]
}

export interface Dashboard {
  targetExamYear: number
  today: string
  weeklyGoalMinutes: number
  totalMinutes: number
  thisWeekMinutes: number
  lastWeekMinutes: number
  goalPercent: number
  questionsThisWeek: number
  topicCounts: { total: number; notStarted: number; inProgress: number; completed: number; needsRevision: number }
  reviewDue: Topic[]
  todayTasks: Task[]
  lastExam: MockExam | null
  netChange: number | null
  netTrend: { examId: number; name: string; date: string; net: number }[]
  thisWeekDaily: { date: string; minutes: number }[]
  weeklyTrend: { weekStart: string; minutes: number; goalMinutes: number }[]
  upcoming: UpcomingItem[]
  nextKpss: UpcomingItem | null
}

export interface WeakTopicRecommendation {
  topicId: number
  topicName: string
  subjectId: number
  subjectName: string
  subjectColor: string
  status: TopicStatus
  score: number
  summary: string
  reasons: { code: string; text: string; weight: number }[]
  dataNotes: string[]
}

export interface WeakTopicReport {
  generatedFor: string
  examsConsidered: number
  topicsAnalyzed: number
  recommendations: WeakTopicRecommendation[]
  limitations: string[]
}

export interface TopicReview {
  id: number
  reviewedOn: string
  quality: number
  stageAfter: number
  nextReviewOn: string
  notes: string | null
}

export type EventCategory = 'KPSS' | 'UNIVERSITY_EXAM' | 'GRADUATION' | 'PROJECT_DEADLINE' | 'INTERNSHIP' | 'APPLICATION' | 'OFFICIAL_ANNOUNCEMENT' | 'OTHER'
export type VerificationStatus = 'UNVERIFIED' | 'VERIFIED'

export interface CalendarEvent {
  id: number
  title: string
  category: EventCategory
  startDate: string
  endDate: string | null
  startTime: string | null
  description: string | null
  official: boolean
  sourceUrl: string | null
  publishedOn: string | null
  verificationStatus: VerificationStatus
  verifiedOn: string | null
  daysUntil: number
}

export type CalendarEventInput = Omit<CalendarEvent, 'id' | 'daysUntil' | 'verifiedOn'> & { verifiedOn?: string | null }

export interface Milestone {
  id: number
  title: string
  targetDate: string
  description: string | null
  completedOn: string | null
  daysUntil: number
}

export interface UpcomingItem {
  kind: 'EVENT' | 'MILESTONE'
  id: number
  title: string
  category: EventCategory | 'MILESTONE'
  date: string
  endDate: string | null
  daysUntil: number
  ongoing: boolean
  official: boolean
  verificationStatus: VerificationStatus | null
}

export interface PeriodReport {
  kind: 'WEEKLY' | 'MONTHLY'
  title: string
  from: string
  toInclusive: string
  inProgress: boolean
  goalMinutes: number
  actualMinutes: number
  previousMinutes: number
  goalPercent: number
  breakdown: { label: string; start: string; minutes: number }[]
  tasksPlanned: number
  tasksDone: number
  tasksSkipped: number
  plannedMinutes: number
  questionsSolved: number
  correct: number
  wrong: number
  accuracyPercent: number | null
  previousAccuracyPercent: number | null
  subjects: { subjectId: number | null; subjectName: string; subjectColor: string; minutes: number; previousMinutes: number; correct: number; wrong: number; previousCorrect: number; previousWrong: number }[]
  completedTopics: { id: number; name: string; subjectName: string; completedOn: string }[]
  reviewsDone: number
  exams: { id: number; name: string; date: string; totalNet: number; changeFromPrevious: number | null }[]
  improving: { area: string; text: string }[]
  declining: { area: string; text: string }[]
  suggestions: string[]
  dataNotes: string[]
}

export interface AiStatus {
  enabled: boolean
  reachable: boolean
  model: string
  modelAvailable: boolean
  installedModels: string[]
  message: string
}

export interface SessionDraft {
  subjectId: number | null
  subjectName: string | null
  topicId: number | null
  topicName: string | null
  date: string
  startTime: string | null
  endTime: string | null
  breakMinutes: number
  studyType: StudyType
  questionsSolved: number | null
  correctCount: number | null
  wrongCount: number | null
  blankCount: number | null
  selfRating: number | null
  notes: string | null
  warnings: string[]
}

export interface ChatTurn { role: 'user' | 'assistant'; content: string }
export interface CoachReply { reply: string; usedTools: { name: string; label: string }[] }

// ---------------------------------------------------------------- Günün sözü
export type QuoteCategory = 'AYET' | 'SOZ' | 'ATASOZU'

export interface Quote {
  id: number
  category: QuoteCategory
  text: string
  /** Sure ve ayet no, söyleyen kişi ve yeri ya da "Atasözü" */
  source: string
  /** Hazır söz: silinemez, yalnızca kapatılabilir */
  builtin: boolean
  active: boolean
}

export interface DailyQuote {
  date: string
  /** Uygun söz yoksa (tüm türler kapalı) null */
  quote: Quote | null
}

// ---------------------------------------------------------------- Hazır konu şablonları
export interface CurriculumSubjectPreview {
  templateName: string
  questions: string
  matchedSubjectId: number | null
  matchedSubjectName: string | null
  newTopics: string[]
  alreadyExisting: number
}

export interface CurriculumPreview {
  id: string
  title: string
  note: string
  checkedOn: string
  sources: string[]
  subjects: CurriculumSubjectPreview[]
}

export interface CurriculumApplyResult {
  createdSubjects: number
  addedTopics: number
  skippedTopics: number
}

// ---------------------------------------------------------------- Otomatik yedek
export interface AutoBackupStatus {
  /** Yedeklerin yazıldığı klasörün tam yolu (ör. Google Drive) */
  dir: string
  lastFile: string | null
  lastAt: string | null
  count: number
  lastError: string | null
}

/** configured=false: henüz şifre belirlenmemiş. */
/** owner: uygulamanın sahibi (kullanıcıları yönetebilen tek hesap). */
export interface AuthStatus { authenticated: boolean; configured: boolean; username: string | null; owner: boolean }

export interface UserSummary { id: number; username: string; createdAt: string; owner: boolean }

/** Davet veya şifre yenileme kodu: yalnızca oluşturulduğunda bir kez gösterilir. */
export interface IssuedCode { code: string; expiresAt: string }
