import React, { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import {
  AlertCircle,
  ArrowLeft,
  ArrowRight,
  CheckCircle2,
  Loader2,
  Mail,
} from 'lucide-react';
import { authApi, MessageResponse } from '../api/endpoints';
import { ApiError } from '../api/client';
import { useApp } from '../context/AppContext';

const EMAIL_FORMAT_REGEX = /^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$/;

// Deduplicate concurrent token verification requests so React StrictMode double-mounts
// do not consume a single-use verification token twice.
const inFlightVerifications = new Map<string, Promise<MessageResponse>>();

function verifyTokenOnce(token: string): Promise<MessageResponse> {
  const existing = inFlightVerifications.get(token);
  if (existing) {
    return existing;
  }
  const request = authApi.verifyEmail(token).finally(() => {
    inFlightVerifications.delete(token);
  });
  inFlightVerifications.set(token, request);
  return request;
}

export const VerifyEmailPage: React.FC = () => {
  const [searchParams] = useSearchParams();
  const token = (searchParams.get('token') || '').trim();
  const { currentUser, refreshProfile } = useApp();

  const [status, setStatus] = useState<'verifying' | 'success' | 'error' | 'idle'>(() =>
    token ? 'verifying' : 'idle'
  );
  const [message, setMessage] = useState<string | null>(null);

  const [resendEmail, setResendEmail] = useState(() => currentUser?.email || '');
  const [resending, setResending] = useState(false);
  const [resendFieldError, setResendFieldError] = useState<string | null>(null);
  const [resendSuccess, setResendSuccess] = useState<string | null>(null);
  const [resendError, setResendError] = useState<string | null>(null);

  useEffect(() => {
    if (currentUser?.email && !resendEmail) {
      setResendEmail(currentUser.email);
    }
  }, [currentUser?.email, resendEmail]);

  useEffect(() => {
    if (!token) {
      setStatus('idle');
      setMessage(
        'This verification link is missing a token. Request a new verification email below.'
      );
      return;
    }

    let cancelled = false;
    setStatus('verifying');
    setMessage(null);

    verifyTokenOnce(token)
      .then(async (response) => {
        if (cancelled) return;
        setStatus('success');
        setMessage(
          response.message ||
            'Your email address has been verified! You now have full verified access to CampusPulse AI.'
        );
        await refreshProfile();
      })
      .catch((err) => {
        if (cancelled) return;
        setStatus('error');
        if (err instanceof ApiError) {
          setMessage(err.message);
        } else {
          setMessage(
            'Unable to verify your email right now. Please request a new verification link below.'
          );
        }
      });

    return () => {
      cancelled = true;
    };
  }, [token, refreshProfile]);

  const handleResend = async (e: React.FormEvent) => {
    e.preventDefault();
    setResendFieldError(null);
    setResendError(null);
    setResendSuccess(null);

    const trimmedEmail = resendEmail.trim();
    if (!trimmedEmail) {
      setResendFieldError('Email address is required.');
      return;
    }
    if (!EMAIL_FORMAT_REGEX.test(trimmedEmail)) {
      setResendFieldError(
        'Please enter a valid email address (Gmail, Outlook, Yahoo, university, or custom domain).'
      );
      return;
    }

    setResending(true);
    try {
      const response = await authApi.resendVerification(trimmedEmail);
      if (response.emailDelivery && !response.emailDelivery.sent) {
        setResendError(
          response.emailDelivery.message ||
            response.message ||
            'Unable to deliver the verification email right now.'
        );
      } else {
        setResendSuccess(
          response.message ||
            'If an unverified account exists with this email address, a new verification link has been sent.'
        );
      }
    } catch (err) {
      if (err instanceof ApiError) {
        setResendError(err.message);
        if (err.validationErrors?.email) {
          setResendFieldError(err.validationErrors.email);
        }
      } else {
        setResendError('Unable to resend verification email right now. Please try again.');
      }
    } finally {
      setResending(false);
    }
  };

  return (
    <div className="min-h-screen bg-[#f5f7fb] text-[#152543] flex flex-col justify-center items-center p-4">
      <div className="bg-white rounded-3xl border border-slate-200/90 max-w-md w-full p-6 sm:p-8 shadow-xl shadow-slate-900/5">
        <div className="text-center mb-6">
          <div className="w-12 h-12 rounded-2xl bg-gradient-to-br from-blue-600 to-indigo-700 text-white font-extrabold flex items-center justify-center text-xl mx-auto mb-3 shadow-md shadow-blue-500/20">
            C
          </div>
          <span className="text-[10px] font-extrabold tracking-widest uppercase text-blue-600">
            Student-First Campus Tools
          </span>
          <h1 className="font-display font-extrabold text-2xl text-[#152543] mt-1">
            Campus<span className="text-blue-600">Pulse</span> AI
          </h1>
          <h2 className="font-display font-bold text-base text-[#152543] mt-3">
            Email Verification
          </h2>
          <p className="text-xs text-slate-400 mt-1">
            Confirm ownership of your email address to activate campus issue reporting.
          </p>
        </div>

        {status === 'verifying' && (
          <div className="p-5 rounded-2xl bg-slate-50 border border-slate-200 flex items-center justify-center gap-3 text-xs font-semibold text-slate-600">
            <Loader2 className="w-4 h-4 animate-spin text-blue-600 shrink-0" />
            <span>Verifying your email link…</span>
          </div>
        )}

        {status === 'success' && (
          <div className="space-y-5">
            <div className="p-4 rounded-xl bg-emerald-50 border border-emerald-200 text-emerald-800 text-xs font-medium flex items-start gap-2.5">
              <CheckCircle2 className="w-4 h-4 text-emerald-600 shrink-0 mt-0.5" />
              <span className="leading-relaxed">{message}</span>
            </div>
            <Link
              to={currentUser ? '/overview' : '/login'}
              className="w-full py-2.5 rounded-xl bg-blue-600 hover:bg-blue-700 text-white font-bold text-sm shadow-md shadow-blue-500/20 transition-all flex items-center justify-center gap-2"
            >
              <span>{currentUser ? 'Continue to CampusPulse AI' : 'Sign In to Your Account'}</span>
              <ArrowRight className="w-4 h-4" />
            </Link>
          </div>
        )}

        {(status === 'error' || status === 'idle') && (
          <div className="space-y-5">
            {message && (
              <div className="p-3.5 rounded-xl bg-rose-50 border border-rose-200 text-rose-800 text-xs font-medium flex items-start gap-2">
                <AlertCircle className="w-4 h-4 text-rose-600 shrink-0 mt-0.5" />
                <span className="leading-relaxed">{message}</span>
              </div>
            )}

            {resendError && (
              <div className="p-3.5 rounded-xl bg-rose-50 border border-rose-200 text-rose-800 text-xs font-medium flex items-start gap-2">
                <AlertCircle className="w-4 h-4 text-rose-600 shrink-0 mt-0.5" />
                <span className="leading-relaxed">{resendError}</span>
              </div>
            )}

            {resendSuccess && (
              <div className="p-3.5 rounded-xl bg-emerald-50 border border-emerald-200 text-emerald-800 text-xs font-medium flex items-start gap-2">
                <CheckCircle2 className="w-4 h-4 text-emerald-600 shrink-0 mt-0.5" />
                <span className="leading-relaxed">{resendSuccess}</span>
              </div>
            )}

            <form onSubmit={handleResend} noValidate className="space-y-4">
              <div>
                <label
                  htmlFor="verify-resend-email"
                  className="block text-xs font-bold uppercase tracking-wider text-slate-700 mb-1.5"
                >
                  Email Address
                </label>
                <div className="relative">
                  <Mail className="w-4 h-4 text-slate-400 absolute left-3.5 top-1/2 -translate-y-1/2" />
                  <input
                    id="verify-resend-email"
                    type="email"
                    value={resendEmail}
                    onChange={(e) => setResendEmail(e.target.value)}
                    placeholder="you@university.edu"
                    autoComplete="email"
                    className="w-full pl-10 pr-3.5 py-2.5 rounded-xl border border-slate-200 bg-white text-sm font-medium text-slate-800 focus:outline-hidden focus:ring-2 focus:ring-blue-500/20 focus:border-blue-500"
                  />
                </div>
                {resendFieldError && (
                  <p className="text-[11px] text-rose-600 mt-1 font-medium">{resendFieldError}</p>
                )}
              </div>

              <button
                type="submit"
                disabled={resending}
                className="w-full py-2.5 rounded-xl bg-blue-600 hover:bg-blue-700 disabled:opacity-60 text-white font-bold text-sm shadow-md shadow-blue-500/20 transition-all cursor-pointer flex items-center justify-center gap-2"
              >
                {resending ? (
                  <>
                    <Loader2 className="w-4 h-4 animate-spin" />
                    <span>Sending Verification Link…</span>
                  </>
                ) : (
                  <>
                    <span>Resend Verification Email</span>
                    <ArrowRight className="w-4 h-4" />
                  </>
                )}
              </button>
            </form>

            <div className="text-center pt-1">
              <Link
                to={currentUser ? '/overview' : '/login'}
                className="inline-flex items-center gap-1.5 text-xs font-semibold text-slate-500 hover:text-blue-600 transition-colors"
              >
                <ArrowLeft className="w-3.5 h-3.5" />
                <span>{currentUser ? 'Back to Overview' : 'Back to Sign In'}</span>
              </Link>
            </div>
          </div>
        )}
      </div>

      <p className="text-xs text-slate-400 mt-6">
        CampusPulse AI · Secure University Issue Management
      </p>
    </div>
  );
};
