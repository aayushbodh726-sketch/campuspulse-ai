const TOKEN_STORAGE_KEY = 'campuspulse_access_token';
const API_BASE_URL = (import.meta.env.VITE_API_BASE_URL || '').trim().replace(/\/+$/, '');

export interface BackendErrorPayload {
  timestamp?: string;
  status?: number;
  error?: string;
  message?: string;
  path?: string;
  validationErrors?: Record<string, string> | null;
}

export class ApiError extends Error {
  public readonly status: number;
  public readonly validationErrors?: Record<string, string>;

  constructor(status: number, message: string, validationErrors?: Record<string, string> | null) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.validationErrors = validationErrors || undefined;
  }
}

let unauthorizedCallback: (() => void) | null = null;

export function registerUnauthorizedHandler(handler: () => void): void {
  unauthorizedCallback = handler;
}

export function getApiBaseUrl(): string {
  return API_BASE_URL;
}

export function isStaticHostMissingBackendUrl(): boolean {
  if (API_BASE_URL || typeof window === 'undefined') {
    return false;
  }
  return window.location.hostname.toLowerCase().endsWith('.github.io');
}

export function getStoredToken(): string | null {
  try {
    return sessionStorage.getItem(TOKEN_STORAGE_KEY);
  } catch {
    return null;
  }
}

export function setStoredToken(token: string | null): void {
  try {
    if (token) {
      sessionStorage.setItem(TOKEN_STORAGE_KEY, token);
    } else {
      sessionStorage.removeItem(TOKEN_STORAGE_KEY);
    }
  } catch {
    // Ignore storage errors in restricted environments
  }
}

interface RequestOptions extends RequestInit {
  skipAuthRedirect?: boolean;
}

function defaultMessageForStatus(status: number): string {
  switch (status) {
    case 400:
      return 'Please check the submitted information and try again.';
    case 401:
      return 'Your session has expired. Please sign in again.';
    case 403:
      return 'You do not have permission to perform this action.';
    case 404:
      return 'The requested API endpoint could not be found.';
    case 405:
      return 'The authentication endpoint rejected this request (HTTP 405). Verify VITE_API_BASE_URL points to the running CampusPulse backend server.';
    case 409:
      return 'This record conflicts with an existing item.';
    case 429:
      return 'Too many requests. Please wait a moment and try again.';
    default:
      return status >= 500
        ? 'An unexpected server error occurred. Please try again shortly.'
        : 'Request failed.';
  }
}

function sanitizeTextMessage(rawText: string, contentType: string, status: number): string | null {
  const trimmed = rawText.trim();
  if (!trimmed) {
    return null;
  }
  const isHtml =
    contentType.toLowerCase().includes('text/html') ||
    /^\s*(?:<!doctype|<html|<head|<body|<title)/i.test(trimmed) ||
    /<\/?(?:html|head|body|title|h1|center|div|p|script)\b/i.test(trimmed);

  if (isHtml) {
    return defaultMessageForStatus(status);
  }

  return trimmed.length > 300 ? defaultMessageForStatus(status) : trimmed;
}

export async function apiRequest<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const { skipAuthRedirect = false, headers: customHeaders, ...fetchOptions } = options;

  if (isStaticHostMissingBackendUrl()) {
    throw new ApiError(
      0,
      'Backend API URL is not configured for this GitHub Pages deployment. Please configure VITE_API_BASE_URL to point to the CampusPulse backend server.'
    );
  }

  const headers = new Headers(customHeaders);
  if (!headers.has('Content-Type') && fetchOptions.body !== undefined) {
    headers.set('Content-Type', 'application/json');
  }
  headers.set('Accept', 'application/json');

  const token = getStoredToken();
  if (token && !headers.has('Authorization')) {
    headers.set('Authorization', `Bearer ${token}`);
  }

  const url = `${API_BASE_URL}${path}`;

  let response: Response;
  try {
    response = await fetch(url, {
      ...fetchOptions,
      headers,
    });
  } catch {
    throw new ApiError(
      0,
      'Unable to connect to the CampusPulse API server. Please make sure the backend service is running.'
    );
  }

  if (response.status === 204) {
    return undefined as T;
  }

  const contentType = response.headers.get('content-type') || '';
  const isJson = contentType.toLowerCase().includes('application/json');

  let payload: unknown = null;
  if (isJson) {
    try {
      payload = await response.json();
    } catch {
      payload = null;
    }
  } else {
    try {
      const text = await response.text();
      const safeMessage = sanitizeTextMessage(text, contentType, response.status);
      payload = safeMessage ? { message: safeMessage } : null;
    } catch {
      payload = null;
    }
  }

  if (!response.ok) {
    const errorBody = (payload && typeof payload === 'object' ? payload : {}) as BackendErrorPayload;
    const message = errorBody.message || defaultMessageForStatus(response.status);

    if (response.status === 401 && !skipAuthRedirect) {
      setStoredToken(null);
      if (unauthorizedCallback) {
        unauthorizedCallback();
      }
    }

    throw new ApiError(response.status, message, errorBody.validationErrors);
  }

  return payload as T;
}
