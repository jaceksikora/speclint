import { Link, useParams } from 'react-router'

import { useCurrentUser } from '@/features/auth/session'
import { LoadError } from '@/features/review/LoadError'
import { ReviewResult } from '@/features/review/ReviewResult'
import { ReviewStatusSelect } from '@/features/review/ReviewStatusSelect'
import { formatDate, useSavedReview } from '@/features/review/savedReviews'
import { ApiError } from '@/lib/api'

export function SavedReviewPage() {
  const { data: user } = useCurrentUser()
  const { id = '' } = useParams()
  return user && <OpenedReview key={`${user.accountId}/${id}`} accountId={user.accountId} id={id} />
}

function OpenedReview({ accountId, id }: { accountId: number; id: string }) {
  const { data: review, error, isPending, refetch } = useSavedReview(accountId, id)

  if (error instanceof ApiError && error.status === 404) {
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
