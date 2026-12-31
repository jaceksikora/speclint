interface ErrorDetails {
  code?: string
  /** Written by the backend for users. Not logged. */
  userMessage?: string
  retryAt?: Date
}

export class ApiError extends Error {
  readonly status: number
  readonly code?: string
  readonly userMessage?: string
  readonly retryAt?: Date

  constructor(status: number, details: ErrorDetails = {}) {
    super(`Request failed with status ${status}`)
    this.name = 'ApiError'
    this.status = status
    this.code = details.code
    this.userMessage = details.userMessage
    this.retryAt = details.retryAt
  }
}

/** Explains any failed request to the user. */
export function describeError(error: Error) {
  if (!(error instanceof ApiError)) {
    return "We couldn't reach SpecLint. Check your connection and try again."
  }
  const message = error.userMessage ?? 'Something went wrong. Please try again.'
  if (!error.retryAt) {
    return message
  }
  const time = error.retryAt.toLocaleString('en-GB', { dateStyle: 'medium', timeStyle: 'short' })
  return `${message} You can try again from ${time}, your local time.`
}

/** Calls the backend and throws ApiError for any unsuccessful response. */
export async function apiFetch(path: string, init: RequestInit = {}): Promise<Response> {
  const headers = new Headers(init.headers)
  const method = (init.method ?? 'GET').toUpperCase()
  if (method !== 'GET') {
    // The backend rejects changes that do not echo its CSRF cookie in this header.
    const token = readCookie('XSRF-TOKEN')
    if (token) {
      headers.set('X-XSRF-TOKEN', token)
    }
  }
  const response = await fetch(path, { ...init, headers })
  if (!response.ok) {
    throw new ApiError(response.status, await readErrorDetails(response))
  }
  return response
}

/** Many errors, such as 401, have no JSON body. */
async function readErrorDetails(response: Response): Promise<ErrorDetails> {
  let body: unknown
  try {
    body = await response.json()
  } catch {
    return {}
  }
  if (typeof body !== 'object' || body === null) {
    return {}
  }
  const { code, message, retryAt } = body as Record<string, unknown>
  const retryDate = typeof retryAt === 'string' ? new Date(retryAt) : undefined
  return {
    code: typeof code === 'string' ? code : undefined,
    userMessage: typeof message === 'string' ? message : undefined,
    retryAt: retryDate && !Number.isNaN(retryDate.getTime()) ? retryDate : undefined,
  }
}

function readCookie(name: string): string | undefined {
  const prefix = `${name}=`
  const entry = document.cookie.split('; ').find((cookie) => cookie.startsWith(prefix))
  return entry && decodeURIComponent(entry.slice(prefix.length))
}
