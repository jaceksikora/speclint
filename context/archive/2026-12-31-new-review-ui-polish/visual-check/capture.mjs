// Takes the same screenshots before and after the visual change. See README.md in this folder.
import { mkdir } from 'node:fs/promises'
import { createRequire } from 'node:module'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

// playwright-core is installed in the temporary folder that this script is started from.
const { chromium } = createRequire(path.join(process.cwd(), 'capture.cjs'))('playwright-core')

const APP = process.env.APP_URL ?? 'http://localhost:5173'
const VIEWPORTS = { desktop: { width: 1280, height: 800 }, mobile: { width: 390, height: 844 } }
const PARALLEL_PAGES = 4

const [set, otherFolder] = process.argv.slice(2)
if (set !== 'before' && set !== 'after') {
  console.error('Usage: node capture.mjs <before|after> [other output folder]')
  process.exit(2)
}
const here = path.dirname(fileURLToPath(import.meta.url))
const output = otherFolder ? path.resolve(otherFolder) : path.join(here, '..', 'screenshots', set)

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
  rule('SPEC-002', 'Ambiguous language', 'MEDIUM', 'FAILED', 1),
  rule('SPEC-003', 'Multiple responsibilities', 'LOW', 'FAILED', 1),
  rule('SPEC-004', 'Missing acceptance criteria', 'HIGH', 'FAILED', 2),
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
const FINDINGS = [
  finding(
    'SPEC-004',
    'Nothing says when the export is complete. The story names the goal, but a tester cannot tell which columns the file must contain, which period it must cover, whether cancelled invoices belong in it, or what the clerk should see once the file is ready. Two people could build different exports and both would match this description, so the team would only discover the disagreement during acceptance.',
    'Add criteria for the file format, the columns, the period and the confirmation shown to the clerk.',
  ),
  finding(
    'SPEC-004',
    'The email to the manager has no criterion.',
    'State who receives the email and what it contains.',
  ),
  finding(
    'SPEC-002',
    'Several words can be read in more than one way, so the selected invoices are not defined.',
    'Replace them with an exact period, for example the last 30 days.',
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
const USER = { 'GET /api/me': json({ accountId: 1, email: 'analyst@example.com' }) }
const analysis = (answer) => ({ ...USER, 'POST /api/analyses': answer })
const OPENED = { ...USER, [`GET /api/reviews/${REVIEW_ID}`]: json(SAVED_REVIEW) }

const submit = async (page) => {
  await page.getByLabel('User story').fill(STORY)
  await page.getByRole('button', { name: 'Review story' }).click()
}
const showResult = async (page) => {
  await submit(page)
  await page.getByText(`${RESULT.score} / 100`, { exact: true }).waitFor()
}
const showOpened = (page) => page.getByRole('heading', { name: SAVED_REVIEW.identifier }).waitFor()

/** `api` lists every allowed request. `fakedFailure` is the only one that may fail, exactly once. */
const STATES = {
  empty: { api: USER, prepare: (page) => page.getByLabel('User story').waitFor() },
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
    prepare: showResult,
    hasTable: true,
  },
  'result-not-saved': {
    api: analysis(json({ ...RESULT, save: { state: 'FAILED', reviewId: REVIEW_ID } })),
    prepare: showResult,
    hasTable: true,
  },
  'opened-review': {
    path: `/reviews/${REVIEW_ID}`,
    api: OPENED,
    prepare: showOpened,
    hasTable: true,
  },
  'delete-dialog': {
    path: `/reviews/${REVIEW_ID}`,
    api: OPENED,
    // The dialog covers the window, so a full-page image would show a backdrop that ends midway.
    windowOnly: true,
    prepare: async (page) => {
      await showOpened(page)
      await page.getByRole('button', { name: 'Delete review' }).click()
      await page.getByRole('alertdialog').waitFor()
    },
  },
  'sign-in': {
    path: '/sign-in',
    api: { 'GET /api/me': { status: 401, body: '' } },
    fakedFailure: '/api/me',
    prepare: (page) => page.getByRole('link', { name: 'Sign in with Google' }).waitFor(),
  },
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

async function capture(browser, name, size) {
  const state = STATES[name]
  const label = `${name}-${size}`
  const problems = []
  let failuresLeft = state.fakedFailure ? 1 : 0
  const context = await browser.newContext({
    viewport: VIEWPORTS[size],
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
    await page.screenshot({
      path: path.join(output, `${label}.png`),
      fullPage: !state.windowOnly,
      animations: 'disabled',
    })

    let table = ''
    if (state.hasTable) {
      const { needs, has, fits } = await page.evaluate(measureTable)
      table = `  table needs ${needs} px, has ${has} px: ${fits ? 'fits' : 'CUT OFF'}`
      // The old look is known to cut the table off, so there this is only reported.
      if (!fits && set === 'after') {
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
const browser = await chromium.launch({ channel: 'chrome' })
const jobs = Object.keys(STATES).flatMap((name) => Object.keys(VIEWPORTS).map((size) => [name, size]))
const results = []
const next = jobs.entries()
await Promise.all(
  Array.from({ length: PARALLEL_PAGES }, async () => {
    for (const [index, [name, size]] of next) {
      results[index] = await capture(browser, name, size)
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
