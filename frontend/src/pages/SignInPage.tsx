import { useSearchParams } from 'react-router'

import { buttonVariants } from '@/components/ui/button'
import { useSessionContext } from '@/features/auth/session'

export function SignInPage() {
  const [searchParams] = useSearchParams()
  const { notice } = useSessionContext()

  return (
    <main className="mx-auto flex min-h-svh max-w-2xl flex-col items-start justify-center gap-4 p-6">
      <h1 className="text-3xl font-semibold tracking-tight">SpecLint</h1>
      <p className="text-muted-foreground">Improve your user stories before refinement.</p>
      {notice === 'session-ended' && (
        <p role="alert" className="rounded-lg border bg-muted/50 p-4 text-sm">
          Your session has ended. For your privacy, your text and reviews were cleared from this page.
          Saved reviews are still in your account.
        </p>
      )}
      {searchParams.has('error') && (
        <p role="alert" className="text-destructive">
          Sign-in wasn't completed. Please try again.
        </p>
      )}
      {/* A normal link, because the backend redirects the whole page to Google. */}
      <a href="/api/auth/login/google" className={buttonVariants({ size: 'lg' })}>
        Sign in with Google
      </a>
    </main>
  )
}
