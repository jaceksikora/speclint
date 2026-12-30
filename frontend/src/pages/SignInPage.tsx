import { useSearchParams } from 'react-router'

import { buttonVariants } from '@/components/ui/button'

export function SignInPage() {
  const [searchParams] = useSearchParams()

  return (
    <main className="mx-auto flex min-h-svh max-w-2xl flex-col items-start justify-center gap-4 p-6">
      <h1 className="text-3xl font-semibold tracking-tight">SpecLint</h1>
      <p className="text-muted-foreground">Improve your user stories before refinement.</p>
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
