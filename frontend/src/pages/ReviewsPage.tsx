import { FileText } from 'lucide-react'
import { type ComponentProps, useEffect, useRef, useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router'

import { Alert } from '@/components/ui/alert'
import { Badge } from '@/components/ui/badge'
import { Card } from '@/components/ui/card'
import { PageHeading } from '@/components/ui/page-heading'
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
  type ReviewStatus,
  type ReviewSummary,
  formatDate,
  useSavedReviews,
} from '@/features/review/savedReviews'

const STATUS_BADGES: Record<ReviewStatus, ComponentProps<typeof Badge>['variant']> = {
  NEW: 'new',
  IN_PROGRESS: 'in-progress',
  COMPLETED: 'completed',
}

export function ReviewsPage() {
  const { data: user } = useCurrentUser()
  return user && <ReviewList key={user.accountId} accountId={user.accountId} />
}

function ReviewList({ accountId }: { accountId: number }) {
  const { data: reviews, error, isPending, refetch } = useSavedReviews(accountId)
  const navigate = useNavigate()
  const heading = useRef<HTMLHeadingElement>(null)
  // Set by the page of a review that was just deleted. It names only the account.
  const { deletedFor } = (useLocation().state ?? {}) as { deletedFor?: number }
  const [reviewDeleted] = useState(deletedFor === accountId)

  useEffect(() => {
    if (reviewDeleted) {
      heading.current?.focus()
    }
  }, [reviewDeleted])

  // Otherwise a reload or the Back button would show the message again.
  useEffect(() => {
    if (deletedFor !== undefined) {
      void navigate('/reviews', { replace: true })
    }
  }, [deletedFor, navigate])

  return (
    <section aria-labelledby="reviews-heading" className="flex flex-col gap-6 lg:gap-8 roomy:gap-14">
      <PageHeading
        ref={heading}
        id="reviews-heading"
        tabIndex={-1}
        aria-describedby={reviewDeleted ? 'review-deleted' : undefined}
      >
        Saved reviews
      </PageHeading>
      {reviewDeleted && (
        <Alert id="review-deleted" role="status" variant="success" className="lg:text-base">
          The review was deleted.
        </Alert>
      )}
      {isPending && (
        <Card asChild className="text-muted-foreground sm:p-6 lg:text-lg">
          <p role="status">Loading your reviews…</p>
        </Card>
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
    <Card asChild className="sm:p-6 lg:text-lg">
      <p>
        You have no saved reviews yet.{' '}
        <Link to="/" className="underline underline-offset-4">
          Review a story
        </Link>
      </p>
    </Card>
  )
}

function ReviewTable({ reviews }: { reviews: ReviewSummary[] }) {
  return (
    <Card className="p-1 sm:p-4 lg:px-6 lg:py-2">
      {/* Smaller text on narrow screens, so that all four columns fit without scrolling. */}
      <Table aria-labelledby="reviews-heading" className="text-xs sm:text-base lg:text-xl roomy:text-3xl">
        <TableHeader>
          <TableRow className="border-highlight/50 hover:bg-transparent lg:h-18 roomy:h-22 [&>th]:font-semibold">
            <TableHead className="pl-2 lg:pl-5">Review</TableHead>
            <TableHead>Date</TableHead>
            <TableHead>Score</TableHead>
            <TableHead>Status</TableHead>
          </TableRow>
        </TableHeader>
        <TableBody>
          {reviews.map((review) => (
            <TableRow key={review.id} className="h-16 border-highlight/50 lg:h-20 roomy:h-26">
              <TableHead scope="row" className="pl-2 whitespace-normal sm:whitespace-nowrap lg:pl-5">
                <Link
                  to={`/reviews/${review.id}`}
                  className="inline-flex items-center gap-3 py-2 font-semibold underline-offset-4 hover:underline max-sm:underline lg:gap-6"
                >
                  <FileText
                    aria-hidden="true"
                    className="hidden size-6 shrink-0 text-highlight sm:block lg:size-9 roomy:size-11"
                  />
                  {review.identifier}
                </Link>
              </TableHead>
              <TableCell className="font-mono whitespace-normal sm:text-sm md:whitespace-nowrap lg:text-lg roomy:text-2xl">
                {formatDate(review.createdAt)}
              </TableCell>
              <TableCell>
                <span className="text-lg font-semibold tabular-nums lg:mr-1 roomy:mr-2 sm:text-2xl lg:text-4xl roomy:text-5xl">
                  {review.score}
                </span>{' '}
                <span className="font-mono sm:text-sm lg:text-lg roomy:text-2xl">/ 100</span>
              </TableCell>
              <TableCell>
                <Badge
                  variant={STATUS_BADGES[review.status]}
                  className="max-sm:h-6 max-sm:gap-1.5 max-sm:px-2 max-sm:text-xs max-sm:before:size-2 lg:h-10 lg:gap-3 lg:px-4 lg:text-lg lg:before:size-4 roomy:h-12 roomy:px-5 roomy:text-2xl"
                >
                  {REVIEW_STATUS_LABELS[review.status]}
                </Badge>
              </TableCell>
            </TableRow>
          ))}
        </TableBody>
      </Table>
    </Card>
  )
}
