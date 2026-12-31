import { useQueryClient } from '@tanstack/react-query'
import { useEffect, useRef, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router'

import { useCurrentUser } from '@/features/auth/session'
import { DeleteReview } from '@/features/review/DeleteReview'
import { LoadError } from '@/features/review/LoadError'
import { ReviewResult } from '@/features/review/ReviewResult'
import { ReviewStatusSelect } from '@/features/review/ReviewStatusSelect'
import { formatDate, forgetReview, useDeletedReviews, useSavedReview } from '@/features/review/savedReviews'
import { ApiError } from '@/lib/api'

export function SavedReviewPage() {
  const { data: user } = useCurrentUser()
  const { id = '' } = useParams()
  return user && <OpenedReview key={`${user.accountId}/${id}`} accountId={user.accountId} id={id} />
}

function OpenedReview({ accountId, id }: { accountId: number; id: string }) {
  const { data: review, error: loadError, isPending, refetch } = useSavedReview(accountId, id)
  const [deleteOpen, setDeleteOpen] = useState(false)
  const queryClient = useQueryClient()
  const navigate = useNavigate()
  const deleted = useRef(false)
  // A failed background reload must not remove the dialog, or the user couldn't retry the deletion.
  const error = deleteOpen ? null : loadError
  const wasDeleted = useDeletedReviews(accountId).includes(id)
  const notFound = wasDeleted || (loadError instanceof ApiError && loadError.status === 404)

  useEffect(() => {
    if (notFound) {
      deleted.current = true
    }
  }, [notFound])

  useEffect(
    () => () => {
      // Not earlier, because this page would load the deleted review again.
      if (deleted.current) {
        forgetReview(queryClient, accountId, id)
      }
    },
    [queryClient, accountId, id],
  )

  function leaveDeletedReview() {
    deleted.current = true
    void navigate('/reviews', { replace: true, state: { deletedFor: accountId } })
  }

  // This page's own deletion keeps the dialog open until the list appears.
  if (notFound && !deleteOpen) {
    return (
      <div className="flex flex-col items-start gap-4">
        <h2 className="text-xl font-semibold tracking-tight">Review not found</h2>
        <BackToList />
      </div>
    )
  }
  return (
    <div className="flex flex-col items-start gap-6">
      <BackToList />
      {isPending && (
        <p role="status" className="text-sm text-muted-foreground">
          Loading the review…
        </p>
      )}
      {error && (
        <LoadError
          title="We couldn't load this review."
          error={error}
          onRetry={() => void refetch()}
        />
      )}
      {review && (
        <>
          <div>
            <h2 className="text-xl font-semibold tracking-tight">{review.identifier}</h2>
            <p className="text-sm text-muted-foreground">{formatDate(review.createdAt)}</p>
          </div>
          <ReviewStatusSelect accountId={accountId} reviewId={review.id} status={review.status} />
          <div className="w-full">
            <ReviewResult review={review.result} />
          </div>
          <DeleteReview
            accountId={accountId}
            reviewId={review.id}
            identifier={review.identifier}
            open={deleteOpen}
            onOpenChange={setDeleteOpen}
            onDeleted={leaveDeletedReview}
          />
        </>
      )}
    </div>
  )
}

function BackToList() {
  return (
    <Link to="/reviews" className="text-sm underline underline-offset-4">
      Back to saved reviews
    </Link>
  )
}
