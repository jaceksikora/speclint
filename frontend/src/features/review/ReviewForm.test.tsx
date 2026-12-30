import { QueryClient, QueryClientProvider, onlineManager } from '@tanstack/react-query'
import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import { MemoryRouter } from 'react-router'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'

import { AppRoutes } from '@/app/AppRoutes'
import type { Review } from '@/features/review/review'

const STORY = 'As a clerk, I want to print an invoice.'
const EDITED_STORY = 'As a clerk, I want to print an invoice as a PDF.'

const ACCOUNT_NOTICE =
  'Your account has changed, so the review was not submitted. The previous text was cleared.'

const REVIEW: Review = {
  score: 75,
  totalFindings: 2,
  applicableRules: 2,
  findings: [
    {
      ruleId: 'SPEC-004',
      ruleTitle: 'Missing acceptance criteria',
      severity: 'HIGH',
      explanation: 'Nobody can tell when this is done. <img src=x alt="injected">',
      recommendation: 'Add testable <b>criteria</b>.',
    },
    {
      ruleId: 'SPEC-002',
      ruleTitle: 'Ambiguous language',
      severity: 'MEDIUM',
      explanation: 'One word is vague.',
      recommendation: 'Use a measurable value.',
    },
  ],
  rules: [
    rule('SPEC-002', 'Ambiguous language', 'MEDIUM', 'FAILED', 10, 1),
    rule('SPEC-004', 'Missing acceptance criteria', 'HIGH', 'FAILED', 15, 1),
    rule('SPEC-008', 'Missing boundary conditions', 'LOW', 'NOT_APPLICABLE', 0, 0),
  ],
}

function rule(
  ruleId: string,
  ruleTitle: string,
  severity: Review['rules'][number]['severity'],
  status: Review['rules'][number]['status'],
  penalty: number,
  findingCount: number,
) {
  return { ruleId, ruleTitle, severity, status, penalty, findingCount }
}

/** Answers only the review request. Everything else behaves like a signed-in session. */
const analyze = vi.fn<(init?: RequestInit) => Promise<Response>>()
let signedIn = true
let userCheckFails = false
let accountId = 1
let email = 'analyst@example.com'

beforeEach(() => {
  vi.stubEnv('TZ', 'Europe/Warsaw')
  signedIn = true
  userCheckFails = false
  accountId = 1
  email = 'analyst@example.com'
  vi.stubGlobal('fetch', async (path: string, init?: RequestInit) => {
    if (path === '/api/analyses') {
      return analyze(init)
    }
    if (path === '/api/auth/logout') {
      signedIn = false
      return new Response(null, { status: 204 })
    }
    if (userCheckFails) {
      return new Response(null, { status: 500 })
    }
    return signedIn
      ? Response.json({ accountId, email })
      : new Response(null, { status: 401 })
  })
})

afterEach(() => {
  cleanup()
  analyze.mockReset()
  onlineManager.setOnline(true)
  vi.restoreAllMocks()
  vi.unstubAllGlobals()
  vi.unstubAllEnvs()
})

async function openPage() {
  const queryClient = new QueryClient()
  const page = render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter>
        <AppRoutes />
      </MemoryRouter>
    </QueryClientProvider>,
  )
  await screen.findByLabelText('User story')
  return { queryClient, page }
}

const input = () => screen.getByLabelText<HTMLTextAreaElement>('User story')
const button = (name: string) => screen.getByRole<HTMLButtonElement>('button', { name })
const type = (text: string) => fireEvent.change(input(), { target: { value: text } })

function submit(text = STORY) {
  type(text)
  fireEvent.click(button('Review story'))
}

/** Another user signs in from another tab. This page doesn't know yet. */
function switchAccount() {
  accountId = 2
  email = 'other@example.com'
}

/** The first user reviews a story, edits it and submits again after the switch. */
async function submitAfterAccountSwitch({ nextUserCheckFails = false } = {}) {
  analyze
    .mockResolvedValueOnce(Response.json(REVIEW))
    .mockResolvedValueOnce(failure(409, 'ACCOUNT_CHANGED'))
  const opened = await openPage()
  submit()
  await screen.findByText('75 / 100')
  switchAccount()
  expect(screen.getByText('Signed in as analyst@example.com')).toBeDefined()
  userCheckFails = nextUserCheckFails
  submit(EDITED_STORY)
  return opened
}

/** Keeps the next review running until the test answers it. */
function holdAnswer() {
  let answer: (response: Response) => void = () => {}
  analyze.mockReturnValueOnce(new Promise((resolve) => (answer = resolve)))
  return (response: Response) => answer(response)
}

function failure(status: number, code: string, retryAt?: string) {
  return Response.json({ code, message: `Message for ${code}.`, retryAt }, { status })
}

test('shows the privacy notice before anything is submitted', async () => {
  await openPage()

  expect(screen.getByText(/sent to an external AI provider/).textContent).toMatch(
    /only synthetic, public or approved anonymised stories/,
  )
  expect(analyze).not.toHaveBeenCalled()
})

test('accepts 1 to 5,000 characters', async () => {
  await openPage()
  expect(button('Review story').disabled).toBe(true)
  type(' \n ')
  expect(button('Review story').disabled).toBe(true)

  type('x'.repeat(5000))
  expect(screen.getByText('5,000 / 5,000 characters')).toBeDefined()
  expect(button('Review story').disabled).toBe(false)

  type('x'.repeat(5001))
  expect(screen.getByText('5,001 / 5,000 characters')).toBeDefined()
  expect(screen.getByRole('alert').textContent).toContain('too long')
  expect(button('Review story').disabled).toBe(true)
})

test('sends one request for a double click and shows progress', async () => {
  let answer: (response: Response) => void = () => {}
  analyze.mockReturnValue(new Promise((resolve) => (answer = resolve)))
  await openPage()
  type(STORY)

  const submitButton = button('Review story')
  submitButton.click()
  submitButton.click()

  expect(await screen.findByText(/Reviewing your story/)).toBeDefined()
  expect(button('Reviewing…').getAttribute('aria-disabled')).toBe('true')
  button('Reviewing…').click()
  answer(Response.json(REVIEW))

  expect((await screen.findByText(/Review complete/)).getAttribute('role')).toBe('status')
  expect(analyze).toHaveBeenCalledTimes(1)
  expect(analyze.mock.calls[0]?.[0]?.body).toBe(JSON.stringify({ story: STORY, expectedAccountId: 1 }))
})

test('locks the story while its review runs, so the result matches the text', async () => {
  const answer = holdAnswer()
  await openPage()
  submit()

  await screen.findByText(/Reviewing your story/)
  // fireEvent.change ignores readOnly, so check the property itself.
  expect(input().readOnly).toBe(true)

  answer(Response.json(REVIEW))
  expect(await screen.findByText('75 / 100')).toBeDefined()
  expect(input().readOnly).toBe(false)
  expect(input().value).toBe(STORY)
})

test('shows the full result and treats AI text as plain text', async () => {
  analyze.mockResolvedValue(Response.json(REVIEW))
  await openPage()
  submit()

  const result = within(await screen.findByRole('region', { name: 'Review result' }))
  expect(result.getByText('Not saved')).toBeDefined()
  expect(result.getByText('75 / 100')).toBeDefined()
  expect(result.getByText('Total findings').nextSibling?.textContent).toBe('2')
  expect(result.getByText('Applicable rules').nextSibling?.textContent).toBe('2 of 3')
  expect(result.getByText(/100 only means that no violations were detected/)).toBeDefined()

  const findings = result.getAllByRole('listitem').map((item) => item.textContent)
  expect(findings[0]).toContain('HighSPEC-004 Missing acceptance criteria')
  expect(findings[0]).toContain('<img src=x alt="injected">')
  expect(findings[0]).toContain('Recommendation: Add testable <b>criteria</b>.')
  expect(findings[1]).toContain('MediumSPEC-002 Ambiguous language')
  expect(result.queryByRole('img')).toBeNull()

  const rows = result.getAllByRole('row').map((row) =>
    Array.from(row.children, (cell) => cell.textContent),
  )
  expect(rows).toEqual([
    ['Rule', 'Severity', 'Status', 'Penalty', 'Findings'],
    ['SPEC-002 Ambiguous language', 'Medium', 'Failed', '10', '1'],
    ['SPEC-004 Missing acceptance criteria', 'High', 'Failed', '15', '1'],
    ['SPEC-008 Missing boundary conditions', 'Low', 'Not applicable', '0', '0'],
  ])
})

test.each([
  [400, 'INVALID_REQUEST'],
  [400, 'STORY_EMPTY'],
  [400, 'STORY_TOO_LONG'],
  [422, 'NOT_A_REQUIREMENT'],
  [409, 'ANALYSIS_RUNNING'],
  [502, 'INVALID_ANALYSIS'],
  [503, 'AI_BUSY'],
  [503, 'AI_UNAVAILABLE'],
  [504, 'ANALYSIS_TIMEOUT'],
])('explains error %i %s, keeps the text and allows a retry', async (status, code) => {
  analyze.mockResolvedValueOnce(failure(status, code)).mockResolvedValueOnce(Response.json(REVIEW))
  await openPage()
  submit()

  expect((await screen.findByRole('alert')).textContent).toContain(`Message for ${code}.`)
  expect(input().value).toBe(STORY)
  expect(screen.queryByRole('region', { name: 'Review result' })).toBeNull()

  fireEvent.click(button('Try again'))
  expect(await screen.findByText('75 / 100')).toBeDefined()
  expect(screen.queryByRole('alert')).toBeNull()
  expect(analyze).toHaveBeenCalledTimes(2)
})

test('hides the old result as soon as the story is edited', async () => {
  analyze
    .mockResolvedValueOnce(Response.json(REVIEW))
    .mockResolvedValueOnce(Response.json({ ...REVIEW, score: 90 }))
  await openPage()
  submit()
  await screen.findByRole('region', { name: 'Review result' })

  type(EDITED_STORY)
  expect(screen.queryByRole('region', { name: 'Review result' })).toBeNull()
  expect(screen.queryByText(/Review complete/)).toBeNull()
  expect(input().value).toBe(EDITED_STORY)

  // The same text again is still a new edit, so the old result stays hidden.
  type(STORY)
  expect(screen.queryByRole('region', { name: 'Review result' })).toBeNull()
  expect(screen.queryByText(/Review complete/)).toBeNull()

  submit(EDITED_STORY)
  expect(await screen.findByText('90 / 100')).toBeDefined()
  expect(screen.getByText('Review complete. Score: 90 out of 100.')).toBeDefined()
  expect(screen.queryByText('75 / 100')).toBeNull()
})

test('hides the old error as soon as the story is edited', async () => {
  analyze
    .mockResolvedValueOnce(failure(503, 'AI_UNAVAILABLE'))
    .mockResolvedValueOnce(Response.json(REVIEW))
  await openPage()
  submit()
  await screen.findByRole('alert')

  type(EDITED_STORY)
  expect(screen.queryByRole('alert')).toBeNull()
  expect(input().value).toBe(EDITED_STORY)

  fireEvent.click(button('Review story'))
  expect(await screen.findByText('75 / 100')).toBeDefined()
  expect(analyze).toHaveBeenCalledTimes(2)
  expect(analyze.mock.calls[1]?.[0]?.body).toBe(JSON.stringify({ story: EDITED_STORY, expectedAccountId: 1 }))
})

test('keeps the edited story and hides the old result when a new review fails', async () => {
  analyze
    .mockResolvedValueOnce(Response.json(REVIEW))
    .mockResolvedValueOnce(failure(503, 'AI_UNAVAILABLE'))
    .mockResolvedValueOnce(Response.json({ ...REVIEW, score: 90 }))
  await openPage()
  submit()
  await screen.findByText('75 / 100')
  submit(EDITED_STORY)

  expect((await screen.findByRole('alert')).textContent).toContain('Message for AI_UNAVAILABLE.')
  expect(screen.queryByRole('region', { name: 'Review result' })).toBeNull()
  expect(screen.queryByText(/Review complete/)).toBeNull()
  expect(input().value).toBe(EDITED_STORY)

  fireEvent.click(button('Try again'))
  expect(await screen.findByText('90 / 100')).toBeDefined()
  expect(analyze).toHaveBeenCalledTimes(3)
  expect(analyze.mock.calls[2]?.[0]?.body).toBe(JSON.stringify({ story: EDITED_STORY, expectedAccountId: 1 }))
})

test.each(['USER_LIMIT', 'PRODUCT_LIMIT'])('shows the local retry time for %s', async (code) => {
  analyze.mockResolvedValue(failure(429, code, '2027-01-06T00:00:00Z'))
  await openPage()
  submit()

  // Midnight UTC is 01:00 in Warsaw in winter.
  expect((await screen.findByRole('alert')).textContent).toContain('6 Jan 2027, 01:00')
  expect(button('Try again').disabled).toBe(false)
  expect(input().value).toBe(STORY)
})

test('explains an error without details', async () => {
  analyze.mockResolvedValue(new Response('<html>Bad gateway</html>', { status: 502 }))
  await openPage()
  submit()

  expect((await screen.findByRole('alert')).textContent).toContain('Something went wrong')
})

test('leads to sign-in when the session has ended', async () => {
  analyze.mockImplementation(async () => {
    signedIn = false
    return new Response(null, { status: 401 })
  })
  const { queryClient } = await openPage()
  submit()

  expect(await screen.findByRole('link', { name: 'Sign in with Google' })).toBeDefined()
  await waitFor(() => expect(queryClient.getMutationCache().getAll()).toEqual([]))
})

test('shows nothing from the review when the session ends during a new review', async () => {
  analyze.mockResolvedValueOnce(Response.json(REVIEW)).mockImplementationOnce(async () => {
    signedIn = false
    return new Response(null, { status: 401 })
  })
  const { queryClient } = await openPage()
  submit()
  await screen.findByText('75 / 100')
  submit(EDITED_STORY)

  expect(await screen.findByRole('link', { name: 'Sign in with Google' })).toBeDefined()
  await waitFor(() => expect(queryClient.getMutationCache().getAll()).toEqual([]))
  expect(screen.queryByLabelText('User story')).toBeNull()
  expect(screen.queryByRole('region', { name: 'Review result' })).toBeNull()
  expect(screen.queryByText(/Review complete/)).toBeNull()
  expect(screen.queryByRole('alert')).toBeNull()
})

test('keeps the story when a review is refused but the user is still signed in', async () => {
  analyze
    .mockResolvedValueOnce(new Response(null, { status: 403 }))
    .mockResolvedValueOnce(Response.json(REVIEW))
  await openPage()
  submit()

  expect((await screen.findByRole('alert')).textContent).toContain('Something went wrong')
  expect(screen.getByText('Signed in as analyst@example.com')).toBeDefined()
  expect(input().value).toBe(STORY)

  fireEvent.click(button('Try again'))
  expect(await screen.findByText('75 / 100')).toBeDefined()
})

test("keeps the story when a review is refused and the session can't be checked", async () => {
  analyze
    .mockImplementationOnce(async () => {
      userCheckFails = true
      return new Response(null, { status: 401 })
    })
    .mockResolvedValueOnce(Response.json(REVIEW))
  await openPage()
  submit()

  expect((await screen.findByRole('alert')).textContent).toContain('Something went wrong')
  expect(input().value).toBe(STORY)

  userCheckFails = false
  fireEvent.click(button('Try again'))
  expect(await screen.findByText('75 / 100')).toBeDefined()
})

test('fails at once when offline and sends again only after a click', async () => {
  analyze.mockRejectedValueOnce(new TypeError('Failed to fetch'))
  analyze.mockResolvedValue(Response.json(REVIEW))
  await openPage()
  onlineManager.setOnline(false)
  submit()

  expect((await screen.findByRole('alert')).textContent).toContain("couldn't reach SpecLint")
  expect(input().value).toBe(STORY)

  onlineManager.setOnline(true)
  await new Promise((resolve) => setTimeout(resolve, 100))
  expect(analyze).toHaveBeenCalledTimes(1)

  fireEvent.click(button('Try again'))
  expect(await screen.findByText('75 / 100')).toBeDefined()
  expect(analyze).toHaveBeenCalledTimes(2)
})

test('forgets the story when the page closes and never stores it', async () => {
  const setItem = vi.spyOn(Storage.prototype, 'setItem')
  analyze.mockResolvedValue(Response.json(REVIEW))
  const { queryClient, page } = await openPage()
  submit()
  await screen.findByText('75 / 100')

  page.unmount()

  await waitFor(() => expect(queryClient.getMutationCache().getAll()).toEqual([]))
  expect(JSON.stringify(queryClient.getQueryCache().getAll().map((query) => query.state))).not.toContain(STORY)
  expect(setItem).not.toHaveBeenCalled()
  expect(document.cookie).not.toContain('clerk')
  expect(window.location.href).not.toContain('clerk')
})

test('forgets the story on sign-out, even while a review is running', async () => {
  analyze.mockReturnValue(new Promise(() => {}))
  const { queryClient } = await openPage()
  submit()
  await screen.findByText(/Reviewing your story/)
  expect(queryClient.getMutationCache().getAll()).toHaveLength(1)

  fireEvent.click(button('Sign out'))

  expect(await screen.findByRole('link', { name: 'Sign in with Google' })).toBeDefined()
  await waitFor(() => expect(queryClient.getMutationCache().getAll()).toEqual([]))
})

test('forgets the story when another user signs in from another tab', async () => {
  analyze.mockResolvedValue(Response.json(REVIEW))
  const { queryClient } = await openPage()
  submit()
  await screen.findByText('75 / 100')

  switchAccount()
  void queryClient.invalidateQueries()

  expect(await screen.findByText('Signed in as other@example.com')).toBeDefined()
  expect(input().value).toBe('')
  expect(screen.queryByText('75 / 100')).toBeNull()
})

test('never shows a late result to another user who signed in from another tab', async () => {
  const answer = holdAnswer()
  const { queryClient } = await openPage()
  submit()
  await screen.findByText(/Reviewing your story/)

  switchAccount()
  void queryClient.invalidateQueries()
  await screen.findByText('Signed in as other@example.com')
  expect(queryClient.getMutationCache().getAll()).toHaveLength(1)

  answer(Response.json(REVIEW))
  // The empty cache shows that the late answer has been processed.
  await waitFor(() => expect(queryClient.getMutationCache().getAll()).toEqual([]))
  expect(input().value).toBe('')
  expect(screen.queryByRole('region', { name: 'Review result' })).toBeNull()
  expect(screen.queryByText(/Review complete/)).toBeNull()

  analyze.mockResolvedValueOnce(Response.json({ ...REVIEW, score: 90 }))
  submit(EDITED_STORY)
  expect(await screen.findByText('90 / 100')).toBeDefined()
})

test('refuses a review and clears the old story when the account changed in another tab', async () => {
  const { queryClient } = await submitAfterAccountSwitch()

  expect(await screen.findByText('Signed in as other@example.com')).toBeDefined()
  expect(screen.getByRole('alert').textContent).toBe(ACCOUNT_NOTICE)
  await waitFor(() => expect(queryClient.getMutationCache().getAll()).toEqual([]))
  expect(input().value).toBe('')
  expect(screen.queryByRole('region', { name: 'Review result' })).toBeNull()
  expect(screen.queryByText(/Review complete/)).toBeNull()
  // The request names the displayed account, and nothing is sent again without a click.
  expect(analyze).toHaveBeenCalledTimes(2)
  expect(analyze.mock.calls[1]?.[0]?.body).toBe(
    JSON.stringify({ story: EDITED_STORY, expectedAccountId: 1 }),
  )
})

test("hides the previous user's data even if the new user can't be checked", async () => {
  const { queryClient } = await submitAfterAccountSwitch({ nextUserCheckFails: true })

  expect(await screen.findByText(/couldn't check whether you're signed in/)).toBeDefined()
  expect(screen.getByText(ACCOUNT_NOTICE)).toBeDefined()
  expect(screen.queryByText(/analyst@example.com/)).toBeNull()
  expect(screen.queryByLabelText('User story')).toBeNull()
  expect(screen.queryByRole('region', { name: 'Review result' })).toBeNull()
  await waitFor(() => expect(queryClient.getMutationCache().getAll()).toEqual([]))

  userCheckFails = false
  fireEvent.click(button('Try again'))
  expect(await screen.findByText('Signed in as other@example.com')).toBeDefined()
  expect(input().value).toBe('')
})

test('lets the new user start a review, which removes the account message', async () => {
  await submitAfterAccountSwitch()
  await screen.findByText('Signed in as other@example.com')
  expect(screen.getByText(ACCOUNT_NOTICE)).toBeDefined()

  const answer = holdAnswer()
  submit()
  await screen.findByText(/Reviewing your story/)
  expect(screen.queryByText(ACCOUNT_NOTICE)).toBeNull()
  expect(analyze.mock.calls[2]?.[0]?.body).toBe(
    JSON.stringify({ story: STORY, expectedAccountId: 2 }),
  )

  answer(Response.json({ ...REVIEW, score: 90 }))
  expect(await screen.findByText('90 / 100')).toBeDefined()
})

test('does not carry the account message to the sign-in page', async () => {
  await submitAfterAccountSwitch()
  await screen.findByText('Signed in as other@example.com')
  expect(screen.getByText(ACCOUNT_NOTICE)).toBeDefined()

  fireEvent.click(button('Sign out'))

  expect(await screen.findByRole('link', { name: 'Sign in with Google' })).toBeDefined()
  expect(screen.queryByText(ACCOUNT_NOTICE)).toBeNull()
})

test('clears the refused story even if the first user has signed in again', async () => {
  analyze.mockResolvedValueOnce(failure(409, 'ACCOUNT_CHANGED'))
  await openPage()
  submit()

  expect(await screen.findByText(ACCOUNT_NOTICE)).toBeDefined()
  expect(await screen.findByText('Signed in as analyst@example.com')).toBeDefined()
  await waitFor(() => expect(input().value).toBe(''))
  expect(screen.getAllByRole('alert')).toHaveLength(1)
})

test.each([401, 403])('explains the account change when a review is refused with %i', async (status) => {
  analyze.mockImplementationOnce(async () => {
    switchAccount()
    return new Response(null, { status })
  })
  await openPage()
  submit()

  expect(await screen.findByText(ACCOUNT_NOTICE)).toBeDefined()
  expect(screen.getByText('Signed in as other@example.com')).toBeDefined()
  expect(input().value).toBe('')
})

test("keeps the new user's text when the previous user's review is refused late", async () => {
  const answer = holdAnswer()
  const { queryClient } = await openPage()
  submit()
  await screen.findByText(/Reviewing your story/)

  switchAccount()
  void queryClient.invalidateQueries()
  await screen.findByText('Signed in as other@example.com')
  type(EDITED_STORY)
  // An unnecessary user check would now replace the page and lose the text.
  userCheckFails = true

  answer(failure(409, 'ACCOUNT_CHANGED'))
  // The message shows that the late refusal has reached the screen.
  expect(await screen.findByText(ACCOUNT_NOTICE)).toBeDefined()
  await waitFor(() => expect(queryClient.getMutationCache().getAll()).toEqual([]))
  expect(input().value).toBe(EDITED_STORY)
})

test("does not show an old refusal beside the new user's own review", async () => {
  const answerOld = holdAnswer()
  const { queryClient } = await openPage()
  submit()
  await screen.findByText(/Reviewing your story/)
  switchAccount()
  void queryClient.invalidateQueries()
  await screen.findByText('Signed in as other@example.com')

  analyze.mockResolvedValueOnce(Response.json({ ...REVIEW, score: 90 }))
  submit(EDITED_STORY)
  await screen.findByText('90 / 100')
  expect(queryClient.getMutationCache().getAll()).toHaveLength(2)

  answerOld(failure(409, 'ACCOUNT_CHANGED'))
  await waitFor(() => expect(queryClient.getMutationCache().getAll()).toHaveLength(1))
  expect(screen.queryByText(ACCOUNT_NOTICE)).toBeNull()
  expect(screen.getByText('90 / 100')).toBeDefined()
})

test('keeps new text when an old review is refused after switching away and back', async () => {
  const answerOld = holdAnswer()
  const { queryClient } = await openPage()
  submit()
  await screen.findByText(/Reviewing your story/)
  switchAccount()
  void queryClient.invalidateQueries()
  await screen.findByText('Signed in as other@example.com')
  accountId = 1
  email = 'analyst@example.com'
  void queryClient.invalidateQueries()
  await screen.findByText('Signed in as analyst@example.com')
  type(EDITED_STORY)
  // An unnecessary user check would now replace the page and lose the text.
  userCheckFails = true

  answerOld(failure(409, 'ACCOUNT_CHANGED'))
  expect(await screen.findByText(ACCOUNT_NOTICE)).toBeDefined()
  await waitFor(() => expect(queryClient.getMutationCache().getAll()).toEqual([]))
  expect(input().value).toBe(EDITED_STORY)
})
