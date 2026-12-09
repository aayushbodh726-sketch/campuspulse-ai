import React from 'react';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { LoginPage } from '../components/LoginPage';
import { ApiError } from '../api/client';

const loginMock = vi.fn();
const registerMock = vi.fn();

vi.mock('../context/AppContext', () => ({
  useApp: () => ({
    login: loginMock,
    register: registerMock,
  }),
}));

function renderLoginPage(initialMode: 'login' | 'register' = 'login') {
  return render(
    <MemoryRouter initialEntries={['/login']}>
      <Routes>
        <Route path="/login" element={<LoginPage initialMode={initialMode} />} />
        <Route path="/overview" element={<div>Overview Destination</div>} />
      </Routes>
    </MemoryRouter>
  );
}

describe('LoginPage authentication flow and form validation', () => {
  beforeEach(() => {
    loginMock.mockReset();
    registerMock.mockReset();
  });

  it('validates required login fields before calling backend', async () => {
    const user = userEvent.setup();
    renderLoginPage();

    // In login mode there is a tab toggle "Sign In" and submit button "Sign In"
    const submitButtons = screen.getAllByRole('button', { name: /sign in/i });
    await user.click(submitButtons[submitButtons.length - 1]);

    expect(screen.getByText('Email address is required.')).toBeInTheDocument();
    expect(screen.getByText('Password is required.')).toBeInTheDocument();
    expect(loginMock).not.toHaveBeenCalled();
  });

  it('validates registration fields including full name and minimum password length', async () => {
    const user = userEvent.setup();
    renderLoginPage();

    await user.click(screen.getByRole('button', { name: 'Register' }));
    await user.type(screen.getByPlaceholderText('you@university.edu'), 'aayush@university.edu');
    await user.type(screen.getByPlaceholderText(/min 8 chars/i), 'short');
    await user.click(screen.getByRole('button', { name: /create student account/i }));

    expect(
      screen.getByText('Please enter your full name (at least 2 characters).')
    ).toBeInTheDocument();
    expect(screen.getByText('Password must be at least 8 characters long.')).toBeInTheDocument();
    expect(registerMock).not.toHaveBeenCalled();
  });

  it('submits valid login credentials and navigates to /overview, or displays ApiError on failure', async () => {
    const user = userEvent.setup();
    loginMock.mockRejectedValueOnce(new ApiError(401, 'Invalid email or password.'));

    renderLoginPage();

    await user.type(screen.getByPlaceholderText('you@university.edu'), 'student@university.edu');
    await user.type(screen.getByPlaceholderText('Enter your password'), 'WrongPass1');

    const submitButtons = screen.getAllByRole('button', { name: /sign in/i });
    await user.click(submitButtons[submitButtons.length - 1]);

    expect(await screen.findByText('Invalid email or password.')).toBeInTheDocument();

    loginMock.mockResolvedValueOnce({ id: 'u-1', role: 'STUDENT' });
    await user.clear(screen.getByPlaceholderText('Enter your password'));
    await user.type(screen.getByPlaceholderText('Enter your password'), 'CampusPass1');
    await user.click(submitButtons[submitButtons.length - 1]);

    await waitFor(() => {
      expect(loginMock).toHaveBeenLastCalledWith('student@university.edu', 'CampusPass1');
      expect(screen.getByText('Overview Destination')).toBeInTheDocument();
    });
  });

  it('shows Forgot Password? link in Sign In mode and hides it in Register mode', async () => {
    const user = userEvent.setup();
    renderLoginPage('login');

    const forgotLink = screen.getByRole('link', { name: /forgot password\?/i });
    expect(forgotLink).toHaveAttribute('href', '/forgot-password');

    await user.click(screen.getByRole('button', { name: 'Register' }));
    expect(screen.queryByRole('link', { name: /forgot password\?/i })).not.toBeInTheDocument();
  });

  it('accepts Outlook, Yahoo, Hotmail, Gmail, and university emails on registration while rejecting malformed syntax', async () => {
    const user = userEvent.setup();
    const firstRender = renderLoginPage('register');

    await user.type(screen.getByPlaceholderText('e.g. Aayush Sharma'), 'Aayush Bodh');
    await user.type(screen.getByPlaceholderText('you@university.edu'), 'invalid-email');
    await user.type(screen.getByPlaceholderText(/min 8 chars/i), 'CampusPass1');
    await user.click(screen.getByRole('button', { name: /create student account/i }));

    expect(
      screen.getByText(
        'Please enter a valid email address (Gmail, Outlook, Yahoo, university, or custom domain).'
      )
    ).toBeInTheDocument();
    expect(registerMock).not.toHaveBeenCalled();
    firstRender.unmount();

    registerMock.mockResolvedValue({ id: 'u-2', role: 'STUDENT', emailVerified: false });

    const providers = [
      'student@outlook.com',
      'student@hotmail.com',
      'student@yahoo.com',
      'student@gmail.com',
      'student@university.edu',
    ];

    for (const providerEmail of providers) {
      const { unmount } = renderLoginPage('register');
      await user.type(screen.getByPlaceholderText('e.g. Aayush Sharma'), 'Aayush Bodh');
      await user.type(screen.getByPlaceholderText('you@university.edu'), providerEmail);
      await user.type(screen.getByPlaceholderText(/min 8 chars/i), 'CampusPass1');
      await user.click(screen.getByRole('button', { name: /create student account/i }));

      await waitFor(() => {
        expect(registerMock).toHaveBeenLastCalledWith('Aayush Bodh', providerEmail, 'CampusPass1');
        expect(screen.getByText('Overview Destination')).toBeInTheDocument();
      });
      unmount();
    }
  });
});
