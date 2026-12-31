import { useQueryClient } from '@tanstack/react-query'
import { ArrowLeft } from 'lucide-react'
import { useEffect, useRef, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router'

import { Card } from '@/components/ui/card'
import { PageHeading } from '@/components/ui/page-heading'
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
        <PageHeading>Review not found</PageHeading>
        <BackToList />
      </div>
    )
  }
  return (
    <div className="flex flex-col items-start gap-6 lg:gap-8">
      <div className="-mb-2 lg:-mb-6 roomy:-mt-4">
        <BackToList />
      </div>
      {isPending && (
        <Card asChild className="w-full text-muted-foreground sm:p-6 lg:text-lg">
          <p role="status">Loading the review…</p>
        </Card>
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
          <div className="flex w-full flex-col gap-5 md:flex-row md:items-end md:justify-between">
            <div className="min-w-0">
              <PageHeading>{review.identifier}</PageHeading>
              <p className="mt-1 font-mono text-sm lg:text-xl roomy:text-2xl">
                {formatDate(review.createdAt)}
              </p>
            </div>
            <ReviewStatusSelect accountId={accountId} reviewId={review.id} status={review.status} />
          </div>
          <div className="w-full">
            <ReviewResult review={review.result} hideHeading />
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
    <Link
      to="/reviews"
      className="inline-flex items-center gap-2 underline-offset-4 hover:underline lg:gap-3 lg:text-xl roomy:text-2xl"
    >
      <ArrowLeft aria-hidden="true" className="size-5 lg:size-6" />
      Back to saved reviews
    </Link>
  )
}
