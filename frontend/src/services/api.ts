import { clientLogger } from './logger'

export type PostStatus = 'DRAFT' | 'PUBLISHED'
export type CommentStatus = 'PENDING' | 'APPROVED' | 'HIDDEN' | 'REJECTED'
export type ChatConversationStatus = 'OPEN' | 'CLOSED'
export type ChatMessageSender = 'VISITOR' | 'AUTHOR'
export type ChatDeliveryMode = 'LIVE' | 'LEAVE_MESSAGE' | 'AUTHOR_REPLY'

export interface UserResponse {
  id: number
  username: string
  displayName: string
}

export interface ShortNoteResponse {
  id: number
  content: string
  publishedAt: string
}

export interface ShortNotePage {
  items: ShortNoteResponse[]
  hasMore: boolean
}

export interface CategoryResponse {
  id: number
  name: string
  slug: string
  icon?: string | null
  description?: string | null
  postCount: number
}

export interface PostSummaryResponse {
  wordCount?: number
  id: number
  title: string
  slug: string
  summary?: string | null
  coverUrl?: string | null
  status: PostStatus
  publishedAt?: string | null
  createdAt?: string | null
  updatedAt?: string | null
  category?: CategoryResponse | null
}

export interface PostDetailResponse extends PostSummaryResponse {
  contentMarkdown: string
  commentsEnabled: boolean
  seriesContext?: SeriesContextResponse | null
}

export type SeriesStatus = 'DRAFT' | 'PUBLISHED'
export type SeriesProgressStatus = 'ONGOING' | 'COMPLETED'

export interface SeriesChapterLinkResponse {
  number: number
  title: string
  slug: string
}

export interface SeriesContextResponse {
  id: number
  title: string
  slug: string
  status: SeriesStatus
  progressStatus: SeriesProgressStatus
  currentChapterNumber: number
  chapterCount: number
  previousChapter?: SeriesChapterLinkResponse | null
  nextChapter?: SeriesChapterLinkResponse | null
}

export interface SeriesSummaryResponse {
  id: number
  title: string
  slug: string
  description?: string | null
  coverUrl?: string | null
  progressStatus: SeriesProgressStatus
  chapterCount: number
  updatedAt?: string | null
}

export interface SeriesChapterResponse {
  number: number
  post: PostSummaryResponse
}

export interface SeriesDetailResponse extends SeriesSummaryResponse {
  chapters: SeriesChapterResponse[]
}

export interface AdminSeriesSummaryResponse {
  id: number
  title: string
  slug: string
  description?: string | null
  coverUrl?: string | null
  status: SeriesStatus
  progressStatus: SeriesProgressStatus
  totalChapterCount: number
  publishedChapterCount: number
  createdAt?: string | null
  updatedAt?: string | null
}

export interface AdminSeriesDetailResponse extends AdminSeriesSummaryResponse {
  chapters: SeriesChapterResponse[]
}

export interface SeriesRequest {
  title: string
  slug: string
  description?: string
  coverUrl?: string
  status: SeriesStatus
  progressStatus: SeriesProgressStatus
}

export interface UploadedFileResponse {
  id: number
  url: string
  originalFilename: string
  contentType: string
  size: number
}

export interface ArchiveYearResponse {
  year: number
  posts: PostSummaryResponse[]
}

export interface PostRequest {
  title: string
  slug: string
  summary?: string
  contentMarkdown: string
  coverUrl?: string
  status: PostStatus
  commentsEnabled: boolean
  categoryId?: number | null
}

export interface CategoryRequest {
  name: string
  slug: string
  icon?: string
  description?: string
}

export interface SiteProfileResponse {
  id: number
  siteName: string
  displayName: string
  avatarUrl?: string | null
  bootCoverImageUrl?: string | null
  slogan?: string | null
  bio?: string | null
  email?: string | null
  location?: string | null
  blogSince?: string | null
  githubUrl?: string | null
  twitterUrl?: string | null
  rssUrl?: string | null
}

export interface PresenceActivityResponse {
  type: string
  label: string
  detail?: string | null
  music: boolean
  durationMinutes?: number
  artwork?: string | null
}

export type ActivityCategory = 'code' | 'browse' | 'chat' | 'other'
export interface ActivityDay {
  date: string
  spans: { start: number, end: number, category: ActivityCategory }[]
}

export interface DeskSnapshot {
  checkedAt: number
  activities: (PresenceActivityResponse & { lastActiveAt: string })[]
}

export interface PresenceStatusResponse {
  online: boolean
  lastSeenAt?: string | null
  activities: PresenceActivityResponse[]
  viewerCount: number
}

export interface ChatMessageResponse {
  id: number
  sender: ChatMessageSender
  deliveryMode: ChatDeliveryMode
  content: string
  readAt?: string | null
  createdAt?: string | null
}

export interface PublicChatConversationResponse {
  code: string
  status: ChatConversationStatus
  relatedPostId?: number | null
  relatedPostTitle?: string | null
  relatedPostSlug?: string | null
  messages: ChatMessageResponse[]
  unreadAuthorMessages: number
  createdAt?: string | null
  lastMessageAt?: string | null
}

export interface AdminChatConversationSummaryResponse {
  id: number
  code: string
  visitorLabel: string
  status: ChatConversationStatus
  relatedPostId?: number | null
  relatedPostTitle?: string | null
  relatedPostSlug?: string | null
  lastMessagePreview: string
  lastMessageSender?: ChatMessageSender | null
  lastDeliveryMode?: ChatDeliveryMode | null
  unreadVisitorMessages: number
  createdAt?: string | null
  lastMessageAt?: string | null
}

export interface AdminChatConversationResponse {
  id: number
  code: string
  visitorLabel: string
  status: ChatConversationStatus
  relatedPostId?: number | null
  relatedPostTitle?: string | null
  relatedPostSlug?: string | null
  messages: ChatMessageResponse[]
  unreadVisitorMessages: number
  createdAt?: string | null
  lastMessageAt?: string | null
}

export interface ChatEventResponse {
  conversationId?: number | null
  conversationCode?: string | null
  occurredAt: string
}

export interface ChatConversationCreateRequest {
  content: string
  relatedPostSlug?: string
}

export interface ChatMessageRequest {
  content: string
}

export interface PublicCommentResponse {
  id: number
  parentId?: number | null
  authorName: string
  content: string
  ipDisplay: string
  createdAt?: string | null
  replies: PublicCommentResponse[]
}

export interface CommentRequest {
  parentId?: number | null
  authorName: string
  authorEmail: string
  content: string
}

export interface CommentSubmissionResponse {
  status: CommentStatus
  message: string
  comment?: PublicCommentResponse | null
}

export interface AdminCommentResponse {
  id: number
  postId: number
  postTitle: string
  postSlug: string
  parentId?: number | null
  authorName: string
  authorEmail: string
  ipAddress: string
  ipDisplay: string
  userAgent?: string | null
  content: string
  status: CommentStatus
  moderationVerdict?: string | null
  moderationRiskLevel?: string | null
  moderationReason?: string | null
  moderationProvider?: string | null
  moderatedAt?: string | null
  createdAt?: string | null
  manualOverride: boolean
}

export interface ReadTrendPointResponse {
  date: string
  reads: number
}

export interface HotPostResponse {
  id: number
  title: string
  slug: string
  status: PostStatus
  publishedAt?: string | null
  readCount: number
}

export interface ActivityLogResponse {
  id: number
  actionType: string
  targetType: string
  targetId?: number | null
  title: string
  summary?: string | null
  createdAt?: string | null
}

export interface DashboardMetricsResponse {
  totalPosts: number
  publishedPosts: number
  draftPosts: number
  totalReads: number
  todayReads: number
  totalComments: number
  readTrend: ReadTrendPointResponse[]
  hotPosts: HotPostResponse[]
  activities: ActivityLogResponse[]
}

export interface SiteProfileRequest {
  siteName: string
  displayName: string
  avatarUrl?: string
  bootCoverImageUrl?: string
  slogan?: string
  bio?: string
  email?: string
  location?: string
  blogSince?: string
  githubUrl?: string
  twitterUrl?: string
  rssUrl?: string
}

interface ApiErrorBody {
  code?: string
  message?: string
}

export class ApiError extends Error {
  status: number
  code?: string
  requestId?: string

  constructor(status: number, message: string, code?: string, requestId?: string) {
    super(message)
    this.status = status
    this.code = code
    this.requestId = requestId
  }
}

const REQUEST_ID_HEADER = 'X-Request-Id'
const DEFAULT_REQUEST_TIMEOUT_MS = 15_000
const UPLOAD_REQUEST_TIMEOUT_MS = 120_000
const CSRF_COOKIE = 'XSRF-TOKEN'
const CSRF_HEADER = 'X-XSRF-TOKEN'

interface RequestOptions {
  timeoutMs?: number
}

function readCsrfToken() {
  if (typeof document === 'undefined') {
    return ''
  }
  const entry = document.cookie
    .split('; ')
    .find((item) => item.startsWith(`${CSRF_COOKIE}=`))
  return entry ? decodeURIComponent(entry.slice(CSRF_COOKIE.length + 1)) : ''
}

function withCsrfHeader(headers: Headers, init: RequestInit) {
  if (requestMethod(init) === 'GET' || headers.has(CSRF_HEADER)) {
    return headers
  }
  const token = readCsrfToken()
  if (token) {
    headers.set(CSRF_HEADER, token)
  }
  return headers
}

export const AUTH_SESSION_EXPIRED_EVENT = 'blog:auth-session-expired'

function apiLogPath(path: string) {
  const pathname = path.split('?')[0] || '/'
  return pathname
    .replace(/(\/api\/chat\/conversations\/)[^/]+/g, '$1{code}')
    .replace(/(\/api\/admin\/chats\/)[^/]+/g, '$1{id}')
}

function requestMethod(init: RequestInit) {
  return (init.method || 'GET').toUpperCase()
}

async function fetchWithDiagnostics(path: string, init: RequestInit, options: RequestOptions = {}) {
  const controller = new AbortController()
  const externalSignal = init.signal
  let timedOut = false
  const abortFromExternal = () => controller.abort(externalSignal?.reason)
  const timeoutId = globalThis.setTimeout(() => {
    timedOut = true
    controller.abort()
  }, options.timeoutMs ?? DEFAULT_REQUEST_TIMEOUT_MS)

  if (externalSignal?.aborted) {
    abortFromExternal()
  } else {
    externalSignal?.addEventListener('abort', abortFromExternal, { once: true })
  }

  try {
    return await fetch(path, { ...init, signal: controller.signal })
  } catch (error) {
    if (externalSignal?.aborted) {
      throw error
    }
    if (timedOut) {
      throw new ApiError(0, '请求超时，请稍后重试。', 'REQUEST_TIMEOUT')
    }
    clientLogger.error(
      'api.network_failure',
      { method: requestMethod(init), path: apiLogPath(path) },
      error,
    )
    throw error
  } finally {
    globalThis.clearTimeout(timeoutId)
    externalSignal?.removeEventListener('abort', abortFromExternal)
  }
}

// 后端对未认证的管理端请求返回 403（默认 entry point），CSRF token 失效同样是 403；
// 管理端只有单一 ADMIN 角色，不存在真实的越权 403，因此都按会话失效处理以便重新登录。
function isExpiredSession(path: string, status: number) {
  if (status === 401) {
    return true
  }
  return status === 403 && (path.startsWith('/api/admin/') || path.startsWith('/api/auth/'))
}

function notifySessionExpired(path: string, response: Response) {
  if (
    isExpiredSession(path, response.status)
    && path !== '/api/auth/login'
    && typeof window !== 'undefined'
  ) {
    window.dispatchEvent(new CustomEvent(AUTH_SESSION_EXPIRED_EVENT))
  }
}

function logFailedResponse(path: string, init: RequestInit, response: Response) {
  const requestId = response.headers.get(REQUEST_ID_HEADER) || undefined
  const context = {
    method: requestMethod(init),
    path: apiLogPath(path),
    status: response.status,
    requestId,
  }

  if (response.status >= 500) {
    clientLogger.error('api.server_failure', context)
  } else if (response.status === 429) {
    clientLogger.warn('api.rate_limited', context)
  }

  return requestId
}

async function request<T>(path: string, init: RequestInit = {}): Promise<T> {
  const headers = new Headers(init.headers)
  if (!headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json')
  }
  const requestInit: RequestInit = {
    ...init,
    credentials: 'include',
    headers: withCsrfHeader(headers, init),
  }
  const response = await fetchWithDiagnostics(path, requestInit)

  if (!response.ok) {
    notifySessionExpired(path, response)
    const requestId = logFailedResponse(path, requestInit, response)
    let body: ApiErrorBody = {}
    try {
      body = await response.json()
    } catch {
      body = {}
    }
    throw new ApiError(response.status, body.message || '请求失败', body.code, requestId)
  }

  if (response.status === 204) {
    return undefined as T
  }

  const text = await response.text()
  return text ? (JSON.parse(text) as T) : (undefined as T)
}

const sharedPublicRequests = new Map<string, Promise<unknown>>()

function sharedPublicRequest<T>(path: string): Promise<T> {
  const existing = sharedPublicRequests.get(path)
  if (existing) {
    return existing as Promise<T>
  }

  const pending = request<T>(path).finally(() => {
    if (sharedPublicRequests.get(path) === pending) {
      sharedPublicRequests.delete(path)
    }
  })
  sharedPublicRequests.set(path, pending)
  return pending
}

async function requestForm<T>(path: string, formData: FormData, init: RequestInit = {}): Promise<T> {
  const method = init.method || 'POST'
  const requestInit: RequestInit = {
    ...init,
    credentials: 'include',
    method,
    headers: withCsrfHeader(new Headers(init.headers), { ...init, method }),
    body: formData,
  }
  const response = await fetchWithDiagnostics(path, requestInit, {
    timeoutMs: UPLOAD_REQUEST_TIMEOUT_MS,
  })

  if (!response.ok) {
    notifySessionExpired(path, response)
    const requestId = logFailedResponse(path, requestInit, response)
    let body: ApiErrorBody = {}
    try {
      body = await response.json()
    } catch {
      body = {}
    }
    throw new ApiError(response.status, body.message || '请求失败', body.code, requestId)
  }

  const text = await response.text()
  return text ? (JSON.parse(text) as T) : (undefined as T)
}

const jsonBody = (body: unknown) => JSON.stringify(body)

function openEventStream(
  path: string,
  onUpdate: (event: ChatEventResponse) => void,
  onError?: () => void,
) {
  const source = new EventSource(path, { withCredentials: true })
  const handleUpdate = (event: MessageEvent<string>) => {
    try {
      onUpdate(JSON.parse(event.data) as ChatEventResponse)
    } catch (error) {
      clientLogger.error('sse.invalid_payload', { path: apiLogPath(path) }, error)
      onError?.()
    }
  }
  source.addEventListener('chat-update', handleUpdate as EventListener)
  source.onerror = () => onError?.()
  return () => source.close()
}

export interface VisitReport {
  visitor: string
  view: string
  path: string
  revision: number
  visible: boolean
  seconds: number
  progress: number
  referrer: string
  outbound: string
  screen: string
}

export interface VisitorClient {
  ip: string
  country: string
  province: string
  city: string
  isp: string
  device: string
  os: string
  browser: string
  screen: string
}

interface VisitorActivity {
  visitorId: number
  lastSeen: string
  visits: number
  views: number
  seconds: number
}

export interface Visit extends VisitorActivity {
  start: string
  source: string
  path: string
  title: string | null
  online: boolean
  client: VisitorClient
}

export interface VisitStep {
  id: number
  session: number
  time: string
  lastSeen: string
  path: string
  title: string | null
  seconds: number
  progress: number
  source: string
  outbound: string
  client: VisitorClient
}

export interface VisitorDetail extends VisitorActivity {
  firstSeen: string
  steps: VisitStep[]
  more: boolean
}

export interface Visits {
  items: Visit[]
  total: number
  page: number
  size: number
}

export interface VisitorBucket { name: string, count: number }
export interface VisitorOverview {
  from: string
  to: string
  retentionDays: number
  geoAvailable: boolean
  totals: { visitors: number, visits: number, views: number, newcomers: number, seconds: number }
  online: number
  trend: { date: string, visitors: number, views: number }[]
  hours: { weekday: number, hour: number, views: number, visitors: number }[]
  regions: VisitorBucket[]
  devices: VisitorBucket[]
  browsers: VisitorBucket[]
  sources: VisitorBucket[]
  entries: VisitorBucket[]
  exits: VisitorBucket[]
  outbound: VisitorBucket[]
  articles: { path: string, title: string, views: number, visitors: number, seconds: number, completed: number }[]
}

export const api = {
  reportPage(report: VisitReport) {
    return request<void>('/api/analytics/page', {
      method: 'POST', body: jsonBody(report), keepalive: true, referrerPolicy: 'no-referrer',
    })
  },
  visitorOverview(from: string, to: string, signal?: AbortSignal) {
    const params = new URLSearchParams({ from, to })
    return request<VisitorOverview>(`/api/admin/analytics/overview?${params}`, { signal })
  },
  visits(from: string, to: string, page: number, search: string, path: string, live: boolean, signal?: AbortSignal) {
    const params = new URLSearchParams({ from, to, page: String(page), search, path, live: String(live) })
    return request<Visits>(`/api/admin/analytics/visits?${params}`, { signal })
  },
  visitorDetail(id: number, before?: number, signal?: AbortSignal) {
    const params = new URLSearchParams({ id: String(id) })
    if (before !== undefined) params.set('before', String(before))
    return request<VisitorDetail>(`/api/admin/analytics/visitor?${params}`, { signal })
  },
  login(username: string, password: string) {
    return request<UserResponse>('/api/auth/login', {
      method: 'POST',
      body: jsonBody({ username, password }),
    })
  },
  logout() {
    return request<void>('/api/auth/logout', { method: 'POST' })
  },
  me(signal?: AbortSignal) {
    return request<UserResponse>('/api/auth/me', { signal })
  },
  publicPosts() {
    return sharedPublicRequest<PostSummaryResponse[]>('/api/posts')
  },
  publicNotes(before?: number) {
    return request<ShortNotePage>(before === undefined ? '/api/notes' : `/api/notes?before=${before}`)
  },
  publishNote(content: string) {
    return request<ShortNoteResponse>('/api/admin/notes', {
      method: 'POST', body: jsonBody({ content }),
    })
  },
  updateNote(id: number, content: string) {
    return request<ShortNoteResponse>(`/api/admin/notes/${id}`, {
      method: 'PUT', body: jsonBody({ content }),
    })
  },
  deleteNote(id: number) {
    return request<void>(`/api/admin/notes/${id}`, { method: 'DELETE' })
  },
  publicPost(slug: string) {
    return request<PostDetailResponse>(`/api/posts/${slug}`)
  },
  publicSeriesList() {
    return sharedPublicRequest<SeriesSummaryResponse[]>('/api/series')
  },
  publicSeries(slug: string, signal?: AbortSignal) {
    return request<SeriesDetailResponse>(`/api/series/${encodeURIComponent(slug)}`, { signal })
  },
  archive() {
    return request<ArchiveYearResponse[]>('/api/archive')
  },
  publicCategories() {
    return sharedPublicRequest<CategoryResponse[]>('/api/categories')
  },
  publicCategoryPosts(slug: string) {
    return request<PostSummaryResponse[]>(`/api/categories/${slug}/posts`)
  },
  publicSearch(query: string) {
    return request<PostSummaryResponse[]>(`/api/search?q=${encodeURIComponent(query)}`)
  },
  publicSiteProfile() {
    return sharedPublicRequest<SiteProfileResponse>('/api/site-profile')
  },
  async beijingWeather(signal: AbortSignal) {
    // Fixed city coordinates only. Never use the visitor's location or send site credentials.
    const response = await fetchWithDiagnostics(
      'https://api.open-meteo.com/v1/forecast?latitude=39.90&longitude=116.40&current=temperature_2m,weather_code,is_day',
      { signal, credentials: 'omit', referrerPolicy: 'no-referrer' },
      { timeoutMs: 5000 },
    )
    if (!response.ok) return null
    const data: unknown = await response.json()
    if (!data || typeof data !== 'object' || !('current' in data)) return null
    const current = data.current
    if (!current || typeof current !== 'object'
      || !('temperature_2m' in current) || typeof current.temperature_2m !== 'number' || !Number.isFinite(current.temperature_2m)
      || !('weather_code' in current) || typeof current.weather_code !== 'number' || !Number.isInteger(current.weather_code)
      || !('is_day' in current) || (current.is_day !== 0 && current.is_day !== 1)) return null
    return { degrees: Math.round(current.temperature_2m), code: current.weather_code, day: current.is_day === 1 }
  },
  async publicDesk(signal: AbortSignal) {
    const response = await fetchWithDiagnostics('/desk-status.json', {
      cache: 'no-store', credentials: 'omit', signal,
    }, { timeoutMs: 8000 })
    if (!response.ok) throw new Error('桌面状态暂不可用')
    const data: DeskSnapshot = await response.json()
    if (!Number.isFinite(data.checkedAt) || !Array.isArray(data.activities)) throw new Error('桌面状态格式错误')
    return { data, now: (Date.parse(response.headers.get('date') || '') || Date.now()) / 1000 }
  },
  publicPresence() {
    return sharedPublicRequest<PresenceStatusResponse>('/api/presence')
  },
  publicComments(slug: string, signal?: AbortSignal) {
    return request<PublicCommentResponse[]>(`/api/posts/${encodeURIComponent(slug)}/comments`, { signal })
  },
  submitComment(slug: string, body: CommentRequest, signal?: AbortSignal) {
    return request<CommentSubmissionResponse>(`/api/posts/${encodeURIComponent(slug)}/comments`, {
      method: 'POST',
      body: jsonBody(body),
      signal,
    })
  },
  wave(visitorId: string) {
    return request<void>('/api/presence/wave', { method: 'POST', body: jsonBody({ visitorId }) })
  },
  activityDay(daysAgo: number) {
    return sharedPublicRequest<ActivityDay>('/api/presence/day?daysAgo=' + daysAgo)
  },
  presenceViewerHeartbeat(visitorId: string) {
    return request<PresenceStatusResponse>('/api/presence/viewers', {
      method: 'POST',
      body: jsonBody({ visitorId }),
    })
  },
  createChatConversation(body: ChatConversationCreateRequest) {
    return request<PublicChatConversationResponse>('/api/chat/conversations', {
      method: 'POST',
      body: jsonBody(body),
    })
  },
  publicChatConversation(code: string) {
    return request<PublicChatConversationResponse>(`/api/chat/conversations/${encodeURIComponent(code)}`)
  },
  sendPublicChatMessage(code: string, body: ChatMessageRequest) {
    return request<PublicChatConversationResponse>(`/api/chat/conversations/${encodeURIComponent(code)}/messages`, {
      method: 'POST',
      body: jsonBody(body),
    })
  },
  markPublicChatRead(code: string) {
    return request<PublicChatConversationResponse>(`/api/chat/conversations/${encodeURIComponent(code)}/read`, {
      method: 'POST',
    })
  },
  openPublicChatEvents(code: string, onUpdate: (event: ChatEventResponse) => void, onError?: () => void) {
    return openEventStream(
      `/api/chat/conversations/${encodeURIComponent(code)}/events`,
      onUpdate,
      onError,
    )
  },
  posts() {
    return request<PostSummaryResponse[]>('/api/admin/posts')
  },
  seriesList() {
    return request<AdminSeriesSummaryResponse[]>('/api/admin/series')
  },
  series(id: number) {
    return request<AdminSeriesDetailResponse>(`/api/admin/series/${id}`)
  },
  availableSeriesPosts() {
    return request<PostSummaryResponse[]>('/api/admin/series/available-posts')
  },
  createSeries(body: SeriesRequest) {
    return request<AdminSeriesDetailResponse>('/api/admin/series', {
      method: 'POST',
      body: jsonBody(body),
    })
  },
  updateSeries(id: number, body: SeriesRequest) {
    return request<AdminSeriesDetailResponse>(`/api/admin/series/${id}`, {
      method: 'PUT',
      body: jsonBody(body),
    })
  },
  publishSeries(id: number) {
    return request<AdminSeriesDetailResponse>(`/api/admin/series/${id}/publish`, { method: 'POST' })
  },
  unpublishSeries(id: number) {
    return request<AdminSeriesDetailResponse>(`/api/admin/series/${id}/unpublish`, { method: 'POST' })
  },
  deleteSeries(id: number) {
    return request<void>(`/api/admin/series/${id}`, { method: 'DELETE' })
  },
  addSeriesChapter(id: number, postId: number) {
    return request<AdminSeriesDetailResponse>(`/api/admin/series/${id}/chapters`, {
      method: 'POST',
      body: jsonBody({ postId }),
    })
  },
  removeSeriesChapter(id: number, postId: number) {
    return request<AdminSeriesDetailResponse>(`/api/admin/series/${id}/chapters/${postId}`, {
      method: 'DELETE',
    })
  },
  reorderSeriesChapters(id: number, postIds: number[]) {
    return request<AdminSeriesDetailResponse>(`/api/admin/series/${id}/chapters/order`, {
      method: 'PUT',
      body: jsonBody({ postIds }),
    })
  },
  post(id: number) {
    return request<PostDetailResponse>(`/api/admin/posts/${id}`)
  },
  createPost(body: PostRequest) {
    return request<PostDetailResponse>('/api/admin/posts', {
      method: 'POST',
      body: jsonBody(body),
    })
  },
  updatePost(id: number, body: PostRequest) {
    return request<PostDetailResponse>(`/api/admin/posts/${id}`, {
      method: 'PUT',
      body: jsonBody(body),
    })
  },
  publishPost(id: number) {
    return request<PostDetailResponse>(`/api/admin/posts/${id}/publish`, { method: 'POST' })
  },
  unpublishPost(id: number) {
    return request<PostDetailResponse>(`/api/admin/posts/${id}/unpublish`, { method: 'POST' })
  },
  deletePost(id: number) {
    return request<void>(`/api/admin/posts/${id}`, { method: 'DELETE' })
  },
  comments(status?: CommentStatus | '') {
    const query = status ? `?status=${encodeURIComponent(status)}` : ''
    return request<AdminCommentResponse[]>(`/api/admin/comments${query}`)
  },
  approveComment(id: number) {
    return request<AdminCommentResponse>(`/api/admin/comments/${id}/approve`, { method: 'POST' })
  },
  hideComment(id: number) {
    return request<AdminCommentResponse>(`/api/admin/comments/${id}/hide`, { method: 'POST' })
  },
  rejectComment(id: number) {
    return request<AdminCommentResponse>(`/api/admin/comments/${id}/reject`, { method: 'POST' })
  },
  deleteComment(id: number) {
    return request<void>(`/api/admin/comments/${id}`, { method: 'DELETE' })
  },
  chatConversations() {
    return request<AdminChatConversationSummaryResponse[]>('/api/admin/chats')
  },
  chatConversation(id: number) {
    return request<AdminChatConversationResponse>(`/api/admin/chats/${id}`)
  },
  replyChatConversation(id: number, body: ChatMessageRequest) {
    return request<AdminChatConversationResponse>(`/api/admin/chats/${id}/messages`, {
      method: 'POST',
      body: jsonBody(body),
    })
  },
  markAdminChatRead(id: number) {
    return request<AdminChatConversationResponse>(`/api/admin/chats/${id}/read`, { method: 'POST' })
  },
  closeChatConversation(id: number) {
    return request<AdminChatConversationResponse>(`/api/admin/chats/${id}/close`, { method: 'POST' })
  },
  openAdminChatEvents(onUpdate: (event: ChatEventResponse) => void, onError?: () => void) {
    return openEventStream('/api/admin/chats/events', onUpdate, onError)
  },
  dashboard() {
    return request<DashboardMetricsResponse>('/api/admin/dashboard')
  },
  uploadImage(file: File) {
    const formData = new FormData()
    formData.append('file', file)
    return requestForm<UploadedFileResponse>('/api/admin/uploads/images', formData)
  },
  categories() {
    return request<CategoryResponse[]>('/api/admin/categories')
  },
  createCategory(body: CategoryRequest) {
    return request<CategoryResponse>('/api/admin/categories', {
      method: 'POST',
      body: jsonBody(body),
    })
  },
  siteProfile() {
    return request<SiteProfileResponse>('/api/admin/site-profile')
  },
  updateSiteProfile(body: SiteProfileRequest) {
    return request<SiteProfileResponse>('/api/admin/site-profile', {
      method: 'PUT',
      body: jsonBody(body),
    })
  },
}
