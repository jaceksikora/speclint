import { useMutation, useQueryClient } from '@tanstack/react-query'

import { CURRENT_USER_KEY } from '@/features/auth/session'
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

/** Each call costs money, so only a click may start one. */
export function useReviewStory() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: reviewStory,
    retry: false,
    // Otherwise a story submitted offline would wait and be sent on reconnection.
    networkMode: 'always',
    // Forget the story as soon as the page closes.
    gcTime: 0,
    onError: async (error) => {
      // The session may have ended. Checking the user again then leads to sign-in.
      if (error instanceof ApiError && (error.status === 401 || error.status === 403)) {
        await queryClient.invalidateQueries({ queryKey: CURRENT_USER_KEY })
      }
    },
  })
}

async function reviewStory(story: string): Promise<Review> {
  const response = await apiFetch('/api/analyses', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ story }),
  })
  return (await response.json()) as Review
}
