import { Button } from '@/components/ui/button'
import { useCurrentUser, useSignOut } from '@/features/auth/session'
import { ReviewForm } from '@/features/review/ReviewForm'

export function HomePage() {
  const { data: user } = useCurrentUser()
  const signOut = useSignOut()

  return (
    <div className="mx-auto flex min-h-svh max-w-3xl flex-col gap-8 p-6">
      <header className="flex flex-wrap items-center justify-between gap-4 border-b pb-4">
        <div>
          <h1 className="text-2xl font-semibold tracking-tight">SpecLint</h1>
          <p className="text-sm text-muted-foreground">Signed in as {user?.email}</p>
        </div>
        <Button variant="outline" disabled={signOut.isPending} onClick={() => signOut.mutate()}>
          {signOut.isPending ? 'Signing out…' : 'Sign out'}
        </Button>
        {signOut.isError && (
          <p role="alert" className="w-full text-sm text-destructive">
            We couldn't sign you out. Please try again.
          </p>
        )}
      </header>
      <main>
        {/* A different user starts with an empty form, even after switching accounts in another tab. */}
        {user && <ReviewForm key={user.accountId} accountId={user.accountId} />}
      </main>
    </div>
  )
}
