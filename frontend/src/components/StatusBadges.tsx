import type { TaskStatus, TopicStatus, Priority } from '../api/types'
import { PRIORITY_LABEL, TASK_STATUS_LABEL, TOPIC_STATUS_LABEL } from '../lib/format'
import { Badge, type Tone } from './ui'

const TOPIC_TONE: Record<TopicStatus, Tone> = { NOT_STARTED: 'gray', IN_PROGRESS: 'blue', COMPLETED: 'green', NEEDS_REVISION: 'amber' }
const TASK_TONE: Record<TaskStatus, Tone> = { PLANNED: 'blue', DONE: 'green', SKIPPED: 'gray', CARRIED_OVER: 'violet' }
const PRIORITY_TONE: Record<Priority, Tone> = { LOW: 'gray', MEDIUM: 'blue', HIGH: 'red' }

export const TopicStatusBadge = ({ s }: { s: TopicStatus }) => <Badge tone={TOPIC_TONE[s]}>{TOPIC_STATUS_LABEL[s]}</Badge>
export const TaskStatusBadge = ({ s }: { s: TaskStatus }) => <Badge tone={TASK_TONE[s]}>{TASK_STATUS_LABEL[s]}</Badge>
export const PriorityBadge = ({ p }: { p: Priority }) => <Badge tone={PRIORITY_TONE[p]}>{PRIORITY_LABEL[p]}</Badge>

export function SubjectDot({ color }: { color: string | null | undefined }) {
  return <span className="inline-block h-2.5 w-2.5 shrink-0 rounded-full" style={{ backgroundColor: color ?? '#94a3b8' }} aria-hidden />
}
