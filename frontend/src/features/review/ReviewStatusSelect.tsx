import { useEffect, useRef } from 'react'

import { Alert } from '@/components/ui/alert'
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
    <div className="flex flex-col items-start gap-2">
      <Label htmlFor="review-status">Review status</Label>
      <select
        ref={select}
        id="review-status"
        value={change.isPending ? change.variables : status}
        disabled={change.isPending}
        onChange={(event) =>
          change.mutate(event.target.value as ReviewStatus, { onSuccess: () => showNotice(null) })
        }
        className="h-9 rounded-lg border border-input bg-card px-3 text-sm focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-ring disabled:opacity-50"
      >
        {Object.entries(REVIEW_STATUS_LABELS).map(([value, label]) => (
          <option key={value} value={value}>
            {label}
          </option>
        ))}
      </select>
      <p role="status" className="text-sm text-muted-foreground">
        {change.isPending && 'Saving the status…'}
        {change.isSuccess && 'Status saved.'}
      </p>
      {change.isError && (
        <Alert variant="destructive" role="alert">
          The status was not changed. {describeError(change.error)}
        </Alert>
      )}
    </div>
  )
}
