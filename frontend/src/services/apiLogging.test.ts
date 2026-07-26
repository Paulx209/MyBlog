import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import { api, AUTH_SESSION_EXPIRED_EVENT } from '@/services/api'

describe('API diagnostics', () => {
  const secretConversationCode = 'visitor-secret-code'
  let fetchMock: ReturnType<typeof vi.fn>
  let errorSpy: ReturnType<typeof vi.spyOn>
  let warnSpy: ReturnType<typeof vi.spyOn>

  beforeEach(() => {
    fetchMock = vi.fn()
    vi.stubGlobal('fetch', fetchMock)
    errorSpy = vi.spyOn(console, 'error').mockImplementation(() => undefined)
    warnSpy = vi.spyOn(console, 'warn').mockImplementation(() => undefined)
  })

  afterEach(() => {
    vi.useRealTimers()
    vi.unstubAllGlobals()
    vi.restoreAllMocks()
  })

  it('links server failures to the backend request id without leaking private response data', async () => {
    fetchMock.mockResolvedValue(new Response(JSON.stringify({
      code: 'INTERNAL_ERROR',
      message: 'private backend detail',
    }), {
      status: 500,
      headers: {
        'Content-Type': 'application/json',
        'X-Request-Id': 'trace-server-500',
      },
    }))

    await expect(api.publicChatConversation(secretConversationCode)).rejects.toMatchObject({
      status: 500,
      code: 'INTERNAL_ERROR',
      requestId: 'trace-server-500',
    })
    expect(errorSpy).toHaveBeenCalledWith(
      '[client] api.server_failure',
      expect.objectContaining({
        method: 'GET',
        path: '/api/chat/conversations/{code}',
        status: 500,
        requestId: 'trace-server-500',
      }),
    )

    const loggedValues = JSON.stringify(errorSpy.mock.calls)
    expect(loggedValues).not.toContain(secretConversationCode)
    expect(loggedValues).not.toContain('private backend detail')
  })

  it('warns on rate limiting but leaves ordinary client errors quiet', async () => {
    fetchMock
      .mockResolvedValueOnce(new Response('{}', {
        status: 429,
        headers: { 'X-Request-Id': 'trace-rate-limit' },
      }))
      .mockResolvedValueOnce(new Response('{}', { status: 400 }))

    await expect(api.publicChatConversation(secretConversationCode)).rejects.toMatchObject({ status: 429 })
    await expect(api.publicChatConversation(secretConversationCode)).rejects.toMatchObject({ status: 400 })

    expect(warnSpy).toHaveBeenCalledTimes(1)
    expect(warnSpy).toHaveBeenCalledWith(
      '[client] api.rate_limited',
      expect.objectContaining({ requestId: 'trace-rate-limit', status: 429 }),
    )
    expect(errorSpy).not.toHaveBeenCalled()
  })

  it('reports network failures with only the sanitized endpoint', async () => {
    const networkError = new TypeError('Failed to fetch')
    fetchMock.mockRejectedValue(networkError)

    await expect(api.publicChatConversation(secretConversationCode)).rejects.toBe(networkError)
    expect(errorSpy).toHaveBeenCalledWith(
      '[client] api.network_failure',
      { method: 'GET', path: '/api/chat/conversations/{code}' },
      networkError,
    )
    expect(JSON.stringify(errorSpy.mock.calls)).not.toContain(secretConversationCode)
  })

  it('aborts stalled requests and exposes a stable timeout error', async () => {
    vi.useFakeTimers()
    fetchMock.mockImplementation((_path, init: RequestInit) => new Promise((_resolve, reject) => {
      init.signal?.addEventListener('abort', () => {
        reject(new DOMException('aborted', 'AbortError'))
      }, { once: true })
    }))

    const pending = api.publicChatConversation(secretConversationCode)
    const rejection = expect(pending).rejects.toMatchObject({
      status: 0,
      code: 'REQUEST_TIMEOUT',
      message: '请求超时，请稍后重试。',
    })
    await vi.advanceTimersByTimeAsync(15_000)
    await rejection
    expect(errorSpy).not.toHaveBeenCalled()
  })

  it('notifies the app when an authenticated session expires', async () => {
    const dispatchEvent = vi.fn()
    vi.stubGlobal('window', { dispatchEvent })
    fetchMock.mockResolvedValue(new Response(JSON.stringify({
      code: 'UNAUTHORIZED',
      message: '登录已失效',
    }), {
      status: 401,
      headers: { 'Content-Type': 'application/json' },
    }))

    await expect(api.me()).rejects.toMatchObject({ status: 401, code: 'UNAUTHORIZED' })
    expect(dispatchEvent).toHaveBeenCalledTimes(1)
    expect(dispatchEvent.mock.calls[0]?.[0]).toMatchObject({ type: AUTH_SESSION_EXPIRED_EVENT })
  })
})
