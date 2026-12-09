import { beforeEach, describe, expect, it, vi } from 'vitest';
import {
  ApiError,
  apiRequest,
  getStoredToken,
  registerUnauthorizedHandler,
  setStoredToken,
} from '../api/client';
import { assistantApi, ticketsApi } from '../api/endpoints';

describe('API client and endpoints', () => {
  beforeEach(() => {
    sessionStorage.clear();
    vi.restoreAllMocks();
  });

  it('attaches Bearer token from sessionStorage and parses JSON responses', async () => {
    setStoredToken('jwt-token-123');
    const fetchMock = vi.fn().mockResolvedValue(
      new Response(JSON.stringify({ totalTickets: 2, openTickets: 1, resolvedTickets: 1, overdueTickets: 0 }), {
        status: 200,
        headers: { 'content-type': 'application/json' },
      })
    );
    vi.stubGlobal('fetch', fetchMock);

    const summary = await ticketsApi.summary();
    expect(summary.totalTickets).toBe(2);

    const [url, init] = fetchMock.mock.calls[0];
    expect(url).toBe('/api/tickets/summary?includeDemo=false');
    const headers = new Headers(init.headers);
    expect(headers.get('Authorization')).toBe('Bearer jwt-token-123');
    expect(headers.get('Accept')).toBe('application/json');
  });

  it('clears stored token and invokes unauthorized handler on 401 responses', async () => {
    setStoredToken('expired-token');
    const onUnauthorized = vi.fn();
    registerUnauthorizedHandler(onUnauthorized);

    vi.stubGlobal(
      'fetch',
      vi.fn().mockResolvedValue(
        new Response(JSON.stringify({ status: 401, message: 'Token revoked' }), {
          status: 401,
          headers: { 'content-type': 'application/json' },
        })
      )
    );

    await expect(apiRequest('/api/auth/me')).rejects.toMatchObject({
      status: 401,
      message: 'Token revoked',
    });

    expect(getStoredToken()).toBeNull();
    expect(onUnauthorized).toHaveBeenCalledTimes(1);
  });

  it('preserves backend validation errors and sends bounded assistant history', async () => {
    const fetchMock = vi
      .fn()
      .mockResolvedValueOnce(
        new Response(
          JSON.stringify({
            status: 400,
            message: 'Validation failed',
            validationErrors: { title: 'Title must be at least 5 characters long.' },
          }),
          { status: 400, headers: { 'content-type': 'application/json' } }
        )
      )
      .mockResolvedValueOnce(
        new Response(
          JSON.stringify({
            answer: 'Grounded response',
            model: 'gemini-4-hydrogen',
            groundedSources: ['SLA & Policy'],
            generatedAt: '2026-12-07T00:00:00Z',
          }),
          { status: 200, headers: { 'content-type': 'application/json' } }
        )
      );
    vi.stubGlobal('fetch', fetchMock);

    try {
      await apiRequest('/api/tickets', { method: 'POST', body: JSON.stringify({}) });
      expect.unreachable('Expected ApiError');
    } catch (err) {
      expect(err).toBeInstanceOf(ApiError);
      expect((err as ApiError).validationErrors?.title).toBe(
        'Title must be at least 5 characters long.'
      );
    }

    const turns = Array.from({ length: 10 }, (_, idx) => ({
      role: (idx % 2 === 0 ? 'user' : 'assistant') as 'user' | 'assistant',
      text: `Message ${idx}`,
    }));
    await assistantApi.ask('What is my SLA?', turns);

    const [, askInit] = fetchMock.mock.calls[1];
    const parsedBody = JSON.parse(askInit.body as string);
    expect(parsedBody.history).toHaveLength(8);
    expect(parsedBody.history[0].text).toBe('Message 2');
  });

  it('sanitizes static-host HTML 405 responses into clear non-HTML error messages', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn().mockResolvedValue(
        new Response(
          '<html><head><title>405 Not Allowed</title></head><body><center><h1>405 Not Allowed</h1></center></body></html>',
          {
            status: 405,
            headers: { 'content-type': 'text/html' },
          }
        )
      )
    );

    try {
      await apiRequest('/api/auth/register', { method: 'POST', body: JSON.stringify({}) });
      expect.unreachable('Expected ApiError');
    } catch (err) {
      expect(err).toBeInstanceOf(ApiError);
      const apiErr = err as ApiError;
      expect(apiErr.status).toBe(405);
      expect(apiErr.message).not.toContain('<html>');
      expect(apiErr.message).toContain('VITE_API_BASE_URL');
    }
  });

  it('prevents GitHub Pages host from calling itself when VITE_API_BASE_URL is empty', async () => {
    const fetchMock = vi.fn();
    vi.stubGlobal('fetch', fetchMock);
    const originalLocation = window.location;
    Object.defineProperty(window, 'location', {
      configurable: true,
      value: { ...originalLocation, hostname: 'aayushbodh726-sketch.github.io' },
    });

    try {
      await expect(
        apiRequest('/api/auth/register', { method: 'POST', body: JSON.stringify({}) })
      ).rejects.toMatchObject({
        status: 0,
      });
      expect(fetchMock).not.toHaveBeenCalled();
    } finally {
      Object.defineProperty(window, 'location', {
        configurable: true,
        value: originalLocation,
      });
    }
  });
});
