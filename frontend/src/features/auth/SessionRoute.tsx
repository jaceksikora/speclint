import { type ReactNode, useState } from 'react'
import { Navigate, Outlet } from 'react-router'

import { Button } from '@/components/ui/button'
import { type SessionContext, useCurrentUser } from '@/features/auth/session'

interface SessionRouteProps {
  allow: 'signed-in' | 'signed-out'
}

/** Shows its child routes only to the allowed visitors, and nothing private before the check ends. */
export function SessionRoute({ allow }: SessionRouteProps) {
  const { data: user, isError, refetch } = useCurrentUser()
  // Kept here, because the page itself is replaced when the user changes.
  const [accountChanged, showAccountChanged] = useState(false)

  if (user === undefined) {
    return withNotice(
      accountChanged,
      <main className="mx-auto flex min-h-svh max-w-2xl flex-col items-start justify-center gap-4 p-6">
        {isError ? (
          <>
            <p role="alert">We couldn't check whether you're signed in.</p>
            <Button onClick={() => void refetch()}>Try again</Button>
          </>
        ) : (
          <p role="status" className="text-muted-foreground">
            Loading…
          </p>
        )}
      </main>,
    )
  }

  if (allow === 'signed-in' && user === null) {
    return <Navigate to="/sign-in" replace />
  }
  if (allow === 'signed-out' && user !== null) {
    return <Navigate to="/" replace />
  }
  return withNotice(
    accountChanged,
    <Outlet context={{ showAccountChanged } satisfies SessionContext} />,
  )
}

/** The message keeps its place while the content below changes, so it is announced only once. */
function withNotice(accountChanged: boolean, content: ReactNode) {
  return (
    <>
      {accountChanged && (
        <div role="alert" className="mx-auto max-w-3xl px-6 pt-6 text-sm">
          <p className="rounded-lg border bg-muted/50 p-4">
            Your account has changed, so the review was not submitted. The previous text was cleared.
          </p>
        </div>
      )}
      {content}
    </>
  )
}
