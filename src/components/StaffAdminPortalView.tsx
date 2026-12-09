import React, { useCallback, useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  ShieldCheck,
  Users,
  Ticket,
  AlertTriangle,
  CheckCircle2,
  Building,
  Layers,
  Sparkles,
  FileDown,
  History,
  Lock,
  Loader2,
  RefreshCw,
  Plus,
  Pencil,
  ArrowRight,
  Bell,
} from 'lucide-react';
import { useApp } from '../context/AppContext';
import { adminApi, assistantApi, ticketsApi } from '../api/endpoints';
import { ApiError } from '../api/client';
import {
  AdminAuditLog,
  AdminDashboardSummary,
  AiCategorizeResponse,
  TicketCategory,
  PagedResponse,
} from '../types';
import {
  getPriorityBadgeClass,
  getStatusBadgeClass,
  PRIORITY_LABELS,
  STATUS_LABELS,
} from '../services/ticketPolicy';

type PortalTab = 'overview' | 'governance' | 'categorizer' | 'audit';

export const StaffAdminPortalView: React.FC = () => {
  const {
    currentUser,
    departments,
    categories,
    refreshWorkspaceMetadata,
    showFlash,
  } = useApp();
  const navigate = useNavigate();

  const [activeTab, setActiveTab] = useState<PortalTab>('overview');
  const [dashboard, setDashboard] = useState<AdminDashboardSummary | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [exportingCsv, setExportingCsv] = useState(false);

  // Governance: Create Department / Category
  const [deptName, setDeptName] = useState('');
  const [deptSlug, setDeptSlug] = useState('');
  const [deptDesc, setDeptDesc] = useState('');
  const [creatingDept, setCreatingDept] = useState(false);

  const [editingDeptId, setEditingDeptId] = useState<string | null>(null);
  const [editDeptName, setEditDeptName] = useState('');
  const [editDeptDesc, setEditDeptDesc] = useState('');
  const [savingDept, setSavingDept] = useState(false);

  const [catName, setCatName] = useState('');
  const [catSlug, setCatSlug] = useState('');
  const [catDeptId, setCatDeptId] = useState('');
  const [creatingCat, setCreatingCat] = useState(false);

  const [editingCatId, setEditingCatId] = useState<string | null>(null);
  const [editCatName, setEditCatName] = useState('');
  const [editCatDeptId, setEditCatDeptId] = useState('');
  const [savingCat, setSavingCat] = useState(false);

  // AI Categorizer
  const [aiTitle, setAiTitle] = useState('');
  const [aiLocation, setAiLocation] = useState('');
  const [aiDescription, setAiDescription] = useState('');
  const [categorizing, setCategorizing] = useState(false);
  const [aiResult, setAiResult] = useState<AiCategorizeResponse | null>(null);
  const [aiError, setAiError] = useState<string | null>(null);

  // Audit logs tab
  const [auditPage, setAuditPage] = useState<PagedResponse<AdminAuditLog> | null>(null);
  const [auditActionFilter, setAuditActionFilter] = useState('');
  const [auditPageNumber, setAuditPageNumber] = useState(0);
  const [auditLoading, setAuditLoading] = useState(false);

  const isAuthorized = currentUser?.role === 'STAFF' || currentUser?.role === 'ADMIN';

  const loadDashboard = useCallback(async () => {
    if (!isAuthorized) {
      setLoading(false);
      return;
    }
    setLoading(true);
    setError(null);
    try {
      const data = await adminApi.getDashboard(false);
      setDashboard(data);
    } catch (err) {
      setError(
        err instanceof ApiError
          ? err.message
          : 'Unable to load Staff & Admin portal metrics.'
      );
    } finally {
      setLoading(false);
    }
  }, [isAuthorized]);

  const loadAuditLogs = useCallback(async () => {
    if (!isAuthorized) return;
    setAuditLoading(true);
    try {
      const logs = await adminApi.listAuditLogs(
        auditPageNumber,
        15,
        auditActionFilter || undefined
      );
      setAuditPage(logs);
    } catch (err) {
      showFlash('error', err instanceof ApiError ? err.message : 'Unable to load activity logs.');
    } finally {
      setAuditLoading(false);
    }
  }, [isAuthorized, auditPageNumber, auditActionFilter, showFlash]);

  useEffect(() => {
    loadDashboard();
  }, [loadDashboard]);

  useEffect(() => {
    if (activeTab === 'audit') {
      loadAuditLogs();
    }
  }, [activeTab, loadAuditLogs]);

  useEffect(() => {
    if (!catDeptId && departments.length > 0) {
      setCatDeptId(departments[0].id);
    }
  }, [departments, catDeptId]);

  if (!currentUser) return null;

  if (!isAuthorized) {
    return (
      <div className="max-w-2xl mx-auto py-12 px-4 text-center">
        <div className="w-14 h-14 rounded-2xl bg-amber-100 text-amber-700 flex items-center justify-center mx-auto mb-4">
          <Lock className="w-7 h-7" />
        </div>
        <h3 className="font-display font-extrabold text-2xl text-slate-800">
          University Staff or Admin Access Required
        </h3>
        <p className="text-xs text-slate-500 max-w-md mx-auto mt-2 mb-6 leading-relaxed">
          The University Staff &amp; Admin Portal is restricted to authorized STAFF and ADMIN accounts. You are signed in as{' '}
          <strong>
            {currentUser.fullName} ({currentUser.role})
          </strong>
          .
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

  const handleExportCsv = async () => {
    setExportingCsv(true);
    try {
      const blob = await ticketsApi.exportCsv();
      const url = URL.createObjectURL(blob);
      const link = document.createElement('a');
      link.href = url;
      link.download = 'campuspulse-tickets.csv';
      document.body.appendChild(link);
      link.click();
      document.body.removeChild(link);
      URL.revokeObjectURL(url);
      showFlash('success', 'Exported campus tickets CSV report.');
    } catch (err) {
      showFlash('error', err instanceof ApiError ? err.message : 'Unable to export CSV.');
    } finally {
      setExportingCsv(false);
    }
  };

  const toSlug = (val: string) =>
    val
      .trim()
      .toLowerCase()
      .replace(/[^a-z0-9]+/g, '-')
      .replace(/^-+|-+$/g, '');

  const handleCreateDepartment = async (e: React.FormEvent) => {
    e.preventDefault();
    const trimmedName = deptName.trim();
    const resolvedSlug = (deptSlug.trim() || toSlug(trimmedName));
    if (trimmedName.length < 2 || resolvedSlug.length < 2) {
      showFlash('error', 'Department name and slug must be at least 2 characters.');
      return;
    }
    setCreatingDept(true);
    try {
      await adminApi.createDepartment({
        name: trimmedName,
        slug: resolvedSlug,
        description: deptDesc.trim() || undefined,
      });
      setDeptName('');
      setDeptSlug('');
      setDeptDesc('');
      await Promise.all([refreshWorkspaceMetadata(), loadDashboard()]);
      showFlash('success', `Department "${trimmedName}" created.`);
    } catch (err) {
      showFlash('error', err instanceof ApiError ? err.message : 'Unable to create department.');
    } finally {
      setCreatingDept(false);
    }
  };

  const handleSaveDepartmentEdit = async (id: string) => {
    if (editDeptName.trim().length < 2) {
      showFlash('error', 'Department name must be at least 2 characters.');
      return;
    }
    setSavingDept(true);
    try {
      await adminApi.updateDepartment(id, {
        name: editDeptName.trim(),
        description: editDeptDesc.trim() || undefined,
      });
      setEditingDeptId(null);
      await Promise.all([refreshWorkspaceMetadata(), loadDashboard()]);
      showFlash('success', 'Department updated.');
    } catch (err) {
      showFlash('error', err instanceof ApiError ? err.message : 'Unable to update department.');
    } finally {
      setSavingDept(false);
    }
  };

  const handleCreateCategory = async (e: React.FormEvent) => {
    e.preventDefault();
    const trimmedName = catName.trim();
    const resolvedSlug = (catSlug.trim() || toSlug(trimmedName));
    if (trimmedName.length < 2 || resolvedSlug.length < 2 || !catDeptId) {
      showFlash('error', 'Category name, slug, and target department are required.');
      return;
    }
    setCreatingCat(true);
    try {
      await adminApi.createCategory({
        name: trimmedName,
        slug: resolvedSlug,
        departmentId: catDeptId,
      });
      setCatName('');
      setCatSlug('');
      await Promise.all([refreshWorkspaceMetadata(), loadDashboard()]);
      showFlash('success', `Category "${trimmedName}" created.`);
    } catch (err) {
      showFlash('error', err instanceof ApiError ? err.message : 'Unable to create category.');
    } finally {
      setCreatingCat(false);
    }
  };

  const handleSaveCategoryEdit = async (id: string) => {
    if (editCatName.trim().length < 2 || !editCatDeptId) {
      showFlash('error', 'Category name and department are required.');
      return;
    }
    setSavingCat(true);
    try {
      await adminApi.updateCategory(id, {
        name: editCatName.trim(),
        departmentId: editCatDeptId,
      });
      setEditingCatId(null);
      await Promise.all([refreshWorkspaceMetadata(), loadDashboard()]);
      showFlash('success', 'Category routing updated.');
    } catch (err) {
      showFlash('error', err instanceof ApiError ? err.message : 'Unable to update category.');
    } finally {
      setSavingCat(false);
    }
  };

  const handleCategorize = async (e: React.FormEvent) => {
    e.preventDefault();
    setAiError(null);
    if (aiTitle.trim().length < 3 || aiDescription.trim().length < 5) {
      setAiError('Provide at least a short title (3+ chars) and issue description (5+ chars).');
      return;
    }
    setCategorizing(true);
    try {
      const res = await assistantApi.categorize({
        title: aiTitle.trim(),
        description: aiDescription.trim(),
        location: aiLocation.trim() || undefined,
      });
      setAiResult(res);
    } catch (err) {
      setAiError(err instanceof ApiError ? err.message : 'AI categorization failed.');
    } finally {
      setCategorizing(false);
    }
  };

  const avgSlaHours = dashboard?.analytics.averageResolutionHours;

  return (
    <div className="space-y-6">
      {/* Header */}
      <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-4">
        <div>
          <span className="text-[11px] font-extrabold tracking-wider uppercase text-blue-600">
            University Operations Command
          </span>
          <h2 className="font-display font-extrabold text-2xl sm:text-3xl text-[#152543] tracking-tight">
            Staff &amp; Admin Portal
          </h2>
          <p className="text-sm text-slate-500 mt-0.5">
            Campus-wide ticket management, department &amp; category governance, AI triage, SLA reports, and audit logs.
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <button
            type="button"
            onClick={() => navigate('/admin')}
            className="flex items-center gap-1.5 px-3.5 py-2 rounded-xl border border-slate-200 bg-white hover:bg-slate-50 text-slate-700 font-bold text-xs shadow-xs cursor-pointer"
          >
            <Users className="w-3.5 h-3.5 text-blue-600" />
            <span>{currentUser.role === 'ADMIN' ? 'Users & Roles' : 'User Directory'}</span>
          </button>
          <button
            type="button"
            onClick={() => navigate('/notices')}
            className="flex items-center gap-1.5 px-3.5 py-2 rounded-xl border border-slate-200 bg-white hover:bg-slate-50 text-slate-700 font-bold text-xs shadow-xs cursor-pointer"
          >
            <Bell className="w-3.5 h-3.5 text-blue-600" />
            <span>Manage Notices</span>
          </button>
          <button
            type="button"
            onClick={handleExportCsv}
            disabled={exportingCsv}
            className="flex items-center gap-1.5 px-4 py-2 rounded-xl bg-blue-600 hover:bg-blue-700 disabled:opacity-60 text-white font-bold text-xs shadow-md shadow-blue-500/20 cursor-pointer"
          >
            {exportingCsv ? (
              <Loader2 className="w-3.5 h-3.5 animate-spin" />
            ) : (
              <FileDown className="w-3.5 h-3.5" />
            )}
            <span>Export Tickets CSV</span>
          </button>
        </div>
      </div>

      {/* Role Governance Notice */}
      <div className="p-3.5 rounded-xl bg-blue-50/80 border border-blue-200 text-blue-900 text-xs flex flex-col sm:flex-row sm:items-center justify-between gap-2">
        <div className="flex items-center gap-2">
          <ShieldCheck className="w-4 h-4 text-blue-600 shrink-0" />
          <span>
            Signed in as <strong>{currentUser.fullName}</strong> ({currentUser.role}). Both Staff and Admin roles share full campus ticket, notice, analytics, department, and audit log operations.
            {currentUser.role === 'STAFF' && ' Creating staff accounts or promoting/revoking roles remains exclusive to ADMIN.'}
          </span>
        </div>
      </div>

      {error && (
        <div className="p-4 rounded-xl bg-rose-50 border border-rose-200 text-rose-800 text-xs flex items-center justify-between gap-3">
          <span>{error}</span>
          <button
            type="button"
            onClick={loadDashboard}
            className="flex items-center gap-1 px-3 py-1.5 rounded-lg bg-white border border-rose-200 font-bold text-rose-700 hover:bg-rose-100 cursor-pointer shrink-0"
          >
            <RefreshCw className="w-3.5 h-3.5" />
            Retry
          </button>
        </div>
      )}

      {/* KPI Metrics Row */}
      {loading ? (
        <div className="py-12 flex items-center justify-center gap-2 text-xs text-slate-400">
          <Loader2 className="w-5 h-5 animate-spin text-blue-600" />
          <span>Loading campus operations overview…</span>
        </div>
      ) : (
        dashboard && (
          <>
            <div className="grid grid-cols-2 lg:grid-cols-4 gap-4">
              <div className="bg-white p-5 rounded-2xl border border-slate-200/80 shadow-xs">
                <div className="flex items-center justify-between text-slate-500 mb-2">
                  <span className="text-xs font-bold uppercase tracking-wider">Registered Users</span>
                  <div className="w-8 h-8 rounded-xl bg-blue-50 text-blue-600 flex items-center justify-center">
                    <Users className="w-4 h-4" />
                  </div>
                </div>
                <div className="font-display font-extrabold text-2xl sm:text-3xl text-slate-800">
                  {dashboard.totalUsers}
                </div>
                <div className="text-[11px] text-slate-400 mt-1">
                  {dashboard.totalStudents} students · {dashboard.totalStaff} staff · {dashboard.totalAdmins} admin
                </div>
              </div>

              <div className="bg-white p-5 rounded-2xl border border-slate-200/80 shadow-xs">
                <div className="flex items-center justify-between text-slate-500 mb-2">
                  <span className="text-xs font-bold uppercase tracking-wider">Open Queue</span>
                  <div className="w-8 h-8 rounded-xl bg-amber-50 text-amber-600 flex items-center justify-center">
                    <Ticket className="w-4 h-4" />
                  </div>
                </div>
                <div className="font-display font-extrabold text-2xl sm:text-3xl text-amber-600">
                  {dashboard.openTickets}
                </div>
                <div className="text-[11px] text-slate-400 mt-1">
                  {dashboard.pendingTickets} pending · {dashboard.inProgressTickets} in progress
                </div>
              </div>

              <div className="bg-white p-5 rounded-2xl border border-slate-200/80 shadow-xs">
                <div className="flex items-center justify-between text-slate-500 mb-2">
                  <span className="text-xs font-bold uppercase tracking-wider">Critical &amp; High</span>
                  <div className="w-8 h-8 rounded-xl bg-rose-50 text-rose-600 flex items-center justify-center">
                    <AlertTriangle className="w-4 h-4" />
                  </div>
                </div>
                <div className="font-display font-extrabold text-2xl sm:text-3xl text-rose-600">
                  {dashboard.criticalAndHighTickets}
                </div>
                <div className="text-[11px] text-slate-400 mt-1">
                  {dashboard.criticalTickets} critical · {dashboard.highTickets} high · {dashboard.overdueTickets} overdue
                </div>
              </div>

              <div className="bg-white p-5 rounded-2xl border border-slate-200/80 shadow-xs">
                <div className="flex items-center justify-between text-slate-500 mb-2">
                  <span className="text-xs font-bold uppercase tracking-wider">Resolved &amp; SLA</span>
                  <div className="w-8 h-8 rounded-xl bg-emerald-50 text-emerald-600 flex items-center justify-center">
                    <CheckCircle2 className="w-4 h-4" />
                  </div>
                </div>
                <div className="font-display font-extrabold text-2xl sm:text-3xl text-emerald-600">
                  {dashboard.resolvedTickets}
                </div>
                <div className="text-[11px] text-slate-400 mt-1">
                  {avgSlaHours !== null && avgSlaHours !== undefined
                    ? `Avg resolution: ${avgSlaHours}h`
                    : 'No completed resolutions yet'}
                </div>
              </div>
            </div>

            {/* Navigation Tabs */}
            <div className="flex flex-wrap gap-2 border-b border-slate-200 pb-3">
              {(
                [
                  { id: 'overview', label: 'Operations & SLA', icon: Building },
                  { id: 'governance', label: 'Departments & Categories', icon: Layers },
                  { id: 'categorizer', label: 'AI Ticket Categorizer', icon: Sparkles },
                  { id: 'audit', label: 'Activity Audit Logs', icon: History },
                ] as const
              ).map((tab) => {
                const Icon = tab.icon;
                const active = activeTab === tab.id;
                return (
                  <button
                    key={tab.id}
                    type="button"
                    onClick={() => setActiveTab(tab.id)}
                    className={`flex items-center gap-2 px-4 py-2 rounded-xl text-xs font-bold transition-all cursor-pointer ${
                      active
                        ? 'bg-blue-600 text-white shadow-sm shadow-blue-500/20'
                        : 'bg-white text-slate-600 border border-slate-200 hover:bg-slate-50'
                    }`}
                  >
                    <Icon className="w-3.5 h-3.5" />
                    <span>{tab.label}</span>
                  </button>
                );
              })}
            </div>

            {/* Tab 1: Operations & SLA */}
            {activeTab === 'overview' && (
              <div className="space-y-6">
                <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
                  {/* Department Performance */}
                  <div className="bg-white rounded-2xl border border-slate-200/80 p-6 shadow-xs">
                    <div className="flex items-center justify-between pb-4 border-b border-slate-100 mb-4">
                      <div>
                        <h3 className="font-display font-extrabold text-lg text-slate-800">
                          Department Distribution &amp; SLA
                        </h3>
                        <p className="text-xs text-slate-400">
                          Live workload and resolution times across all departments
                        </p>
                      </div>
                      <button
                        type="button"
                        onClick={() => navigate('/insights')}
                        className="text-xs font-bold text-blue-600 hover:text-blue-800 flex items-center gap-1 cursor-pointer"
                      >
                        <span>Full analytics</span>
                        <ArrowRight className="w-3.5 h-3.5" />
                      </button>
                    </div>
                    <div className="space-y-3">
                      {dashboard.analytics.departmentPerformance.map((dept) => (
                        <div
                          key={dept.departmentId}
                          className="p-3.5 rounded-xl bg-slate-50 border border-slate-100 flex items-center justify-between gap-3"
                        >
                          <div>
                            <h4 className="text-xs font-bold text-slate-800">{dept.departmentName}</h4>
                            <p className="text-[11px] text-slate-500">
                              {dept.totalTickets} total · {dept.resolvedTickets} resolved · {dept.overdueTickets} overdue
                            </p>
                          </div>
                          <span className="text-xs font-bold text-slate-700 shrink-0">
                            {dept.averageResolutionHours !== null
                              ? `${dept.averageResolutionHours}h avg`
                              : '—'}
                          </span>
                        </div>
                      ))}
                    </div>
                  </div>

                  {/* Recent Student Tickets */}
                  <div className="bg-white rounded-2xl border border-slate-200/80 p-6 shadow-xs">
                    <div className="flex items-center justify-between pb-4 border-b border-slate-100 mb-4">
                      <div>
                        <h3 className="font-display font-extrabold text-lg text-slate-800">
                          Recent Student Submissions
                        </h3>
                        <p className="text-xs text-slate-400">
                          Latest reports across all students and departments
                        </p>
                      </div>
                      <button
                        type="button"
                        onClick={() => navigate('/tickets')}
                        className="text-xs font-bold text-blue-600 hover:text-blue-800 flex items-center gap-1 cursor-pointer"
                      >
                        <span>Ticket queue</span>
                        <ArrowRight className="w-3.5 h-3.5" />
                      </button>
                    </div>
                    {dashboard.recentTickets.length > 0 ? (
                      <div className="divide-y divide-slate-100">
                        {dashboard.recentTickets.map((ticket) => (
                          <div
                            key={ticket.id}
                            onClick={() => navigate(`/tickets/${ticket.id}`)}
                            className="py-3 flex items-center justify-between gap-3 cursor-pointer hover:bg-slate-50/70 -mx-2 px-2 rounded-xl transition-colors"
                          >
                            <div className="min-w-0">
                              <div className="flex items-center gap-2">
                                <span className="font-mono text-[11px] font-bold text-blue-600">
                                  {ticket.ticketNumber}
                                </span>
                                <span className="text-xs font-bold text-slate-800 truncate">
                                  {ticket.title}
                                </span>
                              </div>
                              <p className="text-[11px] text-slate-400 truncate">
                                {ticket.requesterName} · {ticket.departmentName} · {ticket.location}
                              </p>
                            </div>
                            <div className="flex items-center gap-1.5 shrink-0">
                              <span
                                className={`text-[10px] px-2 py-0.5 rounded-full border ${getPriorityBadgeClass(
                                  ticket.priority
                                )}`}
                              >
                                {PRIORITY_LABELS[ticket.priority]}
                              </span>
                              <span
                                className={`text-[10px] px-2 py-0.5 rounded-full border ${getStatusBadgeClass(
                                  ticket.status
                                )}`}
                              >
                                {STATUS_LABELS[ticket.status]}
                              </span>
                            </div>
                          </div>
                        ))}
                      </div>
                    ) : (
                      <p className="text-xs text-slate-400 text-center py-8">
                        No tickets submitted yet.
                      </p>
                    )}
                  </div>
                </div>

                {/* Recent Audit Preview */}
                <div className="bg-white rounded-2xl border border-slate-200/80 p-6 shadow-xs">
                  <div className="flex items-center justify-between pb-4 border-b border-slate-100 mb-4">
                    <div>
                      <h3 className="font-display font-extrabold text-lg text-slate-800">
                        Recent Administrative Activity
                      </h3>
                      <p className="text-xs text-slate-400">
                        Latest staff and administrator actions recorded in PostgreSQL
                      </p>
                    </div>
                    <button
                      type="button"
                      onClick={() => setActiveTab('audit')}
                      className="text-xs font-bold text-blue-600 hover:text-blue-800 flex items-center gap-1 cursor-pointer"
                    >
                      <span>View full log</span>
                      <ArrowRight className="w-3.5 h-3.5" />
                    </button>
                  </div>
                  {dashboard.recentAuditLogs.length > 0 ? (
                    <div className="space-y-2.5">
                      {dashboard.recentAuditLogs.slice(0, 6).map((log) => (
                        <div
                          key={log.id}
                          className="p-3 rounded-xl bg-slate-50 border border-slate-100 flex flex-col sm:flex-row sm:items-center justify-between gap-2 text-xs"
                        >
                          <div>
                            <span className="font-bold text-slate-800">{log.actorEmail}</span>{' '}
                            <span className="text-[10px] font-bold px-2 py-0.5 rounded bg-blue-50 text-blue-700 border border-blue-200 mx-1">
                              {log.action}
                            </span>
                            <span className="text-slate-600">{log.details}</span>
                          </div>
                          <span className="text-[11px] text-slate-400 shrink-0">
                            {new Date(log.createdAt).toLocaleString()}
                          </span>
                        </div>
                      ))}
                    </div>
                  ) : (
                    <p className="text-xs text-slate-400 text-center py-6">
                      No administrative actions recorded yet.
                    </p>
                  )}
                </div>
              </div>
            )}

            {/* Tab 2: Departments & Categories Governance */}
            {activeTab === 'governance' && (
              <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
                {/* Departments Column */}
                <div className="bg-white rounded-2xl border border-slate-200/80 p-6 shadow-xs space-y-5">
                  <div className="pb-3 border-b border-slate-100">
                    <h3 className="font-display font-extrabold text-lg text-slate-800">
                      Campus Departments ({departments.length})
                    </h3>
                    <p className="text-xs text-slate-400">
                      Manage operational teams that receive routed campus issues
                    </p>
                  </div>

                  <form onSubmit={handleCreateDepartment} noValidate className="space-y-3 p-4 rounded-xl bg-slate-50 border border-slate-100">
                    <h4 className="text-xs font-bold uppercase tracking-wider text-slate-700">
                      Add Department
                    </h4>
                    <div className="grid grid-cols-1 sm:grid-cols-2 gap-2.5">
                      <input
                        type="text"
                        value={deptName}
                        onChange={(e) => {
                          setDeptName(e.target.value);
                          if (!deptSlug) {
                            setDeptSlug(toSlug(e.target.value));
                          }
                        }}
                        placeholder="Department name (e.g. Dining Services)"
                        className="px-3 py-2 rounded-xl border border-slate-200 bg-white text-xs text-slate-800"
                      />
                      <input
                        type="text"
                        value={deptSlug}
                        onChange={(e) => setDeptSlug(e.target.value)}
                        placeholder="Slug (e.g. dining-services)"
                        className="px-3 py-2 rounded-xl border border-slate-200 bg-white text-xs text-slate-800"
                      />
                    </div>
                    <input
                      type="text"
                      value={deptDesc}
                      onChange={(e) => setDeptDesc(e.target.value)}
                      placeholder="Short operational scope description"
                      className="w-full px-3 py-2 rounded-xl border border-slate-200 bg-white text-xs text-slate-800"
                    />
                    <button
                      type="submit"
                      disabled={creatingDept}
                      className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl bg-blue-600 hover:bg-blue-700 disabled:opacity-50 text-white font-bold text-xs cursor-pointer"
                    >
                      <Plus className="w-3.5 h-3.5" />
                      <span>{creatingDept ? 'Creating…' : 'Create Department'}</span>
                    </button>
                  </form>

                  <div className="space-y-2.5">
                    {departments.map((dept) => {
                      const isEditing = editingDeptId === dept.id;
                      return (
                        <div
                          key={dept.id}
                          className="p-3.5 rounded-xl border border-slate-200/80 bg-white space-y-2"
                        >
                          {isEditing ? (
                            <div className="space-y-2">
                              <input
                                type="text"
                                value={editDeptName}
                                onChange={(e) => setEditDeptName(e.target.value)}
                                className="w-full px-3 py-1.5 rounded-lg border border-slate-200 text-xs font-semibold"
                              />
                              <input
                                type="text"
                                value={editDeptDesc}
                                onChange={(e) => setEditDeptDesc(e.target.value)}
                                placeholder="Description"
                                className="w-full px-3 py-1.5 rounded-lg border border-slate-200 text-xs"
                              />
                              <div className="flex items-center gap-2">
                                <button
                                  type="button"
                                  disabled={savingDept}
                                  onClick={() => handleSaveDepartmentEdit(dept.id)}
                                  className="px-3 py-1 rounded-lg bg-blue-600 text-white text-xs font-bold cursor-pointer"
                                >
                                  {savingDept ? 'Saving…' : 'Save'}
                                </button>
                                <button
                                  type="button"
                                  onClick={() => setEditingDeptId(null)}
                                  className="px-3 py-1 rounded-lg border border-slate-200 text-xs font-semibold text-slate-600 cursor-pointer"
                                >
                                  Cancel
                                </button>
                              </div>
                            </div>
                          ) : (
                            <div className="flex items-start justify-between gap-2">
                              <div>
                                <div className="flex items-center gap-2">
                                  <strong className="text-xs font-bold text-slate-800">{dept.name}</strong>
                                  <span className="text-[10px] font-mono text-slate-400">{dept.slug}</span>
                                </div>
                                {dept.description && (
                                  <p className="text-[11px] text-slate-500 mt-0.5">{dept.description}</p>
                                )}
                              </div>
                              <button
                                type="button"
                                onClick={() => {
                                  setEditingDeptId(dept.id);
                                  setEditDeptName(dept.name);
                                  setEditDeptDesc(dept.description || '');
                                }}
                                className="p-1.5 rounded-lg text-slate-400 hover:text-blue-600 hover:bg-slate-50 cursor-pointer"
                                title="Edit department"
                              >
                                <Pencil className="w-3.5 h-3.5" />
                              </button>
                            </div>
                          )}
                        </div>
                      );
                    })}
                  </div>
                </div>

                {/* Categories Column */}
                <div className="bg-white rounded-2xl border border-slate-200/80 p-6 shadow-xs space-y-5">
                  <div className="pb-3 border-b border-slate-100">
                    <h3 className="font-display font-extrabold text-lg text-slate-800">
                      Issue Categories ({categories.length})
                    </h3>
                    <p className="text-xs text-slate-400">
                      Configure category routing rules to departments
                    </p>
                  </div>

                  <form onSubmit={handleCreateCategory} noValidate className="space-y-3 p-4 rounded-xl bg-slate-50 border border-slate-100">
                    <h4 className="text-xs font-bold uppercase tracking-wider text-slate-700">
                      Add Category
                    </h4>
                    <div className="grid grid-cols-1 sm:grid-cols-2 gap-2.5">
                      <input
                        type="text"
                        value={catName}
                        onChange={(e) => {
                          setCatName(e.target.value);
                          if (!catSlug) {
                            setCatSlug(toSlug(e.target.value));
                          }
                        }}
                        placeholder="Category name (e.g. Dining Hall)"
                        className="px-3 py-2 rounded-xl border border-slate-200 bg-white text-xs text-slate-800"
                      />
                      <input
                        type="text"
                        value={catSlug}
                        onChange={(e) => setCatSlug(e.target.value)}
                        placeholder="Slug (e.g. dining-hall)"
                        className="px-3 py-2 rounded-xl border border-slate-200 bg-white text-xs text-slate-800"
                      />
                    </div>
                    <select
                      value={catDeptId}
                      onChange={(e) => setCatDeptId(e.target.value)}
                      className="w-full px-3 py-2 rounded-xl border border-slate-200 bg-white text-xs font-semibold text-slate-700"
                    >
                      <option value="">Select target department…</option>
                      {departments.map((d) => (
                        <option key={d.id} value={d.id}>
                          {d.name}
                        </option>
                      ))}
                    </select>
                    <button
                      type="submit"
                      disabled={creatingCat}
                      className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl bg-blue-600 hover:bg-blue-700 disabled:opacity-50 text-white font-bold text-xs cursor-pointer"
                    >
                      <Plus className="w-3.5 h-3.5" />
                      <span>{creatingCat ? 'Creating…' : 'Create Category'}</span>
                    </button>
                  </form>

                  <div className="space-y-2.5">
                    {categories.map((cat: TicketCategory) => {
                      const isEditing = editingCatId === cat.id;
                      return (
                        <div
                          key={cat.id}
                          className="p-3.5 rounded-xl border border-slate-200/80 bg-white space-y-2"
                        >
                          {isEditing ? (
                            <div className="space-y-2">
                              <input
                                type="text"
                                value={editCatName}
                                onChange={(e) => setEditCatName(e.target.value)}
                                className="w-full px-3 py-1.5 rounded-lg border border-slate-200 text-xs font-semibold"
                              />
                              <select
                                value={editCatDeptId}
                                onChange={(e) => setEditCatDeptId(e.target.value)}
                                className="w-full px-3 py-1.5 rounded-lg border border-slate-200 text-xs font-semibold"
                              >
                                {departments.map((d) => (
                                  <option key={d.id} value={d.id}>
                                    {d.name}
                                  </option>
                                ))}
                              </select>
                              <div className="flex items-center gap-2">
                                <button
                                  type="button"
                                  disabled={savingCat}
                                  onClick={() => handleSaveCategoryEdit(cat.id)}
                                  className="px-3 py-1 rounded-lg bg-blue-600 text-white text-xs font-bold cursor-pointer"
                                >
                                  {savingCat ? 'Saving…' : 'Save'}
                                </button>
                                <button
                                  type="button"
                                  onClick={() => setEditingCatId(null)}
                                  className="px-3 py-1 rounded-lg border border-slate-200 text-xs font-semibold text-slate-600 cursor-pointer"
                                >
                                  Cancel
                                </button>
                              </div>
                            </div>
                          ) : (
                            <div className="flex items-center justify-between gap-2">
                              <div>
                                <div className="flex items-center gap-2">
                                  <strong className="text-xs font-bold text-slate-800">{cat.name}</strong>
                                  <span className="text-[10px] font-mono text-slate-400">{cat.slug}</span>
                                </div>
                                <p className="text-[11px] text-blue-600 font-semibold mt-0.5">
                                  Routes to: {cat.departmentName}
                                </p>
                              </div>
                              <button
                                type="button"
                                onClick={() => {
                                  setEditingCatId(cat.id);
                                  setEditCatName(cat.name);
                                  setEditCatDeptId(cat.departmentId);
                                }}
                                className="p-1.5 rounded-lg text-slate-400 hover:text-blue-600 hover:bg-slate-50 cursor-pointer"
                                title="Edit category"
                              >
                                <Pencil className="w-3.5 h-3.5" />
                              </button>
                            </div>
                          )}
                        </div>
                      );
                    })}
                  </div>
                </div>
              </div>
            )}

            {/* Tab 3: AI Ticket Categorizer */}
            {activeTab === 'categorizer' && (
              <div className="bg-white rounded-2xl border border-slate-200/80 p-6 shadow-xs max-w-3xl space-y-5">
                <div className="pb-3 border-b border-slate-100">
                  <h3 className="font-display font-extrabold text-lg text-slate-800 flex items-center gap-2">
                    <Sparkles className="w-5 h-5 text-blue-600" />
                    <span>AI Ticket Categorization &amp; Triage Advisor</span>
                  </h3>
                  <p className="text-xs text-slate-400 mt-0.5">
                    Calls the backend Gemini AI classifier grounded in live campus departments and categories to recommend routing and priority.
                  </p>
                </div>

                {aiError && (
                  <div className="p-3.5 rounded-xl bg-rose-50 border border-rose-200 text-rose-800 text-xs">
                    {aiError}
                  </div>
                )}

                <form onSubmit={handleCategorize} noValidate className="space-y-4">
                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                    <div>
                      <label className="block text-xs font-bold uppercase tracking-wider text-slate-700 mb-1">
                        Issue Title
                      </label>
                      <input
                        type="text"
                        value={aiTitle}
                        onChange={(e) => setAiTitle(e.target.value)}
                        placeholder="e.g. Exposed electrical cable in Lab 204"
                        className="w-full px-3.5 py-2 rounded-xl border border-slate-200 bg-white text-xs text-slate-800"
                      />
                    </div>
                    <div>
                      <label className="block text-xs font-bold uppercase tracking-wider text-slate-700 mb-1">
                        Location (Optional)
                      </label>
                      <input
                        type="text"
                        value={aiLocation}
                        onChange={(e) => setAiLocation(e.target.value)}
                        placeholder="e.g. Engineering Block B"
                        className="w-full px-3.5 py-2 rounded-xl border border-slate-200 bg-white text-xs text-slate-800"
                      />
                    </div>
                  </div>
                  <div>
                    <label className="block text-xs font-bold uppercase tracking-wider text-slate-700 mb-1">
                      Issue Description
                    </label>
                    <textarea
                      rows={3}
                      value={aiDescription}
                      onChange={(e) => setAiDescription(e.target.value)}
                      placeholder="Describe the reported campus problem to analyze category routing and SLA priority…"
                      className="w-full px-3.5 py-2 rounded-xl border border-slate-200 bg-white text-xs text-slate-800"
                    />
                  </div>
                  <button
                    type="submit"
                    disabled={categorizing}
                    className="inline-flex items-center gap-2 px-4 py-2.5 rounded-xl bg-blue-600 hover:bg-blue-700 disabled:opacity-50 text-white font-bold text-xs shadow-sm cursor-pointer"
                  >
                    {categorizing ? (
                      <Loader2 className="w-4 h-4 animate-spin" />
                    ) : (
                      <Sparkles className="w-4 h-4" />
                    )}
                    <span>{categorizing ? 'Classifying…' : 'Analyze & Categorize Issue'}</span>
                  </button>
                </form>

                {aiResult && (
                  <div className="p-4 rounded-xl bg-slate-50 border border-slate-200 space-y-3">
                    <div className="flex flex-wrap items-center gap-2">
                      <span className="text-xs font-bold text-slate-800">
                        Category: {aiResult.categoryName}
                      </span>
                      <span className="text-slate-300">·</span>
                      <span className="text-xs font-bold text-blue-700">
                        Department: {aiResult.departmentName}
                      </span>
                      <span className="text-slate-300">·</span>
                      <span
                        className={`text-[11px] px-2.5 py-0.5 rounded-full border ${getPriorityBadgeClass(
                          aiResult.suggestedPriority
                        )}`}
                      >
                        {PRIORITY_LABELS[aiResult.suggestedPriority]} Priority
                      </span>
                    </div>
                    <p className="text-xs text-slate-600 leading-relaxed">{aiResult.rationale}</p>
                    <p className="text-[10px] text-slate-400">
                      Model: {aiResult.model} · Generated {new Date(aiResult.generatedAt).toLocaleTimeString()}
                    </p>
                  </div>
                )}
              </div>
            )}

            {/* Tab 4: Audit Logs */}
            {activeTab === 'audit' && (
              <div className="bg-white rounded-2xl border border-slate-200/80 shadow-xs overflow-hidden">
                <div className="p-5 border-b border-slate-100 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
                  <div>
                    <h3 className="font-display font-extrabold text-lg text-slate-800">
                      Administrative &amp; Staff Activity Logs
                    </h3>
                    <p className="text-xs text-slate-400">
                      Immutable audit trail of role updates, ticket triage, assignments, notices, and schema governance
                    </p>
                  </div>
                  <select
                    value={auditActionFilter}
                    onChange={(e) => {
                      setAuditActionFilter(e.target.value);
                      setAuditPageNumber(0);
                    }}
                    className="px-3 py-2 rounded-xl border border-slate-200 bg-white text-xs font-semibold text-slate-700"
                  >
                    <option value="">All Actions</option>
                    <option value="CREATE_USER">User Provisioned</option>
                    <option value="UPDATE_USER_ACCESS">User Access Updated</option>
                    <option value="REVOKE_STAFF_ACCESS">Staff Access Revoked</option>
                    <option value="ASSIGN_TICKET">Ticket Assigned</option>
                    <option value="TRIAGE_TICKET">Ticket Triaged</option>
                    <option value="UPDATE_TICKET_STATUS">Ticket Status Changed</option>
                    <option value="CREATE_DEPARTMENT">Department Created</option>
                    <option value="UPDATE_DEPARTMENT">Department Updated</option>
                    <option value="CREATE_CATEGORY">Category Created</option>
                    <option value="UPDATE_CATEGORY">Category Updated</option>
                    <option value="CREATE_ANNOUNCEMENT">Notice Published</option>
                    <option value="DELETE_ANNOUNCEMENT">Notice Deleted</option>
                  </select>
                </div>

                {auditLoading ? (
                  <div className="py-12 flex items-center justify-center gap-2 text-xs text-slate-400">
                    <Loader2 className="w-4 h-4 animate-spin text-blue-600" />
                    <span>Loading audit logs…</span>
                  </div>
                ) : auditPage && auditPage.content.length > 0 ? (
                  <div className="overflow-x-auto">
                    <table className="w-full text-left text-xs">
                      <thead className="bg-slate-50/80 border-b border-slate-200/80 text-[10px] uppercase tracking-wider text-slate-400 font-bold">
                        <tr>
                          <th className="py-3 px-5">Timestamp</th>
                          <th className="py-3 px-4">Actor</th>
                          <th className="py-3 px-4">Action</th>
                          <th className="py-3 px-4">Target</th>
                          <th className="py-3 px-5">Details</th>
                        </tr>
                      </thead>
                      <tbody className="divide-y divide-slate-100 font-medium">
                        {auditPage.content.map((log) => (
                          <tr key={log.id} className="hover:bg-slate-50/50">
                            <td className="py-3 px-5 text-[11px] text-slate-500 whitespace-nowrap">
                              {new Date(log.createdAt).toLocaleString()}
                            </td>
                            <td className="py-3 px-4">
                              <span className="font-bold text-slate-800">{log.actorEmail}</span>
                              <span className="ml-1.5 text-[10px] font-bold text-blue-600 uppercase">
                                {log.actorRole}
                              </span>
                            </td>
                            <td className="py-3 px-4">
                              <span className="text-[10px] font-bold px-2 py-0.5 rounded-full bg-blue-50 text-blue-700 border border-blue-200">
                                {log.action}
                              </span>
                            </td>
                            <td className="py-3 px-4 font-mono text-[11px] text-slate-600">
                              {log.targetType}
                              {log.targetId ? ` · ${log.targetId}` : ''}
                            </td>
                            <td className="py-3 px-5 text-slate-600">{log.details}</td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                ) : (
                  <p className="text-xs text-slate-400 text-center py-12">
                    No activity logs found for this filter.
                  </p>
                )}

                {auditPage && auditPage.totalPages > 1 && (
                  <div className="px-5 py-3 border-t border-slate-100 bg-slate-50/50 flex items-center justify-between text-xs">
                    <span className="text-slate-500">
                      Page <strong>{auditPageNumber + 1}</strong> of{' '}
                      <strong>{auditPage.totalPages}</strong>
                    </span>
                    <div className="flex items-center gap-2">
                      <button
                        type="button"
                        onClick={() => setAuditPageNumber((p) => Math.max(0, p - 1))}
                        disabled={auditPageNumber === 0}
                        className="px-3 py-1 rounded-lg border border-slate-200 bg-white font-semibold disabled:opacity-40 cursor-pointer"
                      >
                        Previous
                      </button>
                      <button
                        type="button"
                        onClick={() =>
                          setAuditPageNumber((p) => (p + 1 < auditPage.totalPages ? p + 1 : p))
                        }
                        disabled={auditPage.last}
                        className="px-3 py-1 rounded-lg border border-slate-200 bg-white font-semibold disabled:opacity-40 cursor-pointer"
                      >
                        Next
                      </button>
                    </div>
                  </div>
                )}
              </div>
            )}
          </>
        )
      )}
    </div>
  );
};
