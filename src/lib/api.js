// Shared helpers for parsing API error envelopes.
// Every backend endpoint responds with { ok:false, error:{ code, message } }.
// Older endpoints / proxies may return { error: "string" }, so handle both.

export class ApiError extends Error {
  constructor(message, code = 'request_failed', status = 0) {
    super(message)
    this.name = 'ApiError'
    this.code = code
    this.status = status
  }
}

export function apiErrorMessage(data, status, fallback = 'Request failed') {
  const e = data?.error
  if (typeof e === 'string' && e) return e
  if (e && typeof e === 'object') {
    if (typeof e.message === 'string' && e.message) return e.message
    if (typeof e.code === 'string' && e.code) return e.code
  }
  if (typeof data?.message === 'string' && data.message) return data.message
  return status ? `${fallback} (${status})` : fallback
}

export function parseApiError(data, status, fallback = 'Request failed') {
  const e = data?.error
  let code = 'request_failed'
  if (e && typeof e === 'object' && typeof e.code === 'string') code = e.code
  else if (typeof data?.code === 'string') code = data.code
  return new ApiError(apiErrorMessage(data, status, fallback), code, status || 0)
}

// Human-readable message from any thrown value.
export function errMessage(err, fallback = 'Something went wrong') {
  if (!err) return fallback
  if (typeof err === 'string') return err
  if (typeof err.message === 'string' && err.message && err.message !== '[object Object]') {
    return err.message
  }
  if (typeof err.code === 'string' && err.code) return err.code
  return fallback
}
