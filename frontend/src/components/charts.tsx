import {
  Bar, BarChart, CartesianGrid, Legend, Line, LineChart, ReferenceLine, ResponsiveContainer, Tooltip, XAxis, YAxis,
} from 'recharts'
import type { ReactNode } from 'react'
import { formatMinutes, formatNet } from '../lib/format'

// Renkler CSS değişkenlerinden gelir (index.css): açık/koyu tema için ayrı doğrulanmış adımlar.
const C1 = 'var(--chart-1)'
const C2 = 'var(--chart-2)'
const GOAL = 'var(--chart-goal)'
const GRID = 'var(--chart-grid)'
const AXIS = 'var(--chart-axis)'

const axisProps = { stroke: AXIS, tick: { fill: AXIS, fontSize: 12 }, tickLine: false, axisLine: false } as const

function TooltipBox({ title, rows }: { title: ReactNode; rows: { label: string; value: string; color?: string }[] }) {
  return (
    <div className="rounded-lg border border-slate-200 bg-white px-3 py-2 text-xs shadow-md dark:border-slate-700 dark:bg-slate-900">
      <div className="mb-1 font-medium text-slate-700 dark:text-slate-200">{title}</div>
      {rows.map((r) => (
        <div key={r.label} className="flex items-center gap-2 text-slate-600 dark:text-slate-300">
          {r.color && <span className="h-2 w-2 rounded-full" style={{ background: r.color }} />}
          <span>{r.label}:</span><span className="font-medium tabular-nums text-slate-900 dark:text-slate-100">{r.value}</span>
        </div>
      ))}
    </div>
  )
}

/** Tek seri dakika grafiği + hedef çizgisi (ör. günlük veya haftalık süre). */
export function MinutesBarChart({ data, goal, goalLabel, height = 220 }: {
  data: { label: string; tooltip: string; minutes: number }[]; goal?: number; goalLabel?: string; height?: number
}) {
  return (
    <>
    <ResponsiveContainer width="100%" height={height}>
      <BarChart data={data} margin={{ top: 8, right: 8, left: -4, bottom: 0 }}>
        <CartesianGrid vertical={false} stroke={GRID} />
        <XAxis dataKey="label" {...axisProps} />
        <YAxis {...axisProps} tickFormatter={(v: number) => `${(v / 60).toLocaleString('tr-TR', { maximumFractionDigits: 1 })} sa`} />
        <Tooltip
          cursor={{ fill: 'var(--chart-grid)', opacity: 0.4 }}
          content={({ active, payload }) => active && payload?.length ? (
            <TooltipBox title={(payload[0].payload as { tooltip: string }).tooltip}
              rows={[{ label: 'Çalışma', value: formatMinutes(payload[0].value as number), color: C1 },
                ...(goal ? [{ label: goalLabel ?? 'Hedef', value: formatMinutes(goal) }] : [])]} />
          ) : null}
        />
        {goal ? <ReferenceLine y={goal} stroke={GOAL} strokeDasharray="4 4" /> : null}
        <Bar isAnimationActive={false} dataKey="minutes" fill={C1} radius={[4, 4, 0, 0]} maxBarSize={40} />
      </BarChart>
    </ResponsiveContainer>
    {goal ? (
      <div className="mt-2 flex items-center gap-2 text-xs text-slate-500">
        <span className="inline-block w-5 border-t-2 border-dashed" style={{ borderColor: GOAL }} />
        {goalLabel ?? 'Hedef'}: {formatMinutes(goal)}
      </div>
    ) : null}
    </>
  )
}

/** Deneme toplam net trendi. */
export function NetTrendChart({ data, height = 220 }: { data: { label: string; tooltip: string; net: number }[]; height?: number }) {
  return (
    <ResponsiveContainer width="100%" height={height}>
      <LineChart data={data} margin={{ top: 8, right: 12, left: -12, bottom: 0 }}>
        <CartesianGrid vertical={false} stroke={GRID} />
        <XAxis dataKey="label" {...axisProps} />
        <YAxis {...axisProps} allowDecimals={false} />
        <Tooltip
          cursor={{ stroke: AXIS, strokeDasharray: '3 3' }}
          content={({ active, payload }) => active && payload?.length ? (
            <TooltipBox title={(payload[0].payload as { tooltip: string }).tooltip}
              rows={[{ label: 'Toplam net', value: formatNet(payload[0].value as number), color: C1 }]} />
          ) : null}
        />
        <Line isAnimationActive={false} type="monotone" dataKey="net" stroke={C1} strokeWidth={2} dot={{ r: 4, fill: C1, stroke: 'var(--chart-surface)', strokeWidth: 2 }} activeDot={{ r: 6 }} />
      </LineChart>
    </ResponsiveContainer>
  )
}

/** Ders bazında iki dönem karşılaştırması (iki seri, lejantlı). Varsayılan: son deneme vs önceki deneme neti. */
export function SubjectCompareChart({ data, height = 260, format = formatNet, lastLabel = 'Son deneme', previousLabel = 'Önceki deneme', yTick }: {
  data: { subject: string; last: number; previous: number | null }[]; height?: number
  format?: (n: number) => string; lastLabel?: string; previousLabel?: string
  /** Y ekseni etiket biçimi (ör. dakikayı saate çevirmek için). */
  yTick?: (n: number) => string
}) {
  const hasPrev = data.some((d) => d.previous != null)
  return (
    <ResponsiveContainer width="100%" height={height}>
      <BarChart data={data} margin={{ top: 8, right: 8, left: -12, bottom: 0 }} barGap={2}>
        <CartesianGrid vertical={false} stroke={GRID} />
        <XAxis dataKey="subject" {...axisProps} interval={0} />
        <YAxis {...axisProps} tickFormatter={yTick} />
        <Tooltip
          cursor={{ fill: 'var(--chart-grid)', opacity: 0.4 }}
          content={({ active, payload, label }) => active && payload?.length ? (
            <TooltipBox title={label}
              rows={payload.map((p) => ({ label: p.name as string, value: format(p.value as number), color: p.color }))} />
          ) : null}
        />
        {hasPrev && <Legend wrapperStyle={{ fontSize: 12, color: AXIS }} iconType="circle" iconSize={8} />}
        {hasPrev && <Bar isAnimationActive={false} dataKey="previous" name={previousLabel} fill={C2} radius={[4, 4, 0, 0]} maxBarSize={28} />}
        <Bar isAnimationActive={false} dataKey="last" name={lastLabel} fill={C1} radius={[4, 4, 0, 0]} maxBarSize={28} />
      </BarChart>
    </ResponsiveContainer>
  )
}
