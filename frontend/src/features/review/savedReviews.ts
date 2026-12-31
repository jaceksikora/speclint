import { type QueryClient, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'

import { useAccountRequest, userKey } from '@/features/auth/session'
import type { Review } from '@/features/review/review'

export type ReviewStatus = 'NEW' | 'IN_PROGRESS' | 'COMPLETED'

export const REVIEW_STATUS_LABELS: Record<ReviewStatus, string> = {
  NEW: 'New',
  IN_PROGRESS: 'In progress',
  COMPLETED: 'Completed',
}

export interface ReviewSummary {
  id: string
  /** A neutral name that says nothing about the story. */
  identifier: string
  createdAt: string
  score: number
  status: ReviewStatus
}

export interface SavedReview extends ReviewSummary {
  result: Review
}

const reviewsKey = (accountId: number) => userKey(accountId, 'reviews')
const listKey = (accountId: number) => userKey(accountId, 'reviews', 'list')
const reviewKey = (accountId: number, id: string) => userKey(accountId, 'reviews', 'one', id)

// The pages offer their own retry button, so show a failure at once, also when offline.
const SHOW_FAILURES_AT_ONCE = { retry: false, networkMode: 'always' } as const

export function useSavedReviews(accountId: number) {
  const request = useAccountRequest(accountId)
  return useQuery({
    queryKey: listKey(accountId),
    queryFn: async () => (await (await request('/api/reviews')).json()) as ReviewSummary[],
    ...SHOW_FAILURES_AT_ONCE,
  })
}

export function useSavedReview(accountId: number, id: string) {
  const request = useAccountRequest(accountId)
  return useQuery({
    queryKey: reviewKey(accountId, id),
    queryFn: async () =>
      (await (await request(`/api/reviews/${encodeURIComponent(id)}`)).json()) as SavedReview,
    ...SHOW_FAILURES_AT_ONCE,
  })
}

export function useChangeStatus(accountId: number, id: string) {
  const queryClient = useQueryClient()
  const request = useAccountRequest(accountId)
  return useMutation({
    mutationKey: userKey(accountId, 'status'),
    mutationFn: async (status: ReviewStatus) => {
      const response = await request(`/api/reviews/${encodeURIComponent(id)}`, {
        method: 'PATCH',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ status }),
      })
      return (await response.json()) as { status: ReviewStatus }
    },
    ...SHOW_FAILURES_AT_ONCE,
    onSuccess: ({ status }) => {
      // Neither call brings back data that was removed after an account change.
      queryClient.setQueryData<SavedReview>(
        reviewKey(accountId, id),
        (review) => review && { ...review, status },
      )
      queryClient.setQueryData<ReviewSummary[]>(listKey(accountId), (reviews) =>
        reviews?.map((review) => (review.id === id ? { ...review, status } : review)),
      )
      // Replaces any request that started before the change and could bring back the old status.
      void queryClient.invalidateQueries({ queryKey: reviewsKey(accountId) })
    },
  })
}

/** Needed after every attempt: a review can be saved even if its answer was lost. */
export function refreshReviewList(queryClient: QueryClient, accountId: number) {
  void queryClient.invalidateQueries({ queryKey: listKey(accountId) })
}

export function formatDate(date: string) {
  return new Date(date).toLocaleString('en-GB', { dateStyle: 'medium', timeStyle: 'short' })
}
