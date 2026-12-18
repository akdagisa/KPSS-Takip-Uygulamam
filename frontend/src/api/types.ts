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
