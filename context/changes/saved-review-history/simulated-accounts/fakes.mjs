// Throwaway stand-ins for Google sign-in (9100) and the Claude API (9101). Local only.
import { createServer } from 'node:http'
import { generateKeyPairSync, randomUUID, sign } from 'node:crypto'
const { publicKey, privateKey } = generateKeyPairSync('rsa', { modulusLength: 2048 })
const b64 = (v) => Buffer.from(typeof v === 'string' ? v : JSON.stringify(v)).toString('base64url')
const codes = new Map()
const read = async (req) => { let b = ''; for await (const c of req) b += c; return b }
const json = (res, status, v) => { res.writeHead(status, { 'content-type': 'application/json' }); res.end(JSON.stringify(v)) }
createServer(async (req, res) => {
  const url = new URL(req.url, 'http://localhost:9100'), q = url.searchParams
  if (url.pathname === '/authorize') {
    const user = q.get('user')
    if (!user) { res.writeHead(200, { 'content-type': 'text/html' }); return res.end(['a', 'b'].map((u) => `<p><a id="${u}" href="${req.url}&user=${u}">Continue as user ${u.toUpperCase()}</a></p>`).join('')) }
    const code = randomUUID(); codes.set(code, { user, nonce: q.get('nonce'), aud: q.get('client_id') })
    res.writeHead(302, { location: `${q.get('redirect_uri')}?code=${code}&state=${encodeURIComponent(q.get('state'))}` }); return res.end()
  }
  if (url.pathname === '/token') {
    const grant = codes.get(new URLSearchParams(await read(req)).get('code')); if (!grant) return json(res, 400, { error: 'invalid_grant' })
    const now = Math.floor(Date.now() / 1000)
    const data = `${b64({ alg: 'RS256', kid: 'sim' })}.${b64({ iss: 'https://accounts.google.com', sub: `simulated-${grant.user}`, aud: grant.aud, nonce: grant.nonce, email: `${grant.user}@example.com`, iat: now, exp: now + 3600 })}`
    return json(res, 200, { access_token: 'sim', token_type: 'Bearer', expires_in: 3600, scope: 'openid email profile', id_token: `${data}.${sign('RSA-SHA256', Buffer.from(data), privateKey).toString('base64url')}` })
  }
  if (url.pathname === '/jwks') return json(res, 200, { keys: [{ ...publicKey.export({ format: 'jwk' }), kid: 'sim', alg: 'RS256', use: 'sig' }] })
  json(res, 404, {})
}).listen(9100, '127.0.0.1')
let calls = 0
createServer(async (req, res) => {
  if (req.url === '/count') return json(res, 200, { calls })
  await read(req); calls++
  const evaluations = Object.fromEntries(Array.from({ length: 10 }, (_, i) => [`SPEC-${String(i + 1).padStart(3, '0')}`, i === 3
    ? { findings: [{ explanation: 'Completion cannot be verified.', recommendation: 'Add criteria.', done: true }], status: 'FAILED' } : { findings: [], status: 'PASSED' }]))
  json(res, 200, { id: 'msg_1', type: 'message', role: 'assistant', model: 'claude-haiku-5-5', stop_reason: 'end_turn', usage: { input_tokens: 1, output_tokens: 1 },
    content: [{ type: 'text', text: JSON.stringify({ analyzable: true, rejectionReason: null, evaluations }) }] })
}).listen(9101, '127.0.0.1', () => console.log('fakes ready'))
