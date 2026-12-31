import { Lightbulb } from 'lucide-react'
import { type ComponentProps, type ReactNode, useId } from 'react'

import { Alert } from '@/components/ui/alert'
import { Badge } from '@/components/ui/badge'
import { Card } from '@/components/ui/card'
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from '@/components/ui/table'
import { ScoreRing } from '@/features/review/ScoreRing'
import type { Finding, Review, RuleResult, RuleStatus, Severity } from '@/features/review/review'
import { cn } from '@/lib/utils'

const SEVERITY_LABELS: Record<Severity, string> = { HIGH: 'High', MEDIUM: 'Medium', LOW: 'Low' }

const SEVERITY_BADGES: Record<Severity, ComponentProps<typeof Badge>['variant']> = {
  HIGH: 'high',
  MEDIUM: 'medium',
  LOW: 'low',
}

const STATUS_LABELS: Record<RuleStatus, string> = {
  PASSED: 'Passed',
  FAILED: 'Failed',
  NOT_APPLICABLE: 'Not applicable',
}

const STATUS_STYLES: Record<RuleStatus, string | undefined> = {
  PASSED: undefined,
  FAILED: 'font-medium text-destructive',
  NOT_APPLICABLE: 'text-muted-foreground',
}

interface ReviewResultProps {
  review: Review
  saveStatus?: ReactNode
  /** Hides the heading only visually, on a page that already has its own. */
  hideHeading?: boolean
}

/** AI text is always rendered as plain text, never as HTML. */
export function ReviewResult({ review, saveStatus, hideHeading = false }: ReviewResultProps) {
  // A saved review can be open while the form is hidden with its own result.
  const headingId = useId()
  const breakdownId = useId()

  return (
    <section aria-labelledby={headingId} className="flex flex-col gap-8 lg:gap-10">
      <div className="flex flex-col gap-4">
        <h2
          id={headingId}
          className={hideHeading ? 'sr-only' : 'text-2xl font-semibold tracking-tight lg:text-3xl roomy:text-4xl'}
        >
          Review result
        </h2>
        <Card className="flex flex-col gap-5 sm:p-6">
          <dl className="grid grid-cols-2 gap-y-6 sm:grid-cols-[auto_1fr_1fr] sm:items-center sm:gap-x-6 lg:grid-cols-3 lg:gap-x-0">
            <div className="col-span-2 grid grid-cols-[auto_1fr] gap-x-6 sm:col-span-1 lg:justify-self-center">
              <dt className="col-start-2 row-start-2 font-mono text-sm lg:text-lg roomy:text-xl">Score</dt>
              <dd className="contents">
                <span className="sr-only">{`${review.score} / 100`}</span>
                <ScoreRing score={review.score} className="col-start-1 row-span-2 row-start-1" />
                <span
                  aria-hidden="true"
                  className="col-start-2 row-start-1 self-end text-3xl whitespace-nowrap roomy:text-4xl"
                >
                  / 100
                </span>
              </dd>
            </div>
            <Metric label="Total findings" value={review.totalFindings} />
            <Metric
              label="Applicable rules"
              value={`${review.applicableRules} of ${review.rules.length}`}
            />
          </dl>
          <p className="text-sm text-muted-foreground lg:text-base">
            A score of 100 only means that no violations were detected. It doesn't certify that a
            story is ready.
          </p>
        </Card>
        {saveStatus}
      </div>

      <div className="flex flex-col gap-3">
        <h3 className="text-2xl font-semibold tracking-tight lg:text-3xl roomy:text-4xl">Findings</h3>
        {review.findings.length === 0 ? (
          <Alert variant="success">No violations were detected.</Alert>
        ) : (
          <ul className="flex flex-col gap-4 lg:gap-6">
            {review.findings.map((finding, index) => (
              // The list never changes after it arrives, so its order identifies each finding.
              <FindingItem key={index} finding={finding} />
            ))}
          </ul>
        )}
      </div>

      <div className="flex flex-col gap-3">
        <h3
          id={breakdownId}
          className="text-2xl font-semibold tracking-tight lg:text-3xl roomy:text-4xl"
        >
          Score breakdown
        </h3>
        <Card className="p-0 sm:p-4">
          {/* Smaller text on narrow screens, so that all five columns fit without scrolling. */}
          <Table aria-labelledby={breakdownId} className="text-xs sm:text-sm lg:text-base">
            <TableHeader>
              <TableRow>
                <TableHead className="pl-2">Rule</TableHead>
                <TableHead>Severity</TableHead>
                <TableHead>Status</TableHead>
                <TableHead className="text-right">Penalty</TableHead>
                <TableHead className="pr-2 text-right">Findings</TableHead>
              </TableRow>
            </TableHeader>
            <TableBody>
              {review.rules.map((rule) => (
                <RuleRow key={rule.ruleId} rule={rule} />
              ))}
            </TableBody>
          </Table>
        </Card>
      </div>
    </section>
  )
}

function Metric({ label, value }: { label: string; value: string | number }) {
  return (
    <div className="sm:border-l sm:border-highlight/50 sm:py-2 sm:pl-6 lg:pl-20">
      <dt className="font-mono text-sm lg:text-lg roomy:text-xl">{label}</dt>
      <dd className="text-3xl font-semibold tabular-nums lg:mt-1 lg:text-5xl">{value}</dd>
    </div>
  )
}

function FindingItem({ finding }: { finding: Finding }) {
  return (
    <Card
      asChild
      className="flex flex-col gap-3 border-border bg-popover wrap-break-word sm:px-6 lg:px-9 lg:py-6 lg:text-xl roomy:text-2xl"
    >
      <li>
        <div className="flex flex-wrap items-center gap-x-4 gap-y-2 lg:gap-x-8">
          <Badge variant={SEVERITY_BADGES[finding.severity]} className="lg:h-9 lg:px-6 lg:text-lg roomy:px-7 roomy:text-xl">
            {SEVERITY_LABELS[finding.severity]}
          </Badge>
          <h4 className="min-w-0 text-lg font-semibold lg:text-2xl roomy:text-3xl">
            <span className="mr-2 font-mono text-sm font-normal lg:mr-8 lg:text-xl">
              {finding.ruleId}
            </span>{' '}
            {finding.ruleTitle}
          </h4>
        </div>
        <p className="max-w-5xl roomy:max-w-6xl">{finding.explanation}</p>
        <p className="flex max-w-5xl roomy:max-w-6xl flex-wrap gap-x-3 gap-y-1 sm:flex-nowrap lg:gap-x-5">
          <Lightbulb
            aria-hidden="true"
            className="mt-0.5 size-5 shrink-0 text-highlight lg:size-7 lg:mt-0"
          />
          <span className="font-semibold text-highlight">Recommendation:</span>{' '}
          <span className="min-w-0">{finding.recommendation}</span>
        </p>
      </li>
    </Card>
  )
}

function RuleRow({ rule }: { rule: RuleResult }) {
  return (
    <TableRow>
      <TableHead scope="row" className="h-auto py-2 pl-2 font-normal whitespace-normal">
        {rule.ruleId} {rule.ruleTitle}
      </TableHead>
      <TableCell>{SEVERITY_LABELS[rule.severity]}</TableCell>
      <TableCell className={cn('whitespace-normal', STATUS_STYLES[rule.status])}>
        {STATUS_LABELS[rule.status]}
      </TableCell>
      <TableCell className="text-right tabular-nums">{rule.penalty}</TableCell>
      <TableCell className="pr-2 text-right tabular-nums">{rule.findingCount}</TableCell>
    </TableRow>
  )
}
