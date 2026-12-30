import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useEffect, useRef } from 'react'

import {
  CURRENT_USER_KEY,
  type CurrentUser,
  switchUser,
  useSessionContext,
} from '@/features/auth/session'
import { ApiError, apiFetch } from '@/lib/api'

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

interface Submission {
  story: string
  /** The account that the page displays. The backend refuses the review if another one is signed in. */
  accountId: number
}

export function isAccountChanged(error: Error | null) {
  return error instanceof ApiError && error.code === 'ACCOUNT_CHANGED'
}

/** Numbers the submissions, so an old refusal can tell that a newer review has started. */
let latestSubmission = 0

/** Each call costs money, so only a click may start one. */
export function useReviewStory() {
  const queryClient = useQueryClient()
  const { showAccountChanged } = useSessionContext()
  const displayedAccount = () => queryClient.getQueryData<CurrentUser | null>(CURRENT_USER_KEY)?.accountId
  // False once the page has replaced the form that uses this hook.
  const formShown = useRef(true)
  useEffect(() => {
    formShown.current = true
    return () => {
      formShown.current = false
    }
  }, [])

  return useMutation({
    mutationFn: reviewStory,
    retry: false,
    // Otherwise a story submitted offline would wait and be sent on reconnection.
    networkMode: 'always',
    // Forget the story as soon as the page closes.
    gcTime: 0,
    onMutate: () => {
      showAccountChanged(false)
      latestSubmission += 1
      return latestSubmission
    },
    onError: async (error, { accountId }, submission) => {
      const explainAccountChange = () => {
        // Beside a newer review, the message would seem to be about that one.
        if (submission === latestSubmission) {
          showAccountChanged(true)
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
      // The session may have ended. Checking the user again then leads to sign-in.
      if (error instanceof ApiError && (error.status === 401 || error.status === 403)) {
        await queryClient.invalidateQueries({ queryKey: CURRENT_USER_KEY })
        const current = displayedAccount()
        if (current !== undefined && current !== accountId) {
          explainAccountChange()
        }
      }
    },
  })
}

async function reviewStory({ story, accountId }: Submission): Promise<Review> {
  const response = await apiFetch('/api/analyses', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ story, expectedAccountId: accountId }),
  })
  return (await response.json()) as Review
}
