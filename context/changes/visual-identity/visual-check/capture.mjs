// Opens every state of the app in Chrome with a fake API, checks its layout and takes screenshots.
// See README.md in this folder.
import { mkdir } from 'node:fs/promises'
import { createRequire } from 'node:module'
import path from 'node:path'

// playwright-core is installed in the temporary folder that this script is started from.
const { chromium } = createRequire(path.join(process.cwd(), 'capture.cjs'))('playwright-core')

const APP = process.env.APP_URL ?? 'http://localhost:5173'
const VIEWPORTS = {
  1536: { width: 1536, height: 1024 },
  1280: { width: 1280, height: 800 },
  640: { width: 640, height: 900 },
  390: { width: 390, height: 844 },
  375: { width: 375, height: 812 },
  360: { width: 360, height: 740 },
  320: { width: 320, height: 640 },
}
const EVERY_STATE = [1280, 390]
const PARALLEL_PAGES = 6

const [folder, ...only] = process.argv.slice(2)
if (!folder) {
  console.error('Usage: node capture.mjs <output folder> [state ...]')
  process.exit(2)
}
const output = path.resolve(folder)

// Synthetic data. Titles, severities, penalties and order match the backend.
const STORY = `As an accounting clerk, I want to export recent invoices and email them to my manager, so that monthly totals are ready on time.

The export should be fast and include all relevant invoices.`
const REVIEW_ID = '7f3a2c1b-0000-4000-8000-000000000000'
const POINTS = { HIGH: 15, MEDIUM: 10, LOW: 5 }

const rule = (ruleId, ruleTitle, severity, status, findingCount = 0) => ({
  ruleId,
  ruleTitle,
  severity,
  status,
  penalty: status === 'FAILED' ? POINTS[severity] : 0,
  findingCount,
})
const RULES = [
  rule('SPEC-001', 'Missing business value', 'LOW', 'PASSED'),
  rule('SPEC-002', 'Ambiguous language', 'MEDIUM', 'FAILED', 2),
  rule('SPEC-003', 'Multiple responsibilities', 'LOW', 'FAILED', 1),
  rule('SPEC-004', 'Missing acceptance criteria', 'HIGH', 'FAILED', 1),
  rule('SPEC-005', 'Untestable requirements', 'HIGH', 'NOT_APPLICABLE'),
  rule('SPEC-006', 'Logical contradictions', 'HIGH', 'PASSED'),
  rule('SPEC-007', 'Missing negative scenarios', 'MEDIUM', 'PASSED'),
  rule('SPEC-008', 'Missing boundary conditions', 'LOW', 'NOT_APPLICABLE'),
  rule('SPEC-009', 'Missing validation rules', 'MEDIUM', 'PASSED'),
  rule('SPEC-010', 'Undefined error handling', 'MEDIUM', 'FAILED', 1),
]

const finding = (ruleId, explanation, recommendation) => {
  const { ruleTitle, severity } = RULES.find((entry) => entry.ruleId === ruleId)
  return { ruleId, ruleTitle, severity, explanation, recommendation }
}
// The first two are the ones in the mockup, so the images can be compared.
const FINDINGS = [
  finding(
    'SPEC-004',
    'A tester cannot tell which columns the export must contain.',
    'Specify the file format, required columns and reporting period.',
  ),
  finding(
    'SPEC-002',
    'The word “recent” leaves the invoice period unclear.',
    'Define an exact period, such as the last 30 days.',
  ),
  finding(
    'SPEC-002',
    'The word “fast” can be read in more than one way.',
    'State the longest acceptable time for the export.',
  ),
  finding(
    'SPEC-010',
    'The story does not say what happens when the email cannot be delivered.',
    'Describe what the clerk sees after a failed delivery and whether the file stays available.',
  ),
  finding(
    'SPEC-003',
    'Creating the file and sending it could be delivered separately.',
    'Split the story in two, or explain why both parts are needed together.',
  ),
]

const RESULT = {
  score: 100 - RULES.reduce((sum, { penalty }) => sum + penalty, 0),
  totalFindings: FINDINGS.length,
  applicableRules: RULES.filter(({ status }) => status !== 'NOT_APPLICABLE').length,
  findings: FINDINGS,
  rules: RULES,
}
const SAVED_REVIEW = {
  id: REVIEW_ID,
  identifier: 'Review 7F3A2C1B',
  createdAt: '2026-12-30T09:15:00Z',
  score: RESULT.score,
  status: 'IN_PROGRESS',
  result: RESULT,
}

const json = (body, status = 200) => ({ status, json: body })
const LISTED = [
  ['7f3a2c1b', '2026-12-30T09:15:00Z', 60, 'IN_PROGRESS'],
  ['3c86548f', '2026-12-29T13:32:00Z', 75, 'NEW'],
  ['5d31117b', '2026-12-28T08:37:00Z', 90, 'COMPLETED'],
  ['13bc00e2', '2026-12-22T10:27:00Z', 85, 'IN_PROGRESS'],
  ['e53c3fd3', '2026-12-18T15:04:00Z', 85, 'COMPLETED'],
].map(([start, createdAt, score, status]) => ({
  id: `${start}-0000-4000-8000-000000000000`,
  identifier: `Review ${start.toUpperCase()}`,
  createdAt,
  score,
  status,
}))

const scored = (score, status, findings) => ({
  ...SAVED_REVIEW,
  score,
  result: {
    score,
    totalFindings: findings.length,
    applicableRules: RULES.length,
    findings,
    rules: RULES.map((entry) =>
      rule(entry.ruleId, entry.ruleTitle, entry.severity, status, status === 'FAILED' ? 1 : 0),
    ),
  },
})
const EVERY_RULE_FAILED = scored(
  0,
  'FAILED',
  RULES.map(({ ruleId }) => finding(ruleId, 'A synthetic explanation.', 'A synthetic recommendation.')),
)
const LONG_TEXT =
  'Nothing says when the export is complete. The story names the goal, but a tester cannot tell which columns the file must contain, which period it must cover, whether cancelled invoices belong in it, or what the clerk should see once the file is ready. Two people could build different exports and both would match this description, so the team would only discover the disagreement during acceptance.'
const LONG_REVIEW = {
  ...SAVED_REVIEW,
  result: {
    ...RESULT,
    findings: FINDINGS.map((entry) => ({
      ...entry,
      explanation: `${entry.explanation} ${LONG_TEXT} ${'Unbroken'.repeat(30)}`,
      recommendation: `${entry.recommendation} ${LONG_TEXT}`,
    })),
  },
}
const LONG_EMAIL = `${'a.very.long.synthetic.address.'.repeat(4)}analyst@subdomain.example.com`

const USER = { 'GET /api/me': json({ accountId: 1, email: 'analyst@example.com' }) }
const analysis = (answer) => ({ ...USER, 'POST /api/analyses': answer })
const opened = (review) => ({ ...USER, [`GET /api/reviews/${REVIEW_ID}`]: json(review) })
const list = (answer) => ({ ...USER, 'GET /api/reviews': answer })

const submit = async (page) => {
  await page.getByLabel('User story').fill(STORY)
  await page.getByRole('button', { name: 'Review story' }).click()
}
const showResult = async (page) => {
  await submit(page)
  await page.getByText(`${RESULT.score} / 100`, { exact: true }).waitFor()
}
const showOpened = (page) => page.getByRole('heading', { name: SAVED_REVIEW.identifier }).waitFor()

const signedOut = {
  api: { 'GET /api/me': { status: 401, body: '' } },
  fakedFailure: '/api/me',
  prepare: (page) => page.getByRole('link', { name: 'Sign in with Google' }).waitFor(),
}

/**
 * `api` lists every allowed request. `fakedFailure` is the only one that may fail, exactly once.
 * `sizes` adds widths. `inView` must be visible without scrolling, at the given width.
 */
const STATES = {
  'sign-in': {
    ...signedOut,
    path: '/sign-in',
    sizes: [1536, 375, 360],
    inView: { width: 390, find: (page) => page.getByRole('link', { name: 'Sign in with Google' }) },
  },
  'sign-in-error': { ...signedOut, path: '/sign-in?error' },
  empty: {
    api: USER,
    sizes: [375, 360],
    inView: { width: 1280, find: (page) => page.getByRole('button', { name: 'Review story' }) },
    prepare: (page) => page.getByLabel('User story').waitFor(),
  },
  filled: {
    api: USER,
    sizes: [1536],
    prepare: async (page) => {
      await page.getByLabel('User story').fill(STORY)
      // The mockup shows the text box without the focus ring.
      await page.getByLabel('User story').blur()
    },
  },
  'too-long': {
    api: USER,
    prepare: async (page) => {
      await page.getByLabel('User story').fill(STORY.padEnd(5001, ' The clerk exports invoices.'))
      await page.getByText('The story is too long.').waitFor()
    },
  },
  running: {
    api: analysis('never'),
    prepare: async (page) => {
      await submit(page)
      await page.getByText('Reviewing your story.').waitFor()
    },
  },
  error: {
    api: analysis(
      json(
        {
          code: 'INVALID_ANALYSIS',
          message: 'The AI service returned an unusable result, so there is no score.',
        },
        502,
      ),
    ),
    fakedFailure: '/api/analyses',
    prepare: async (page) => {
      await submit(page)
      await page.getByText('Your text is still here.').waitFor()
    },
  },
  'result-saved': {
    api: analysis(json({ ...RESULT, save: { state: 'SAVED', reviewId: REVIEW_ID } })),
    sizes: [1536],
    prepare: showResult,
    hasTable: true,
  },
  'result-not-saved': {
    api: analysis(json({ ...RESULT, save: { state: 'FAILED', reviewId: REVIEW_ID } })),
    prepare: showResult,
    hasTable: true,
  },
  list: {
    path: '/reviews',
    api: list(json(LISTED)),
    sizes: [1536, 375, 360, 320],
    prepare: (page) => page.getByRole('link', { name: LISTED[4].identifier }).waitFor(),
  },
  'list-empty': {
    path: '/reviews',
    api: list(json([])),
    prepare: (page) => page.getByText('You have no saved reviews yet.').waitFor(),
  },
  'list-loading': {
    path: '/reviews',
    api: list('never'),
    prepare: (page) => page.getByText('Loading your reviews…').waitFor(),
  },
  'list-error': {
    path: '/reviews',
    api: list({ status: 500, body: '' }),
    fakedFailure: '/api/reviews',
    prepare: (page) => page.getByRole('alert').waitFor(),
  },
  'opened-review': openedState(SAVED_REVIEW, { sizes: [1536, 640, 375, 360, 320] }),
  'score-0': openedState(EVERY_RULE_FAILED),
  'score-100': openedState(scored(100, 'PASSED', [])),
  'long-content': openedState(LONG_REVIEW, {
    api: { ...opened(LONG_REVIEW), 'GET /api/me': json({ accountId: 1, email: LONG_EMAIL }) },
  }),
  'delete-dialog': openedState(SAVED_REVIEW, {
    // The dialog covers the window, so a full-page image would show a backdrop that ends midway.
    windowOnly: true,
    prepare: async (page) => {
      await showOpened(page)
      await page.getByRole('button', { name: 'Delete review' }).click()
      await page.getByRole('alertdialog').waitFor()
    },
  }),
  'not-found': {
    path: '/missing',
    api: { 'GET /api/me': USER['GET /api/me'] },
    prepare: (page) => page.getByRole('heading', { name: 'Page not found' }).waitFor(),
  },
}

function openedState(review, overrides) {
  return {
    path: `/reviews/${REVIEW_ID}`,
    api: opened(review),
    prepare: showOpened,
    hasTable: true,
    ...overrides,
  }
}

/** Whether the score reaches into the count beside it. */
function scoreOverlaps() {
  const [score, count] = [...document.querySelectorAll('dl > div')]
  const right = Math.max(...[...score.querySelectorAll('dt, span:not(.sr-only)')].map((part) => part.getBoundingClientRect().right))
  const next = count.getBoundingClientRect()
  return next.top < score.getBoundingClientRect().bottom && right > next.left
}

/** Whether all five columns fit without sideways scrolling. */
function measureTable() {
  const table = document.querySelector('[data-slot="table"]')
  const box = table.parentElement
  const right = box.getBoundingClientRect().right
  const headers = [...table.querySelectorAll('thead th')]
  const visible = headers.filter((header) => header.getBoundingClientRect().right <= right + 0.5)
  return {
    needs: box.scrollWidth,
    has: box.clientWidth,
    fits: box.scrollWidth <= box.clientWidth && headers.length === 5 && visible.length === 5,
  }
}

async function capture(browser, name, width) {
  const state = STATES[name]
  const label = `${name}-${width}`
  const problems = []
  let failuresLeft = state.fakedFailure ? 1 : 0
  const context = await browser.newContext({
    viewport: VIEWPORTS[width],
    locale: 'en-GB',
    timezoneId: 'Europe/Warsaw',
    reducedMotion: 'reduce',
  })
  try {
    const page = await context.newPage()
    page.setDefaultTimeout(15_000)
    page.on('pageerror', (error) => problems.push(`page error: ${error.message}`))
    page.on('console', (message) => {
      if (message.type() !== 'error') {
        return
      }
      const { url } = message.location()
      const faked = URL.canParse(url) && new URL(url).pathname === state.fakedFailure
      if (faked && failuresLeft > 0) {
        failuresLeft -= 1
      } else {
        problems.push(`console error: ${message.text()}`)
      }
    })
    await page.route(
      (url) => url.pathname.startsWith('/api/'),
      async (route) => {
        const request = route.request()
        const key = `${request.method()} ${new URL(request.url()).pathname}`
        const answer = state.api[key]
        if (answer === undefined) {
          problems.push(`unexpected request: ${key}`)
          await route.abort()
        } else if (answer !== 'never') {
          await route.fulfill(answer)
        }
      },
    )

    await page.goto(APP + (state.path ?? '/'))
    await state.prepare(page)
    await page.mouse.move(0, 0)
    await page.evaluate(() => document.fonts.ready.then(() => undefined))
    if (state.inView?.width === width) {
      const box = await state.inView.find(page).boundingBox()
      if (box.y + box.height > VIEWPORTS[width].height) {
        problems.push(`the main button ends at ${Math.round(box.y + box.height)} px, below the fold`)
      }
    }
    const pageWidth = await page.evaluate(() => document.documentElement.scrollWidth)
    if (pageWidth > width) {
      problems.push(`the page scrolls sideways: ${pageWidth} px`)
    }
    await page.screenshot({
      path: path.join(output, `${label}.png`),
      fullPage: !state.windowOnly,
      animations: 'disabled',
    })

    let table = ''
    if (state.hasTable) {
      if (await page.evaluate(scoreOverlaps)) {
        problems.push('the score overlaps the findings count')
      }
      const { needs, has, fits } = await page.evaluate(measureTable)
      table = `  table needs ${needs} px, has ${has} px: ${fits ? 'fits' : 'CUT OFF'}`
      if (!fits && width >= 360) {
        problems.push('the breakdown table is cut off')
      }
    }
    return { label, table, problems }
  } catch (error) {
    problems.push(String(error.message).split('\n')[0])
    return { label, table: '', problems }
  } finally {
    await context.close()
  }
}

await mkdir(output, { recursive: true })
const unknown = only.filter((name) => !STATES[name])
if (unknown.length > 0) {
  console.error(`Unknown state: ${unknown.join(', ')}`)
  process.exit(2)
}
const browser = await chromium.launch({ channel: 'chrome' })
const names = only.length > 0 ? only : Object.keys(STATES)
const jobs = names.flatMap((name) =>
  [...(STATES[name].sizes ?? []), ...EVERY_STATE].map((width) => [name, width]),
)
const results = []
const next = jobs.entries()
await Promise.all(
  Array.from({ length: PARALLEL_PAGES }, async () => {
    for (const [index, [name, width]] of next) {
      results[index] = await capture(browser, name, width)
    }
  }),
)
await browser.close()

for (const { label, table, problems } of results) {
  console.log(`${problems.length === 0 ? 'PASS' : 'FAIL'}  ${label}${table}`)
  problems.forEach((problem) => console.log(`      ${problem}`))
}
const failed = results.filter(({ problems }) => problems.length > 0).length
console.log(failed === 0 ? `ALL PASSED: ${results.length} screenshots` : `${failed} FAILED`)
process.exitCode = failed === 0 ? 0 : 1
