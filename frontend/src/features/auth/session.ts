import { type QueryClient, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useEffect, useRef, useState } from 'react'
import { useOutletContext } from 'react-router'

import { ApiError, apiFetch } from '@/lib/api'

export interface CurrentUser {
  accountId: number
  email: string
}

/** Why the page was cleared. A refused request says more than a change found by the regular check. */
export type SessionNotice = 'session-ended' | 'account-changed' | 'review-refused' | 'action-refused'

/** What the pages inside SessionRoute can use. */
export interface SessionContext {
  notice: SessionNotice | null
  showNotice: (notice: SessionNotice | null) => void
  /** Late refusals only make an existing message more precise. The new user may have moved on. */
  explainLateRefusal: () => void
  /** After a click on Sign out, the end of the session needs no explanation. */
  expectSignOut: (expected: boolean) => void
}

export const CURRENT_USER_KEY = ['current-user']

const CURRENT_USER_QUERY = {
  queryKey: CURRENT_USER_KEY,
  queryFn: fetchCurrentUser,
  // Pages share one check. Returning to the tab later repeats it and notices an expired session.
  staleTime: 60_000,
  // The page offers its own retry button, so show a failure at once.
  retry: false,
}

/** The key for every query and mutation with private data, so one user's data can be removed alone. */
export const userKey = (accountId: number, ...parts: (string | number)[]) => [
  'user-data',
  accountId,
  ...parts,
]

export const useSessionContext = () => useOutletContext<SessionContext>()

/** The signed-in user, or null when signed out. Only unexpected failures count as errors. */
export function useCurrentUser() {
  return useQuery(CURRENT_USER_QUERY)
}

/**
 * Removes private data whenever the user changes or the session ends, and remembers why. Used once, above
 * all routes, so the reason survives the move to the sign-in page. It never reaches browser storage.
 */
export function useSession(): SessionContext {
  const queryClient = useQueryClient()
  const [notice, showNotice] = useState<SessionNotice | null>(null)
  const knownAccount = useRef<number | null>(null)
  const signOutExpected = useRef(false)
  // Only watches the check that SessionRoute runs. Undefined while the user is unknown.
  const { data: accountId } = useQuery({
    ...CURRENT_USER_QUERY,
    enabled: false,
    select: selectAccountId,
  })

  useEffect(() => {
    const previous = knownAccount.current
    if (accountId === undefined || accountId === previous) {
      return
    }
    knownAccount.current = accountId
    const expected = signOutExpected.current
    signOutExpected.current = false
    if (previous === null) {
      showNotice(null)
      return
    }
    // The new user's pages may already be loading, so their data stays.
    forgetAccount(queryClient, previous)
    if (accountId === null) {
      showNotice(expected ? null : 'session-ended')
    } else {
      showNotice((current) => current ?? 'account-changed')
    }
  }, [accountId, queryClient])

  return {
    notice,
    showNotice,
    explainLateRefusal: () =>
      showNotice((current) => (current === 'account-changed' ? 'action-refused' : current)),
    expectSignOut: (expected) => {
      signOutExpected.current = expected
    },
  }
}

export function useSignOut() {
  const queryClient = useQueryClient()
  const { expectSignOut } = useSessionContext()
  return useMutation({
    mutationFn: () => apiFetch('/api/auth/logout', { method: 'POST' }),
    onMutate: () => expectSignOut(true),
    onSuccess: async () => {
      await queryClient.cancelQueries()
      queryClient.setQueryData(CURRENT_USER_KEY, null)
      forgetUserData(queryClient)
    },
    // The session may already have ended, for example in another tab. Then this leads to sign-in.
    onError: async () => {
      await queryClient.invalidateQueries({ queryKey: CURRENT_USER_KEY })
      if (displayedUser(queryClient)) {
        expectSignOut(false)
      }
    },
  })
}

/**
 * Sends requests for the account that the page displays. The backend refuses them if another one is
 * signed in, so one user's data never appears under another user's email.
 */
export function useAccountRequest(accountId: number) {
  const queryClient = useQueryClient()
  const { showNotice, explainLateRefusal } = useSessionContext()

  return async (path: string, init: RequestInit = {}) => {
    // The same object for as long as this user stays displayed, also after another check.
    const userAtStart = displayedUser(queryClient)
    const isCurrent = () =>
      userAtStart?.accountId === accountId && displayedUser(queryClient) === userAtStart
    const headers = new Headers(init.headers)
    headers.set('X-Displayed-Account', String(accountId))
    try {
      return await apiFetch(path, { ...init, headers })
    } catch (error) {
      const wasCurrent = isCurrent()
      const explain = () => (wasCurrent ? showNotice('action-refused') : explainLateRefusal())
      if (isAccountChanged(error)) {
        // A late refusal must not clear a newer user's page.
        if (wasCurrent) {
          switchUser(queryClient)
        }
        explain()
      } else if (isSessionProblem(error)) {
        await queryClient.invalidateQueries({ queryKey: CURRENT_USER_KEY })
        const user = displayedUser(queryClient)
        if (user && user.accountId !== accountId) {
          explain()
        }
      }
      throw error
    }
  }
}

export function isAccountChanged(error: unknown) {
  return error instanceof ApiError && error.code === 'ACCOUNT_CHANGED'
}

/** The session may have ended. Checking the user again then leads to sign-in. */
export function isSessionProblem(error: unknown) {
  return error instanceof ApiError && (error.status === 401 || error.status === 403)
}

export function displayedUser(queryClient: QueryClient) {
  return queryClient.getQueryData<CurrentUser | null>(CURRENT_USER_KEY)
}

/** Clears the displayed user at once, then checks who is signed in now. */
export function switchUser(queryClient: QueryClient) {
  forgetUserData(queryClient)
  // Not awaited, so the refused review ends and its story leaves memory without waiting for the check.
  void queryClient.resetQueries({ queryKey: CURRENT_USER_KEY })
}

/** Removes everything the previous user loaded, except the user check itself. */
function forgetUserData(queryClient: QueryClient) {
  queryClient.removeQueries({ predicate: (query) => query.queryKey[0] !== CURRENT_USER_KEY[0] })
  // A submitted story stays in its mutation until this.
  queryClient.getMutationCache().clear()
}

/** Removes the data of one account, including a submitted story whose review is still running. */
function forgetAccount(queryClient: QueryClient, accountId: number) {
  queryClient.removeQueries({ queryKey: userKey(accountId) })
  const mutations = queryClient.getMutationCache()
  mutations
    .findAll({ mutationKey: userKey(accountId) })
    .forEach((mutation) => mutations.remove(mutation))
}

function selectAccountId(user: CurrentUser | null) {
  return user === null ? null : user.accountId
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
