import React, { useCallback, useEffect, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import {
  ArrowLeft,
  CheckCircle2,
  AlertTriangle,
  History,
  Loader2,
  MessageSquarePlus,
  UserPlus,
  AlertCircle,
  SlidersHorizontal,
} from 'lucide-react';
import { useApp } from '../context/AppContext';
import { ticketsApi } from '../api/endpoints';
import { ApiError } from '../api/client';
import {
  getAllowedTransitionsForRole,
  getPriorityBadgeClass,
  getStatusBadgeClass,
  IMPACT_LABELS,
  PRIORITY_LABELS,
  STATUS_LABELS,
  URGENCY_LABELS,
} from '../services/ticketPolicy';
import { AppUser, CampusTicket, TicketPriority, TicketStatus } from '../types';

export const TicketDetailView: React.FC = () => {
  const { id } = useParams<{ id: string }>();
  const navigate = useNavigate();
  const { currentUser, departments, showFlash, refreshSummary } = useApp();

  const [ticket, setTicket] = useState<CampusTicket | null>(null);
  const [assignableStaff, setAssignableStaff] = useState<AppUser[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [nextStatus, setNextStatus] = useState<TicketStatus | ''>('');
  const [updateNote, setUpdateNote] = useState('');
  const [selectedStaffId, setSelectedStaffId] = useState('');
  const [triagePriority, setTriagePriority] = useState<TicketPriority>('MEDIUM');
  const [triageDepartmentId, setTriageDepartmentId] = useState('');
  const [triageNote, setTriageNote] = useState('');
  const [commentText, setCommentText] = useState('');
  const [savingAction, setSavingAction] = useState(false);

  const loadTicket = useCallback(async () => {
    if (!id) return;
    setLoading(true);
    setError(null);
    try {
      const data = await ticketsApi.getById(id);
      setTicket(data);
      setSelectedStaffId(data.assignedStaffId || '');
      setTriagePriority(data.priority);
      setTriageDepartmentId(data.departmentId);

      if (currentUser && (currentUser.role === 'STAFF' || currentUser.role === 'ADMIN')) {
        try {
          const staffList = await ticketsApi.listAssignableStaff();
          setAssignableStaff(staffList);
        } catch {
          setAssignableStaff([]);
        }
      }
    } catch (err) {
      setError(
        err instanceof ApiError
          ? err.message
          : 'Unable to load ticket details.'
      );
      setTicket(null);
    } finally {
      setLoading(false);
    }
  }, [id, currentUser]);

  useEffect(() => {
    loadTicket();
  }, [loadTicket]);

  if (!currentUser) return null;

  if (loading) {
    return (
      <div className="py-24 flex items-center justify-center gap-2 text-xs text-slate-400">
        <Loader2 className="w-5 h-5 animate-spin text-blue-600" />
        <span>Loading ticket timeline…</span>
      </div>
    );
  }

  if (error || !ticket) {
    return (
      <div className="text-center py-20 bg-white rounded-2xl border border-slate-200 max-w-2xl mx-auto px-4">
        <AlertCircle className="w-8 h-8 text-rose-500 mx-auto mb-3" />
        <h3 className="font-bold text-slate-800 text-lg">Ticket Unavailable</h3>
        <p className="text-xs text-slate-500 mt-1 mb-4">
          {error || 'The requested ticket does not exist or you do not have access to it.'}
        </p>
        <button
          onClick={() => navigate('/tickets')}
          className="px-4 py-2 rounded-xl bg-blue-600 text-white font-bold text-xs cursor-pointer"
        >
          Back to tickets
        </button>
      </div>
    );
  }

  const allowedStatuses = getAllowedTransitionsForRole(ticket.status, currentUser.role);
  const canManageTicket = currentUser.role === 'STAFF' || currentUser.role === 'ADMIN';
  const canComment = ticket.status !== 'CANCELLED';

  const handleStatusUpdate = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!nextStatus) return;

    setSavingAction(true);
    try {
      const updated = await ticketsApi.updateStatus(ticket.id, nextStatus, updateNote);
      setTicket(updated);
      setNextStatus('');
      setUpdateNote('');
      await refreshSummary();
      showFlash('success', `Status updated to ${STATUS_LABELS[updated.status]}.`);
    } catch (err) {
      showFlash('error', err instanceof ApiError ? err.message : 'Unable to update ticket status.');
    } finally {
      setSavingAction(false);
    }
  };

  const handleAssignStaff = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selectedStaffId) return;

    setSavingAction(true);
    try {
      const updated = await ticketsApi.assignStaff(ticket.id, selectedStaffId);
      setTicket(updated);
      await refreshSummary();
      showFlash(
        'success',
        `Ticket assigned to ${updated.assignedStaffName || 'selected staff'}.`
      );
    } catch (err) {
      showFlash('error', err instanceof ApiError ? err.message : 'Unable to assign staff member.');
    } finally {
      setSavingAction(false);
    }
  };

  const handleTriageUpdate = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!canManageTicket) return;

    const priorityChanged = triagePriority !== ticket.priority;
    const deptChanged = triageDepartmentId !== ticket.departmentId;
    if (!priorityChanged && !deptChanged) {
      showFlash('error', 'Select a new priority or department to apply triage changes.');
      return;
    }

    setSavingAction(true);
    try {
      const updated = await ticketsApi.triage(ticket.id, {
        priority: priorityChanged ? triagePriority : undefined,
        departmentId: deptChanged ? triageDepartmentId : undefined,
        note: triageNote.trim() || undefined,
      });
      setTicket(updated);
      setTriagePriority(updated.priority);
      setTriageDepartmentId(updated.departmentId);
      setTriageNote('');
      await refreshSummary();
      showFlash('success', 'Ticket priority and department routing updated.');
    } catch (err) {
      showFlash('error', err instanceof ApiError ? err.message : 'Unable to update ticket triage.');
    } finally {
      setSavingAction(false);
    }
  };

  const handleAddComment = async (e: React.FormEvent) => {
    e.preventDefault();
    if (commentText.trim().length < 2) return;

    setSavingAction(true);
    try {
      const updated = await ticketsApi.addComment(ticket.id, commentText.trim());
      setTicket(updated);
      setCommentText('');
      showFlash('success', 'Comment posted to ticket timeline.');
    } catch (err) {
      showFlash('error', err instanceof ApiError ? err.message : 'Unable to add comment.');
    } finally {
      setSavingAction(false);
    }
  };

  return (
    <div className="space-y-6 max-w-5xl mx-auto">
      {/* Top Bar Navigation */}
      <div className="flex items-center justify-between">
        <button
          onClick={() => navigate('/tickets')}
          className="flex items-center gap-1.5 px-3 py-1.5 rounded-xl border border-slate-200 bg-white text-xs font-semibold text-slate-600 hover:bg-slate-100 transition-colors cursor-pointer"
        >
          <ArrowLeft className="w-3.5 h-3.5" />
          <span>Back to tickets</span>
        </button>

        <div className="flex items-center gap-2">
          <span className="text-[11px] font-mono font-bold text-slate-500 bg-slate-100 px-2.5 py-1 rounded-lg">
            {ticket.ticketNumber}
          </span>
          {ticket.demo && (
            <span className="text-[10px] font-bold text-amber-700 bg-amber-50 border border-amber-200 px-2 py-0.5 rounded-full">
              Demo Record
            </span>
          )}
        </div>
      </div>

      {/* Main Ticket Banner */}
      <div className="bg-white rounded-2xl border border-slate-200/80 p-6 sm:p-7 shadow-xs">
        <div className="flex flex-wrap items-center gap-2 mb-3">
          <span
            className={`text-xs px-2.5 py-0.5 rounded-full border font-bold ${getStatusBadgeClass(
              ticket.status
            )}`}
          >
            {STATUS_LABELS[ticket.status]}
          </span>
          <span
            className={`text-xs px-2.5 py-0.5 rounded-full border ${getPriorityBadgeClass(
              ticket.priority
            )}`}
          >
            {PRIORITY_LABELS[ticket.priority]} Priority
          </span>
          {ticket.overdue && (
            <span className="text-xs px-2.5 py-0.5 rounded-full border bg-rose-100 text-rose-700 border-rose-300 font-bold flex items-center gap-1">
              <AlertTriangle className="w-3.5 h-3.5" />
              SLA Overdue
            </span>
          )}
        </div>

        <h2 className="font-display font-extrabold text-2xl sm:text-3xl text-[#152543] tracking-tight mb-2">
          {ticket.title}
        </h2>

        <p className="text-xs text-slate-400 mb-6">
          Created on{' '}
          {new Date(ticket.createdAt).toLocaleDateString(undefined, {
            day: 'numeric',
            month: 'long',
            year: 'numeric',
            hour: '2-digit',
            minute: '2-digit',
          })}
        </p>

        {/* Issue Description */}
        <div className="mb-6">
          <h3 className="text-xs font-bold uppercase tracking-wider text-slate-400 mb-2">
            Issue Description
          </h3>
          <div className="p-4 rounded-xl bg-slate-50 border border-slate-100 text-sm text-slate-700 leading-relaxed whitespace-pre-wrap">
            {ticket.description}
          </div>
        </div>

        {/* Metadata Grid */}
        <div className="grid grid-cols-2 sm:grid-cols-4 gap-4 p-4 rounded-xl bg-slate-50/60 border border-slate-100 text-xs">
          <div>
            <span className="block text-[10px] uppercase tracking-wider font-bold text-slate-400">
              Category
            </span>
            <span className="font-bold text-slate-800 mt-0.5 block">{ticket.categoryName}</span>
          </div>

          <div>
            <span className="block text-[10px] uppercase tracking-wider font-bold text-slate-400">
              Location
            </span>
            <span className="font-bold text-slate-800 mt-0.5 block truncate">
              {ticket.location}
            </span>
          </div>

          <div>
            <span className="block text-[10px] uppercase tracking-wider font-bold text-slate-400">
              Assigned Department
            </span>
            <span className="font-bold text-slate-800 mt-0.5 block">{ticket.departmentName}</span>
          </div>

          <div>
            <span className="block text-[10px] uppercase tracking-wider font-bold text-slate-400">
              Target Resolution SLA
            </span>
            <span className="font-bold text-slate-800 mt-0.5 block">
              {new Date(ticket.resolutionDeadline).toLocaleDateString(undefined, {
                month: 'short',
                day: 'numeric',
                hour: '2-digit',
                minute: '2-digit',
              })}
            </span>
          </div>

          <div>
            <span className="block text-[10px] uppercase tracking-wider font-bold text-slate-400">
              Impact
            </span>
            <span className="font-bold text-slate-800 mt-0.5 block">
              {IMPACT_LABELS[ticket.impact]}
            </span>
          </div>

          <div>
            <span className="block text-[10px] uppercase tracking-wider font-bold text-slate-400">
              Urgency
            </span>
            <span className="font-bold text-slate-800 mt-0.5 block">
              {URGENCY_LABELS[ticket.urgency]}
            </span>
          </div>

          <div>
            <span className="block text-[10px] uppercase tracking-wider font-bold text-slate-400">
              Reported By
            </span>
            <span className="font-bold text-slate-800 mt-0.5 block">{ticket.requesterName}</span>
          </div>

          <div>
            <span className="block text-[10px] uppercase tracking-wider font-bold text-slate-400">
              Assigned Staff
            </span>
            <span className="font-bold text-slate-800 mt-0.5 block">
              {ticket.assignedStaffName || 'Unassigned'}
            </span>
          </div>
        </div>
      </div>

      {/* Two Columns: Timeline & Actions */}
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        {/* Activity Timeline & Comment Box */}
        <div className="lg:col-span-2 bg-white rounded-2xl border border-slate-200/80 p-6 shadow-xs space-y-6">
          <div>
            <div className="flex items-center gap-2 mb-6 pb-3 border-b border-slate-100">
              <History className="w-4 h-4 text-blue-600" />
              <h3 className="font-display font-extrabold text-lg text-slate-800">
                Activity &amp; Audit Timeline
              </h3>
            </div>

            <div className="relative pl-6 space-y-6 before:absolute before:left-2.5 before:top-2 before:bottom-2 before:w-0.5 before:bg-slate-200">
              {ticket.history.map((item) => {
                const isCommentOnly =
                  item.previousStatus !== null && item.previousStatus === item.newStatus;
                return (
                  <div key={item.id} className="relative">
                    <div className="absolute -left-6 top-1 w-5 h-5 rounded-full bg-blue-600 text-white flex items-center justify-center text-[10px] font-bold shadow-xs">
                      •
                    </div>
                    <div>
                      <div className="flex items-center gap-2 flex-wrap text-xs">
                        <span className="font-bold text-slate-800">
                          {item.actorName} ({item.actorRole})
                        </span>
                        <span className="text-slate-400">
                          {isCommentOnly ? 'commented' : 'updated status to'}
                        </span>
                        {!isCommentOnly && (
                          <span
                            className={`text-[10px] font-semibold px-2 py-0.5 rounded-full border ${getStatusBadgeClass(
                              item.newStatus
                            )}`}
                          >
                            {STATUS_LABELS[item.newStatus]}
                          </span>
                        )}
                        <span className="text-[11px] text-slate-400 ml-auto">
                          {new Date(item.createdAt).toLocaleDateString(undefined, {
                            month: 'short',
                            day: 'numeric',
                            hour: '2-digit',
                            minute: '2-digit',
                          })}
                        </span>
                      </div>
                      {item.note && (
                        <p className="text-xs text-slate-600 mt-1.5 p-2.5 rounded-lg bg-slate-50 border border-slate-100 leading-relaxed">
                          {item.note}
                        </p>
                      )}
                    </div>
                  </div>
                );
              })}
            </div>
          </div>

          {canComment && (
            <form onSubmit={handleAddComment} className="pt-4 border-t border-slate-100 space-y-2.5">
              <label className="block text-xs font-bold uppercase tracking-wider text-slate-700">
                Add Follow-up Comment
              </label>
              <div className="flex flex-col sm:flex-row gap-2">
                <input
                  type="text"
                  value={commentText}
                  onChange={(e) => setCommentText(e.target.value)}
                  placeholder="Share additional context or follow-up update…"
                  className="flex-1 px-3.5 py-2 rounded-xl border border-slate-200 bg-white text-xs text-slate-800 focus:outline-hidden focus:ring-2 focus:ring-blue-500/20 focus:border-blue-500"
                />
                <button
                  type="submit"
                  disabled={savingAction || commentText.trim().length < 2}
                  className="px-4 py-2 rounded-xl bg-slate-800 hover:bg-slate-900 disabled:opacity-50 text-white font-bold text-xs flex items-center justify-center gap-1.5 cursor-pointer shrink-0"
                >
                  <MessageSquarePlus className="w-3.5 h-3.5" />
                  <span>Post Comment</span>
                </button>
              </div>
            </form>
          )}
        </div>

        {/* Right Panel: Assignment, Triage & Status Update */}
        <div className="space-y-6">
          {canManageTicket && assignableStaff.length > 0 && (
            <div className="bg-white rounded-2xl border border-slate-200/80 p-6 shadow-xs">
              <div className="pb-3 border-b border-slate-100 mb-4">
                <h3 className="font-display font-extrabold text-base text-slate-800">
                  Assign Staff / Technician
                </h3>
                <p className="text-xs text-slate-400 mt-0.5">
                  Assign an active staff or administrator account to handle this ticket.
                </p>
              </div>
              <form onSubmit={handleAssignStaff} className="space-y-3">
                <select
                  aria-label="Assign staff member"
                  value={selectedStaffId}
                  onChange={(e) => setSelectedStaffId(e.target.value)}
                  className="w-full px-3 py-2 rounded-xl border border-slate-200 bg-white text-xs font-semibold text-slate-700"
                >
                  <option value="">Select staff member…</option>
                  {assignableStaff.map((staff) => (
                    <option key={staff.id} value={staff.id}>
                      {staff.fullName} ({staff.role}
                      {staff.departmentName ? ` · ${staff.departmentName}` : ''})
                    </option>
                  ))}
                </select>
                <button
                  type="submit"
                  disabled={savingAction || !selectedStaffId}
                  className="w-full py-2 rounded-xl bg-slate-800 hover:bg-slate-900 disabled:opacity-50 text-white font-bold text-xs flex items-center justify-center gap-1.5 cursor-pointer"
                >
                  <UserPlus className="w-3.5 h-3.5" />
                  <span>Assign Staff</span>
                </button>
              </form>
            </div>
          )}

          {canManageTicket && (
            <div className="bg-white rounded-2xl border border-slate-200/80 p-6 shadow-xs">
              <div className="pb-3 border-b border-slate-100 mb-4">
                <h3 className="font-display font-extrabold text-base text-slate-800">
                  Priority &amp; Department Triage
                </h3>
                <p className="text-xs text-slate-400 mt-0.5">
                  Override SLA priority or route this ticket to another campus department.
                </p>
              </div>
              <form onSubmit={handleTriageUpdate} noValidate className="space-y-3">
                <div>
                  <label className="block text-[11px] font-bold uppercase tracking-wider text-slate-700 mb-1">
                    Priority
                  </label>
                  <select
                    aria-label="Ticket priority"
                    value={triagePriority}
                    onChange={(e) => setTriagePriority(e.target.value as TicketPriority)}
                    className="w-full px-3 py-2 rounded-xl border border-slate-200 bg-white text-xs font-semibold text-slate-700"
                  >
                    {(Object.keys(PRIORITY_LABELS) as TicketPriority[]).map((p) => (
                      <option key={p} value={p}>
                        {PRIORITY_LABELS[p]}
                      </option>
                    ))}
                  </select>
                </div>

                <div>
                  <label className="block text-[11px] font-bold uppercase tracking-wider text-slate-700 mb-1">
                    Assigned Department
                  </label>
                  <select
                    aria-label="Assigned department"
                    value={triageDepartmentId}
                    onChange={(e) => setTriageDepartmentId(e.target.value)}
                    className="w-full px-3 py-2 rounded-xl border border-slate-200 bg-white text-xs font-semibold text-slate-700"
                  >
                    {departments.map((d) => (
                      <option key={d.id} value={d.id}>
                        {d.name}
                      </option>
                    ))}
                  </select>
                </div>

                <div>
                  <label className="block text-[11px] font-bold uppercase tracking-wider text-slate-700 mb-1">
                    Triage Note (Optional)
                  </label>
                  <input
                    type="text"
                    value={triageNote}
                    onChange={(e) => setTriageNote(e.target.value)}
                    placeholder="Reason for priority or routing change…"
                    className="w-full px-3 py-2 rounded-xl border border-slate-200 bg-white text-xs text-slate-700"
                  />
                </div>

                <button
                  type="submit"
                  disabled={savingAction}
                  className="w-full py-2 rounded-xl bg-indigo-600 hover:bg-indigo-700 disabled:opacity-50 text-white font-bold text-xs flex items-center justify-center gap-1.5 cursor-pointer"
                >
                  <SlidersHorizontal className="w-3.5 h-3.5" />
                  <span>Apply Triage</span>
                </button>
              </form>
            </div>
          )}

          {/* Update Status Panel */}
          <div className="bg-white rounded-2xl border border-slate-200/80 p-6 shadow-xs flex flex-col justify-between">
            <div>
              <div className="pb-3 border-b border-slate-100 mb-4">
                <h3 className="font-display font-extrabold text-base text-slate-800">
                  Update Ticket Status
                </h3>
                <p className="text-xs text-slate-400 mt-0.5">
                  Authorized role transitions according to campus SLA rules.
                </p>
              </div>

              {allowedStatuses.length > 0 ? (
                <form onSubmit={handleStatusUpdate} className="space-y-4">
                  <div>
                    <label className="block text-xs font-bold uppercase tracking-wider text-slate-700 mb-1.5">
                      Next Status
                    </label>
                    <select
                      aria-label="Next status"
                      value={nextStatus}
                      onChange={(e) => setNextStatus(e.target.value as TicketStatus)}
                      required
                      className="w-full px-3 py-2 rounded-xl border border-slate-200 bg-white text-xs font-semibold text-slate-700 focus:outline-hidden focus:ring-2 focus:ring-blue-500/20 focus:border-blue-500"
                    >
                      <option value="">Select next status…</option>
                      {allowedStatuses.map((st) => (
                        <option key={st} value={st}>
                          {STATUS_LABELS[st]}
                        </option>
                      ))}
                    </select>
                  </div>

                  <div>
                    <label className="block text-xs font-bold uppercase tracking-wider text-slate-700 mb-1.5">
                      Resolution Note / Comment
                    </label>
                    <textarea
                      rows={3}
                      value={updateNote}
                      onChange={(e) => setUpdateNote(e.target.value)}
                      placeholder="Add technician note or reason for status update…"
                      className="w-full px-3 py-2 rounded-xl border border-slate-200 bg-white text-xs text-slate-700 focus:outline-hidden focus:ring-2 focus:ring-blue-500/20 focus:border-blue-500"
                    />
                  </div>

                  <button
                    type="submit"
                    disabled={savingAction || !nextStatus}
                    className="w-full py-2.5 rounded-xl bg-blue-600 hover:bg-blue-700 disabled:opacity-50 text-white font-bold text-xs shadow-sm transition-all cursor-pointer flex items-center justify-center gap-1.5"
                  >
                    <CheckCircle2 className="w-4 h-4" />
                    <span>Save status change</span>
                  </button>
                </form>
              ) : (
                <div className="p-4 rounded-xl bg-slate-50 text-center text-xs text-slate-500">
                  {ticket.status === 'CANCELLED'
                    ? 'This ticket is cancelled and no further transitions are available.'
                    : `No status transitions are available for your role while the ticket is ${STATUS_LABELS[ticket.status]}.`}
                </div>
              )}
            </div>

            <div className="mt-6 pt-4 border-t border-slate-100 text-[11px] text-slate-400">
              Every update is recorded with user identity and timestamp.
            </div>
          </div>
        </div>
      </div>
    </div>
  );
};
