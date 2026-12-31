import { Link } from 'react-router'

import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from '@/components/ui/table'
import { useCurrentUser } from '@/features/auth/session'
import { LoadError } from '@/features/review/LoadError'
import {
  REVIEW_STATUS_LABELS,
  type ReviewSummary,
  formatDate,
  useSavedReviews,
} from '@/features/review/savedReviews'

export function ReviewsPage() {
  const { data: user } = useCurrentUser()
  return user && <ReviewList key={user.accountId} accountId={user.accountId} />
}

function ReviewList({ accountId }: { accountId: number }) {
  const { data: reviews, error, isPending, refetch } = useSavedReviews(accountId)

  return (
    <section aria-labelledby="reviews-heading" className="flex flex-col gap-6">
      <h2 id="reviews-heading" className="text-xl font-semibold tracking-tight">
        Saved reviews
      </h2>
      {isPending && (
        <p role="status" className="text-sm text-muted-foreground">
          Loading your reviews…
        </p>
      )}
      {error && (
        <LoadError
          title="We couldn't load your reviews."
          error={error}
          onRetry={() => void refetch()}
        />
      )}
      {reviews && (reviews.length === 0 ? <EmptyList /> : <ReviewTable reviews={reviews} />)}
    </section>
  )
}

function EmptyList() {
  return (
    <p className="text-sm">
      You have no saved reviews yet.{' '}
      <Link to="/" className="underline underline-offset-4">
        Review a story
      </Link>
    </p>
  )
}

function ReviewTable({ reviews }: { reviews: ReviewSummary[] }) {
  return (
    <Table aria-labelledby="reviews-heading">
      <TableHeader>
        <TableRow>
          <TableHead>Review</TableHead>
          <TableHead>Date</TableHead>
          <TableHead className="text-right">Score</TableHead>
          <TableHead>Status</TableHead>
        </TableRow>
      </TableHeader>
      <TableBody>
        {reviews.map((review) => (
          <TableRow key={review.id}>
            <TableHead scope="row" className="font-normal">
              <Link to={`/reviews/${review.id}`} className="underline underline-offset-4">
                {review.identifier}
              </Link>
            </TableHead>
            <TableCell>{formatDate(review.createdAt)}</TableCell>
            <TableCell className="text-right tabular-nums">{review.score}</TableCell>
            <TableCell>{REVIEW_STATUS_LABELS[review.status]}</TableCell>
          </TableRow>
        ))}
      </TableBody>
    </Table>
  )
}
