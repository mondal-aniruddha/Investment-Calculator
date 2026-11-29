/**
 * httpClient.js — Centralized resilient HTTP client for the InFinance frontend.
 *
 * Capabilities:
 *  - Reads base URL from canonical env configuration.
 *  - Automatically attaches Authorization Bearer token from sessionStorage.
 *  - Handles request timeouts via AbortController.
 *  - Retries idempotent GET requests on network failures / 503 responses.
 *  - Dispatches 'infinance-session-expired' and clears credentials on 401.
 *  - Normalizes errors to typed ApiError with status, code, message, fieldErrors, correlationId.
 */
import { ApiError } from './ApiError'
import { API_BASE_URL } from '../config/env'

export { ApiError }

const DEFAULT_TIMEOUT_MS = 15000
const MAX_GET_RETRIES = 2

let memoryAccessToken = null
let refreshPromise = null

export function setAccessToken(token) {
  memoryAccessToken = token || null
}

export function getAccessToken() {
  return memoryAccessToken
}

function getXsrfToken() {
  if (typeof document === 'undefined' || !document.cookie) return null
  const match = document.cookie.match(/(?:^|;\s*)XSRF-TOKEN=([^;]+)/)
  return match ? decodeURIComponent(match[1]) : null
}

export async function ensureCsrfToken() {
  const existing = getXsrfToken()
  if (existing) return existing
  try {
    await fetch(getApiUrl('/api/v1/auth/csrf'), {
      method: 'GET',
      credentials: 'include',
    })
  } catch {
    // Ignore when backend is unreachable
  }
  return getXsrfToken()
}

export async function refreshAccessToken() {
  if (refreshPromise) return refreshPromise
  refreshPromise = (async () => {
    try {
      const xsrf = await ensureCsrfToken()
      const res = await fetch(getApiUrl('/api/v1/auth/refresh'), {
        method: 'POST',
        credentials: 'include',
        headers: {
          'Content-Type': 'application/json',
          ...(xsrf ? { 'X-XSRF-TOKEN': xsrf } : {}),
        },
      })
      if (!res.ok) {
        memoryAccessToken = null
        return null
      }
      const data = await res.json()
      if (data?.token) {
        memoryAccessToken = data.token
        return data
      }
      return null
    } catch {
      return null
    } finally {
      refreshPromise = null
    }
  })()
  return refreshPromise
}

export function getApiUrl(path) {
  if (!path) return ''
  if (path.startsWith('http://') || path.startsWith('https://')) return path
  const cleanPath = path.startsWith('/') ? path : `/${path}`
  return API_BASE_URL ? `${API_BASE_URL}${cleanPath}` : cleanPath
}

function wait(ms) {
  return new Promise((resolve) => setTimeout(resolve, ms))
}

/**
 * Executes an authenticated and resilient HTTP request.
 *
 * @param {string} path  API endpoint path
 * @param {RequestInit & { timeoutMs?: number; skipRetry?: boolean }} options
 * @returns {Promise<any>}
 */
export async function request(path, options = {}) {
  const token = memoryAccessToken

  const {
    timeoutMs = DEFAULT_TIMEOUT_MS,
    skipRetry = false,
    _isRefreshRetry = false,
    signal: userSignal,
    headers: customHeaders = {},
    ...fetchOptions
  } = options

  const method = (fetchOptions.method || 'GET').toUpperCase()
  const isIdempotentGet = method === 'GET'
  const maxAttempts = isIdempotentGet && !skipRetry ? 1 + MAX_GET_RETRIES : 1

  const url = getApiUrl(path)
  const isAuthPath = path.startsWith('/api/v1/auth/')
  const xsrf =
    path === '/api/v1/auth/refresh' || path === '/api/v1/auth/logout' ? getXsrfToken() : null
  const headers = {
    'Content-Type': 'application/json',
    ...(token ? { Authorization: `Bearer ${token}` } : {}),
    ...(xsrf ? { 'X-XSRF-TOKEN': xsrf } : {}),
    ...customHeaders,
  }

  let lastError = null

  for (let attempt = 1; attempt <= maxAttempts; attempt++) {
    const controller = new AbortController()
    let timeoutId = null

    if (timeoutMs > 0) {
      timeoutId = setTimeout(() => {
        controller.abort(new Error(`Request timed out after ${timeoutMs}ms`))
      }, timeoutMs)
    }

    const onUserAbort = () => controller.abort(userSignal?.reason)
    if (userSignal) {
      if (userSignal.aborted) {
        controller.abort(userSignal.reason)
      } else {
        userSignal.addEventListener('abort', onUserAbort, { once: true })
      }
    }

    try {
      const response = await fetch(url, {
        ...fetchOptions,
        method,
        headers,
        ...(isAuthPath ? { credentials: 'include' } : {}),
        signal: controller.signal,
      })

      if (timeoutId) clearTimeout(timeoutId)
      if (userSignal) userSignal.removeEventListener('abort', onUserAbort)

      const correlationId = response.headers.get('X-Correlation-ID')
      const contentType = response.headers.get('content-type') || ''
      const isHtmlHeader = contentType.toLowerCase().includes('text/html')

      const text = await response.text()
      const isHtmlBody = /^\s*<!doctype/i.test(text) || /^\s*<html/i.test(text)
      const isHtml = isHtmlHeader || isHtmlBody

      // Detect HTML fallback (e.g. Netlify 200 SPA rewrite for missing backend or 503 error page)
      if (isHtml) {
        throw new ApiError({
          status: response.status,
          code: 'API_UNREACHABLE',
          message: "We couldn't reach the InFinance server. Please try again in a few minutes.",
          correlationId,
        })
      }

      // Global 401 handling — attempt one silent refresh, then clear session and notify subscribers
      if (response.status === 401) {
        const canTryRefresh =
          !_isRefreshRetry &&
          token &&
          path !== '/api/v1/auth/refresh' &&
          path !== '/api/v1/auth/login' &&
          path !== '/api/v1/auth/logout'

        if (canTryRefresh) {
          const refreshed = await refreshAccessToken()
          if (refreshed?.token) {
            return request(path, { ...options, _isRefreshRetry: true })
          }
        }

        memoryAccessToken = null
        if (typeof window !== 'undefined' && typeof window.dispatchEvent === 'function') {
          window.dispatchEvent(new CustomEvent('infinance-session-expired'))
        }
      }

      // If status is 503 and we have retry attempts remaining for GET
      if (response.status === 503 && isIdempotentGet && attempt < maxAttempts) {
        await wait(300 * Math.pow(2, attempt - 1))
        continue
      }

      let payload = {}
      if (text.trim()) {
        try {
          payload = JSON.parse(text)
        } catch {
          throw new ApiError({
            status: response.status,
            code: 'INVALID_JSON_RESPONSE',
            message: `The server returned an unparseable response (${response.status}).`,
            correlationId,
          })
        }
      }

      if (!response.ok) {
        let friendlyMessage = payload.message || payload.error
        if (response.status === 429) {
          friendlyMessage =
            friendlyMessage || 'Too many requests. Please wait a moment and try again.'
        } else if (response.status === 503) {
          friendlyMessage =
            friendlyMessage || 'Service is temporarily unavailable. Please try again shortly.'
        } else if (response.status === 401) {
          friendlyMessage = friendlyMessage || 'Your session has expired. Please sign in again.'
        } else if (response.status === 403) {
          friendlyMessage = friendlyMessage || 'You do not have permission to perform this action.'
        } else if (!friendlyMessage) {
          friendlyMessage = `Server returned error (${response.status}).`
        }

        throw new ApiError({
          status: response.status,
          code:
            payload.code ||
            (response.status === 429 ? 'RATE_LIMIT_EXCEEDED' : `HTTP_${response.status}`),
          message: friendlyMessage,
          fieldErrors: payload.fieldErrors || [],
          correlationId: payload.correlationId || correlationId,
        })
      }

      return payload
    } catch (err) {
      if (timeoutId) clearTimeout(timeoutId)
      if (userSignal) userSignal.removeEventListener('abort', onUserAbort)

      if (err instanceof ApiError) {
        throw err
      }

      if (userSignal?.aborted) {
        throw new ApiError({
          status: 0,
          code: 'REQUEST_ABORTED',
          message: 'Request was cancelled.',
        })
      }

      const isTimeout = err?.name === 'AbortError' || err?.message?.includes('timed out')
      lastError = new ApiError({
        status: isTimeout ? 408 : 0,
        code: isTimeout ? 'REQUEST_TIMEOUT' : 'NETWORK_ERROR',
        message: isTimeout
          ? 'Request timed out. Please check your connection and try again.'
          : 'Unable to reach the server. Please check your network connection.',
      })

      if (isIdempotentGet && attempt < maxAttempts) {
        await wait(300 * Math.pow(2, attempt - 1))
        continue
      }

      throw lastError
    }
  }

  throw lastError
}

/**
 * Convenience HTTP method wrappers.
 */
export const httpClient = {
  get: (path, options) => request(path, { ...options, method: 'GET' }),
  post: (path, body, options) =>
    request(path, { ...options, method: 'POST', body: JSON.stringify(body) }),
  put: (path, body, options) =>
    request(path, { ...options, method: 'PUT', body: JSON.stringify(body) }),
  del: (path, options) => request(path, { ...options, method: 'DELETE' }),
  request,
  getApiUrl,
}

export default httpClient
