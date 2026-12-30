import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'

import { ApiError, apiFetch } from '@/lib/api'

export interface CurrentUser {
  email: string
}

export const CURRENT_USER_KEY = ['current-user']

/** The signed-in user, or null when signed out. Only unexpected failures count as errors. */
export function useCurrentUser() {
  return useQuery({
    queryKey: CURRENT_USER_KEY,
    queryFn: fetchCurrentUser,
    // Pages share one check. Returning to the tab later repeats it and notices an expired session.
    staleTime: 60_000,
    // The page offers its own retry button, so show a failure at once.
    retry: false,
  })
}

export function useSignOut() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: () => apiFetch('/api/auth/logout', { method: 'POST' }),
    onSuccess: async () => {
      await queryClient.cancelQueries()
      queryClient.setQueryData(CURRENT_USER_KEY, null)
      // Remove everything else the previous user loaded.
      queryClient.removeQueries({ predicate: (query) => query.queryKey[0] !== CURRENT_USER_KEY[0] })
      // A submitted story stays in its mutation until this.
      queryClient.getMutationCache().clear()
    },
    // The session may already have ended, for example in another tab. Then this leads to sign-in.
    onError: () => queryClient.invalidateQueries({ queryKey: CURRENT_USER_KEY }),
  })
}

async function fetchCurrentUser(): Promise<CurrentUser | null> {
  try {
    const response = await apiFetch('/api/me')
    return (await response.json()) as CurrentUser
  } catch (error) {
    if (error instanceof ApiError && error.status === 401) {
      return null
    }
    throw error
  }
}
