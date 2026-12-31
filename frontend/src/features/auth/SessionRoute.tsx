import type { ReactNode } from 'react'
import { Navigate, Outlet } from 'react-router'

import { Alert } from '@/components/ui/alert'
import { Button } from '@/components/ui/button'
import { Brand } from '@/components/ui/logo'
import { PageContainer } from '@/components/ui/page-container'
import { type SessionContext, type SessionNotice, useCurrentUser } from '@/features/auth/session'

interface SessionRouteProps {
  allow: 'signed-in' | 'signed-out'
  session: SessionContext
}

/** The sign-in page explains the end of a session itself. */
const NOTICES: Record<Exclude<SessionNotice, 'session-ended'>, string> = {
  'review-refused':
    'Your account has changed, so the review was not submitted. The previous text was cleared.',
  'action-refused':
    "Your account has changed, so the action was not completed. The previous user's data was cleared.",
  'account-changed': "Your account has changed. The previous user's data was cleared.",
}

/** Shows its child routes only to the allowed visitors, and nothing private before the check ends. */
export function SessionRoute({ allow, session }: SessionRouteProps) {
  const { data: user, isError, refetch } = useCurrentUser()
  const notice = allow === 'signed-in' ? session.notice : null

  if (user === undefined) {
    return withNotice(
      notice,
      <main className="mx-auto flex min-h-svh max-w-2xl flex-col items-start justify-center gap-4 p-4 sm:p-6">
        <Brand />
        {isError ? (
          <>
            <Alert variant="destructive" role="alert">
              We couldn't check whether you're signed in.
            </Alert>
            <Button onClick={() => void refetch()}>Try again</Button>
          </>
        ) : (
          <p role="status">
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
  return withNotice(notice, <Outlet context={session} />)
}

/** The message keeps its place while the content below changes, so it is announced only once. */
function withNotice(notice: SessionNotice | null, content: ReactNode) {
  return (
    <>
      {notice && notice !== 'session-ended' && (
        <PageContainer role="alert" className="pt-4 pb-4 sm:pt-6">
          <Alert variant="warning">{NOTICES[notice]}</Alert>
        </PageContainer>
      )}
      {content}
    </>
  )
}
