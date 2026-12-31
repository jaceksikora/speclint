import { useRef } from 'react'

import { Alert } from '@/components/ui/alert'
import {
  AlertDialog,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogTitle,
  AlertDialogTrigger,
} from '@/components/ui/alert-dialog'
import { Button } from '@/components/ui/button'
import { useSessionContext } from '@/features/auth/session'
import { useDeleteReview } from '@/features/review/savedReviews'
import { describeError } from '@/lib/api'

interface DeleteReviewProps {
  accountId: number
  reviewId: string
  identifier: string
  open: boolean
  onOpenChange: (open: boolean) => void
  /** Called only while this review is still on the page. */
  onDeleted: () => void
}

export function DeleteReview({
  accountId,
  reviewId,
  identifier,
  open,
  onOpenChange,
  onDeleted,
}: DeleteReviewProps) {
  const deletion = useDeleteReview(accountId)
  const { showNotice } = useSessionContext()
  const started = useRef(false)
  const deleting = deletion.isPending || deletion.isSuccess

  function changeOpen(nextOpen: boolean) {
    // Closing the dialog can't stop a deletion that has been sent.
    if (started.current) {
      return
    }
    deletion.reset()
    onOpenChange(nextOpen)
  }

  function confirm() {
    // The ref also stops a second click that arrives before the page has updated.
    if (started.current) {
      return
    }
    started.current = true
    // These run only while this review is still on the page.
    deletion.mutate(reviewId, {
      onSuccess: () => {
        showNotice(null)
        onDeleted()
      },
      onError: () => {
        started.current = false
      },
    })
  }

  return (
    <AlertDialog open={open} onOpenChange={changeOpen}>
      <AlertDialogTrigger asChild>
        <Button variant="outline">Delete review</Button>
      </AlertDialogTrigger>
      <AlertDialogContent className="border-highlight/60">
        <AlertDialogTitle>Delete {identifier}?</AlertDialogTitle>
        <AlertDialogDescription>
          This permanently deletes the review and its findings. It can't be undone. Your daily
          analysis limit stays the same.
        </AlertDialogDescription>
        {deletion.isError && (
          <Alert variant="destructive" role="alert">
            We couldn't confirm that the review was deleted. {describeError(deletion.error)}
          </Alert>
        )}
        {/* While deleting, aria-disabled keeps the keyboard focus here, ready for another attempt. */}
        <div className="flex flex-wrap justify-end gap-2">
          <AlertDialogCancel asChild>
            <Button variant="outline" aria-disabled={deleting}>
              Cancel
            </Button>
          </AlertDialogCancel>
          <Button
            variant="destructive"
            aria-disabled={deleting}
            onClick={confirm}
          >
            {deleting ? 'Deleting…' : 'Delete permanently'}
          </Button>
        </div>
      </AlertDialogContent>
    </AlertDialog>
  )
}
