import { useSearchParams } from 'react-router'

import { Alert } from '@/components/ui/alert'
import { buttonVariants } from '@/components/ui/button'
import { Card } from '@/components/ui/card'
import { useSessionContext } from '@/features/auth/session'

export function SignInPage() {
  const [searchParams] = useSearchParams()
  const { notice } = useSessionContext()

  return (
    <main className="mx-auto flex min-h-svh max-w-lg flex-col justify-center p-4 sm:p-6">
      <Card className="flex flex-col items-start gap-4 p-6 sm:p-8">
        <h1 className="text-3xl font-semibold tracking-tight">SpecLint</h1>
        <p className="text-muted-foreground">Improve your user stories before refinement.</p>
        {notice === 'session-ended' && (
          <Alert role="alert">
            Your session has ended. For your privacy, your text and reviews were cleared from this
            page. Saved reviews are still in your account.
          </Alert>
        )}
        {searchParams.has('error') && (
          <Alert variant="destructive" role="alert">
            Sign-in wasn't completed. Please try again.
          </Alert>
        )}
        {/* A normal link, because the backend redirects the whole page to Google. */}
        <a href="/api/auth/login/google" className={buttonVariants({ size: 'lg' })}>
          Sign in with Google
        </a>
      </Card>
    </main>
  )
}
