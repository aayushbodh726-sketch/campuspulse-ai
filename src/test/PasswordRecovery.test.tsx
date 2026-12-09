import React from 'react';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { ForgotPasswordPage } from '../components/ForgotPasswordPage';
import { ResetPasswordPage } from '../components/ResetPasswordPage';
import { ApiError } from '../api/client';

describe('ForgotPasswordPage and ResetPasswordPage', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it('validates email and renders generic confirmation message on forgot password submit', async () => {
    const user = userEvent.setup();
    vi.stubGlobal(
      'fetch',
      vi.fn().mockResolvedValue(
        new Response(
          JSON.stringify({
            message:
              'If an account exists with this email address, you will receive a password reset link shortly.',
          }),
          { status: 200, headers: { 'content-type': 'application/json' } }
        )
      )
    );

    render(
      <MemoryRouter initialEntries={['/forgot-password']}>
        <Routes>
          <Route path="/forgot-password" element={<ForgotPasswordPage />} />
          <Route path="/login" element={<div>Login Page</div>} />
        </Routes>
      </MemoryRouter>
    );

    await user.click(screen.getByRole('button', { name: /send reset link/i }));
    expect(screen.getByText('Email address is required.')).toBeInTheDocument();

    await user.type(screen.getByPlaceholderText('you@university.edu'), 'student@university.edu');
    await user.click(screen.getByRole('button', { name: /send reset link/i }));

    expect(
      await screen.findByText(
        'If an account exists with this email address, you will receive a password reset link shortly.'
      )
    ).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /back to sign in/i })).toHaveAttribute('href', '/login');
  });

  it('shows error when reset link has no token and validates password rules when token is present', async () => {
    const user = userEvent.setup();

    const { unmount } = render(
      <MemoryRouter initialEntries={['/reset-password']}>
        <Routes>
          <Route path="/reset-password" element={<ResetPasswordPage />} />
        </Routes>
      </MemoryRouter>
    );

    expect(
      screen.getByText(/missing a valid token/i)
    ).toBeInTheDocument();
    unmount();

    const fetchMock = vi.fn().mockResolvedValue(
      new Response(
        JSON.stringify({
          message: 'Your password has been reset successfully. You can now sign in with your new password.',
        }),
        { status: 200, headers: { 'content-type': 'application/json' } }
      )
    );
    vi.stubGlobal('fetch', fetchMock);

    render(
      <MemoryRouter initialEntries={['/reset-password?token=valid-token-123']}>
        <Routes>
          <Route path="/reset-password" element={<ResetPasswordPage />} />
          <Route path="/login" element={<div>Login Page</div>} />
        </Routes>
      </MemoryRouter>
    );

    await user.type(screen.getByLabelText('New Password'), 'weak');
    await user.type(screen.getByLabelText('Confirm New Password'), 'different');
    await user.click(screen.getByRole('button', { name: /reset password/i }));

    expect(
      screen.getByText('Password must be 8–72 characters and include uppercase, lowercase, and a digit.')
    ).toBeInTheDocument();
    expect(screen.getByText('Passwords do not match.')).toBeInTheDocument();
    expect(fetchMock).not.toHaveBeenCalled();

    await user.clear(screen.getByLabelText('New Password'));
    await user.clear(screen.getByLabelText('Confirm New Password'));
    await user.type(screen.getByLabelText('New Password'), 'CampusNew1');
    await user.type(screen.getByLabelText('Confirm New Password'), 'CampusNew1');
    await user.click(screen.getByRole('button', { name: /reset password/i }));

    expect(
      await screen.findByText(
        'Your password has been reset successfully. You can now sign in with your new password.'
      )
    ).toBeInTheDocument();

    await waitFor(() => {
      expect(fetchMock).toHaveBeenCalledTimes(1);
    });
    expect(screen.getByRole('link', { name: /sign in with new password/i })).toHaveAttribute(
      'href',
      '/login'
    );
  });

  it('displays server rejection message for expired or already-used reset tokens', async () => {
    const user = userEvent.setup();
    vi.stubGlobal(
      'fetch',
      vi.fn().mockResolvedValue(
        new Response(
          JSON.stringify({
            status: 400,
            message: 'This password reset link has expired. Please request a new one.',
          }),
          { status: 400, headers: { 'content-type': 'application/json' } }
        )
      )
    );

    render(
      <MemoryRouter initialEntries={['/reset-password?token=expired-token']}>
        <Routes>
          <Route path="/reset-password" element={<ResetPasswordPage />} />
        </Routes>
      </MemoryRouter>
    );

    await user.type(screen.getByLabelText('New Password'), 'CampusNew1');
    await user.type(screen.getByLabelText('Confirm New Password'), 'CampusNew1');
    await user.click(screen.getByRole('button', { name: /reset password/i }));

    expect(
      await screen.findByText('This password reset link has expired. Please request a new one.')
    ).toBeInTheDocument();
    expect(ApiError).toBeDefined();
  });

  it('displays clear delivery failure feedback when ForgotPasswordPage receives emailDelivery.sent=false', async () => {
    const user = userEvent.setup();
    vi.stubGlobal(
      'fetch',
      vi.fn().mockResolvedValue(
        new Response(
          JSON.stringify({
            message: 'We could not deliver the email to student@outlook.com.',
            emailDelivery: {
              sent: false,
              status: 'FAILED',
              message:
                'We could not deliver the email to student@outlook.com. Please verify the address is typed correctly and can receive external mail, then try again.',
            },
          }),
          { status: 200, headers: { 'content-type': 'application/json' } }
        )
      )
    );

    render(
      <MemoryRouter initialEntries={['/forgot-password']}>
        <Routes>
          <Route path="/forgot-password" element={<ForgotPasswordPage />} />
        </Routes>
      </MemoryRouter>
    );

    await user.type(screen.getByPlaceholderText('you@university.edu'), 'student@outlook.com');
    await user.click(screen.getByRole('button', { name: /send reset link/i }));

    expect(
      await screen.findByText(/We could not deliver the email to student@outlook\.com/i)
    ).toBeInTheDocument();
  });
});
