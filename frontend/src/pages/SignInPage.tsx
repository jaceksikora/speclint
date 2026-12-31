import { useSearchParams } from 'react-router'

import { Alert } from '@/components/ui/alert'
import { Card } from '@/components/ui/card'
import { GoogleButton } from '@/components/ui/google-button'
import { Brand, Logo } from '@/components/ui/logo'
import { PageContainer } from '@/components/ui/page-container'
import { useSessionContext } from '@/features/auth/session'

export function SignInPage() {
  const [searchParams] = useSearchParams()
  const { notice } = useSessionContext()

  return (
    <main className="flex min-h-svh items-center py-8">
      <PageContainer className="grid items-center gap-8 lg:grid-cols-[1.08fr_1fr] lg:gap-14 roomy:pl-20">
        <div className="flex flex-col gap-4 lg:gap-8 roomy:gap-12">
          <Brand className="lg:text-5xl xl:text-6xl" />
          <h1 className="text-hero font-semibold tracking-tight">
            Catch requirement gaps before <span className="text-highlight">refinement.</span>
          </h1>
          <p className="max-w-2xl text-lg text-pretty lg:text-2xl xl:text-3xl xl:leading-snug">
            Check your user stories against 10 quality rules and get a clear recommendation for each
            finding.
          </p>
        </div>
        <Card className="flex flex-col gap-6 p-6 sm:p-10 xl:gap-10 xl:px-12 xl:py-14">
          <div className="flex flex-col items-center gap-2 text-center">
            <Logo className="mb-4 hidden h-24 sm:block xl:h-28" />
            <h2 className="text-2xl font-semibold tracking-tight lg:text-4xl xl:text-5xl">Sign in to SpecLint</h2>
            <p className="text-balance lg:text-xl xl:text-2xl">Review stories and access your saved reviews.</p>
          </div>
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
          <GoogleButton href="/api/auth/login/google" />
        </Card>
      </PageContainer>
    </main>
  )
}
