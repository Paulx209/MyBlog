export type ClientLogValue = string | number | boolean | null | undefined

export type ClientLogContext = Record<string, ClientLogValue>

const MAX_VALUE_LENGTH = 256

function sanitizeValue(value: ClientLogValue): ClientLogValue {
  if (typeof value !== 'string') {
    return value
  }

  return value.replace(/[\r\n\t]+/g, ' ').slice(0, MAX_VALUE_LENGTH)
}

function sanitizeContext(context: ClientLogContext): ClientLogContext {
  return Object.fromEntries(
    Object.entries(context)
      .filter(([, value]) => value !== undefined)
      .map(([key, value]) => [key, sanitizeValue(value)]),
  )
}

export const clientLogger = {
  warn(event: string, context: ClientLogContext = {}) {
    console.warn(`[client] ${event}`, sanitizeContext(context))
  },
  error(event: string, context: ClientLogContext = {}, cause?: unknown) {
    const safeContext = sanitizeContext(context)
    if (cause instanceof Error) {
      console.error(`[client] ${event}`, safeContext, cause)
      return
    }
    console.error(`[client] ${event}`, safeContext)
  },
}
