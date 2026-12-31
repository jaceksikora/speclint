import { Shield, Sparkles } from 'lucide-react'
import { type FormEvent, useEffect, useRef, useState } from 'react'

import { Alert } from '@/components/ui/alert'
import { Button } from '@/components/ui/button'
import { Card } from '@/components/ui/card'
import { Label } from '@/components/ui/label'
import { PageHeading } from '@/components/ui/page-heading'
import { Spinner } from '@/components/ui/spinner'
import { Textarea } from '@/components/ui/textarea'
import { isAccountChanged } from '@/features/auth/session'
import { ReviewResult } from '@/features/review/ReviewResult'
import { SaveStatus } from '@/features/review/SaveStatus'
import { MAX_STORY_LENGTH, useReviewStory } from '@/features/review/review'
import { useDeletedReviews } from '@/features/review/savedReviews'
import { describeError } from '@/lib/api'
import { cn } from '@/lib/utils'

export function ReviewForm({ accountId }: { accountId: number }) {
  // The only copy of the story outside the request itself.
  const [story, setStory] = useState('')
  const review = useReviewStory(accountId)
  const submitting = useRef(false)
  const { reset } = review
  const deletedReviews = useDeletedReviews(accountId)
  const save = review.data?.save
  const resultDeleted =
    save !== undefined && save.state !== 'BLOCKED' && deletedReviews.includes(save.reviewId)

  // The findings of a deleted review also leave this page and its memory. The typed story stays.
  useEffect(() => {
    if (resultDeleted) {
      reset()
    }
  }, [resultDeleted, reset])

  const tooLong = story.length > MAX_STORY_LENGTH
  const validStory = story.trim() !== '' && !tooLong

  function edit(text: string) {
    setStory(text)
    // The old result or error describes the previous text. Resetting a running review would
    // skip its onSettled and block every later submission.
    if (!review.isPending && !submitting.current) {
      review.reset()
    }
  }

  function submit(event: FormEvent) {
    event.preventDefault()
    // The ref also stops a second click that arrives before the page has updated.
    if (!validStory || review.isPending || submitting.current) {
      return
    }
    submitting.current = true
    review.mutate(
      { story, accountId },
      {
        onSettled: (_review, error) => {
          submitting.current = false
          // If the same user is signed in again, this form may still be here with the old text.
          if (isAccountChanged(error)) {
            setStory('')
            review.reset()
          }
        },
      },
    )
  }

  return (
    <div className="flex flex-col gap-8">
      <form onSubmit={submit} className="flex flex-col gap-6 roomy:gap-10">
        <div className="flex flex-col gap-1">
          <PageHeading>New review</PageHeading>
          <p className="text-base lg:text-2xl roomy:text-3xl">
            Paste an English user story to check it against 10 quality rules.
          </p>
        </div>

        <Card className="flex flex-col gap-5 sm:p-6 lg:gap-6 lg:p-8">
          <Alert
            id="privacy-notice"
            icon={Shield}
            className="border-highlight/30 bg-notice lg:items-center lg:gap-6 lg:px-7 lg:text-xl roomy:text-2xl [&>svg]:size-6 [&>svg]:text-highlight lg:[&>svg]:size-10"
          >
            <p className="font-semibold">Before you submit</p>
            <p className="mt-1 lg:mt-0">
              Your story is sent to an external AI provider. Submit only synthetic, public or
              approved anonymised stories.
            </p>
          </Alert>

          <div className="flex flex-col gap-3">
            <Label htmlFor="story" className="text-lg font-semibold lg:text-2xl roomy:text-3xl">
              User story
            </Label>
            <Textarea
              id="story"
              value={story}
              onChange={(event) => edit(event.target.value)}
              readOnly={review.isPending}
              autoComplete="off"
              aria-invalid={tooLong}
              aria-describedby="privacy-notice story-length"
              className="max-h-96 min-h-[max(10rem,25svh)] lg:px-6 lg:py-4 lg:text-xl roomy:text-2xl"
            />
            {tooLong && (
              <p role="alert" className="font-medium text-destructive">
                The story is too long. Shorten it to {formatCount(MAX_STORY_LENGTH)} characters.
              </p>
            )}
          </div>

          {review.isError && (
            <Alert variant="destructive" role="alert" className="lg:text-base">
              <p className="font-medium">{describeError(review.error)}</p>
              <p className="mt-1 text-foreground">There is no score. Your text is still here.</p>
            </Alert>
          )}

          <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
            <p
              id="story-length"
              className={cn('font-mono text-sm lg:text-lg roomy:text-xl', tooLong && 'text-destructive')}
            >
              {formatCount(story.length)} / {formatCount(MAX_STORY_LENGTH)} characters
            </p>
            {/* While a review runs, aria-disabled keeps the keyboard focus here, ready for a retry. */}
            <Button
              type="submit"
              size="lg"
              className="lg:h-14 lg:px-7 lg:text-xl roomy:h-16 roomy:text-2xl roomy:font-semibold"
              disabled={!validStory}
              aria-disabled={review.isPending}
            >
              <Sparkles aria-hidden="true" className="size-5 lg:size-7" />
              {submitLabel(review.isPending, review.isError)}
            </Button>
          </div>

          {/* Always present, because screen readers announce only changes inside it. */}
          <p role="status" className={statusStyle(review.status)}>
            {review.isPending && <Spinner className="text-highlight" />}
            {review.isPending && 'Reviewing your story. This can take up to a minute.'}
            {review.isSuccess && `Review complete. Score: ${review.data.score} out of 100.`}
          </p>
        </Card>
      </form>

      {review.isSuccess && (
        <ReviewResult
          review={review.data}
          saveStatus={<SaveStatus save={review.data.save} accountId={accountId} />}
        />
      )}
    </div>
  )
}

function submitLabel(isPending: boolean, isError: boolean) {
  if (isPending) {
    return 'Reviewing…'
  }
  return isError ? 'Try again' : 'Review story'
}

/** Without text, the element takes no space but stays available to screen readers. */
function statusStyle(status: 'idle' | 'pending' | 'success' | 'error') {
  if (status === 'pending') {
    return 'flex w-full items-center gap-3 rounded-lg border bg-muted p-4 text-sm font-medium'
  }
  return status === 'success' ? 'text-sm text-muted-foreground' : 'sr-only'
}

function formatCount(count: number) {
  return count.toLocaleString('en')
}
