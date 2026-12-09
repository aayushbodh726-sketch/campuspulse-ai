import React, { useCallback, useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  Shield,
  Lock,
  Loader2,
  RefreshCw,
  ChevronLeft,
  ChevronRight,
  Search,
  UserPlus,
  X,
  AlertCircle,
  CheckCircle2,
} from 'lucide-react';
import { useApp } from '../context/AppContext';
import { adminApi } from '../api/endpoints';
import { ApiError } from '../api/client';
import { AppUser, PagedResponse, UserRole } from '../types';

const PAGE_SIZE = 20;

export const AdminUsersView: React.FC = () => {
  const { currentUser, departments, showFlash } = useApp();
  const navigate = useNavigate();

  const [usersPage, setUsersPage] = useState<PagedResponse<AppUser> | null>(null);
  const [page, setPage] = useState(0);
  const [roleFilter, setRoleFilter] = useState<UserRole | 'ALL'>('ALL');
  const [searchQuery, setSearchQuery] = useState('');
  const [debouncedSearch, setDebouncedSearch] = useState('');

  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [savingUserId, setSavingUserId] = useState<string | null>(null);

  const [roleMap, setRoleMap] = useState<Record<string, UserRole>>({});
  const [deptMap, setDeptMap] = useState<Record<string, string>>({});
  const [activeMap, setActiveMap] = useState<Record<string, boolean>>({});

  // Admin-only create staff/user modal
  const [showCreateModal, setShowCreateModal] = useState(false);
  const [newFullName, setNewFullName] = useState('');
  const [newEmail, setNewEmail] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [newRole, setNewRole] = useState<UserRole>('STAFF');
  const [newDeptId, setNewDeptId] = useState('');
  const [creatingUser, setCreatingUser] = useState(false);
  const [createError, setCreateError] = useState<string | null>(null);

  const canViewDirectory = currentUser?.role === 'STAFF' || currentUser?.role === 'ADMIN';
  const isAdmin = currentUser?.role === 'ADMIN';

  useEffect(() => {
    const timer = setTimeout(() => {
      setDebouncedSearch(searchQuery.trim());
      setPage(0);
    }, 250);
    return () => clearTimeout(timer);
  }, [searchQuery]);

  const loadUsers = useCallback(async () => {
    if (!canViewDirectory) {
      setLoading(false);
      return;
    }
    setLoading(true);
    setError(null);
    try {
      const response = await adminApi.listUsers(
        page,
        PAGE_SIZE,
        roleFilter !== 'ALL' ? roleFilter : undefined,
        debouncedSearch || undefined
      );
      setUsersPage(response);
      const nextRoles: Record<string, UserRole> = {};
      const nextDepts: Record<string, string> = {};
      const nextActive: Record<string, boolean> = {};
      response.content.forEach((u) => {
        nextRoles[u.id] = u.role;
        nextDepts[u.id] = u.departmentId || '';
        nextActive[u.id] = u.active;
      });
      setRoleMap(nextRoles);
      setDeptMap(nextDepts);
      setActiveMap(nextActive);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Unable to load user directory.');
    } finally {
      setLoading(false);
    }
  }, [canViewDirectory, page, roleFilter, debouncedSearch]);

  useEffect(() => {
    loadUsers();
  }, [loadUsers]);

  if (!currentUser) return null;

  if (!canViewDirectory) {
    return (
      <div className="max-w-2xl mx-auto py-12 px-4 text-center">
        <div className="w-14 h-14 rounded-2xl bg-amber-100 text-amber-700 flex items-center justify-center mx-auto mb-4">
          <Lock className="w-7 h-7" />
        </div>
        <h3 className="font-display font-extrabold text-2xl text-slate-800">
          Staff or Administrator Access Required
        </h3>
        <p className="text-xs text-slate-500 max-w-md mx-auto mt-2 mb-6 leading-relaxed">
          The campus user directory is restricted to verified Staff and Administrator accounts. You are currently signed in as{' '}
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

  const handleSave = async (userId: string) => {
    if (!isAdmin) return;
    const role = roleMap[userId] || 'STUDENT';
    const departmentId = deptMap[userId] || null;
    const active = activeMap[userId] ?? true;

    setSavingUserId(userId);
    try {
      const updated = await adminApi.updateUserAccess(userId, {
        role,
        departmentId,
        active,
      });
      setUsersPage((prev) =>
        prev
          ? {
              ...prev,
              content: prev.content.map((u) => (u.id === userId ? updated : u)),
            }
          : prev
      );
      showFlash('success', `Updated access for ${updated.fullName}.`);
    } catch (err) {
      showFlash('error', err instanceof ApiError ? err.message : 'Unable to update user access.');
    } finally {
      setSavingUserId(null);
    }
  };

  const handleCreateUser = async (e: React.FormEvent) => {
    e.preventDefault();
    setCreateError(null);
    if (newFullName.trim().length < 2) {
      setCreateError('Full name must be at least 2 characters.');
      return;
    }
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/.test(newEmail.trim())) {
      setCreateError('Please enter a valid email address.');
      return;
    }
    if (!/^(?=.*[a-z])(?=.*[A-Z])(?=.*\d).{8,72}$/.test(newPassword)) {
      setCreateError(
        'Password must be 8+ characters and include uppercase, lowercase, and a number.'
      );
      return;
    }

    setCreatingUser(true);
    try {
      const created = await adminApi.createUser({
        fullName: newFullName.trim(),
        email: newEmail.trim(),
        password: newPassword,
        role: newRole,
        departmentId: newDeptId || null,
      });
      setShowCreateModal(false);
      setNewFullName('');
      setNewEmail('');
      setNewPassword('');
      setNewRole('STAFF');
      setNewDeptId('');
      setPage(0);
      await loadUsers();
      showFlash('success', `Provisioned ${created.role} account for ${created.fullName}.`);
    } catch (err) {
      setCreateError(
        err instanceof ApiError ? err.message : 'Unable to provision user account.'
      );
    } finally {
      setCreatingUser(false);
    }
  };

  const users = usersPage?.content || [];
  const totalPages = usersPage?.totalPages || 0;

  return (
    <div className="space-y-6">
      {/* Top Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <span className="text-[11px] font-extrabold tracking-wider uppercase text-blue-600">
            {isAdmin ? 'Directory & Governance' : 'Campus Directory'}
          </span>
          <h2 className="font-display font-extrabold text-2xl sm:text-3xl text-[#152543]">
            {isAdmin ? 'Registered Users & Role Access' : 'Registered Users Directory'}
          </h2>
          <p className="text-sm text-slate-500 mt-0.5">
            {isAdmin
              ? 'View all student, staff, and admin accounts, provision staff accounts, and govern role access.'
              : 'View all registered student, staff, and admin accounts across campus.'}
          </p>
        </div>

        {isAdmin && (
          <button
            type="button"
            onClick={() => {
              setCreateError(null);
              setShowCreateModal(true);
            }}
            className="flex items-center gap-1.5 px-4 py-2 rounded-xl bg-blue-600 hover:bg-blue-700 text-white font-bold text-xs sm:text-sm shadow-md shadow-blue-500/20 transition-all cursor-pointer self-start sm:self-auto"
          >
            <UserPlus className="w-4 h-4" />
            <span>Create Staff Account</span>
          </button>
        )}
      </div>

      {/* Info notice */}
      <div className="p-3.5 rounded-xl bg-blue-50/80 border border-blue-200 text-blue-900 text-xs flex items-center gap-2">
        <Shield className="w-4 h-4 text-blue-600 shrink-0" />
        <div>
          {isAdmin
            ? 'Role and activation changes immediately increment token version in PostgreSQL, revoking active JWT sessions of demoted or disabled users.'
            : 'Read-only directory view: Staff members can inspect all student and campus accounts. Only authorized ADMIN accounts can create staff accounts, promote users, or revoke access.'}
        </div>
      </div>

      {/* Filter bar */}
      <div className="bg-white rounded-2xl border border-slate-200/80 p-4 shadow-xs grid grid-cols-1 md:grid-cols-3 gap-3">
        <div className="md:col-span-2 relative">
          <Search className="w-4 h-4 text-slate-400 absolute left-3.5 top-1/2 -translate-y-1/2" />
          <input
            type="text"
            value={searchQuery}
            onChange={(e) => setSearchQuery(e.target.value)}
            placeholder="Search users by full name or email…"
            className="w-full pl-10 pr-8 py-2 rounded-xl border border-slate-200 bg-slate-50/50 text-xs font-medium text-slate-800"
          />
          {searchQuery && (
            <button
              type="button"
              onClick={() => setSearchQuery('')}
              className="absolute right-3 top-1/2 -translate-y-1/2 text-slate-400 hover:text-slate-600"
            >
              <X className="w-3.5 h-3.5" />
            </button>
          )}
        </div>

        <select
          value={roleFilter}
          onChange={(e) => {
            setRoleFilter(e.target.value as UserRole | 'ALL');
            setPage(0);
          }}
          className="px-3 py-2 rounded-xl border border-slate-200 bg-white text-xs font-semibold text-slate-700"
        >
          <option value="ALL">All Roles</option>
          <option value="STUDENT">Students Only</option>
          <option value="STAFF">Staff Only</option>
          <option value="ADMIN">Administrators Only</option>
        </select>
      </div>

      {/* Create Staff Modal (ADMIN only) */}
      {showCreateModal && isAdmin && (
        <div className="fixed inset-0 z-50 bg-slate-900/40 backdrop-blur-xs flex items-center justify-center p-4">
          <div className="bg-white rounded-2xl border border-slate-200 max-w-md w-full p-6 shadow-2xl">
            <h3 className="font-display font-extrabold text-lg text-slate-800 mb-1">
              Provision Staff or Admin Account
            </h3>
            <p className="text-xs text-slate-400 mb-4">
              Create a verified university staff or administrator account directly.
            </p>

            {createError && (
              <div className="mb-3 p-2.5 rounded-xl bg-rose-50 border border-rose-200 text-rose-800 text-xs flex items-center gap-2">
                <AlertCircle className="w-4 h-4 text-rose-600 shrink-0" />
                <span>{createError}</span>
              </div>
            )}

            <form onSubmit={handleCreateUser} noValidate className="space-y-3.5">
              <div>
                <label className="block text-xs font-bold uppercase tracking-wider text-slate-700 mb-1">
                  Full Name
                </label>
                <input
                  type="text"
                  value={newFullName}
                  onChange={(e) => setNewFullName(e.target.value)}
                  placeholder="e.g. Jordan Patel"
                  className="w-full px-3.5 py-2 rounded-xl border border-slate-200 bg-white text-xs text-slate-800"
                />
              </div>

              <div>
                <label className="block text-xs font-bold uppercase tracking-wider text-slate-700 mb-1">
                  Email Address
                </label>
                <input
                  type="email"
                  value={newEmail}
                  onChange={(e) => setNewEmail(e.target.value)}
                  placeholder="jordan.patel@university.edu"
                  className="w-full px-3.5 py-2 rounded-xl border border-slate-200 bg-white text-xs text-slate-800"
                />
              </div>

              <div>
                <label className="block text-xs font-bold uppercase tracking-wider text-slate-700 mb-1">
                  Initial Password
                </label>
                <input
                  type="password"
                  value={newPassword}
                  onChange={(e) => setNewPassword(e.target.value)}
                  placeholder="At least 8 chars, upper, lower & digit"
                  className="w-full px-3.5 py-2 rounded-xl border border-slate-200 bg-white text-xs text-slate-800"
                />
              </div>

              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs font-bold uppercase tracking-wider text-slate-700 mb-1">
                    Role
                  </label>
                  <select
                    value={newRole}
                    onChange={(e) => setNewRole(e.target.value as UserRole)}
                    className="w-full px-3 py-2 rounded-xl border border-slate-200 bg-white text-xs font-semibold text-slate-700"
                  >
                    <option value="STAFF">Staff</option>
                    <option value="ADMIN">Administrator</option>
                    <option value="STUDENT">Student</option>
                  </select>
                </div>

                <div>
                  <label className="block text-xs font-bold uppercase tracking-wider text-slate-700 mb-1">
                    Department (Optional)
                  </label>
                  <select
                    value={newDeptId}
                    onChange={(e) => setNewDeptId(e.target.value)}
                    className="w-full px-3 py-2 rounded-xl border border-slate-200 bg-white text-xs font-semibold text-slate-700"
                  >
                    <option value="">Campus-wide / None</option>
                    {departments.map((d) => (
                      <option key={d.id} value={d.id}>
                        {d.name}
                      </option>
                    ))}
                  </select>
                </div>
              </div>

              <div className="flex items-center justify-end gap-2 pt-2">
                <button
                  type="button"
                  onClick={() => setShowCreateModal(false)}
                  className="px-3.5 py-2 rounded-xl border border-slate-200 text-xs font-bold text-slate-600 hover:bg-slate-50 cursor-pointer"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={creatingUser}
                  className="px-4 py-2 rounded-xl bg-blue-600 hover:bg-blue-700 disabled:opacity-60 text-white text-xs font-bold shadow-sm cursor-pointer"
                >
                  {creatingUser ? 'Provisioning…' : 'Create Account'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {error && (
        <div className="p-4 rounded-xl bg-rose-50 border border-rose-200 text-rose-800 text-xs flex items-center justify-between gap-3">
          <span>{error}</span>
          <button
            onClick={loadUsers}
            className="flex items-center gap-1 px-3 py-1.5 rounded-lg bg-white border border-rose-200 font-bold text-rose-700 hover:bg-rose-100 cursor-pointer shrink-0"
          >
            <RefreshCw className="w-3.5 h-3.5" />
            Retry
          </button>
        </div>
      )}

      {/* Users Table */}
      <div className="bg-white rounded-2xl border border-slate-200/80 shadow-xs overflow-hidden">
        {loading ? (
          <div className="py-16 flex items-center justify-center gap-2 text-xs text-slate-400">
            <Loader2 className="w-4 h-4 animate-spin text-blue-600" />
            <span>Loading user accounts…</span>
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead className="bg-slate-50/80 border-b border-slate-200/80 text-[10px] uppercase tracking-wider text-slate-400 font-bold">
                <tr>
                  <th className="py-3 px-6">User Account</th>
                  <th className="py-3 px-4">Role</th>
                  <th className="py-3 px-4">Department</th>
                  <th className="py-3 px-4">Verification</th>
                  <th className="py-3 px-4">Status</th>
                  {isAdmin && <th className="py-3 px-6 text-right">Actions</th>}
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100 font-medium">
                {users.map((user) => {
                  const currentR = roleMap[user.id] ?? user.role;
                  const currentD = deptMap[user.id] ?? (user.departmentId || '');
                  const currentA = activeMap[user.id] ?? user.active;
                  const isSaving = savingUserId === user.id;

                  return (
                    <tr key={user.id} className="hover:bg-slate-50/50 transition-colors">
                      <td className="py-4 px-6">
                        <div className="flex items-center gap-3">
                          <div className="w-8 h-8 rounded-lg bg-blue-600 text-white font-bold flex items-center justify-center text-xs shrink-0">
                            {user.fullName.charAt(0).toUpperCase()}
                          </div>
                          <div>
                            <strong className="text-slate-800 text-sm block">
                              {user.fullName}
                            </strong>
                            <span className="text-[11px] text-slate-400">{user.email}</span>
                          </div>
                        </div>
                      </td>

                      <td className="py-4 px-4">
                        {isAdmin ? (
                          <select
                            value={currentR}
                            onChange={(e) =>
                              setRoleMap((prev) => ({
                                ...prev,
                                [user.id]: e.target.value as UserRole,
                              }))
                            }
                            className="px-2.5 py-1.5 rounded-lg border border-slate-200 bg-white text-xs font-semibold text-slate-800"
                          >
                            <option value="STUDENT">Student</option>
                            <option value="STAFF">Staff</option>
                            <option value="ADMIN">Administrator</option>
                          </select>
                        ) : (
                          <span className="text-[11px] font-bold px-2.5 py-0.5 rounded-full bg-blue-50 text-blue-700 border border-blue-200">
                            {user.role}
                          </span>
                        )}
                      </td>

                      <td className="py-4 px-4">
                        {isAdmin ? (
                          <select
                            value={currentD}
                            onChange={(e) =>
                              setDeptMap((prev) => ({ ...prev, [user.id]: e.target.value }))
                            }
                            className="px-2.5 py-1.5 rounded-lg border border-slate-200 bg-white text-xs font-semibold text-slate-800"
                          >
                            <option value="">Campus-wide / None</option>
                            {departments.map((d) => (
                              <option key={d.id} value={d.id}>
                                {d.name}
                              </option>
                            ))}
                          </select>
                        ) : (
                          <span className="text-slate-600">{user.departmentName || 'Campus-wide'}</span>
                        )}
                      </td>

                      <td className="py-4 px-4">
                        {user.emailVerified ? (
                          <span className="inline-flex items-center gap-1 text-[11px] font-semibold text-emerald-700">
                            <CheckCircle2 className="w-3.5 h-3.5" />
                            Verified
                          </span>
                        ) : (
                          <span className="text-[11px] font-semibold text-amber-700">Unverified</span>
                        )}
                      </td>

                      <td className="py-4 px-4">
                        {isAdmin ? (
                          <select
                            value={currentA ? 'ACTIVE' : 'INACTIVE'}
                            onChange={(e) =>
                              setActiveMap((prev) => ({
                                ...prev,
                                [user.id]: e.target.value === 'ACTIVE',
                              }))
                            }
                            className="px-2.5 py-1.5 rounded-lg border border-slate-200 bg-white text-xs font-semibold text-slate-800"
                          >
                            <option value="ACTIVE">Active</option>
                            <option value="INACTIVE">Disabled</option>
                          </select>
                        ) : (
                          <span
                            className={`text-[11px] font-bold px-2.5 py-0.5 rounded-full border ${
                              user.active
                                ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
                                : 'bg-rose-50 text-rose-700 border-rose-200'
                            }`}
                          >
                            {user.active ? 'Active' : 'Disabled'}
                          </span>
                        )}
                      </td>

                      {isAdmin && (
                        <td className="py-4 px-6 text-right">
                          <button
                            onClick={() => handleSave(user.id)}
                            disabled={isSaving}
                            className="px-3.5 py-1.5 rounded-lg bg-blue-600 hover:bg-blue-700 disabled:opacity-50 text-white font-bold text-xs shadow-xs transition-colors cursor-pointer"
                          >
                            {isSaving ? 'Saving…' : 'Save Access'}
                          </button>
                        </td>
                      )}
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}

        {totalPages > 1 && (
          <div className="px-6 py-3.5 border-t border-slate-100 bg-slate-50/50 flex items-center justify-between text-xs">
            <span className="text-slate-500">
              Page <strong className="text-slate-800">{page + 1}</strong> of{' '}
              <strong className="text-slate-800">{totalPages}</strong>
            </span>
            <div className="flex items-center gap-2">
              <button
                onClick={() => setPage((p) => Math.max(0, p - 1))}
                disabled={page === 0}
                className="flex items-center gap-1 px-3 py-1.5 rounded-lg border border-slate-200 bg-white text-slate-700 font-semibold disabled:opacity-40 cursor-pointer"
              >
                <ChevronLeft className="w-3.5 h-3.5" />
                Previous
              </button>
              <button
                onClick={() => setPage((p) => (p + 1 < totalPages ? p + 1 : p))}
                disabled={usersPage?.last ?? true}
                className="flex items-center gap-1 px-3 py-1.5 rounded-lg border border-slate-200 bg-white text-slate-700 font-semibold disabled:opacity-40 cursor-pointer"
              >
                Next
                <ChevronRight className="w-3.5 h-3.5" />
              </button>
            </div>
          </div>
        )}
      </div>
    </div>
  );
};
