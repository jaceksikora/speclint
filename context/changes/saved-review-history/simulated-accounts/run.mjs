import { chromium } from 'playwright-core'
import { execSync } from 'node:child_process'
const APP = 'http://localhost:5173'
let failed = 0
const check = (name, ok, extra = '') => { if (!ok) failed++; console.log(`${ok ? 'PASS' : 'FAIL'}  ${name}${ok ? '' : ' ' + extra}`) }
const cid = execSync('docker ps -q --filter label=org.testcontainers=true --filter ancestor=postgres:18-alpine').toString().trim().split('\n')
if (cid.length !== 1) throw new Error('expected one throwaway database')
const sql = (q) => execSync(`docker exec -i ${cid[0]} psql -U test -d test -At`, { input: q }).toString().trim()
const calls = async () => (await (await fetch('http://127.0.0.1:9101/count')).json()).calls
const browser = await chromium.launch({ channel: 'chrome' })
const context = await browser.newContext()
const signIn = async (page, user) => {
  await page.goto(APP + '/sign-in'); await page.getByRole('link', { name: 'Sign in with Google' }).click()
  if (!page.url().startsWith('http://127.0.0.1:9100/')) throw new Error('not the local sign-in: ' + new URL(page.url()).host)
  await page.click('#' + user); await page.getByText(`Signed in as ${user}@example.com`).waitFor()
}
const signOut = async (page) => { await page.getByRole('button', { name: 'Sign out' }).click(); await page.getByRole('link', { name: 'Sign in with Google' }).waitFor() }
const review = async (page, text) => {
  await page.getByLabel('User story').fill(text); await page.getByRole('button', { name: 'Review story' }).click()
  await page.getByText('This review is saved in your account').waitFor()
}
const tabA = await context.newPage()
// Records every state of the page, so even a brief wrong combination is noticed.
await context.addInitScript(() => { window.seen = new Set(); new MutationObserver(() => { const t = document.body?.innerText ?? ''; window.seen.add([t.match(/Signed in as (\S+)/)?.[1] ?? 'nobody', ...new Set(t.match(/Review [0-9A-F]{8}/g) ?? [])].join(' + ')) }).observe(document, { childList: true, subtree: true, characterData: true }) })
await signIn(tabA, 'a'); await review(tabA, 'As a clerk, I want to print an invoice.')
await tabA.getByRole('link', { name: 'Saved reviews' }).click()
await tabA.getByRole('link', { name: /^Review / }).click()
await tabA.getByLabel('Review status').selectOption('IN_PROGRESS'); await tabA.getByText('Status saved.').waitFor()
await signOut(tabA)
await signIn(tabA, 'b'); await review(tabA, 'As a manager, I want to approve a request.'); await signOut(tabA)
const [idA, idB, accA, accB] = ['a', 'b'].map((u) => sql(`SELECT r.id FROM review r JOIN app_user u ON u.id=r.user_id WHERE google_subject='simulated-${u}'`)).concat(['a', 'b'].map((u) => sql(`SELECT id FROM app_user WHERE google_subject='simulated-${u}'`)))
const name = (id) => 'Review ' + id.slice(0, 8).toUpperCase(), A = name(idA), B = name(idB)
const snapshot = () => sql(`SELECT * FROM review ORDER BY id; SELECT * FROM review_version ORDER BY id; SELECT * FROM rule_result ORDER BY 1,2; SELECT * FROM finding ORDER BY id`)
check('setup: one review per user, A is IN_PROGRESS', idA && idB && sql(`SELECT status FROM review WHERE id='${idA}'`) === 'IN_PROGRESS')
const before = snapshot(), usage = sql('SELECT count(*) FROM analysis_usage'), aiCalls = await calls()

async function switchThen(label, prepare, act, notice, after) {
  await context.clearCookies(); await signIn(tabA, 'a'); await prepare()
  const loaded = Date.now()
  const tabB = await context.newPage(); await tabB.goto(APP); await signOut(tabB); await signIn(tabB, 'b')
  check(`${label}: old tab still shows A before acting`, await tabA.getByText('Signed in as a@example.com').isVisible())
  await tabA.evaluate(() => window.seen.clear())
  const answers = []; const listen = (r) => { if (r.url().includes('/api/')) answers.push(`${r.request().method()} ${new URL(r.url()).pathname.replace(/[0-9a-f-]{36}/, ':id')} ${r.status()}`) }
  tabA.on('response', listen); await act()
  await tabA.getByText(notice).waitFor(); await tabA.getByText('Signed in as b@example.com').waitFor(); await after(); await tabA.waitForLoadState('networkidle')
  tabA.off('response', listen)
  const seen = await tabA.evaluate(() => [...window.seen])
  check(`${label}: message and B's email`, true)
  check(`${label}: acted within 60 s`, Date.now() - loaded < 60000)
  check(`${label}: server refused with 409`, / 409$/.test(answers[0]), answers.join())
  check(`${label}: no review ever under the wrong email`, !seen.some((s) => (s.includes('b@') && s.includes(A)) || (!s.startsWith('b@') && s.includes(B)) || (s.startsWith('nobody') && s.includes(A))), seen.join(' | '))
  await tabA.screenshot({ path: `${label.replace(/\W+/g, '-')}.png` })
  console.log(`      requests: ${answers.join(', ')}`)
  await tabB.close()
}
await switchThen('5.10 submit', async () => {}, async () => {
  await tabA.getByLabel('User story').fill('As a clerk, I want SECRET-A-TEXT.'); await tabA.getByRole('button', { name: 'Review story' }).click()
}, 'Your account has changed, so the review was not submitted. The previous text was cleared.', async () => check('5.10 submit: form is empty', (await tabA.getByLabel('User story').inputValue()) === ''))
const ACTION = "Your account has changed, so the action was not completed. The previous user's data was cleared."
await switchThen('5.11 list', async () => {}, () => tabA.getByRole('link', { name: 'Saved reviews' }).click(), ACTION, async () => {
  await tabA.getByRole('link', { name: B }).waitFor(); check("5.11 list: only B's review is listed", (await tabA.getByRole('link', { name: /^Review [0-9A-F]{8}/ }).count()) === 1) })
await switchThen('5.11 status', async () => { await tabA.getByRole('link', { name: 'Saved reviews' }).click(); await tabA.getByRole('link', { name: A }).click(); await tabA.getByLabel('Review status').waitFor() },
  () => tabA.getByLabel('Review status').selectOption('COMPLETED'), ACTION, () => tabA.getByRole('heading', { name: 'Review not found' }).waitFor())
// Direct requests in B's real session, past the page.
const direct = await tabA.evaluate(async ([idA, accA, accB]) => {
  const csrf = decodeURIComponent(document.cookie.match(/XSRF-TOKEN=([^;]+)/)[1]), out = {}
  for (const [who, acc] of [['own account', accB], ["A's account", accA]]) for (const [m, p, body] of [['GET', ''], ['PATCH', '', '{"status":"COMPLETED"}'], ['POST', '/save']])
    out[`${m} ${p || '/'} naming ${who}`] = (await fetch(`/api/reviews/${idA}${p}`, { method: m, body, headers: { 'X-Displayed-Account': acc, 'X-XSRF-TOKEN': csrf, 'Content-Type': 'application/json' } })).status
  return out }, [idA, accA, accB])
for (const [k, v] of Object.entries(direct)) check(`B requests A's review: ${k} -> ${v}`, v === (k.includes('own') ? 404 : 409))
check('database: all review rows are unchanged, A is still IN_PROGRESS', snapshot() === before)
check('refused submission used no daily limit and no AI call', sql('SELECT count(*) FROM analysis_usage') === usage && (await calls()) === aiCalls)
await context.clearCookies(); await signIn(tabA, 'a'); await tabA.getByRole('link', { name: 'Saved reviews' }).click(); await tabA.getByRole('link', { name: A }).click()
check('A signs in again: status is still In progress', (await tabA.getByLabel('Review status').inputValue()) === 'IN_PROGRESS')
console.log(`total calls to the fake AI: ${await calls()}`); await browser.close(); console.log(failed ? `${failed} FAILED` : 'ALL PASSED'); process.exit(failed ? 1 : 0)
