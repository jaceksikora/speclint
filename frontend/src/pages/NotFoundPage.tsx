import { Link } from 'react-router'

import { buttonVariants } from '@/components/ui/button'
import { Brand } from '@/components/ui/logo'

export function NotFoundPage() {
  return (
    <main className="mx-auto flex min-h-svh max-w-2xl flex-col items-start justify-center gap-4 p-4 sm:p-6">
      <Brand />
      <h1 className="text-page-title font-medium tracking-tight">Page not found</h1>
      <Link to="/" className={buttonVariants()}>
        Back to home
      </Link>
    </main>
  )
}
