import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter } from 'react-router'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'

import { AppRoutes } from '@/app/AppRoutes'

const fetchMock = vi.fn<typeof fetch>()

beforeEach(() => {
  vi.stubGlobal('fetch', fetchMock)
  document.cookie = 'XSRF-TOKEN=test-token'
})

afterEach(() => {
  cleanup()
  fetchMock.mockReset()
  vi.unstubAllGlobals()
})

function renderAt(path: string) {
  const queryClient = new QueryClient()
  render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter initialEntries={[path]}>
        <AppRoutes />
      </MemoryRouter>
    </QueryClientProvider>,
  )
  return queryClient
}

const signedIn = () => Response.json({ accountId: 1, email: 'analyst@example.com' })
const status = (code: number) => new Response(null, { status: code })

test('shows the not-found page for an unknown route', () => {
  renderAt('/does-not-exist')

  expect(screen.getByRole('heading', { name: 'Page not found' })).toBeDefined()
  expect(screen.getByRole('link', { name: 'Back to home' }).getAttribute('href')).toBe('/')
})

test('sends signed-out visitors to sign-in without showing private content', async () => {
  fetchMock.mockResolvedValue(status(401))
  renderAt('/')

  expect(screen.getByRole('status').textContent).toBe('Loading…')
  expect(screen.queryByRole('button', { name: 'Sign out' })).toBeNull()

  const link = await screen.findByRole('link', { name: 'Sign in with Google' })
  expect(link.getAttribute('href')).toBe('/api/auth/login/google')
  expect(screen.queryByRole('alert')).toBeNull()
})

test('shows the private start page to signed-in users, also when they open sign-in', async () => {
  fetchMock.mockResolvedValue(signedIn())
  renderAt('/sign-in')

  expect(await screen.findByText('Signed in as analyst@example.com')).toBeDefined()
  expect(screen.queryByRole('link', { name: 'Sign in with Google' })).toBeNull()
})

test('explains a failed or cancelled sign-in', async () => {
  fetchMock.mockResolvedValue(status(401))
  renderAt('/sign-in?error')

  expect((await screen.findByRole('alert')).textContent).toContain("Sign-in wasn't completed")
})

test('offers a retry when the sign-in check fails', async () => {
  fetchMock.mockResolvedValueOnce(status(500)).mockResolvedValueOnce(signedIn())
  renderAt('/')

  expect((await screen.findByRole('alert')).textContent).toContain("couldn't check")
  fireEvent.click(screen.getByRole('button', { name: 'Try again' }))

  expect(await screen.findByText('Signed in as analyst@example.com')).toBeDefined()
})

test('signing out sends the CSRF token, clears cached data and returns to sign-in', async () => {
  fetchMock.mockResolvedValueOnce(signedIn()).mockResolvedValueOnce(status(204))
  fetchMock.mockResolvedValue(status(401))
  const queryClient = renderAt('/')
  const signOut = await screen.findByRole('button', { name: 'Sign out' })
  queryClient.setQueryData(['private-data'], 'secret')

  fireEvent.click(signOut)

  expect(await screen.findByRole('link', { name: 'Sign in with Google' })).toBeDefined()
  const [path, init] = fetchMock.mock.calls[1] ?? []
  expect(path).toBe('/api/auth/logout')
  expect(init?.method).toBe('POST')
  expect(new Headers(init?.headers).get('X-XSRF-TOKEN')).toBe('test-token')
  await waitFor(() => expect(queryClient.getQueryData(['private-data'])).toBeUndefined())
  // The user asked for this, so nothing needs an explanation.
  expect(screen.queryByRole('alert')).toBeNull()
})

test('keeps the user signed in and explains when signing out fails', async () => {
  fetchMock.mockResolvedValueOnce(signedIn()).mockResolvedValueOnce(status(500))
  fetchMock.mockResolvedValue(signedIn())
  renderAt('/')

  fireEvent.click(await screen.findByRole('button', { name: 'Sign out' }))

  expect((await screen.findByRole('alert')).textContent).toContain("couldn't sign you out")
  expect(screen.getByText('Signed in as analyst@example.com')).toBeDefined()
})

test('returns to sign-in when another tab has already signed the user out', async () => {
  fetchMock.mockResolvedValueOnce(signedIn()).mockResolvedValueOnce(status(403))
  fetchMock.mockResolvedValue(status(401))
  renderAt('/')

  fireEvent.click(await screen.findByRole('button', { name: 'Sign out' }))

  expect(await screen.findByRole('link', { name: 'Sign in with Google' })).toBeDefined()
  expect(screen.queryByRole('alert')).toBeNull()
})

test('explains the end of a session after an earlier sign-out failed', async () => {
  fetchMock.mockResolvedValueOnce(signedIn()).mockResolvedValueOnce(status(500))
  fetchMock.mockResolvedValueOnce(signedIn()).mockResolvedValue(status(401))
  const queryClient = renderAt('/')
  fireEvent.click(await screen.findByRole('button', { name: 'Sign out' }))
  expect((await screen.findByRole('alert')).textContent).toContain("couldn't sign you out")

  void queryClient.invalidateQueries()

  await screen.findByRole('link', { name: 'Sign in with Google' })
  expect((await screen.findByRole('alert')).textContent).toContain('Your session has ended')
})
