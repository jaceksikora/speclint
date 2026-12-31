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
import type { Finding, Review, RuleResult, RuleStatus, Severity } from '@/features/review/review'
import { cn } from '@/lib/utils'

const SEVERITY_LABELS: Record<Severity, string> = { HIGH: 'High', MEDIUM: 'Medium', LOW: 'Low' }

const SEVERITY_BADGES: Record<Severity, ComponentProps<typeof Badge>['variant']> = {
  HIGH: 'destructive',
  MEDIUM: 'warning',
  LOW: 'secondary',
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

/** AI text is always rendered as plain text, never as HTML. */
export function ReviewResult({ review, saveStatus }: { review: Review; saveStatus?: ReactNode }) {
  // A saved review can be open while the form is hidden with its own result.
  const headingId = useId()
  const breakdownId = useId()

  return (
    <section aria-labelledby={headingId} className="flex flex-col gap-8 border-t pt-8">
      <div className="flex flex-col gap-3">
        <h2 id={headingId} className="text-xl font-semibold tracking-tight">
          Review result
        </h2>
        <Card className="flex flex-col gap-4 sm:p-6">
          <dl className="grid grid-cols-2 gap-x-6 gap-y-4 sm:flex sm:items-end sm:gap-x-10">
            <Metric label="Score" value={`${review.score} / 100`} prominent />
            <Metric label="Total findings" value={review.totalFindings} />
            <Metric
              label="Applicable rules"
              value={`${review.applicableRules} of ${review.rules.length}`}
            />
          </dl>
          <p className="text-sm text-muted-foreground">
            A score of 100 only means that no violations were detected. It doesn't certify that a
            story is ready.
          </p>
        </Card>
        {saveStatus}
      </div>

      <div className="flex flex-col gap-3">
        <h3 className="font-semibold">Findings</h3>
        {review.findings.length === 0 ? (
          <Alert variant="success">No violations were detected.</Alert>
        ) : (
          <ul className="flex flex-col gap-3">
            {review.findings.map((finding, index) => (
              // The list never changes after it arrives, so its order identifies each finding.
              <FindingItem key={index} finding={finding} />
            ))}
          </ul>
        )}
      </div>

      <div className="flex flex-col gap-3">
        <h3 id={breakdownId} className="font-semibold">
          Score breakdown
        </h3>
        <Card className="p-0 sm:p-2">
          {/* Smaller text on narrow screens, so that all five columns fit without scrolling. */}
          <Table aria-labelledby={breakdownId} className="text-xs sm:text-sm">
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

interface MetricProps {
  label: string
  value: string | number
  prominent?: boolean
}

function Metric({ label, value, prominent = false }: MetricProps) {
  return (
    <div className={prominent ? 'col-span-2' : undefined}>
      <dt className="text-sm text-muted-foreground">{label}</dt>
      <dd
        className={cn(
          'font-semibold tabular-nums',
          prominent ? 'text-5xl tracking-tight' : 'text-xl',
        )}
      >
        {value}
      </dd>
    </div>
  )
}

function FindingItem({ finding }: { finding: Finding }) {
  return (
    <Card asChild className="flex flex-col gap-3 text-sm wrap-break-word">
      <li>
        <div className="flex flex-wrap items-center gap-2">
          <Badge variant={SEVERITY_BADGES[finding.severity]}>
            {SEVERITY_LABELS[finding.severity]}
          </Badge>
          <h4 className="min-w-0 font-medium">
            {finding.ruleId} {finding.ruleTitle}
          </h4>
        </div>
        <p>{finding.explanation}</p>
        <p className="rounded-md bg-muted p-3">
          <span className="font-medium">Recommendation:</span> {finding.recommendation}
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
