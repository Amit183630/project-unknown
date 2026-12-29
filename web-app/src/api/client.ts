import type { AuthTokensResponse, ProblemDetail } from '../types/api';

const BASE_URL = (import.meta.env.VITE_API_BASE_URL ?? '').replace(/\/$/, '');
const REFRESH_TOKEN_KEY = 'platform.refreshToken';
const ACCESS_TOKEN_KEY = 'platform.accessToken';
const ACCESS_EXPIRES_KEY = 'platform.accessExpiresAt';
const USER_CACHE_KEY = 'platform.user';

/**
 * Access token stays in sessionStorage (tab-scoped, survives F5 reloads without
 * burning /auth/refresh rate limits or triggering mid-flight rotation aborts).
 * Refresh token persists in localStorage for cross-tab/expiry recovery.
 */
let accessToken: string | null = readSession(ACCESS_TOKEN_KEY);
let accessExpiresAt: string | null = readSession(ACCESS_EXPIRES_KEY);
let refreshInFlight: Promise<AuthTokensResponse | null> | null = null;
let onSessionExpired: (() => void) | null = null;

function readSession(key: string): string | null {
  try {
    return sessionStorage.getItem(key);
  } catch {
    return null;
  }
}

function writeSession(key: string, value: string | null) {
  try {
    if (value) {
      sessionStorage.setItem(key, value);
    } else {
      sessionStorage.removeItem(key);
    }
  } catch {
    // Ignore storage errors
  }
}

export class ApiError extends Error {
  readonly status: number;
  readonly code: string;
  readonly fieldErrors: Record<string, string>;
  readonly correlationId?: string;
  readonly retryAfter?: string | null;

  constructor(
    status: number,
    message: string,
    code = 'REQUEST_FAILED',
    fieldErrors: Record<string, string> = {},
    correlationId?: string,
    retryAfter?: string | null,
  ) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.code = code;
    this.fieldErrors = fieldErrors;
    this.correlationId = correlationId;
    this.retryAfter = retryAfter;
  }
}

export function setSessionExpiredHandler(handler: () => void) {
  onSessionExpired = handler;
}

export function getStoredRefreshToken(): string | null {
  try {
    return localStorage.getItem(REFRESH_TOKEN_KEY);
  } catch {
    return null;
  }
}

export function getCachedUser<T>(): T | null {
  const raw = readSession(USER_CACHE_KEY);
  if (!raw) return null;
  try {
    return JSON.parse(raw) as T;
  } catch {
    return null;
  }
}

export function setCachedUser(user: unknown | null) {
  writeSession(USER_CACHE_KEY, user ? JSON.stringify(user) : null);
}

export function setTokens(tokens: AuthTokensResponse | null) {
  accessToken = tokens?.accessToken ?? null;
  accessExpiresAt = tokens?.expiresAt ?? null;
  writeSession(ACCESS_TOKEN_KEY, accessToken);
  writeSession(ACCESS_EXPIRES_KEY, accessExpiresAt);
  setCachedUser(tokens?.user ?? null);
  try {
    if (tokens?.refreshToken) {
      localStorage.setItem(REFRESH_TOKEN_KEY, tokens.refreshToken);
    } else {
      localStorage.removeItem(REFRESH_TOKEN_KEY);
    }
  } catch {
    // Ignore storage quota / privacy mode errors
  }
}

export function clearTokens() {
  setTokens(null);
}

export function getAccessToken(): string | null {
  return accessToken;
}

export function hasValidAccessToken(): boolean {
  if (!accessToken || !accessExpiresAt) return false;
  const expiresMs = Date.parse(accessExpiresAt);
  // Treat token as expiring 30s early to avoid boundary 401s
  return !Number.isNaN(expiresMs) && expiresMs - Date.now() > 30_000;
}

/**
 * Single-flight refresh lock: ensures concurrent 401 responses share ONE
 * /api/v1/auth/refresh call so single-use refresh token rotation never
 * triggers false reuse detection.
 */
export async function refreshSessionSingleFlight(): Promise<AuthTokensResponse | null> {
  if (refreshInFlight) {
    return refreshInFlight;
  }

  const refreshToken = getStoredRefreshToken();
  if (!refreshToken) {
    return null;
  }

  refreshInFlight = (async () => {
    try {
      const response = await fetch(`${BASE_URL}/api/v1/auth/refresh`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ refreshToken }),
      });

      if (!response.ok) {
        // Only wipe session on actual auth rejection (401/403), NEVER on 429 rate limits or 5xx blips
        if (response.status === 401 || response.status === 403) {
          clearTokens();
          onSessionExpired?.();
        }
        return null;
      }

      const tokens = (await response.json()) as AuthTokensResponse;
      setTokens(tokens);
      return tokens;
    } catch {
      return null;
    } finally {
      refreshInFlight = null;
    }
  })();

  return refreshInFlight;
}

interface RequestOptions extends Omit<RequestInit, 'body'> {
  body?: unknown;
  auth?: boolean;
  retryOnUnauthorized?: boolean;
}

export async function apiRequest<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const { body, auth = true, retryOnUnauthorized = true, headers: extraHeaders, ...rest } = options;

  const headers = new Headers(extraHeaders);
  if (body !== undefined && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json');
  }
  if (auth && accessToken) {
    headers.set('Authorization', `Bearer ${accessToken}`);
  }

  const response = await fetch(`${BASE_URL}${path}`, {
    ...rest,
    headers,
    body: body !== undefined ? JSON.stringify(body) : undefined,
  });

  if (response.status === 401 && auth && retryOnUnauthorized && getStoredRefreshToken()) {
    const refreshed = await refreshSessionSingleFlight();
    if (refreshed) {
      return apiRequest<T>(path, { ...options, retryOnUnauthorized: false });
    }
  }

  if (!response.ok) {
    throw await parseApiError(response);
  }

  if (response.status === 204) {
    return undefined as T;
  }

  const text = await response.text();
  return (text ? JSON.parse(text) : undefined) as T;
}

export async function parseApiError(response: Response): Promise<ApiError> {
  const retryAfter = response.headers.get('Retry-After');
  const contentType = response.headers.get('Content-Type') ?? '';

  if (contentType.includes('json')) {
    try {
      const problem = (await response.json()) as ProblemDetail;
      return new ApiError(
        response.status,
        problem.detail || problem.title || `Request failed (${response.status})`,
        problem.code || `HTTP_${response.status}`,
        problem.errors ?? {},
        problem.correlationId,
        retryAfter,
      );
    } catch {
      // Fall through to generic message
    }
  }

  return new ApiError(
    response.status,
    response.status === 503
      ? 'Upstream service is temporarily unavailable.'
      : `Request failed with status ${response.status}`,
    `HTTP_${response.status}`,
    {},
    response.headers.get('X-Correlation-Id') ?? undefined,
    retryAfter,
  );
}
