export type UserRole = 'STUDENT' | 'STAFF' | 'ADMIN';

export type TicketImpact = 'INDIVIDUAL' | 'SMALL_GROUP' | 'MANY' | 'CAMPUS';

export type TicketUrgency = 'ROUTINE' | 'SOON' | 'URGENT';

export type TicketPriority = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';

export type TicketStatus =
  | 'SUBMITTED'
  | 'ACKNOWLEDGED'
  | 'IN_PROGRESS'
  | 'RESOLVED'
  | 'CLOSED'
  | 'REOPENED'
  | 'CANCELLED';

export interface EmailDeliveryOutcome {
  sent: boolean;
  status: 'SENT' | 'NOT_CONFIGURED' | 'FAILED';
  message: string;
}

export interface AppUser {
  id: string;
  fullName: string;
  email: string;
  role: UserRole;
  departmentId: string | null;
  departmentName: string | null;
  active: boolean;
  emailVerified: boolean;
  emailVerifiedAt: string | null;
  createdAt: string;
}

export interface AuthResponse {
  accessToken: string;
  tokenType: string;
  expiresInSeconds: number;
  user: AppUser;
  emailDelivery?: EmailDeliveryOutcome | null;
}

export interface Department {
  id: string;
  name: string;
  slug: string;
  description?: string | null;
  createdAt?: string;
}

export interface TicketCategory {
  id: string;
  name: string;
  slug: string;
  departmentId: string;
  departmentName: string;
}

export interface TicketHistory {
  id: string;
  actorId: string;
  actorName: string;
  actorRole: UserRole;
  previousStatus: TicketStatus | null;
  newStatus: TicketStatus;
  note: string;
  createdAt: string;
}

export interface CampusTicket {
  id: string;
  ticketNumber: string;
  requesterId: string;
  requesterName: string;
  requesterEmail: string;
  categoryId: string;
  categoryName: string;
  categorySlug: string;
  departmentId: string;
  departmentName: string;
  assignedStaffId: string | null;
  assignedStaffName: string | null;
  title: string;
  description: string;
  location: string;
  impact: TicketImpact;
  urgency: TicketUrgency;
  priority: TicketPriority;
  status: TicketStatus;
  demo: boolean;
  overdue: boolean;
  resolutionDeadline: string;
  resolvedAt: string | null;
  createdAt: string;
  updatedAt: string;
  history: TicketHistory[];
}

export interface PagedResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  last: boolean;
}

export interface TicketPersonalSummary {
  totalTickets: number;
  openTickets: number;
  resolvedTickets: number;
  overdueTickets: number;
}

export interface CampusNotice {
  id: string;
  title: string;
  content: string;
  category: string;
  authorId: string | null;
  authorName: string;
  publishedAt: string;
  createdAt: string;
}

export interface CampusNotification {
  id: string;
  title: string;
  message: string;
  read: boolean;
  createdAt: string;
}

export interface NotificationInbox {
  notifications: PagedResponse<CampusNotification>;
  unreadCount: number;
}

export interface CategoryStat {
  categoryId: string;
  categoryName: string;
  categorySlug: string;
  count: number;
  percentage: number;
}

export interface DepartmentPerformance {
  departmentId: string;
  departmentName: string;
  totalTickets: number;
  resolvedTickets: number;
  overdueTickets: number;
  averageResolutionHours: number | null;
}

export interface RecurringIssue {
  categoryName: string;
  categorySlug: string;
  location: string;
  count: number;
  latestReport: string;
  ticketNumbers: string[];
}

export interface MonthlyTrend {
  month: string;
  createdCount: number;
  resolvedCount: number;
}

export interface AnalyticsSummary {
  totalTickets: number;
  openTickets: number;
  resolvedTickets: number;
  overdueTickets: number;
  averageResolutionHours: number | null;
  categoryDistribution: CategoryStat[];
  departmentPerformance: DepartmentPerformance[];
  recurringIssues: RecurringIssue[];
  monthlyTrends: MonthlyTrend[];
  includesDemoRecords: boolean;
}

export interface CampusFaq {
  id: string;
  question: string;
  answer: string;
  category: string;
}

export interface AssistantConversationTurn {
  role: 'user' | 'assistant';
  text: string;
}

export interface AssistantAskResponse {
  answer: string;
  model: string;
  groundedSources: string[];
  generatedAt: string;
}

export interface InsightsBriefingResponse {
  summary: string;
  model: string;
  generatedAt: string;
}

export interface AdminAuditLog {
  id: string;
  actorId: string | null;
  actorEmail: string;
  actorRole: string;
  action: string;
  targetType: string;
  targetId: string | null;
  details: string | null;
  createdAt: string;
}

export interface AdminDashboardSummary {
  totalUsers: number;
  totalStudents: number;
  totalStaff: number;
  totalAdmins: number;
  activeUsers: number;
  verifiedUsers: number;
  totalTickets: number;
  openTickets: number;
  pendingTickets: number;
  inProgressTickets: number;
  resolvedTickets: number;
  criticalTickets: number;
  highTickets: number;
  criticalAndHighTickets: number;
  overdueTickets: number;
  analytics: AnalyticsSummary;
  recentTickets: CampusTicket[];
  recentAuditLogs: AdminAuditLog[];
}

export interface AiCategorizeResponse {
  categoryId: string;
  categoryName: string;
  departmentId: string;
  departmentName: string;
  suggestedPriority: TicketPriority;
  rationale: string;
  model: string;
  generatedAt: string;
}

