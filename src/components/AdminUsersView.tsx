import React, { useCallback, useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  Shield,
  Lock,
  Loader2,
  RefreshCw,
  ChevronLeft,
  ChevronRight,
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
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [savingUserId, setSavingUserId] = useState<string | null>(null);

  const [roleMap, setRoleMap] = useState<Record<string, UserRole>>({});
  const [deptMap, setDeptMap] = useState<Record<string, string>>({});
  const [activeMap, setActiveMap] = useState<Record<string, boolean>>({});

  const isAdmin = currentUser?.role === 'ADMIN';

  const loadUsers = useCallback(async () => {
    if (!isAdmin) {
      setLoading(false);
      return;
    }
    setLoading(true);
    setError(null);
    try {
      const response = await adminApi.listUsers(page, PAGE_SIZE);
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
  }, [isAdmin, page]);

  useEffect(() => {
    loadUsers();
  }, [loadUsers]);

  if (!currentUser) return null;

  if (!isAdmin) {
    return (
      <div className="max-w-2xl mx-auto py-12 px-4 text-center">
        <div className="w-14 h-14 rounded-2xl bg-amber-100 text-amber-700 flex items-center justify-center mx-auto mb-4">
          <Lock className="w-7 h-7" />
        </div>
        <h3 className="font-display font-extrabold text-2xl text-slate-800">
          Administrator Access Required
        </h3>
        <p className="text-xs text-slate-500 max-w-md mx-auto mt-2 mb-6 leading-relaxed">
          The user access table is restricted to the Administrator role. You are currently signed in as{' '}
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

  const users = usersPage?.content || [];
  const totalPages = usersPage?.totalPages || 0;

  return (
    <div className="space-y-6">
      {/* Top Header */}
      <div>
        <span className="text-[11px] font-extrabold tracking-wider uppercase text-blue-600">
          Administration
        </span>
        <h2 className="font-display font-extrabold text-2xl sm:text-3xl text-[#152543]">
          User Access & Role Management
        </h2>
        <p className="text-sm text-slate-500 mt-0.5">
          Configure role authorization, department assignments, and account status for university users.
        </p>
      </div>

      {/* Info notice */}
      <div className="p-3.5 rounded-xl bg-blue-50/80 border border-blue-200 text-blue-900 text-xs flex items-center gap-2">
        <Shield className="w-4 h-4 text-blue-600 shrink-0" />
        <div>
          Role changes are persisted immediately in PostgreSQL and govern ticket queues, status transitions, and administrative privileges.
        </div>
      </div>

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
                  <th className="py-3 px-4">Assigned Department</th>
                  <th className="py-3 px-4">Status</th>
                  <th className="py-3 px-6 text-right">Actions</th>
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
                        <select
                          value={currentR}
                          onChange={(e) =>
                            setRoleMap((prev) => ({ ...prev, [user.id]: e.target.value as UserRole }))
                          }
                          className="px-2.5 py-1.5 rounded-lg border border-slate-200 bg-white text-xs font-semibold text-slate-800"
                        >
                          <option value="STUDENT">Student</option>
                          <option value="STAFF">Staff</option>
                          <option value="ADMIN">Administrator</option>
                        </select>
                      </td>

                      <td className="py-4 px-4">
                        <select
                          value={currentD}
                          onChange={(e) =>
                            setDeptMap((prev) => ({ ...prev, [user.id]: e.target.value }))
                          }
                          className="px-2.5 py-1.5 rounded-lg border border-slate-200 bg-white text-xs font-semibold text-slate-800"
                        >
                          <option value="">No Department</option>
                          {departments.map((d) => (
                            <option key={d.id} value={d.id}>
                              {d.name}
                            </option>
                          ))}
                        </select>
                      </td>

                      <td className="py-4 px-4">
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
                      </td>

                      <td className="py-4 px-6 text-right">
                        <button
                          onClick={() => handleSave(user.id)}
                          disabled={isSaving}
                          className="px-3.5 py-1.5 rounded-lg bg-blue-600 hover:bg-blue-700 disabled:opacity-50 text-white font-bold text-xs shadow-xs transition-colors cursor-pointer"
                        >
                          {isSaving ? 'Saving…' : 'Save Access'}
                        </button>
                      </td>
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
