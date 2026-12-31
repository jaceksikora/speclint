import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import { MemoryRouter } from 'react-router'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'

import { AppRoutes } from '@/app/AppRoutes'
import type { Review } from '@/features/review/review'
import type { SavedReview } from '@/features/review/savedReviews'

const STORY = 'As a clerk, I want to print an invoice.'
const ACTION_NOTICE =
  "Your account has changed, so the action was not completed. The previous user's data was cleared."

const RESULT: Review = {
  score: 85,
  totalFindings: 1,
  applicableRules: 1,
  findings: [
    {
      ruleId: 'SPEC-004',
      ruleTitle: 'Missing acceptance criteria',
      severity: 'HIGH',
      explanation: 'Unclear. <img src=x alt="injected">',
      recommendation: 'Add <b>criteria</b>.',
    },
  ],
  rules: [
    {
      ruleId: 'SPEC-004',
      ruleTitle: 'Missing acceptance criteria',
      severity: 'HIGH',
      status: 'FAILED',
      penalty: 15,
      findingCount: 1,
    },
  ],
}

function saved(id: string, createdAt: string): SavedReview {
  const identifier = `Review ${id.slice(0, 8).toUpperCase()}`
  return { id, identifier, createdAt, score: 85, status: 'NEW', result: RESULT }
}

const ANNAS = saved('aaaaaaaa-0000-4000-8000-000000000001', '2027-01-05T12:00:00Z')
const BENS = saved('bbbbbbbb-0000-4000-8000-000000000002', '2027-01-05T12:00:00Z')

/** A small server. Like the real one, it answers only for the account that is signed in. */
let reviews: Record<number, SavedReview[]>
let account: number | null
let userCheckFails: boolean
/** Every request except the user check. */
let requests: { method: string; path: string; body?: unknown }[]
/** Replaces the next answer to a saved review request. */
let nextAnswer: (() => Promise<Response>) | null
let analyze: () => Promise<Response>

const empty = (status: number) => new Response(null, { status })
const failure = (status: number, code: string) =>
  Response.json({ code, message: `Message for ${code}.` }, { status })

beforeEach(() => {
  vi.stubEnv('TZ', 'Europe/Warsaw')
  reviews = { 1: [{ ...ANNAS }], 2: [{ ...BENS }] }
  account = 1
  userCheckFails = false
  requests = []
  nextAnswer = null
  analyze = async () => Response.json({ ...RESULT, save: { state: 'SAVED', reviewId: ANNAS.id } })
  vi.stubGlobal('fetch', async (path: string, init: RequestInit = {}) => {
    if (path === '/api/me') {
      if (userCheckFails) {
        return empty(500)
      }
      return account
        ? Response.json({ accountId: account, email: account === 1 ? 'anna@example.com' : 'ben@example.com' })
        : empty(401)
    }
    const method = init.method ?? 'GET'
    const body: unknown = typeof init.body === 'string' ? JSON.parse(init.body) : undefined
    requests.push({ method, path, body })
    if (path === '/api/auth/logout') {
      account = null
      return empty(204)
    }
    if (path === '/api/analyses') {
      return analyze()
    }
    if (!path.startsWith('/api/reviews')) {
      throw new Error(`Unexpected request: ${path}`)
    }
    if (nextAnswer) {
      const answer = nextAnswer
      nextAnswer = null
      return answer()
    }
    if (!account) {
      return empty(401)
    }
    if (new Headers(init.headers).get('X-Displayed-Account') !== String(account)) {
      return failure(409, 'ACCOUNT_CHANGED')
    }
    const own = reviews[account] ?? []
    if (path === '/api/reviews') {
      return Response.json(own.map(({ result: _result, ...summary }) => summary))
    }
    const review = own.find(({ id }) => path === `/api/reviews/${id}`)
    if (!review) {
      return failure(404, 'REVIEW_NOT_FOUND')
    }
    if (method === 'PATCH') {
      review.status = (body as SavedReview).status
      return Response.json({ status: review.status })
    }
    return Response.json(review)
  })
})

afterEach(() => {
  cleanup()
  vi.restoreAllMocks()
  vi.unstubAllGlobals()
  vi.unstubAllEnvs()
})

async function openPage(path: string) {
  const queryClient = new QueryClient()
  render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter initialEntries={[path]}>
        <AppRoutes />
      </MemoryRouter>
    </QueryClientProvider>,
  )
  await screen.findByText('Signed in as anna@example.com')
  return queryClient
}

/** Keeps the next saved review request running until the test answers it. */
function holdAnswer() {
  let answer: (response: Response) => void = () => {}
  const held = new Promise<Response>((resolve) => (answer = resolve))
  nextAnswer = () => held
  return (response: Response) => answer(response)
}

const click = (role: 'link' | 'button', name: string) =>
  fireEvent.click(screen.getByRole(role, { name }))
const statusSelect = () => screen.getByLabelText<HTMLSelectElement>('Review status')
const setStatus = (value: string) => fireEvent.change(statusSelect(), { target: { value } })
const story = () => screen.getByLabelText<HTMLTextAreaElement>('User story')
const sent = (method: string, path: string) =>
  requests.filter((request) => request.method === method && request.path === path)

test('lists saved reviews with their date, score and status', async () => {
  const answer = holdAnswer()
  await openPage('/reviews')
  expect(await screen.findByText('Loading your reviews…')).toBeDefined()
  expect(screen.queryByText(/no saved reviews/)).toBeNull()

  answer(Response.json([{ ...ANNAS, status: 'IN_PROGRESS' }]))

  const link = await screen.findByRole('link', { name: 'Review AAAAAAAA' })
  expect(link.getAttribute('href')).toBe(`/reviews/${ANNAS.id}`)
  const cells = Array.from(link.closest('tr')!.children, (cell) => cell.textContent)
  expect(cells).toEqual(['Review AAAAAAAA', '5 Jan 2027, 13:00', '85', 'In progress'])
  expect(screen.queryByText('Loading your reviews…')).toBeNull()
})

test('leads from an empty list to a new review', async () => {
  reviews[1] = []
  await openPage('/reviews')
  expect(await screen.findByText(/no saved reviews yet/)).toBeDefined()

  click('link', 'Review a story')

  expect(screen.getByRole('textbox', { name: 'User story' })).toBeDefined()
})

test.each([
  ['the list', '/reviews', '/api/reviews', "couldn't load your reviews"],
  ['a review', `/reviews/${ANNAS.id}`, `/api/reviews/${ANNAS.id}`, "couldn't load this review"],
])('shows an error for %s after one request and offers a retry', async (_case, page, path, message) => {
  nextAnswer = async () => empty(500)
  await openPage(page)

  expect((await screen.findByRole('alert')).textContent).toContain(message)
  expect(sent('GET', path)).toHaveLength(1)

  click('button', 'Try again')
  expect(await screen.findByText('Review AAAAAAAA')).toBeDefined()
  expect(screen.queryByRole('alert')).toBeNull()
  expect(sent('GET', path)).toHaveLength(2)
})

test('opens a saved review and treats AI text as plain text', async () => {
  await openPage('/reviews')
  fireEvent.click(await screen.findByRole('link', { name: 'Review AAAAAAAA' }))

  const result = within(await screen.findByRole('region', { name: 'Review result' }))
  expect(screen.getByRole('heading', { name: 'Review AAAAAAAA' })).toBeDefined()
  expect(screen.getByText('5 Jan 2027, 13:00')).toBeDefined()
  expect(result.getByText('85 / 100')).toBeDefined()
  expect(result.getByText('Unclear. <img src=x alt="injected">')).toBeDefined()
  expect(result.queryByRole('img')).toBeNull()
  // The save state belongs only to a new result.
  expect(result.queryByText(/saved/i)).toBeNull()
  expect(statusSelect().value).toBe('NEW')
})

test("says that an unknown or another user's review was not found, after one request", async () => {
  await openPage(`/reviews/${BENS.id}`)

  expect(await screen.findByRole('heading', { name: 'Review not found' })).toBeDefined()
  expect(sent('GET', `/api/reviews/${BENS.id}`)).toHaveLength(1)
  click('link', 'Back to saved reviews')
  expect(await screen.findByRole('link', { name: 'Review AAAAAAAA' })).toBeDefined()
})

test('changes only the status and shows it in the list', async () => {
  await openPage('/reviews')
  fireEvent.click(await screen.findByRole('link', { name: 'Review AAAAAAAA' }))
  await screen.findByLabelText('Review status')
  const answer = holdAnswer()

  setStatus('COMPLETED')

  expect(await screen.findByText('Saving the status…')).toBeDefined()
  expect(statusSelect().disabled).toBe(true)
  expect(statusSelect().value).toBe('COMPLETED')
  reviews[1]![0]!.status = 'COMPLETED'
  answer(Response.json({ status: 'COMPLETED' }))

  expect(await screen.findByText('Status saved.')).toBeDefined()
  expect(statusSelect().disabled).toBe(false)
  expect(statusSelect().value).toBe('COMPLETED')
  expect(sent('PATCH', `/api/reviews/${ANNAS.id}`)).toEqual([
    expect.objectContaining({ body: { status: 'COMPLETED' } }),
  ])

  // The next list request never ends, so the new status comes from the update itself.
  holdAnswer()
  click('link', 'Saved reviews')
  expect(screen.getByRole('cell', { name: 'Completed' })).toBeDefined()
})

test('returns to the stored status when a change fails', async () => {
  await openPage(`/reviews/${ANNAS.id}`)
  await screen.findByLabelText('Review status')
  nextAnswer = async () => empty(500)

  setStatus('IN_PROGRESS')

  expect((await screen.findByRole('alert')).textContent).toContain('The status was not changed.')
  expect(statusSelect().value).toBe('NEW')
  expect(statusSelect().disabled).toBe(false)

  setStatus('IN_PROGRESS')
  expect(await screen.findByText('Status saved.')).toBeDefined()
  expect(screen.queryByRole('alert')).toBeNull()
})

test('keeps typed text while the user looks at saved reviews', async () => {
  const setItem = vi.spyOn(Storage.prototype, 'setItem')
  await openPage('/')
  fireEvent.change(story(), { target: { value: STORY } })

  click('link', 'Saved reviews')
  await screen.findByRole('link', { name: 'Review AAAAAAAA' })
  // Hidden from the keyboard and screen readers, not only from view.
  expect(screen.queryByRole('textbox')).toBeNull()
  expect(story().closest('[hidden]')).not.toBeNull()

  click('link', 'New review')
  expect(screen.getByRole<HTMLTextAreaElement>('textbox').value).toBe(STORY)
  expect(setItem).not.toHaveBeenCalled()
})

test.each([
  ['sign-out', () => click('button', 'Sign out')],
  ['the end of the session', () => (account = null)],
  ['an account change', () => (account = 2)],
])('clears text typed before visiting saved reviews after %s', async (_case, change) => {
  const queryClient = await openPage('/')
  fireEvent.change(story(), { target: { value: STORY } })
  click('link', 'Saved reviews')
  await screen.findByRole('link', { name: 'Review AAAAAAAA' })

  change()
  if (account !== 1) {
    void queryClient.invalidateQueries({ queryKey: ['current-user'] })
  }
  await waitFor(() => expect(screen.queryByText('Signed in as anna@example.com')).toBeNull())

  expect(screen.queryByDisplayValue(STORY)).toBeNull()
  expect(screen.queryByText('Review AAAAAAAA')).toBeNull()
  // The next user, or the same one after signing in again, starts with an empty form.
  account ??= 1
  void queryClient.invalidateQueries({ queryKey: ['current-user'] })
  await screen.findByText(/^Signed in as/)
  expect(story().value).toBe('')
})

const OLD_TAB_ACTIONS = [
  ['opening the list', '/', () => click('link', 'Saved reviews')],
  ['opening a review', '/reviews', () => click('link', 'Review AAAAAAAA')],
  ['changing a status', `/reviews/${ANNAS.id}`, () => setStatus('COMPLETED')],
] as const

async function actInOldTab(page: string, act: () => void, nextUserCheckFails = false) {
  await openPage(page)
  if (page !== '/') {
    await screen.findByText('Review AAAAAAAA')
  }
  account = 2
  userCheckFails = nextUserCheckFails
  act()
}

test.each(OLD_TAB_ACTIONS)(
  'refuses %s after an account switch and moves to the new user',
  async (_case, page, act) => {
    await actInOldTab(page, act)

    expect(await screen.findByText('Signed in as ben@example.com')).toBeDefined()
    expect(screen.getByText(ACTION_NOTICE)).toBeDefined()
    expect(screen.queryByText('Review AAAAAAAA')).toBeNull()
    expect(reviews[1]![0]!.status).toBe('NEW')

    click('link', 'Saved reviews')
    expect(await screen.findByRole('link', { name: 'Review BBBBBBBB' })).toBeDefined()
    // Loading a list doesn't remove the message, but a successful change does.
    expect(screen.getByText(ACTION_NOTICE)).toBeDefined()
    click('link', 'Review BBBBBBBB')
    await screen.findByLabelText('Review status')
    setStatus('COMPLETED')
    await screen.findByText('Status saved.')
    expect(screen.queryByText(ACTION_NOTICE)).toBeNull()
  },
)

test.each(OLD_TAB_ACTIONS)(
  "shows nobody's data after %s is refused and the new user can't be checked",
  async (_case, page, act) => {
    await actInOldTab(page, act, true)

    expect(await screen.findByText(/couldn't check whether you're signed in/)).toBeDefined()
    expect(screen.getByText(ACTION_NOTICE)).toBeDefined()
    expect(screen.queryByText(/example\.com/)).toBeNull()
    expect(screen.queryByText(/^Review [AB]{8}$/)).toBeNull()
  },
)

test('a late status answer brings nothing back after an account change', async () => {
  const queryClient = await openPage(`/reviews/${ANNAS.id}`)
  await screen.findByLabelText('Review status')
  const answer = holdAnswer()
  setStatus('COMPLETED')
  await screen.findByText('Saving the status…')
  const change = queryClient.getMutationCache().getAll()[0]!

  account = 2
  void queryClient.invalidateQueries({ queryKey: ['current-user'] })
  await screen.findByText('Signed in as ben@example.com')
  await screen.findByRole('heading', { name: 'Review not found' })
  answer(Response.json({ status: 'COMPLETED' }))

  await waitFor(() => expect(change.state.status).toBe('success'))
  expect(queryClient.getQueryCache().findAll({ queryKey: ['user-data', 1] })).toEqual([])
  expect(screen.queryByText('Review AAAAAAAA')).toBeNull()
})

test.each([
  ['succeeds', async () => Response.json({ ...RESULT, save: { state: 'SAVED', reviewId: ANNAS.id } })],
  ['shows an error', () => Promise.reject(new TypeError('Failed to fetch'))],
])('refreshes the open list when a review %s', async (_case, answer) => {
  let finish: () => void = () => {}
  const finished = new Promise<void>((resolve) => (finish = resolve))
  analyze = () => finished.then(answer)
  await openPage('/')
  fireEvent.change(story(), { target: { value: STORY } })
  click('button', 'Review story')
  click('link', 'Saved reviews')
  await screen.findByRole('link', { name: 'Review AAAAAAAA' })

  // The server saved the review, whether or not its answer arrives.
  reviews[1]!.unshift(saved('cccccccc-0000-4000-8000-000000000003', '2027-01-05T13:00:00Z'))
  finish()

  expect(await screen.findByRole('link', { name: 'Review CCCCCCCC' })).toBeDefined()
})
