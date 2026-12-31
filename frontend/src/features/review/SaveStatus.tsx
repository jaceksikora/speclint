import { useRef } from 'react'

import { Alert } from '@/components/ui/alert'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { useSessionContext } from '@/features/auth/session'
import { type BlockReason, type SaveOutcome, useSaveRetry } from '@/features/review/review'
import { ApiError, describeError } from '@/lib/api'

const BLOCK_REASONS: Record<BlockReason, string> = {
  COPIED_TEXT: 'it contains text copied from your story',
  PERSONAL_DATA: 'it seems to contain personal data, such as an email address or a phone number',
}

/** Says whether the result on the page was saved, and offers another attempt if saving failed. */
export function SaveStatus({ save, accountId }: { save: SaveOutcome; accountId: number }) {
  const retry = useSaveRetry(accountId)
  const { showNotice } = useSessionContext()
  const saving = useRef(false)

  const saved = save.state === 'SAVED' || retry.isSuccess
  const expired = retry.error instanceof ApiError && retry.error.status === 404

  function saveAgain(reviewId: string) {
    // The ref also stops a second click that arrives before the page has updated.
    if (saving.current) {
      return
    }
    saving.current = true
    // These run only while this result is still on the page.
    retry.mutate(reviewId, {
      onSuccess: () => showNotice(null),
      onSettled: () => {
        saving.current = false
      },
    })
  }

  return (
    <Alert variant={saved ? 'success' : 'warning'} className="sm:p-5 lg:text-base">
      <div className="flex flex-col items-start gap-3">
        <div role="status" className="flex flex-col items-start gap-2">
          <Badge variant={saved ? 'success' : 'warning'}>{saved ? 'Saved' : 'Not saved'}</Badge>
          <p className="text-foreground">{describeSave(save, saved, expired)}</p>
        </div>
        {retry.isError && !expired && (
          <p role="alert" className="text-destructive">
            {describeError(retry.error)}
          </p>
        )}
        {save.state === 'FAILED' && !saved && !expired && (
          // While saving, aria-disabled keeps the keyboard focus here, ready for another attempt.
          <Button
            variant="outline"
            className="text-foreground"
            aria-disabled={retry.isPending}
            onClick={() => saveAgain(save.reviewId)}
          >
            {retry.isPending ? 'Saving…' : 'Try saving again'}
          </Button>
        )}
        <p className="text-muted-foreground">
          This result stays here until you edit the story, run a new review,
          {saved && ' delete the saved review,'} sign out or your session ends, or reload or close
          the page.{saved && ' The saved review stays in your account unless you delete it.'}
        </p>
      </div>
    </Alert>
  )
}

function describeSave(save: SaveOutcome, saved: boolean, expired: boolean) {
  if (saved) {
    return 'This review is saved in your account. The text of your story is not stored.'
  }
  if (expired) {
    return 'This result can no longer be saved. Run a new review to save one.'
  }
  if (save.state === 'BLOCKED') {
    return `This result was not saved, because ${BLOCK_REASONS[save.reason]}. You can run a new review.`
  }
  return "This result couldn't be saved. You can try again for 30 minutes, without using another analysis."
}
