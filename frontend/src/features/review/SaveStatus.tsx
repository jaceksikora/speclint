import { useRef } from 'react'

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
    <div className="flex flex-col items-start gap-3 rounded-lg border p-4 text-sm">
      <div role="status" className="flex flex-col items-start gap-2">
        <Badge variant="outline">{saved ? 'Saved' : 'Not saved'}</Badge>
        <p>{describeSave(save, saved, expired)}</p>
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
          aria-disabled={retry.isPending}
          className="aria-disabled:opacity-50"
          onClick={() => saveAgain(save.reviewId)}
        >
          {retry.isPending ? 'Saving…' : 'Try saving again'}
        </Button>
      )}
      <p className="text-muted-foreground">
        {saved
          ? 'The result disappears from this page when you edit the story, or leave or reload the page. The saved review stays in your account.'
          : 'This result disappears when you edit the story, or leave or reload the page.'}
      </p>
    </div>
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
