import { Route, Routes } from 'react-router'

import { SessionRoute } from '@/features/auth/SessionRoute'
import { useSession } from '@/features/auth/session'
import { HomePage } from '@/pages/HomePage'
import { NotFoundPage } from '@/pages/NotFoundPage'
import { SignInPage } from '@/pages/SignInPage'

export function AppRoutes() {
  const session = useSession()

  return (
    <Routes>
      <Route element={<SessionRoute allow="signed-in" session={session} />}>
        <Route index element={<HomePage />} />
      </Route>
      <Route element={<SessionRoute allow="signed-out" session={session} />}>
        <Route path="sign-in" element={<SignInPage />} />
      </Route>
      <Route path="*" element={<NotFoundPage />} />
    </Routes>
  )
}
