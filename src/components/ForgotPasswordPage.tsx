import React, { useState } from 'react';
import { Link } from 'react-router-dom';
import { AlertCircle, ArrowLeft, ArrowRight, CheckCircle2, Loader2, Mail } from 'lucide-react';
import { authApi } from '../api/endpoints';
import { ApiError } from '../api/client';

const EMAIL_FORMAT_REGEX = /^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$/;

export const ForgotPasswordPage: React.FC = () => {
  const [email, setEmail] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [fieldError, setFieldError] = useState<string | null>(null);
  const [successMessage, setSuccessMessage] = useState<string | null>(null);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setErrorMessage(null);
    setFieldError(null);

    const trimmedEmail = email.trim();
    if (!trimmedEmail) {
      setFieldError('Email address is required.');
      return;
    }
    if (!EMAIL_FORMAT_REGEX.test(trimmedEmail)) {
      setFieldError(
        'Please enter a valid email address (Gmail, Outlook, Yahoo, university, or custom domain).'
      );
      return;
    }

    setSubmitting(true);
    try {
      const response = await authApi.forgotPassword(trimmedEmail);
      if (response.emailDelivery && !response.emailDelivery.sent) {
        setErrorMessage(
          response.emailDelivery.message ||
            response.message ||
            'Unable to deliver the password reset email right now.'
        );
        return;
      }
      setSuccessMessage(
        response.message ||
          'If an account exists with this email address, you will receive a password reset link shortly.'
      );
    } catch (err) {
      if (err instanceof ApiError) {
        setErrorMessage(err.message);
        if (err.validationErrors?.email) {
          setFieldError(err.validationErrors.email);
        }
      } else {
        setErrorMessage('Unable to send reset link right now. Please try again shortly.');
      }
    } finally {
      setSubmitting(false);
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
            Forgot your password?
          </h2>
          <p className="text-xs text-slate-400 mt-1">
            Enter your registered email address and we&apos;ll send you a password reset link.
          </p>
        </div>

        {errorMessage && (
          <div className="mb-4 p-3 rounded-xl bg-rose-50 border border-rose-200 text-rose-800 text-xs font-medium flex items-start gap-2">
            <AlertCircle className="w-4 h-4 text-rose-600 shrink-0 mt-0.5" />
            <span>{errorMessage}</span>
          </div>
        )}

        {successMessage ? (
          <div className="space-y-5">
            <div className="p-4 rounded-xl bg-emerald-50 border border-emerald-200 text-emerald-800 text-xs font-medium flex items-start gap-2.5">
              <CheckCircle2 className="w-4 h-4 text-emerald-600 shrink-0 mt-0.5" />
              <span className="leading-relaxed">{successMessage}</span>
            </div>
            <Link
              to="/login"
              className="w-full py-2.5 rounded-xl bg-blue-600 hover:bg-blue-700 text-white font-bold text-sm shadow-md shadow-blue-500/20 transition-all flex items-center justify-center gap-2"
            >
              <ArrowLeft className="w-4 h-4" />
              <span>Back to Sign In</span>
            </Link>
          </div>
        ) : (
          <form onSubmit={handleSubmit} noValidate className="space-y-4">
            <div>
              <label
                htmlFor="forgot-email"
                className="block text-xs font-bold uppercase tracking-wider text-slate-700 mb-1.5"
              >
                Email Address
              </label>
              <div className="relative">
                <Mail className="w-4 h-4 text-slate-400 absolute left-3.5 top-1/2 -translate-y-1/2" />
                <input
                  id="forgot-email"
                  type="email"
                  value={email}
                  onChange={(e) => setEmail(e.target.value)}
                  placeholder="you@university.edu"
                  autoComplete="email"
                  className="w-full pl-10 pr-3.5 py-2.5 rounded-xl border border-slate-200 bg-white text-sm font-medium text-slate-800 focus:outline-hidden focus:ring-2 focus:ring-blue-500/20 focus:border-blue-500"
                />
              </div>
              {fieldError && (
                <p className="text-[11px] text-rose-600 mt-1 font-medium">{fieldError}</p>
              )}
            </div>

            <button
              type="submit"
              disabled={submitting}
              className="w-full py-2.5 rounded-xl bg-blue-600 hover:bg-blue-700 disabled:opacity-60 text-white font-bold text-sm shadow-md shadow-blue-500/20 transition-all cursor-pointer flex items-center justify-center gap-2"
            >
              {submitting ? (
                <>
                  <Loader2 className="w-4 h-4 animate-spin" />
                  <span>Sending Reset Link…</span>
                </>
              ) : (
                <>
                  <span>Send Reset Link</span>
                  <ArrowRight className="w-4 h-4" />
                </>
              )}
            </button>

            <div className="text-center pt-1">
              <Link
                to="/login"
                className="inline-flex items-center gap-1.5 text-xs font-semibold text-slate-500 hover:text-blue-600 transition-colors"
              >
                <ArrowLeft className="w-3.5 h-3.5" />
                <span>Back to Sign In</span>
              </Link>
            </div>
          </form>
        )}
      </div>

      <p className="text-xs text-slate-400 mt-6">
        CampusPulse AI · Secure University Issue Management
      </p>
    </div>
  );
};
