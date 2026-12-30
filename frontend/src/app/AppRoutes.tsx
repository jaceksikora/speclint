import { Route, Routes } from 'react-router'

import { SessionRoute } from '@/features/auth/SessionRoute'
import { HomePage } from '@/pages/HomePage'
import { NotFoundPage } from '@/pages/NotFoundPage'
import { SignInPage } from '@/pages/SignInPage'

export function AppRoutes() {
  return (
    <Routes>
      {/* Different keys, so a message for the signed-in user can't reach the sign-in page. */}
      <Route element={<SessionRoute key="signed-in" allow="signed-in" />}>
        <Route index element={<HomePage />} />
      </Route>
      <Route element={<SessionRoute key="signed-out" allow="signed-out" />}>
        <Route path="sign-in" element={<SignInPage />} />
      </Route>
      <Route path="*" element={<NotFoundPage />} />
    </Routes>
  )
}
