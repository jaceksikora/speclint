import { Navigate, Outlet } from 'react-router'

import { Button } from '@/components/ui/button'
import { useCurrentUser } from '@/features/auth/session'

interface SessionRouteProps {
  allow: 'signed-in' | 'signed-out'
}

/** Shows its child routes only to the allowed visitors, and nothing private before the check ends. */
export function SessionRoute({ allow }: SessionRouteProps) {
  const { data: user, isError, refetch } = useCurrentUser()

  if (user === undefined) {
    return (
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
      </main>
    )
  }

  if (allow === 'signed-in' && user === null) {
    return <Navigate to="/sign-in" replace />
  }
  if (allow === 'signed-out' && user !== null) {
    return <Navigate to="/" replace />
  }
  return <Outlet />
}
