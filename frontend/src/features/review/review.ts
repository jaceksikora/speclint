import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useEffect, useRef } from 'react'

import {
  CURRENT_USER_KEY,
  displayedUser,
  isAccountChanged,
  isSessionProblem,
  switchUser,
  useAccountRequest,
  useSessionContext,
  userKey,
} from '@/features/auth/session'
import { refreshReviewList } from '@/features/review/savedReviews'
import { apiFetch } from '@/lib/api'

export const MAX_STORY_LENGTH = 5000

export type Severity = 'HIGH' | 'MEDIUM' | 'LOW'
export type RuleStatus = 'PASSED' | 'FAILED' | 'NOT_APPLICABLE'

export interface Finding {
  ruleId: string
  ruleTitle: string
  severity: Severity
  explanation: string
  recommendation: string
}

export interface RuleResult {
  ruleId: string
  ruleTitle: string
  severity: Severity
  status: RuleStatus
  penalty: number
  findingCount: number
}

export interface Review {
  score: number
  totalFindings: number
  applicableRules: number
  findings: Finding[]
  rules: RuleResult[]
}

export type BlockReason = 'COPIED_TEXT' | 'PERSONAL_DATA'

export type SaveOutcome =
  | { state: 'SAVED'; reviewId: string }
  | { state: 'BLOCKED'; reason: BlockReason }
  | { state: 'FAILED'; reviewId: string }

/** A new result, which is shown whether or not it was saved. */
export interface CompletedReview extends Review {
  save: SaveOutcome
}

interface Submission {
  story: string
  /** The account that the page displays. The backend refuses the review if another one is signed in. */
  accountId: number
}

/** Numbers the submissions, so an old refusal can tell that a newer review has started. */
let latestSubmission = 0

/** Each call costs money, so only a click may start one. */
export function useReviewStory(accountId: number) {
  const queryClient = useQueryClient()
  const { showNotice } = useSessionContext()
  // False once the page has replaced the form that uses this hook.
  const formShown = useRef(true)
  useEffect(() => {
    formShown.current = true
    return () => {
      formShown.current = false
    }
  }, [])

  return useMutation({
    mutationKey: userKey(accountId, 'review'),
    mutationFn: reviewStory,
    retry: false,
    // Otherwise a story submitted offline would wait and be sent on reconnection.
    networkMode: 'always',
    // Forget the story as soon as the page closes.
    gcTime: 0,
    onMutate: () => {
      showNotice(null)
      latestSubmission += 1
      return latestSubmission
    },
    onError: async (error, _submitted, submission) => {
      const explainAccountChange = () => {
        // Beside a newer review, the message would seem to be about that one.
        if (submission === latestSubmission) {
          showNotice('review-refused')
        }
      }
      if (isAccountChanged(error)) {
        // A late refusal must not clear a newer form, whoever it belongs to.
        if (formShown.current) {
          switchUser(queryClient)
        }
        explainAccountChange()
        return
      }
      if (isSessionProblem(error)) {
        await queryClient.invalidateQueries({ queryKey: CURRENT_USER_KEY })
        const user = displayedUser(queryClient)
        if (user && user.accountId !== accountId) {
          explainAccountChange()
        }
      }
    },
    onSettled: () => refreshReviewList(queryClient, accountId),
  })
}

/** Saves a finished result that couldn't be saved before. Never starts another analysis. */
export function useSaveRetry(accountId: number) {
  const queryClient = useQueryClient()
  const request = useAccountRequest(accountId)
  return useMutation({
    mutationKey: userKey(accountId, 'save'),
    mutationFn: (reviewId: string) => request(`/api/reviews/${reviewId}/save`, { method: 'POST' }),
    retry: false,
    // Otherwise an attempt made offline would wait instead of showing an error.
    networkMode: 'always',
    gcTime: 0,
    onSettled: () => refreshReviewList(queryClient, accountId),
  })
}

async function reviewStory({ story, accountId }: Submission): Promise<CompletedReview> {
  const response = await apiFetch('/api/analyses', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ story, expectedAccountId: accountId }),
  })
  return (await response.json()) as CompletedReview
}
