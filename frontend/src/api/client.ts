import type {
  Dashboard, ExamType, MockExam, MockExamInput, Session, SessionOutcome, Settings,
  StudyType, Subject, Task, TaskInput, TaskStatus, Topic, TopicInput, TopicReview, WeakTopicReport,
  CalendarEvent, CalendarEventInput, Milestone, PeriodReport, UpcomingItem,
  AiStatus, ChatTurn, CoachReply, SessionDraft,
  DailyQuote, Quote, QuoteCategory, CurriculumApplyResult, CurriculumPreview, AutoBackupStatus, AuthStatus, IssuedCode, UserSummary,
} from './types'

/** Backend'in döndürdüğü RFC 7807 ProblemDetail'i taşıyan hata. */
export class ApiError extends Error {
  status: number
  fieldErrors: Record<string, string>

  constructor(status: number, message: string, fieldErrors: Record<string, string> = {}) {
    super(message)
    this.status = status
    this.fieldErrors = fieldErrors
  }
}

/** Oturum yokken gelen her 401'de yayınlanır; AuthGate giriş ekranını açar. */
export const AUTH_EXPIRED_EVENT = 'kpss-auth-expired'

async function request<T>(method: string, url: string, body?: unknown): Promise<T> {
  let res: Response
  try {
    res = await fetch('/api' + url, {
      method,
      headers: body !== undefined ? { 'Content-Type': 'application/json' } : undefined,
      body: body !== undefined ? JSON.stringify(body) : undefined,
    })
  } catch {
    throw new ApiError(0, 'Sunucuya ulaşılamadı. İnternet bağlantını ve uygulamanın açık olduğunu kontrol et.')
  }
  if (res.status === 204) return undefined as T
  const text = await res.text()
  const data = text ? JSON.parse(text) : undefined
  if (!res.ok) {
    if (res.status === 401 && url !== '/auth/login') window.dispatchEvent(new Event(AUTH_EXPIRED_EVENT))
    const errors = (data?.errors ?? {}) as Record<string, string>
    const detail = data?.detail ?? `İstek başarısız (${res.status})`
    const fields = Object.entries(errors).map(([k, v]) => `${k}: ${v}`).join(', ')
    throw new ApiError(res.status, fields ? `${detail} ${fields}` : detail, errors)
  }
  return data as T
}

const get = <T,>(url: string) => request<T>('GET', url)
const post = <T,>(url: string, body: unknown) => request<T>('POST', url, body)
const put = <T,>(url: string, body: unknown) => request<T>('PUT', url, body)
const patch = <T,>(url: string, body: unknown) => request<T>('PATCH', url, body)
const del = (url: string) => request<void>('DELETE', url)

export const api = {
  authStatus: () => get<AuthStatus>('/auth/status'),
  login: (username: string, password: string) => post<AuthStatus>('/auth/login', { username, password }),
  logout: () => post<void>('/auth/logout', {}),
  logoutAll: () => post<void>('/auth/logout-all', {}),
  register: (code: string, username: string, password: string) => post<AuthStatus>('/auth/register', { code, username, password }),
  resetPassword: (code: string, password: string) => post<AuthStatus>('/auth/reset-password', { code, password }),
  changePassword: (currentPassword: string, newPassword: string) => post<void>('/auth/change-password', { currentPassword, newPassword }),

  users: () => get<UserSummary[]>('/users'),
  createInvite: () => post<IssuedCode>('/users/invites', {}),
  createResetCode: (id: number) => post<IssuedCode>(`/users/${id}/reset-code`, {}),
  deleteUser: (id: number) => del(`/users/${id}`),

  dashboard: () => get<Dashboard>('/dashboard'),

  settings: () => get<Settings>('/settings'),
  updateSettings: (s: Settings) => put<Settings>('/settings', s),

  subjects: () => get<Subject[]>('/subjects'),
  createSubject: (s: { name: string; color: string }) => post<Subject>('/subjects', s),
  updateSubject: (id: number, s: { name: string; color: string }) => put<Subject>(`/subjects/${id}`, s),
  deleteSubject: (id: number) => del(`/subjects/${id}`),

  topics: (subjectId?: number) => get<Topic[]>(subjectId ? `/topics?subjectId=${subjectId}` : '/topics'),
  createTopic: (subjectId: number, t: TopicInput) => post<Topic>(`/subjects/${subjectId}/topics`, t),
  updateTopic: (id: number, t: TopicInput) => put<Topic>(`/topics/${id}`, t),
  deleteTopic: (id: number) => del(`/topics/${id}`),
  /** quality: 2 = Zor, 3 = Orta, 5 = Kolay */
  reviewTopic: (id: number, quality: number) => post<Topic>(`/topics/${id}/reviews`, { quality }),
  topicReviews: (id: number) => get<TopicReview[]>(`/topics/${id}/reviews`),

  weakTopics: () => get<WeakTopicReport>('/analysis/weak-topics'),

  events: (from: string, to: string) => get<CalendarEvent[]>(`/calendar/events?from=${from}&to=${to}`),
  createEvent: (e: CalendarEventInput) => post<CalendarEvent>('/calendar/events', e),
  updateEvent: (id: number, e: CalendarEventInput) => put<CalendarEvent>(`/calendar/events/${id}`, e),
  deleteEvent: (id: number) => del(`/calendar/events/${id}`),
  upcoming: (days = 90, limit = 12) => get<UpcomingItem[]>(`/calendar/upcoming?days=${days}&limit=${limit}`),
  milestones: () => get<Milestone[]>('/milestones'),
  createMilestone: (m: { title: string; targetDate: string; description: string | null }) => post<Milestone>('/milestones', m),
  updateMilestone: (id: number, m: { title: string; targetDate: string; description: string | null }) => put<Milestone>(`/milestones/${id}`, m),
  completeMilestone: (id: number, completed: boolean) => patch<Milestone>(`/milestones/${id}/complete`, { completed }),
  deleteMilestone: (id: number) => del(`/milestones/${id}`),

  curriculumPreview: (id: string) => get<CurriculumPreview>(`/curriculum-templates/${id}/preview`),
  applyCurriculum: (id: string, createMissingSubjects: boolean) =>
    post<CurriculumApplyResult>(`/curriculum-templates/${id}/apply`, { createMissingSubjects }),

  quoteToday: () => get<DailyQuote>('/quotes/today'),
  quotes: () => get<Quote[]>('/quotes'),
  createQuote: (q: { category: QuoteCategory; text: string; source: string }) => post<Quote>('/quotes', q),
  setQuoteActive: (id: number, active: boolean) => patch<Quote>(`/quotes/${id}`, { active }),
  deleteQuote: (id: number) => del(`/quotes/${id}`),
  quoteCategories: () => get<{ categories: QuoteCategory[] }>('/quotes/categories'),
  updateQuoteCategories: (categories: QuoteCategory[]) => put<{ categories: QuoteCategory[] }>('/quotes/categories', { categories }),

  aiStatus: () => get<AiStatus>('/ai/status'),
  quickLog: (text: string) => post<SessionDraft>('/ai/quick-log', { text }),
  coach: (messages: ChatTurn[]) => post<CoachReply>('/ai/coach', { messages }),

  autoBackupStatus: () => get<AutoBackupStatus | undefined>('/backup/auto'),
  runAutoBackup: () => post<AutoBackupStatus>('/backup/auto/run', {}),
  exportBackup: () => get<Record<string, unknown>>('/export/backup'),
  restoreBackup: (file: unknown) => post<{ restored: Record<string, number> }>('/import/backup?confirm=REPLACE_ALL', file),

  weeklyReport: (date?: string) => get<PeriodReport>(`/reports/weekly${date ? `?date=${date}` : ''}`),
  monthlyReport: (month?: string) => get<PeriodReport>(`/reports/monthly${month ? `?month=${month}` : ''}`),

  tasks: (from: string, to: string) => get<Task[]>(`/tasks?from=${from}&to=${to}`),
  createTask: (t: TaskInput) => post<Task>('/tasks', t),
  updateTask: (id: number, t: TaskInput) => put<Task>(`/tasks/${id}`, t),
  setTaskStatus: (id: number, status: TaskStatus) => patch<Task>(`/tasks/${id}/status`, { status }),
  carryOver: (id: number, targetDate: string) => post<Task>(`/tasks/${id}/carry-over`, { targetDate }),
  deleteTask: (id: number) => del(`/tasks/${id}`),

  sessions: (from: string, to: string) =>
    get<Session[]>(`/sessions?from=${encodeURIComponent(from)}&to=${encodeURIComponent(to)}`),
  createSession: (s: {
    clientRequestId: string; subjectId: number | null; topicId: number | null; taskId?: number | null
    startedAt: string; endedAt: string; studyType: StudyType; markTaskDone?: boolean
  } & SessionOutcome) => post<Session>('/sessions', s),
  updateSession: (id: number, s: {
    subjectId: number | null; topicId: number | null; startedAt: string; endedAt: string; studyType: StudyType
  } & SessionOutcome) => put<Session>(`/sessions/${id}`, s),
  deleteSession: (id: number) => del(`/sessions/${id}`),
  activeTimer: () => get<Session | undefined>('/sessions/timer/active'),
  startTimer: (s: { clientRequestId: string; subjectId: number | null; topicId: number | null; taskId?: number | null; studyType: StudyType }) =>
    post<Session>('/sessions/timer/start', s),
  stopTimer: (id: number, o: SessionOutcome & { markTaskDone?: boolean }) => post<Session>(`/sessions/${id}/stop`, o),

  examTypes: () => get<ExamType[]>('/exam-types'),
  createExamType: (t: Omit<ExamType, 'id'>) => post<ExamType>('/exam-types', t),
  updateExamType: (id: number, t: Omit<ExamType, 'id'>) => put<ExamType>(`/exam-types/${id}`, t),
  deleteExamType: (id: number) => del(`/exam-types/${id}`),

  mockExams: () => get<MockExam[]>('/mock-exams'),
  createMockExam: (e: MockExamInput) => post<MockExam>('/mock-exams', e),
  updateMockExam: (id: number, e: MockExamInput) => put<MockExam>(`/mock-exams/${id}`, e),
  deleteMockExam: (id: number) => del(`/mock-exams/${id}`),
}
