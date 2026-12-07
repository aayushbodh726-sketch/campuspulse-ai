const TOKEN_STORAGE_KEY = 'campuspulse_access_token';
const API_BASE_URL = (import.meta.env.VITE_API_BASE_URL || '').replace(/\/+$/, '');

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
      return 'The requested resource could not be found.';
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

export async function apiRequest<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const { skipAuthRedirect = false, headers: customHeaders, ...fetchOptions } = options;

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
  const isJson = contentType.includes('application/json');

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
      payload = text ? { message: text } : null;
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
