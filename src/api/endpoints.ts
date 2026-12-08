import {
  apiRequest,
  ApiError,
  getApiBaseUrl,
  getStoredToken,
  isStaticHostMissingBackendUrl,
} from './client';
import {
  AdminAuditLog,
  AdminDashboardSummary,
  AiCategorizeResponse,
  AnalyticsSummary,
  AppUser,
  AssistantAskResponse,
  AssistantConversationTurn,
  AuthResponse,
  CampusFaq,
  CampusNotice,
  CampusNotification,
  CampusTicket,
  Department,
  EmailDeliveryOutcome,
  InsightsBriefingResponse,
  NotificationInbox,
  PagedResponse,
  TicketCategory,
  TicketImpact,
  TicketPersonalSummary,
  TicketPriority,
  TicketStatus,
  TicketUrgency,
  UserRole,
} from '../types';

export interface LoginPayload {
  email: string;
  password: string;
}

export interface RegisterPayload {
  fullName: string;
  email: string;
  password: string;
}

export interface ResetPasswordPayload {
  token: string;
  newPassword: string;
  confirmPassword: string;
}

export interface MessageResponse {
  message: string;
  emailDelivery?: EmailDeliveryOutcome | null;
}

export interface CreateTicketPayload {
  categoryId: string;
  title: string;
  description: string;
  location: string;
  impact: TicketImpact;
  urgency: TicketUrgency;
}

export interface TicketFilterParams {
  status?: TicketStatus;
  priority?: TicketPriority;
  categoryId?: string;
  departmentId?: string;
  search?: string;
  includeDemo?: boolean;
  page?: number;
  size?: number;
}

export interface TicketTriagePayload {
  priority?: TicketPriority;
  departmentId?: string;
  categoryId?: string;
  note?: string;
}

export interface CreateUserPayload {
  fullName: string;
  email: string;
  password: string;
  role: UserRole;
  departmentId?: string | null;
}

function buildQuery(params: Record<string, string | number | boolean | undefined>): string {
  const qs = new URLSearchParams();
  Object.entries(params).forEach(([key, value]) => {
    if (value !== undefined && value !== '') {
      qs.set(key, String(value));
    }
  });
  const encoded = qs.toString();
  return encoded ? `?${encoded}` : '';
}

export const authApi = {
  login: (payload: LoginPayload) =>
    apiRequest<AuthResponse>('/api/auth/login', {
      method: 'POST',
      body: JSON.stringify(payload),
      skipAuthRedirect: true,
    }),

  register: (payload: RegisterPayload) =>
    apiRequest<AuthResponse>('/api/auth/register', {
      method: 'POST',
      body: JSON.stringify(payload),
      skipAuthRedirect: true,
    }),

  verifyEmail: (token: string) =>
    apiRequest<MessageResponse>('/api/auth/verify-email', {
      method: 'POST',
      body: JSON.stringify({ token }),
      skipAuthRedirect: true,
    }),

  resendVerification: (email?: string) =>
    apiRequest<MessageResponse>('/api/auth/resend-verification', {
      method: 'POST',
      body: JSON.stringify(email ? { email } : {}),
      skipAuthRedirect: true,
    }),

  forgotPassword: (email: string) =>
    apiRequest<MessageResponse>('/api/auth/forgot-password', {
      method: 'POST',
      body: JSON.stringify({ email }),
      skipAuthRedirect: true,
    }),

  resetPassword: (payload: ResetPasswordPayload) =>
    apiRequest<MessageResponse>('/api/auth/reset-password', {
      method: 'POST',
      body: JSON.stringify(payload),
      skipAuthRedirect: true,
    }),

  me: () => apiRequest<AppUser>('/api/auth/me'),

  logout: () =>
    apiRequest<void>('/api/auth/logout', {
      method: 'POST',
      skipAuthRedirect: true,
    }),
};

export const referenceApi = {
  listDepartments: () => apiRequest<Department[]>('/api/departments'),
  listCategories: () => apiRequest<TicketCategory[]>('/api/categories'),
};

export const ticketsApi = {
  list: (filters: TicketFilterParams = {}) =>
    apiRequest<PagedResponse<CampusTicket>>(
      `/api/tickets${buildQuery({
        status: filters.status,
        priority: filters.priority,
        categoryId: filters.categoryId,
        departmentId: filters.departmentId,
        search: filters.search,
        includeDemo: filters.includeDemo ?? false,
        page: filters.page ?? 0,
        size: filters.size ?? 10,
      })}`
    ),

  exportCsv: async (filters: TicketFilterParams = {}): Promise<Blob> => {
    if (isStaticHostMissingBackendUrl()) {
      throw new ApiError(
        0,
        'Backend API URL is not configured for this GitHub Pages deployment. Please configure VITE_API_BASE_URL to point to the CampusPulse backend server.'
      );
    }

    const qs = buildQuery({
      status: filters.status,
      priority: filters.priority,
      categoryId: filters.categoryId,
      departmentId: filters.departmentId,
      search: filters.search,
      includeDemo: filters.includeDemo ?? false,
    });

    const headers = new Headers();
    headers.set('Accept', 'text/csv');
    const token = getStoredToken();
    if (token) {
      headers.set('Authorization', `Bearer ${token}`);
    }

    const url = `${getApiBaseUrl()}/api/tickets/export${qs}`;
    let response: Response;
    try {
      response = await fetch(url, { headers });
    } catch {
      throw new ApiError(0, 'Unable to connect to the CampusPulse API server to export tickets.');
    }

    if (!response.ok) {
      throw new ApiError(response.status, 'Unable to export ticket dataset.');
    }

    return response.blob();
  },

  summary: (includeDemo = false) =>
    apiRequest<TicketPersonalSummary>(`/api/tickets/summary${buildQuery({ includeDemo })}`),

  getById: (ticketId: string) => apiRequest<CampusTicket>(`/api/tickets/${ticketId}`),

  create: (payload: CreateTicketPayload) =>
    apiRequest<CampusTicket>('/api/tickets', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),

  updateStatus: (ticketId: string, status: TicketStatus, note?: string) =>
    apiRequest<CampusTicket>(`/api/tickets/${ticketId}/status`, {
      method: 'PATCH',
      body: JSON.stringify({ status, note: note?.trim() || undefined }),
    }),

  assignStaff: (ticketId: string, staffId: string, note?: string) =>
    apiRequest<CampusTicket>(`/api/tickets/${ticketId}/assign`, {
      method: 'PATCH',
      body: JSON.stringify({ staffId, note: note?.trim() || undefined }),
    }),

  triage: (ticketId: string, payload: TicketTriagePayload) =>
    apiRequest<CampusTicket>(`/api/tickets/${ticketId}/triage`, {
      method: 'PATCH',
      body: JSON.stringify({
        priority: payload.priority || undefined,
        departmentId: payload.departmentId || undefined,
        categoryId: payload.categoryId || undefined,
        note: payload.note?.trim() || undefined,
      }),
    }),

  addComment: (ticketId: string, note: string) =>
    apiRequest<CampusTicket>(`/api/tickets/${ticketId}/comments`, {
      method: 'POST',
      body: JSON.stringify({ note }),
    }),

  listAssignableStaff: (departmentId?: string) =>
    apiRequest<AppUser[]>(
      `/api/tickets/assignable-staff${buildQuery({ departmentId })}`
    ),
};

export const announcementsApi = {
  list: (page = 0, size = 10) =>
    apiRequest<PagedResponse<CampusNotice>>(`/api/announcements${buildQuery({ page, size })}`),

  create: (title: string, content: string, category: string) =>
    apiRequest<CampusNotice>('/api/announcements', {
      method: 'POST',
      body: JSON.stringify({ title, content, category }),
    }),

  delete: (id: string) =>
    apiRequest<void>(`/api/announcements/${id}`, {
      method: 'DELETE',
    }),
};

export const notificationsApi = {
  getInbox: (page = 0, size = 10) =>
    apiRequest<NotificationInbox>(`/api/notifications${buildQuery({ page, size })}`),

  markRead: (notificationId: string) =>
    apiRequest<CampusNotification>(`/api/notifications/${notificationId}/read`, {
      method: 'PATCH',
    }),

  markAllRead: () =>
    apiRequest<void>('/api/notifications/read-all', {
      method: 'PATCH',
    }),
};

export const analyticsApi = {
  getSummary: (includeDemo = false) =>
    apiRequest<AnalyticsSummary>(`/api/analytics/summary${buildQuery({ includeDemo })}`),

  getAiBriefing: () =>
    apiRequest<InsightsBriefingResponse>('/api/analytics/ai-summary', {
      method: 'POST',
    }),
};

export const assistantApi = {
  listFaqs: () => apiRequest<CampusFaq[]>('/api/assistant/faqs'),

  ask: (question: string, history: AssistantConversationTurn[] = []) =>
    apiRequest<AssistantAskResponse>('/api/assistant/ask', {
      method: 'POST',
      body: JSON.stringify({
        question,
        history: history.slice(-8),
      }),
    }),

  categorize: (payload: { title: string; description: string; location?: string }) =>
    apiRequest<AiCategorizeResponse>('/api/assistant/categorize', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
};

export const adminApi = {
  getDashboard: (includeDemo = false) =>
    apiRequest<AdminDashboardSummary>(`/api/admin/dashboard${buildQuery({ includeDemo })}`),

  listUsers: (page = 0, size = 20, role?: UserRole, search?: string) =>
    apiRequest<PagedResponse<AppUser>>(
      `/api/admin/users${buildQuery({
        page,
        size,
        role,
        search: search?.trim() || undefined,
      })}`
    ),

  createUser: (payload: CreateUserPayload) =>
    apiRequest<AppUser>('/api/admin/users', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),

  updateUserAccess: (
    userId: string,
    payload: { role: UserRole; departmentId: string | null; active?: boolean }
  ) =>
    apiRequest<AppUser>(`/api/admin/users/${userId}`, {
      method: 'PATCH',
      body: JSON.stringify(payload),
    }),

  listAuditLogs: (page = 0, size = 20, action?: string) =>
    apiRequest<PagedResponse<AdminAuditLog>>(
      `/api/admin/audit-logs${buildQuery({ page, size, action })}`
    ),

  createDepartment: (payload: { name: string; slug: string; description?: string }) =>
    apiRequest<Department>('/api/admin/departments', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),

  updateDepartment: (id: string, payload: { name: string; description?: string }) =>
    apiRequest<Department>(`/api/admin/departments/${id}`, {
      method: 'PATCH',
      body: JSON.stringify(payload),
    }),

  createCategory: (payload: { name: string; slug: string; departmentId: string }) =>
    apiRequest<TicketCategory>('/api/admin/categories', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),

  updateCategory: (id: string, payload: { name: string; departmentId: string }) =>
    apiRequest<TicketCategory>(`/api/admin/categories/${id}`, {
      method: 'PATCH',
      body: JSON.stringify(payload),
    }),
};
