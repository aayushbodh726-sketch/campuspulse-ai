import React from 'react';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { VerifyEmailPage } from '../components/VerifyEmailPage';
import { NewTicketView } from '../components/NewTicketView';

const refreshProfileMock = vi.fn();
const resendVerificationEmailMock = vi.fn();
const showFlashMock = vi.fn();
const refreshSummaryMock = vi.fn();

let mockCurrentUser: {
  id: string;
  fullName: string;
  email: string;
  role: 'STUDENT';
  departmentId: null;
  departmentName: null;
  active: boolean;
  emailVerified: boolean;
  emailVerifiedAt: string | null;
  createdAt: string;
} | null = null;

vi.mock('../context/AppContext', () => ({
  useApp: () => ({
    currentUser: mockCurrentUser,
    categories: [
      {
        id: 'cat-wifi',
        name: 'IT & Wi-Fi',
        slug: 'it-wifi',
        departmentId: 'dept-it',
        departmentName: 'IT Services',
      },
    ],
    departments: [{ id: 'dept-it', name: 'IT Services', slug: 'it-services' }],
    showFlash: showFlashMock,
    refreshSummary: refreshSummaryMock,
    refreshProfile: refreshProfileMock,
    resendVerificationEmail: resendVerificationEmailMock,
  }),
}));

describe('Email verification flow and unverified ticket guard', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
    refreshProfileMock.mockReset().mockResolvedValue(null);
    resendVerificationEmailMock.mockReset();
    showFlashMock.mockReset();
    refreshSummaryMock.mockReset();
    mockCurrentUser = null;
  });

  it('verifies token automatically and refreshes profile on VerifyEmailPage', async () => {
    const fetchMock = vi.fn().mockResolvedValue(
      new Response(
        JSON.stringify({
          message:
            'Your email address (alex@outlook.com) has been verified! You now have full verified access to CampusPulse AI.',
        }),
        { status: 200, headers: { 'content-type': 'application/json' } }
      )
    );
    vi.stubGlobal('fetch', fetchMock);

    render(
      <MemoryRouter initialEntries={['/verify-email?token=verify-tok-123']}>
        <Routes>
          <Route path="/verify-email" element={<VerifyEmailPage />} />
          <Route path="/login" element={<div>Login Page</div>} />
        </Routes>
      </MemoryRouter>
    );

    expect(
      await screen.findByText(/alex@outlook\.com\) has been verified!/i)
    ).toBeInTheDocument();
    expect(fetchMock).toHaveBeenCalledTimes(1);
    expect(refreshProfileMock).toHaveBeenCalledTimes(1);
    expect(screen.getByRole('link', { name: /sign in to your account/i })).toHaveAttribute(
      'href',
      '/login'
    );
  });

  it('shows expired link error and surfaces SMTP delivery failures when resending verification', async () => {
    const user = userEvent.setup();
    const fetchMock = vi
      .fn()
      .mockResolvedValueOnce(
        new Response(
          JSON.stringify({
            status: 400,
            message:
              'This email verification link has expired. Please request a new verification email.',
          }),
          { status: 400, headers: { 'content-type': 'application/json' } }
        )
      )
      .mockResolvedValueOnce(
        new Response(
          JSON.stringify({
            message: 'We could not deliver the email to alex@yahoo.com.',
            emailDelivery: {
              sent: false,
              status: 'FAILED',
              message:
                'We could not deliver the email to alex@yahoo.com. Please verify the address is typed correctly and can receive external mail, then try again.',
            },
          }),
          { status: 200, headers: { 'content-type': 'application/json' } }
        )
      );
    vi.stubGlobal('fetch', fetchMock);

    render(
      <MemoryRouter initialEntries={['/verify-email?token=expired-tok-456']}>
        <Routes>
          <Route path="/verify-email" element={<VerifyEmailPage />} />
        </Routes>
      </MemoryRouter>
    );

    expect(
      await screen.findByText(
        'This email verification link has expired. Please request a new verification email.'
      )
    ).toBeInTheDocument();

    await user.type(screen.getByLabelText('Email Address'), 'alex@yahoo.com');
    await user.click(screen.getByRole('button', { name: /resend verification email/i }));

    expect(
      await screen.findByText(/We could not deliver the email to alex@yahoo\.com/i)
    ).toBeInTheDocument();
  });

  it('blocks ticket submission and provides resend action in NewTicketView when email is unverified', async () => {
    const user = userEvent.setup();
    mockCurrentUser = {
      id: 'u-1',
      fullName: 'Unverified Student',
      email: 'student@hotmail.com',
      role: 'STUDENT',
      departmentId: null,
      departmentName: null,
      active: true,
      emailVerified: false,
      emailVerifiedAt: null,
      createdAt: '2026-12-08T00:00:00Z',
    };
    resendVerificationEmailMock.mockResolvedValueOnce({
      message: 'Verification link sent to student@hotmail.com.',
      emailDelivery: {
        sent: true,
        status: 'SENT',
        message: 'Verification link sent to student@hotmail.com.',
      },
    });

    render(
      <MemoryRouter initialEntries={['/report']}>
        <Routes>
          <Route path="/report" element={<NewTicketView />} />
        </Routes>
      </MemoryRouter>
    );

    expect(screen.getByText('Verify your email address before submitting')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /submit report/i })).toBeDisabled();

    await user.click(screen.getByRole('button', { name: /resend verification email/i }));
    await waitFor(() => {
      expect(resendVerificationEmailMock).toHaveBeenCalledWith('student@hotmail.com');
    });
  });
});
