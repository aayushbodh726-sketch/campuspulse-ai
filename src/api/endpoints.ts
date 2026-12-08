import { apiRequest } from './client';
import {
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
};

export const adminApi = {
  listUsers: (page = 0, size = 20) =>
    apiRequest<PagedResponse<AppUser>>(`/api/admin/users${buildQuery({ page, size })}`),

  updateUserAccess: (
    userId: string,
    payload: { role: UserRole; departmentId: string | null; active?: boolean }
  ) =>
    apiRequest<AppUser>(`/api/admin/users/${userId}`, {
      method: 'PATCH',
      body: JSON.stringify(payload),
    }),

  createDepartment: (payload: { name: string; slug: string; description?: string }) =>
    apiRequest<Department>('/api/admin/departments', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),

  createCategory: (payload: { name: string; slug: string; departmentId: string }) =>
    apiRequest<TicketCategory>('/api/admin/categories', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
};
