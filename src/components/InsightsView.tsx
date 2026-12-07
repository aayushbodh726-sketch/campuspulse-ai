import React, { useCallback, useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  AlertTriangle,
  Repeat,
  CheckCircle2,
  Clock,
  Layers,
  Calendar,
  Loader2,
  RefreshCw,
  Lock,
  Building,
  Sparkles,
} from 'lucide-react';
import { useApp } from '../context/AppContext';
import { analyticsApi } from '../api/endpoints';
import { ApiError } from '../api/client';
import { AnalyticsSummary, InsightsBriefingResponse } from '../types';

export const InsightsView: React.FC = () => {
  const { currentUser, categories } = useApp();
  const navigate = useNavigate();

  const [analytics, setAnalytics] = useState<AnalyticsSummary | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [briefing, setBriefing] = useState<InsightsBriefingResponse | null>(null);
  const [briefingLoading, setBriefingLoading] = useState(false);
  const [briefingError, setBriefingError] = useState<string | null>(null);

  const isAuthorized = currentUser?.role === 'STAFF' || currentUser?.role === 'ADMIN';

  const loadAnalytics = useCallback(async () => {
    if (!isAuthorized) {
      setLoading(false);
      return;
    }
    setLoading(true);
    setError(null);
    try {
      const summary = await analyticsApi.getSummary(false);
      setAnalytics(summary);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Unable to load analytics insights.');
    } finally {
      setLoading(false);
    }
  }, [isAuthorized]);

  useEffect(() => {
    loadAnalytics();
  }, [loadAnalytics]);

  const handleGenerateBriefing = async () => {
    setBriefingLoading(true);
    setBriefingError(null);
    try {
      const result = await analyticsApi.getAiBriefing();
      setBriefing(result);
    } catch (err) {
      setBriefingError(
        err instanceof ApiError ? err.message : 'Unable to generate AI operations briefing.'
      );
    } finally {
      setBriefingLoading(false);
    }
  };

  if (!currentUser) return null;

  if (!isAuthorized) {
    return (
      <div className="max-w-2xl mx-auto py-12 px-4 text-center">
        <div className="w-14 h-14 rounded-2xl bg-amber-100 text-amber-700 flex items-center justify-center mx-auto mb-4">
          <Lock className="w-7 h-7" />
        </div>
        <h3 className="font-display font-extrabold text-2xl text-slate-800">
          Staff or Administrator Access Required
        </h3>
        <p className="text-xs text-slate-500 max-w-md mx-auto mt-2 mb-6 leading-relaxed">
          Department and campus-wide operational insights are restricted to verified Staff and Administrator accounts.
        </p>
        <button
          onClick={() => navigate('/overview')}
          className="inline-flex items-center gap-2 px-5 py-2.5 rounded-xl bg-blue-600 hover:bg-blue-700 text-white font-bold text-xs sm:text-sm shadow-md transition-all cursor-pointer"
        >
          <span>Back to Overview</span>
        </button>
      </div>
    );
  }

  if (loading) {
    return (
      <div className="py-24 flex items-center justify-center gap-2 text-xs text-slate-400">
        <Loader2 className="w-5 h-5 animate-spin text-blue-600" />
        <span>Calculating campus analytics…</span>
      </div>
    );
  }

  if (error || !analytics) {
    return (
      <div className="max-w-3xl mx-auto p-5 rounded-2xl bg-rose-50 border border-rose-200 text-rose-800 text-xs flex items-center justify-between gap-4">
        <span>{error || 'Analytics data is currently unavailable.'}</span>
        <button
          onClick={loadAnalytics}
          className="flex items-center gap-1 px-3 py-1.5 rounded-lg bg-white border border-rose-200 font-bold text-rose-700 hover:bg-rose-100 cursor-pointer shrink-0"
        >
          <RefreshCw className="w-3.5 h-3.5" />
          Retry
        </button>
      </div>
    );
  }

  const total = analytics.totalTickets;
  const resolutionRate =
    total > 0 ? Math.round((analytics.resolvedTickets * 100) / total) : 0;
  const avgResolutionHours = analytics.averageResolutionHours;

  return (
    <div className="space-y-6">
      {/* Top Header */}
      <div>
        <span className="text-[11px] font-extrabold tracking-wider uppercase text-blue-600">
          Campus Intelligence
        </span>
        <h2 className="font-display font-extrabold text-2xl sm:text-3xl text-[#152543]">
          Campus Insights & Patterns
        </h2>
        <p className="text-sm text-slate-500 mt-0.5">
          {currentUser.role === 'STAFF'
            ? `Department-scoped analytics for ${currentUser.departmentName || 'your team'}.`
            : 'Platform-wide service analytics and recurring pattern detection to guide lasting fixes.'}
        </p>
      </div>

      {/* 4 Stat Cards */}
      <div className="grid grid-cols-2 lg:grid-cols-4 gap-4">
        <div className="bg-white p-5 rounded-2xl border border-slate-200/80 shadow-xs">
          <div className="flex items-center justify-between text-slate-500 mb-2">
            <span className="text-xs font-bold uppercase tracking-wider">Avg. resolution</span>
            <div className="w-8 h-8 rounded-xl bg-blue-50 text-blue-600 flex items-center justify-center font-bold">
              <Clock className="w-4 h-4" />
            </div>
          </div>
          <div className="font-display font-extrabold text-2xl sm:text-3xl text-slate-800">
            {avgResolutionHours !== null ? `${avgResolutionHours}h` : '—'}
          </div>
          <div className="text-[11px] text-slate-400 mt-1">For resolved reports</div>
        </div>

        <div className="bg-white p-5 rounded-2xl border border-slate-200/80 shadow-xs">
          <div className="flex items-center justify-between text-slate-500 mb-2">
            <span className="text-xs font-bold uppercase tracking-wider">Overdue</span>
            <div className="w-8 h-8 rounded-xl bg-rose-50 text-rose-600 flex items-center justify-center font-bold">
              <AlertTriangle className="w-4 h-4" />
            </div>
          </div>
          <div className="font-display font-extrabold text-2xl sm:text-3xl text-rose-600">
            {analytics.overdueTickets}
          </div>
          <div className="text-[11px] text-slate-400 mt-1">Needs staff follow-up</div>
        </div>

        <div className="bg-white p-5 rounded-2xl border border-slate-200/80 shadow-xs">
          <div className="flex items-center justify-between text-slate-500 mb-2">
            <span className="text-xs font-bold uppercase tracking-wider">Resolution rate</span>
            <div className="w-8 h-8 rounded-xl bg-emerald-50 text-emerald-600 flex items-center justify-center font-bold">
              <CheckCircle2 className="w-4 h-4" />
            </div>
          </div>
          <div className="font-display font-extrabold text-2xl sm:text-3xl text-emerald-600">
            {resolutionRate}%
          </div>
          <div className="text-[11px] text-slate-400 mt-1">Resolved vs total tickets</div>
        </div>

        <div className="bg-white p-5 rounded-2xl border border-slate-200/80 shadow-xs">
          <div className="flex items-center justify-between text-slate-500 mb-2">
            <span className="text-xs font-bold uppercase tracking-wider">Categories</span>
            <div className="w-8 h-8 rounded-xl bg-indigo-50 text-indigo-600 flex items-center justify-center font-bold">
              <Layers className="w-4 h-4" />
            </div>
          </div>
          <div className="font-display font-extrabold text-2xl sm:text-3xl text-indigo-600">
            {categories.length}
          </div>
          <div className="text-[11px] text-slate-400 mt-1">Active issue categories</div>
        </div>
      </div>

      {/* Two Columns: Category Breakdown & Intelligence Engine rules */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <div className="bg-white rounded-2xl border border-slate-200/80 p-6 shadow-xs">
          <div className="flex items-center justify-between pb-4 border-b border-slate-100 mb-5">
            <div>
              <h3 className="font-display font-extrabold text-lg text-slate-800">
                Reports by category
              </h3>
              <p className="text-xs text-slate-400">Where campus service is requested</p>
            </div>
            <span className="text-xs font-mono font-bold text-slate-500 bg-slate-100 px-2.5 py-1 rounded-lg">
              {total} total
            </span>
          </div>

          {analytics.categoryDistribution.length > 0 ? (
            <div className="space-y-4">
              {analytics.categoryDistribution.map((cat) => (
                <div key={cat.categoryId} className="space-y-1.5">
                  <div className="flex items-center justify-between text-xs">
                    <strong className="text-slate-800 font-semibold">{cat.categoryName}</strong>
                    <span className="text-slate-500">
                      {cat.count} report{cat.count !== 1 ? 's' : ''} ({cat.percentage}%)
                    </span>
                  </div>
                  <div className="h-2 rounded-full bg-slate-100 overflow-hidden">
                    <div
                      className="h-full rounded-full bg-gradient-to-r from-blue-600 to-indigo-600 transition-all duration-500"
                      style={{ width: `${Math.max(cat.count > 0 ? 5 : 0, cat.percentage)}%` }}
                    />
                  </div>
                </div>
              ))}
            </div>
          ) : (
            <p className="text-xs text-slate-400 text-center py-8">
              No category reports recorded in this scope yet.
            </p>
          )}
        </div>

        {/* Department Performance */}
        <div className="bg-white rounded-2xl border border-slate-200/80 p-6 shadow-xs">
          <div className="flex items-center justify-between pb-4 border-b border-slate-100 mb-5">
            <div>
              <h3 className="font-display font-extrabold text-lg text-slate-800">
                Department Performance
              </h3>
              <p className="text-xs text-slate-400">Live SLA and resolution metrics</p>
            </div>
            <span className="text-[11px] font-bold px-2 py-0.5 rounded-full bg-blue-50 text-blue-700 border border-blue-200">
              Live SLA
            </span>
          </div>

          <div className="space-y-3">
            {analytics.departmentPerformance.map((dept) => (
              <div
                key={dept.departmentId}
                className="p-3.5 rounded-xl bg-slate-50 border border-slate-100 flex items-center justify-between gap-3"
              >
                <div className="flex items-center gap-2.5 min-w-0">
                  <Building className="w-4 h-4 text-blue-600 shrink-0" />
                  <div className="min-w-0">
                    <h4 className="text-xs font-bold text-slate-800 truncate">
                      {dept.departmentName}
                    </h4>
                    <p className="text-[11px] text-slate-500">
                      {dept.totalTickets} total · {dept.resolvedTickets} resolved ·{' '}
                      {dept.overdueTickets} overdue
                    </p>
                  </div>
                </div>
                <span className="text-xs font-bold text-slate-700 shrink-0">
                  {dept.averageResolutionHours !== null ? `${dept.averageResolutionHours}h avg` : '—'}
                </span>
              </div>
            ))}
          </div>
        </div>
      </div>

      {/* AI Operations Briefing */}
      <div className="bg-white rounded-2xl border border-slate-200/80 p-6 shadow-xs">
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <div>
            <h3 className="font-display font-extrabold text-lg text-slate-800 flex items-center gap-2">
              <Sparkles className="w-5 h-5 text-blue-600" />
              <span>AI Operations Briefing</span>
            </h3>
            <p className="text-xs text-slate-400 mt-0.5">
              Synthesizes your live SLA metrics, department bottlenecks, and recurring patterns into an actionable 3-point briefing.
            </p>
          </div>
          <button
            type="button"
            onClick={handleGenerateBriefing}
            disabled={briefingLoading}
            className="inline-flex items-center gap-2 px-4 py-2 rounded-xl bg-blue-600 hover:bg-blue-700 disabled:opacity-50 text-white font-bold text-xs shadow-sm transition-all cursor-pointer shrink-0 self-start sm:self-auto"
          >
            {briefingLoading ? (
              <Loader2 className="w-3.5 h-3.5 animate-spin" />
            ) : (
              <Sparkles className="w-3.5 h-3.5" />
            )}
            <span>{briefing ? 'Refresh Briefing' : 'Generate Briefing'}</span>
          </button>
        </div>

        {briefingError && (
          <div className="mt-4 p-3.5 rounded-xl bg-rose-50 border border-rose-200 text-rose-800 text-xs">
            {briefingError}
          </div>
        )}

        {briefing && (
          <div className="mt-4 p-4 rounded-xl bg-slate-50 border border-slate-200/70 text-xs sm:text-sm text-slate-700 leading-relaxed whitespace-pre-wrap">
            {briefing.summary}
            <div className="mt-2 text-[10px] text-slate-400">
              Generated at {new Date(briefing.generatedAt).toLocaleTimeString()} · Scoped to{' '}
              {currentUser.role === 'STAFF'
                ? currentUser.departmentName || 'Department'
                : 'Campus-wide'}{' '}
              metrics
            </div>
          </div>
        )}
      </div>

      {/* Recurring Issue Signals Panel */}
      <div className="bg-white rounded-2xl border border-slate-200/80 p-6 sm:p-7 shadow-xs">
        <div className="flex items-center justify-between mb-2">
          <div>
            <h3 className="font-display font-extrabold text-lg text-slate-800 flex items-center gap-2">
              <Repeat className="w-5 h-5 text-blue-600" />
              <span>Recurring Issue Signals</span>
            </h3>
            <p className="text-xs text-slate-400 mt-0.5">
              Identifies locations where the same problem has been reported multiple times in the past 90 days.
            </p>
          </div>
          <span className="text-xs font-bold px-2.5 py-1 rounded-full bg-amber-50 text-amber-800 border border-amber-200">
            {analytics.recurringIssues.length} Pattern
            {analytics.recurringIssues.length !== 1 ? 's' : ''} Detected
          </span>
        </div>

        {analytics.recurringIssues.length > 0 ? (
          <div className="divide-y divide-slate-100 mt-4">
            {analytics.recurringIssues.map((issue, idx) => (
              <div
                key={idx}
                className="py-4 flex flex-col sm:flex-row sm:items-center justify-between gap-3"
              >
                <div className="flex items-start gap-3">
                  <div className="w-9 h-9 rounded-xl bg-amber-100 text-amber-800 font-extrabold flex items-center justify-center shrink-0 text-sm mt-0.5">
                    ↻
                  </div>
                  <div>
                    <h4 className="text-sm font-bold text-slate-800 flex items-center gap-2">
                      <span>{issue.categoryName}</span>
                      <span className="text-slate-300">·</span>
                      <span className="text-blue-700">{issue.location}</span>
                    </h4>
                    <div className="flex flex-wrap items-center gap-3 text-xs text-slate-400 mt-1">
                      <span className="flex items-center gap-1">
                        <Calendar className="w-3.5 h-3.5" />
                        Latest report:{' '}
                        {new Date(issue.latestReport).toLocaleDateString(undefined, {
                          month: 'short',
                          day: 'numeric',
                          year: 'numeric',
                        })}
                      </span>
                      <span>·</span>
                      <span className="font-mono text-[11px] text-slate-500">
                        Tickets: {issue.ticketNumbers.join(', ')}
                      </span>
                    </div>
                  </div>
                </div>

                <div className="flex items-center gap-2 self-start sm:self-auto">
                  <span className="text-xs font-bold px-3 py-1 rounded-full bg-amber-100 text-amber-800 border border-amber-200">
                    {issue.count} reports in 90 days
                  </span>
                  <button
                    onClick={() => navigate('/tickets')}
                    className="text-xs font-bold text-blue-600 hover:text-blue-800 px-2 py-1 cursor-pointer"
                  >
                    View tickets →
                  </button>
                </div>
              </div>
            ))}
          </div>
        ) : (
          <div className="text-center py-10 bg-slate-50 rounded-xl border border-slate-100 mt-4">
            <p className="text-xs text-slate-500">
              No repeated locations detected yet. When multiple tickets share a category and location, the engine will surface them here.
            </p>
          </div>
        )}
      </div>
    </div>
  );
};
