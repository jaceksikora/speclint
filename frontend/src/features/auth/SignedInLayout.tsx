import { NavLink, Outlet } from 'react-router'

import { Alert } from '@/components/ui/alert'
import { Button } from '@/components/ui/button'
import { Brand } from '@/components/ui/logo'
import { PageContainer } from '@/components/ui/page-container'
import { useCurrentUser, useSessionContext, useSignOut } from '@/features/auth/session'
import { cn } from '@/lib/utils'

/** The header and links around every page for signed-in users. */
export function SignedInLayout() {
  const { data: user } = useCurrentUser()
  const session = useSessionContext()
  const signOut = useSignOut()

  return (
    <div className="flex min-h-svh flex-col">
      <header className="border-b bg-card/85">
        {/* On narrow screens the links move to a second row. */}
        <PageContainer className="flex flex-wrap items-center gap-x-4 md:gap-x-12 roomy:gap-x-20">
          <h1 className="py-3">
            <Brand className="lg:text-3xl roomy:text-4xl" />
          </h1>
          <nav aria-label="Main" className="order-last flex w-full gap-8 md:order-none md:w-auto lg:gap-12 lg:text-lg roomy:gap-16 roomy:text-2xl">
            <PageLink to="/">New review</PageLink>
            <PageLink to="/reviews">Saved reviews</PageLink>
          </nav>
          <div className="flex min-w-0 flex-1 items-center justify-end gap-2 sm:gap-4">
            {/* The visible address can be cut off, so screen readers get the full one. */}
            <span className="sr-only">Signed in as {user?.email}</span>
            <span aria-hidden="true" className="truncate text-sm sm:text-base lg:text-lg roomy:text-2xl">
              {user?.email}
            </span>
            <Button
              variant="ghost"
              className="-mr-3.5 sm:text-base lg:text-lg roomy:text-2xl"
              disabled={signOut.isPending}
              onClick={() => signOut.mutate()}
            >
              {signOut.isPending ? 'Signing out…' : 'Sign out'}
            </Button>
          </div>
        </PageContainer>
      </header>
      {signOut.isError && (
        <PageContainer className="pt-4 sm:pt-6">
          <Alert variant="destructive" role="alert">
            We couldn't sign you out. Please try again.
          </Alert>
        </PageContainer>
      )}
      <PageContainer className="py-6 lg:py-10 roomy:pt-16">
        <main>
          <Outlet context={session} />
        </main>
      </PageContainer>
    </div>
  )
}

function PageLink({ to, children }: { to: string; children: string }) {
  return (
    <NavLink
      to={to}
      end={to === '/'}
      className={({ isActive }) =>
        cn(
          'border-y-3 border-transparent pt-2 pb-2 hover:border-b-input md:py-5 roomy:py-4',
          // High contrast mode gives transparent borders a color, so it would underline every tab.
          'forced-colors:border-t-0',
          isActive
            ? 'border-b-highlight font-semibold hover:border-b-highlight'
            : 'forced-colors:border-b-0',
        )
      }
    >
      {children}
    </NavLink>
  )
}
