import React, { useCallback, useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  Search,
  X,
  Plus,
  MapPin,
  Loader2,
  ChevronLeft,
  ChevronRight,
  RefreshCw,
  FileDown,
} from 'lucide-react';
import { useApp } from '../context/AppContext';
import { ticketsApi } from '../api/endpoints';
import { ApiError } from '../api/client';
import {
  getPriorityBadgeClass,
  getStatusBadgeClass,
  PRIORITY_LABELS,
  STATUS_LABELS,
} from '../services/ticketPolicy';
import { CampusTicket, PagedResponse, TicketPriority, TicketStatus } from '../types';

const PAGE_SIZE = 10;

export const TicketsListView: React.FC = () => {
  const { currentUser, categories, departments, showFlash } = useApp();
  const navigate = useNavigate();

  const [searchQuery, setSearchQuery] = useState('');
  const [debouncedSearch, setDebouncedSearch] = useState('');
  const [selectedStatus, setSelectedStatus] = useState<string>('ALL');
  const [selectedPriority, setSelectedPriority] = useState<string>('ALL');
  const [selectedCategory, setSelectedCategory] = useState<string>('ALL');
  const [selectedDepartment, setSelectedDepartment] = useState<string>('ALL');
  const [page, setPage] = useState(0);

  const [ticketPage, setTicketPage] = useState<PagedResponse<CampusTicket> | null>(null);
  const [loading, setLoading] = useState(true);
  const [exportingCsv, setExportingCsv] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const isStaffOrAdmin = currentUser?.role === 'STAFF' || currentUser?.role === 'ADMIN';

  useEffect(() => {
    const timer = setTimeout(() => {
      setDebouncedSearch(searchQuery.trim());
      setPage(0);
    }, 250);
    return () => clearTimeout(timer);
  }, [searchQuery]);

  const fetchTickets = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const response = await ticketsApi.list({
        search: debouncedSearch || undefined,
        status: selectedStatus !== 'ALL' ? (selectedStatus as TicketStatus) : undefined,
        priority: selectedPriority !== 'ALL' ? (selectedPriority as TicketPriority) : undefined,
        categoryId: selectedCategory !== 'ALL' ? selectedCategory : undefined,
        departmentId:
          isStaffOrAdmin && selectedDepartment !== 'ALL' ? selectedDepartment : undefined,
        page,
        size: PAGE_SIZE,
      });
      setTicketPage(response);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Unable to load tickets.');
    } finally {
      setLoading(false);
    }
  }, [
    debouncedSearch,
    selectedStatus,
    selectedPriority,
    selectedCategory,
    selectedDepartment,
    isStaffOrAdmin,
    page,
  ]);

  useEffect(() => {
    fetchTickets();
  }, [fetchTickets]);

  if (!currentUser) return null;

  const handleClearFilters = () => {
    setSearchQuery('');
    setDebouncedSearch('');
    setSelectedStatus('ALL');
    setSelectedPriority('ALL');
    setSelectedCategory('ALL');
    setSelectedDepartment('ALL');
    setPage(0);
  };

  const handleExportCsv = async () => {
    setExportingCsv(true);
    try {
      const blob = await ticketsApi.exportCsv({
        search: debouncedSearch || undefined,
        status: selectedStatus !== 'ALL' ? (selectedStatus as TicketStatus) : undefined,
        priority: selectedPriority !== 'ALL' ? (selectedPriority as TicketPriority) : undefined,
        categoryId: selectedCategory !== 'ALL' ? selectedCategory : undefined,
        departmentId:
          isStaffOrAdmin && selectedDepartment !== 'ALL' ? selectedDepartment : undefined,
      });
      const url = URL.createObjectURL(blob);
      const link = document.createElement('a');
      link.href = url;
      link.download = 'campuspulse-tickets.csv';
      document.body.appendChild(link);
      link.click();
      document.body.removeChild(link);
      URL.revokeObjectURL(url);
      showFlash('success', 'Exported filtered tickets to CSV.');
    } catch (err) {
      showFlash('error', err instanceof ApiError ? err.message : 'Unable to export tickets.');
    } finally {
      setExportingCsv(false);
    }
  };

  const isFiltered =
    searchQuery.trim().length > 0 ||
    selectedStatus !== 'ALL' ||
    selectedPriority !== 'ALL' ||
    selectedCategory !== 'ALL' ||
    selectedDepartment !== 'ALL';

  const items = ticketPage?.content || [];
  const totalElements = ticketPage?.totalElements || 0;
  const totalPages = ticketPage?.totalPages || 0;

  return (
    <div className="space-y-6">
      {/* Top Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <span className="text-[11px] font-extrabold tracking-wider uppercase text-blue-600">
            Issue Tracker
          </span>
          <h2 className="font-display font-extrabold text-2xl sm:text-3xl text-[#152543]">
            {currentUser.role === 'STUDENT' ? 'My tickets' : 'All campus tickets'}
          </h2>
          <p className="text-sm text-slate-500 mt-0.5">
            Search tickets, filter by priority or department, and open full SLA audit timelines.
          </p>
        </div>

        <div className="flex items-center gap-2 self-start sm:self-auto">
          {isStaffOrAdmin && (
            <button
              type="button"
              onClick={handleExportCsv}
              disabled={exportingCsv}
              className="flex items-center gap-1.5 px-3.5 py-2 rounded-xl border border-slate-200 bg-white hover:bg-slate-50 disabled:opacity-50 text-slate-700 font-bold text-xs shadow-xs transition-all cursor-pointer"
            >
              {exportingCsv ? (
                <Loader2 className="w-3.5 h-3.5 animate-spin text-blue-600" />
              ) : (
                <FileDown className="w-3.5 h-3.5 text-blue-600" />
              )}
              <span>Export CSV</span>
            </button>
          )}
          <button
            onClick={() => navigate('/report')}
            className="flex items-center gap-1.5 px-4 py-2 rounded-xl bg-blue-600 hover:bg-blue-700 text-white font-bold text-xs sm:text-sm shadow-md shadow-blue-500/20 active:scale-98 transition-all cursor-pointer"
          >
            <Plus className="w-4 h-4" />
            <span>New ticket</span>
          </button>
        </div>
      </div>

      {/* Filter and Search Bar */}
      <div className="bg-white rounded-2xl border border-slate-200/80 p-4 sm:p-5 shadow-xs space-y-3.5">
        <div
          className={`grid grid-cols-1 gap-3 ${
            isStaffOrAdmin ? 'md:grid-cols-6' : 'md:grid-cols-5'
          }`}
        >
          {/* Search box */}
          <div className="md:col-span-2 relative">
            <Search className="w-4 h-4 text-slate-400 absolute left-3.5 top-1/2 -translate-y-1/2" />
            <input
              type="text"
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              placeholder="Search title, location, or ticket ID…"
              className="w-full pl-10 pr-8 py-2 rounded-xl border border-slate-200 bg-slate-50/50 text-sm font-medium text-slate-800 focus:outline-hidden focus:ring-2 focus:ring-blue-500/20 focus:border-blue-500 transition-all"
            />
            {searchQuery && (
              <button
                onClick={() => setSearchQuery('')}
                className="absolute right-3 top-1/2 -translate-y-1/2 text-slate-400 hover:text-slate-600"
              >
                <X className="w-3.5 h-3.5" />
              </button>
            )}
          </div>

          {/* Status filter */}
          <div>
            <select
              aria-label="Filter by status"
              value={selectedStatus}
              onChange={(e) => {
                setSelectedStatus(e.target.value);
                setPage(0);
              }}
              className="w-full px-3 py-2 rounded-xl border border-slate-200 bg-white text-xs font-semibold text-slate-700 focus:outline-hidden focus:ring-2 focus:ring-blue-500/20 focus:border-blue-500 transition-all"
            >
              <option value="ALL">All Statuses</option>
              {(Object.keys(STATUS_LABELS) as TicketStatus[]).map((status) => (
                <option key={status} value={status}>
                  {STATUS_LABELS[status]}
                </option>
              ))}
            </select>
          </div>

          {/* Priority filter */}
          <div>
            <select
              aria-label="Filter by priority"
              value={selectedPriority}
              onChange={(e) => {
                setSelectedPriority(e.target.value);
                setPage(0);
              }}
              className="w-full px-3 py-2 rounded-xl border border-slate-200 bg-white text-xs font-semibold text-slate-700 focus:outline-hidden focus:ring-2 focus:ring-blue-500/20 focus:border-blue-500 transition-all"
            >
              <option value="ALL">All Priorities</option>
              {(Object.keys(PRIORITY_LABELS) as TicketPriority[]).map((priority) => (
                <option key={priority} value={priority}>
                  {PRIORITY_LABELS[priority]}
                </option>
              ))}
            </select>
          </div>

          {/* Category filter */}
          <div>
            <select
              aria-label="Filter by category"
              value={selectedCategory}
              onChange={(e) => {
                setSelectedCategory(e.target.value);
                setPage(0);
              }}
              className="w-full px-3 py-2 rounded-xl border border-slate-200 bg-white text-xs font-semibold text-slate-700 focus:outline-hidden focus:ring-2 focus:ring-blue-500/20 focus:border-blue-500 transition-all"
            >
              <option value="ALL">All Categories</option>
              {categories.map((cat) => (
                <option key={cat.id} value={cat.id}>
                  {cat.name}
                </option>
              ))}
            </select>
          </div>

          {/* Department filter for Staff/Admin */}
          {isStaffOrAdmin && (
            <div>
              <select
                aria-label="Filter by department"
                value={selectedDepartment}
                onChange={(e) => {
                  setSelectedDepartment(e.target.value);
                  setPage(0);
                }}
                className="w-full px-3 py-2 rounded-xl border border-slate-200 bg-white text-xs font-semibold text-slate-700 focus:outline-hidden focus:ring-2 focus:ring-blue-500/20 focus:border-blue-500 transition-all"
              >
                <option value="ALL">All Departments</option>
                {departments.map((dept) => (
                  <option key={dept.id} value={dept.id}>
                    {dept.name}
                  </option>
                ))}
              </select>
            </div>
          )}
        </div>

        <div className="flex items-center justify-between text-xs pt-1">
          <div className="flex items-center gap-2 text-slate-500">
            <span>
              Showing <strong className="text-slate-800">{totalElements}</strong> ticket
              {totalElements !== 1 ? 's' : ''}
            </span>
            {isFiltered && (
              <span className="text-[10px] bg-blue-100 text-blue-700 font-bold px-2 py-0.5 rounded-full">
                Filtered
              </span>
            )}
          </div>

          {isFiltered && (
            <button
              onClick={handleClearFilters}
              className="text-xs font-semibold text-blue-600 hover:text-blue-800 transition-colors flex items-center gap-1 cursor-pointer"
            >
              <X className="w-3.5 h-3.5" />
              Reset filters
            </button>
          )}
        </div>
      </div>

      {error && (
        <div className="p-4 rounded-xl bg-rose-50 border border-rose-200 text-rose-800 text-xs flex items-center justify-between gap-3">
          <span>{error}</span>
          <button
            onClick={fetchTickets}
            className="flex items-center gap-1 px-3 py-1.5 rounded-lg bg-white border border-rose-200 font-bold text-rose-700 hover:bg-rose-100 cursor-pointer shrink-0"
          >
            <RefreshCw className="w-3.5 h-3.5" />
            Retry
          </button>
        </div>
      )}

      {/* Tickets Table / List */}
      <div className="bg-white rounded-2xl border border-slate-200/80 shadow-xs overflow-hidden">
        {loading ? (
          <div className="py-16 flex items-center justify-center gap-2 text-xs text-slate-400">
            <Loader2 className="w-4 h-4 animate-spin text-blue-600" />
            <span>Loading tickets…</span>
          </div>
        ) : items.length > 0 ? (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead className="bg-slate-50/80 border-b border-slate-200/80 text-[10px] uppercase tracking-wider text-slate-400 font-bold">
                <tr>
                  <th className="py-3 px-4 sm:px-6">Ticket</th>
                  <th className="py-3 px-4">Category &amp; Location</th>
                  <th className="py-3 px-4">Department</th>
                  <th className="py-3 px-4">Priority</th>
                  <th className="py-3 px-4">Status</th>
                  <th className="py-3 px-4">Reporter</th>
                  <th className="py-3 px-4 sm:px-6 text-right">Created</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100 font-medium">
                {items.map((ticket) => (
                  <tr
                    key={ticket.id}
                    onClick={() => navigate(`/tickets/${ticket.id}`)}
                    className="hover:bg-slate-50/80 cursor-pointer transition-colors group"
                  >
                    <td className="py-3.5 px-4 sm:px-6">
                      <div className="flex items-center gap-2">
                        <span className="font-mono text-[11px] font-bold text-blue-600 group-hover:underline">
                          {ticket.ticketNumber}
                        </span>
                      </div>
                      <div className="font-bold text-slate-800 text-xs sm:text-sm mt-0.5 group-hover:text-blue-600 transition-colors max-w-xs sm:max-w-md truncate">
                        {ticket.title}
                      </div>
                    </td>

                    <td className="py-3.5 px-4">
                      <div className="font-semibold text-slate-700">{ticket.categoryName}</div>
                      <div className="text-[11px] text-slate-400 flex items-center gap-1 mt-0.5">
                        <MapPin className="w-3 h-3 text-slate-400 shrink-0" />
                        <span className="truncate max-w-[160px]">{ticket.location}</span>
                      </div>
                    </td>

                    <td className="py-3.5 px-4">
                      <span className="font-semibold text-slate-700">{ticket.departmentName}</span>
                    </td>

                    <td className="py-3.5 px-4">
                      <span
                        className={`inline-block text-[11px] px-2.5 py-0.5 rounded-full border ${getPriorityBadgeClass(
                          ticket.priority
                        )}`}
                      >
                        {PRIORITY_LABELS[ticket.priority]}
                      </span>
                    </td>

                    <td className="py-3.5 px-4">
                      <span
                        className={`inline-block text-[11px] px-2.5 py-0.5 rounded-full border ${getStatusBadgeClass(
                          ticket.status
                        )}`}
                      >
                        {STATUS_LABELS[ticket.status]}
                      </span>
                    </td>

                    <td className="py-3.5 px-4">
                      <div className="text-slate-700 font-semibold">{ticket.requesterName}</div>
                      <div className="text-[10px] text-slate-400">{ticket.requesterEmail}</div>
                    </td>

                    <td className="py-3.5 px-4 sm:px-6 text-right text-slate-400 text-[11px]">
                      {new Date(ticket.createdAt).toLocaleDateString(undefined, {
                        month: 'short',
                        day: 'numeric',
                        year: 'numeric',
                      })}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ) : (
          <div className="text-center py-16 px-4">
            <div className="w-12 h-12 rounded-2xl bg-slate-100 text-slate-400 flex items-center justify-center mx-auto mb-3 font-bold text-lg">
              🔍
            </div>
            <h4 className="font-bold text-slate-800 text-sm">No matching tickets found</h4>
            <p className="text-xs text-slate-400 max-w-sm mx-auto mt-1 mb-4">
              {isFiltered
                ? 'Try adjusting your search criteria or clear active filters.'
                : 'No tickets have been filed in this scope yet.'}
            </p>
            {isFiltered && (
              <button
                onClick={handleClearFilters}
                className="px-3.5 py-2 rounded-xl bg-slate-100 hover:bg-slate-200 text-slate-700 font-bold text-xs transition-colors cursor-pointer"
              >
                Clear all filters
              </button>
            )}
          </div>
        )}

        {/* Pagination Controls */}
        {totalPages > 1 && (
          <div className="px-4 sm:px-6 py-3.5 border-t border-slate-100 bg-slate-50/50 flex items-center justify-between text-xs">
            <span className="text-slate-500">
              Page <strong className="text-slate-800">{page + 1}</strong> of{' '}
              <strong className="text-slate-800">{totalPages}</strong>
            </span>
            <div className="flex items-center gap-2">
              <button
                onClick={() => setPage((p) => Math.max(0, p - 1))}
                disabled={page === 0}
                className="flex items-center gap-1 px-3 py-1.5 rounded-lg border border-slate-200 bg-white text-slate-700 font-semibold disabled:opacity-40 hover:bg-slate-50 cursor-pointer"
              >
                <ChevronLeft className="w-3.5 h-3.5" />
                Previous
              </button>
              <button
                onClick={() => setPage((p) => (p + 1 < totalPages ? p + 1 : p))}
                disabled={ticketPage?.last ?? true}
                className="flex items-center gap-1 px-3 py-1.5 rounded-lg border border-slate-200 bg-white text-slate-700 font-semibold disabled:opacity-40 hover:bg-slate-50 cursor-pointer"
              >
                Next
                <ChevronRight className="w-3.5 h-3.5" />
              </button>
            </div>
          </div>
        )}
      </div>

      <p className="text-[11px] text-slate-400 text-center">
        Ticket visibility and administrative actions are enforced server-side according to authenticated user role.
      </p>
    </div>
  );
};
