import { Outlet, useLocation } from 'react-router'

import { useCurrentUser, useSessionContext } from '@/features/auth/session'
import { ReviewForm } from '@/features/review/ReviewForm'

/**
 * The review form. It surrounds the other signed-in pages and is only hidden there, so typed text and a
 * running review are still here when the user comes back. The text is never put into browser storage.
 */
export function HomePage() {
  const { data: user } = useCurrentUser()
  const session = useSessionContext()
  const { pathname } = useLocation()

  return (
    <>
      <div hidden={pathname !== '/'}>
        {/* A different user starts with an empty form, even after switching accounts in another tab. */}
        {user && <ReviewForm key={user.accountId} accountId={user.accountId} />}
      </div>
      <Outlet context={session} />
    </>
  )
}
