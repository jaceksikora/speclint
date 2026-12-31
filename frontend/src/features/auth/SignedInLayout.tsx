import { NavLink, Outlet } from 'react-router'

import { Alert } from '@/components/ui/alert'
import { Button } from '@/components/ui/button'
import { useCurrentUser, useSessionContext, useSignOut } from '@/features/auth/session'
import { cn } from '@/lib/utils'

/** The header and links around every page for signed-in users. */
export function SignedInLayout() {
  const { data: user } = useCurrentUser()
  const session = useSessionContext()
  const signOut = useSignOut()

  return (
    <div className="mx-auto flex min-h-svh max-w-3xl flex-col gap-6 p-4 sm:gap-8 sm:p-6">
      <header className="flex flex-wrap items-center justify-between gap-4 border-b pb-4">
        <div>
          <h1 className="text-2xl font-semibold tracking-tight">SpecLint</h1>
          <p className="text-sm text-muted-foreground">Signed in as {user?.email}</p>
        </div>
        <Button variant="outline" disabled={signOut.isPending} onClick={() => signOut.mutate()}>
          {signOut.isPending ? 'Signing out…' : 'Sign out'}
        </Button>
        {signOut.isError && (
          <Alert variant="destructive" role="alert">
            We couldn't sign you out. Please try again.
          </Alert>
        )}
        <nav aria-label="Main" className="flex w-full gap-6 text-sm">
          <PageLink to="/">New review</PageLink>
          <PageLink to="/reviews">Saved reviews</PageLink>
        </nav>
      </header>
      <main>
        <Outlet context={session} />
      </main>
    </div>
  )
}

function PageLink({ to, children }: { to: string; children: string }) {
  return (
    <NavLink
      to={to}
      end={to === '/'}
      className={({ isActive }) =>
        cn('underline-offset-4 hover:underline', isActive && 'font-semibold text-primary underline')
      }
    >
      {children}
    </NavLink>
  )
}
