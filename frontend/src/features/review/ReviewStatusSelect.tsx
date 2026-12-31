import { useEffect, useRef } from 'react'

import { Alert } from '@/components/ui/alert'
import { Card } from '@/components/ui/card'
import { Label } from '@/components/ui/label'
import { useSessionContext } from '@/features/auth/session'
import {
  REVIEW_STATUS_LABELS,
  type ReviewStatus,
  useChangeStatus,
} from '@/features/review/savedReviews'
import { describeError } from '@/lib/api'

interface ReviewStatusSelectProps {
  accountId: number
  reviewId: string
  /** The stored status. It is shown again if a change fails. */
  status: ReviewStatus
}

export function ReviewStatusSelect({ accountId, reviewId, status }: ReviewStatusSelectProps) {
  const change = useChangeStatus(accountId, reviewId)
  const { showNotice } = useSessionContext()
  const select = useRef<HTMLSelectElement>(null)
  const changed = change.isSuccess || change.isError

  // Locking the control takes the keyboard focus away, so give it back unless the user has moved on.
  useEffect(() => {
    if (changed && document.activeElement === document.body) {
      select.current?.focus()
    }
  }, [changed])

  return (
    <Card className="flex w-full shrink-0 flex-col gap-2 md:w-80">
      <div className="flex items-center justify-between gap-3">
        <Label htmlFor="review-status">Review status</Label>
        <p role="status" className="text-sm leading-none text-muted-foreground">
          {change.isPending && 'Saving the status…'}
          {change.isSuccess && 'Status saved.'}
        </p>
      </div>
      <select
        ref={select}
        id="review-status"
        value={change.isPending ? change.variables : status}
        disabled={change.isPending}
        onChange={(event) =>
          change.mutate(event.target.value as ReviewStatus, { onSuccess: () => showNotice(null) })
        }
        className="h-11 w-full rounded-lg border border-input bg-card px-3 font-medium lg:text-lg focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-ring disabled:opacity-50"
      >
        {Object.entries(REVIEW_STATUS_LABELS).map(([value, label]) => (
          <option key={value} value={value}>
            {label}
          </option>
        ))}
      </select>
      {change.isError && (
        <Alert variant="destructive" role="alert">
          The status was not changed. {describeError(change.error)}
        </Alert>
      )}
    </Card>
  )
}
