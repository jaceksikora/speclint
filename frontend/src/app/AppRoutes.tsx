import { Route, Routes } from 'react-router'

import { SessionRoute } from '@/features/auth/SessionRoute'
import { SignedInLayout } from '@/features/auth/SignedInLayout'
import { useSession } from '@/features/auth/session'
import { HomePage } from '@/pages/HomePage'
import { NotFoundPage } from '@/pages/NotFoundPage'
import { ReviewsPage } from '@/pages/ReviewsPage'
import { SavedReviewPage } from '@/pages/SavedReviewPage'
import { SignInPage } from '@/pages/SignInPage'

export function AppRoutes() {
  const session = useSession()

  return (
    <Routes>
      <Route element={<SessionRoute allow="signed-in" session={session} />}>
        <Route element={<SignedInLayout />}>
          <Route path="/" element={<HomePage />}>
            <Route path="reviews" element={<ReviewsPage />} />
            <Route path="reviews/:id" element={<SavedReviewPage />} />
          </Route>
        </Route>
      </Route>
      <Route element={<SessionRoute allow="signed-out" session={session} />}>
        <Route path="sign-in" element={<SignInPage />} />
      </Route>
      <Route path="*" element={<NotFoundPage />} />
    </Routes>
  )
}
