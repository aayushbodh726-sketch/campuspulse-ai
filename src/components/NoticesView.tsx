import React, { useCallback, useEffect, useState } from 'react';
import {
  Bell,
  Plus,
  Calendar,
  Loader2,
  RefreshCw,
  ChevronLeft,
  ChevronRight,
  AlertCircle,
  Trash2,
} from 'lucide-react';
import { useApp } from '../context/AppContext';
import { announcementsApi } from '../api/endpoints';
import { ApiError } from '../api/client';
import { CampusNotice, PagedResponse } from '../types';

const PAGE_SIZE = 10;

export const NoticesView: React.FC = () => {
  const { currentUser, showFlash } = useApp();

  const [noticePage, setNoticePage] = useState<PagedResponse<CampusNotice> | null>(null);
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [showAddModal, setShowAddModal] = useState(false);
  const [title, setTitle] = useState('');
  const [body, setBody] = useState('');
  const [category, setCategory] = useState('Guidance');
  const [publishing, setPublishing] = useState(false);
  const [deletingId, setDeletingId] = useState<string | null>(null);
  const [confirmDeleteId, setConfirmDeleteId] = useState<string | null>(null);
  const [modalError, setModalError] = useState<string | null>(null);

  const canManageNotices = currentUser?.role === 'STAFF' || currentUser?.role === 'ADMIN';

  const loadNotices = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const response = await announcementsApi.list(page, PAGE_SIZE);
      setNoticePage(response);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Unable to load campus notices.');
    } finally {
      setLoading(false);
    }
  }, [page]);

  useEffect(() => {
    loadNotices();
  }, [loadNotices]);

  if (!currentUser) return null;

  const handleCreate = async (e: React.FormEvent) => {
    e.preventDefault();
    setModalError(null);
    if (title.trim().length < 3 || body.trim().length < 10) {
      setModalError('Title must be at least 3 characters and content at least 10 characters.');
      return;
    }

    setPublishing(true);
    try {
      await announcementsApi.create(title.trim(), body.trim(), category.trim());
      setTitle('');
      setBody('');
      setCategory('Guidance');
      setShowAddModal(false);
      setPage(0);
      await loadNotices();
      showFlash('success', 'Campus notice published successfully.');
    } catch (err) {
      setModalError(err instanceof ApiError ? err.message : 'Failed to publish notice.');
    } finally {
      setPublishing(false);
    }
  };

  const handleDelete = async (id: string) => {
    setDeletingId(id);
    try {
      await announcementsApi.delete(id);
      setConfirmDeleteId(null);
      await loadNotices();
      showFlash('success', 'Campus notice removed.');
    } catch (err) {
      showFlash('error', err instanceof ApiError ? err.message : 'Failed to delete notice.');
    } finally {
      setDeletingId(null);
    }
  };

  const notices = noticePage?.content || [];
  const totalPages = noticePage?.totalPages || 0;

  return (
    <div className="space-y-6 max-w-4xl mx-auto">
      {/* Top Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <span className="text-[11px] font-extrabold tracking-wider uppercase text-blue-600">
            Campus Information
          </span>
          <h2 className="font-display font-extrabold text-2xl sm:text-3xl text-[#152543]">
            Campus Notices
          </h2>
          <p className="text-sm text-slate-500 mt-0.5">
            Official maintenance advisories, platform announcements, and reporting guidance.
          </p>
        </div>

        {canManageNotices && (
          <button
            onClick={() => {
              setModalError(null);
              setShowAddModal(true);
            }}
            className="flex items-center gap-1.5 px-4 py-2 rounded-xl bg-blue-600 hover:bg-blue-700 text-white font-bold text-xs sm:text-sm shadow-md shadow-blue-500/20 transition-all cursor-pointer self-start sm:self-auto"
          >
            <Plus className="w-4 h-4" />
            <span>Publish notice</span>
          </button>
        )}
      </div>

      {error && (
        <div className="p-4 rounded-xl bg-rose-50 border border-rose-200 text-rose-800 text-xs flex items-center justify-between gap-3">
          <span>{error}</span>
          <button
            onClick={loadNotices}
            className="flex items-center gap-1 px-3 py-1.5 rounded-lg bg-white border border-rose-200 font-bold text-rose-700 hover:bg-rose-100 cursor-pointer shrink-0"
          >
            <RefreshCw className="w-3.5 h-3.5" />
            Retry
          </button>
        </div>
      )}

      {/* Modal to add notice (Staff and Admin) */}
      {showAddModal && (
        <div className="fixed inset-0 z-50 bg-slate-900/40 backdrop-blur-xs flex items-center justify-center p-4">
          <div className="bg-white rounded-2xl border border-slate-200 max-w-lg w-full p-6 shadow-2xl">
            <h3 className="font-display font-extrabold text-lg text-slate-800 mb-1">
              Publish New Campus Notice
            </h3>
            <p className="text-xs text-slate-400 mb-4">
              Notices will appear on the student overview dashboard and notices feed.
            </p>

            {modalError && (
              <div className="mb-3 p-2.5 rounded-xl bg-rose-50 border border-rose-200 text-rose-800 text-xs flex items-center gap-2">
                <AlertCircle className="w-4 h-4 text-rose-600 shrink-0" />
                <span>{modalError}</span>
              </div>
            )}

            <form onSubmit={handleCreate} noValidate className="space-y-4">
              <div>
                <label className="block text-xs font-bold uppercase tracking-wider text-slate-700 mb-1">
                  Category
                </label>
                <select
                  value={category}
                  onChange={(e) => setCategory(e.target.value)}
                  className="w-full px-3 py-2 rounded-xl border border-slate-200 bg-white text-xs font-semibold text-slate-700"
                >
                  <option value="Guidance">Guidance</option>
                  <option value="Maintenance">Maintenance</option>
                  <option value="Platform">Platform</option>
                  <option value="Safety Advisory">Safety Advisory</option>
                </select>
              </div>

              <div>
                <label className="block text-xs font-bold uppercase tracking-wider text-slate-700 mb-1">
                  Title
                </label>
                <input
                  type="text"
                  required
                  value={title}
                  onChange={(e) => setTitle(e.target.value)}
                  placeholder="e.g. Scheduled Network Upgrade in Hostel Block B"
                  className="w-full px-3.5 py-2 rounded-xl border border-slate-200 bg-white text-xs font-medium text-slate-800"
                />
              </div>

              <div>
                <label className="block text-xs font-bold uppercase tracking-wider text-slate-700 mb-1">
                  Notice Details
                </label>
                <textarea
                  rows={4}
                  required
                  value={body}
                  onChange={(e) => setBody(e.target.value)}
                  placeholder="Add clear announcement details..."
                  className="w-full px-3.5 py-2 rounded-xl border border-slate-200 bg-white text-xs font-medium text-slate-800 resize-y"
                />
              </div>

              <div className="flex items-center justify-end gap-2 pt-2">
                <button
                  type="button"
                  onClick={() => setShowAddModal(false)}
                  className="px-3.5 py-2 rounded-xl border border-slate-200 text-xs font-bold text-slate-600 hover:bg-slate-50 cursor-pointer"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={publishing}
                  className="px-4 py-2 rounded-xl bg-blue-600 hover:bg-blue-700 disabled:opacity-60 text-white text-xs font-bold shadow-sm cursor-pointer"
                >
                  {publishing ? 'Publishing…' : 'Publish Notice'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Notices Feed */}
      {loading ? (
        <div className="py-16 flex items-center justify-center gap-2 text-xs text-slate-400">
          <Loader2 className="w-4 h-4 animate-spin text-blue-600" />
          <span>Loading campus notices…</span>
        </div>
      ) : (
        <div className="space-y-4">
          {notices.map((notice) => (
            <div
              key={notice.id}
              className="bg-white rounded-2xl border border-slate-200/80 p-6 shadow-xs hover:border-slate-300 transition-colors"
            >
              <div className="flex items-center justify-between gap-4 mb-2">
                <span className="text-[11px] font-extrabold px-2.5 py-0.5 rounded-full bg-blue-50 text-blue-700 border border-blue-200 uppercase tracking-wider">
                  {notice.category}
                </span>
                <div className="flex items-center gap-3">
                  <span className="text-xs text-slate-400 flex items-center gap-1">
                    <Calendar className="w-3.5 h-3.5" />
                    {new Date(notice.publishedAt).toLocaleDateString(undefined, {
                      month: 'short',
                      day: 'numeric',
                      year: 'numeric',
                    })}
                  </span>
                  {canManageNotices && (
                    confirmDeleteId === notice.id ? (
                      <div className="flex items-center gap-1.5">
                        <button
                          type="button"
                          disabled={deletingId === notice.id}
                          onClick={() => handleDelete(notice.id)}
                          className="px-2 py-1 rounded-lg bg-rose-600 hover:bg-rose-700 text-white font-bold text-[11px] cursor-pointer"
                        >
                          {deletingId === notice.id ? 'Removing…' : 'Confirm'}
                        </button>
                        <button
                          type="button"
                          onClick={() => setConfirmDeleteId(null)}
                          className="px-2 py-1 rounded-lg border border-slate-200 text-[11px] font-semibold text-slate-600 cursor-pointer"
                        >
                          Cancel
                        </button>
                      </div>
                    ) : (
                      <button
                        type="button"
                        onClick={() => setConfirmDeleteId(notice.id)}
                        title="Delete notice"
                        className="p-1 text-slate-400 hover:text-rose-600 rounded-lg hover:bg-rose-50 transition-colors cursor-pointer"
                      >
                        <Trash2 className="w-3.5 h-3.5" />
                      </button>
                    )
                  )}
                </div>
              </div>

              <h3 className="font-display font-extrabold text-base sm:text-lg text-slate-800 mb-2">
                {notice.title}
              </h3>

              <p className="text-xs sm:text-sm text-slate-600 leading-relaxed whitespace-pre-wrap">
                {notice.content}
              </p>

              <p className="text-[11px] text-slate-400 mt-3">
                Published by {notice.authorName}
              </p>
            </div>
          ))}

          {notices.length === 0 && !error && (
            <div className="text-center py-12 bg-white rounded-2xl border border-slate-200">
              <Bell className="w-8 h-8 text-slate-300 mx-auto mb-2" />
              <p className="text-xs text-slate-500">No published campus notices yet.</p>
            </div>
          )}

          {totalPages > 1 && (
            <div className="flex items-center justify-between text-xs pt-2">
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
                  disabled={noticePage?.last ?? true}
                  className="flex items-center gap-1 px-3 py-1.5 rounded-lg border border-slate-200 bg-white text-slate-700 font-semibold disabled:opacity-40 cursor-pointer"
                >
                  Next
                  <ChevronRight className="w-3.5 h-3.5" />
                </button>
              </div>
            </div>
          )}
        </div>
      )}

      <p className="text-[11px] text-slate-400 text-center">
        Campus notices provide general student advisories and operational updates.
      </p>
    </div>
  );
};
