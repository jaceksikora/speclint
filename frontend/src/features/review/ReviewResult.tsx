import { type ReactNode, useId } from 'react'

import { Badge } from '@/components/ui/badge'
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from '@/components/ui/table'
import type { Finding, Review, RuleResult, RuleStatus, Severity } from '@/features/review/review'

const SEVERITY_LABELS: Record<Severity, string> = { HIGH: 'High', MEDIUM: 'Medium', LOW: 'Low' }

const STATUS_LABELS: Record<RuleStatus, string> = {
  PASSED: 'Passed',
  FAILED: 'Failed',
  NOT_APPLICABLE: 'Not applicable',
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
        {saveStatus}
        <dl className="flex flex-wrap gap-x-10 gap-y-4">
          <Metric label="Score" value={`${review.score} / 100`} />
          <Metric label="Total findings" value={review.totalFindings} />
          <Metric label="Applicable rules" value={`${review.applicableRules} of ${review.rules.length}`} />
        </dl>
        <p className="text-sm text-muted-foreground">
          A score of 100 only means that no violations were detected. It doesn't certify that a story
          is ready.
        </p>
      </div>

      <div className="flex flex-col gap-3">
        <h3 className="font-semibold">Findings</h3>
        {review.findings.length === 0 ? (
          <p className="text-sm">No violations were detected.</p>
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
        <Table aria-labelledby={breakdownId}>
          <TableHeader>
            <TableRow>
              <TableHead>Rule</TableHead>
              <TableHead>Severity</TableHead>
              <TableHead>Status</TableHead>
              <TableHead className="text-right">Penalty</TableHead>
              <TableHead className="text-right">Findings</TableHead>
            </TableRow>
          </TableHeader>
          <TableBody>
            {review.rules.map((rule) => (
              <RuleRow key={rule.ruleId} rule={rule} />
            ))}
          </TableBody>
        </Table>
      </div>
    </section>
  )
}

function Metric({ label, value }: { label: string; value: string | number }) {
  return (
    <div>
      <dt className="text-sm text-muted-foreground">{label}</dt>
      <dd className="text-2xl font-semibold tabular-nums">{value}</dd>
    </div>
  )
}

function FindingItem({ finding }: { finding: Finding }) {
  return (
    <li className="flex flex-col gap-2 rounded-lg border p-4 text-sm">
      <div className="flex flex-wrap items-center gap-2">
        <Badge variant={finding.severity === 'HIGH' ? 'destructive' : 'secondary'}>
          {SEVERITY_LABELS[finding.severity]}
        </Badge>
        <h4 className="font-medium">
          {finding.ruleId} {finding.ruleTitle}
        </h4>
      </div>
      <p>{finding.explanation}</p>
      <p>
        <span className="font-medium">Recommendation:</span> {finding.recommendation}
      </p>
    </li>
  )
}

function RuleRow({ rule }: { rule: RuleResult }) {
  return (
    <TableRow>
      <TableHead scope="row" className="h-auto py-2 font-normal whitespace-normal">
        {rule.ruleId} {rule.ruleTitle}
      </TableHead>
      <TableCell>{SEVERITY_LABELS[rule.severity]}</TableCell>
      <TableCell className={rule.status === 'FAILED' ? 'font-medium text-destructive' : undefined}>
        {STATUS_LABELS[rule.status]}
      </TableCell>
      <TableCell className="text-right tabular-nums">{rule.penalty}</TableCell>
      <TableCell className="text-right tabular-nums">{rule.findingCount}</TableCell>
    </TableRow>
  )
}
