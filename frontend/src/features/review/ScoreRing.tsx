import { cn } from '@/lib/utils'

const RADIUS = 52
const STROKE = 11
/** How far a rounded line end reaches beyond the line, as a percentage of the circle. */
const CAP = (STROKE / 2 / (2 * Math.PI * RADIUS)) * 100

/** Decorative. The page must also give the score as text. */
export function ScoreRing({ score, className }: { score: number; className?: string }) {
  return (
    <div aria-hidden="true" className={cn('relative size-34 shrink-0', className)}>
      <svg viewBox="0 0 120 120" className="size-full -rotate-90 fill-none">
        <circle cx="60" cy="60" r={RADIUS} strokeWidth={STROKE} className="stroke-border/60" />
        {/* No arc at 0, because its rounded ends would still draw a dot. */}
        {score > 0 && (
          <circle
            cx="60"
            cy="60"
            r={RADIUS}
            strokeWidth={STROKE}
            strokeLinecap="round"
            className="stroke-score"
            // The rounded ends are part of the shown length, so 95 doesn't look like 100.
            {...(score < 100 && {
              pathLength: 100,
              strokeDasharray: `${Math.max(score - 2 * CAP, 0.01)} 100`,
              strokeDashoffset: -CAP,
            })}
          />
        )}
      </svg>
      <span className="absolute inset-0 flex items-center justify-center text-5xl font-semibold tracking-tight tabular-nums">
        {score}
      </span>
    </div>
  )
}
