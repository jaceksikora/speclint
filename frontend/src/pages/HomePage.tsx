import { Button } from '@/components/ui/button'
import { useCurrentUser, useSignOut } from '@/features/auth/session'

export function HomePage() {
  const { data: user } = useCurrentUser()
  const signOut = useSignOut()

  return (
    <main className="mx-auto flex min-h-svh max-w-2xl flex-col items-start justify-center gap-4 p-6">
      <h1 className="text-3xl font-semibold tracking-tight">SpecLint</h1>
      <p className="text-muted-foreground">Signed in as {user?.email}</p>
      <p>Story reviews are coming next.</p>
      {signOut.isError && (
        <p role="alert" className="text-destructive">
          We couldn't sign you out. Please try again.
        </p>
      )}
      <Button variant="outline" disabled={signOut.isPending} onClick={() => signOut.mutate()}>
        {signOut.isPending ? 'Signing out…' : 'Sign out'}
      </Button>
    </main>
  )
}
