import React from 'react';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { StaffAdminPortalView } from '../components/StaffAdminPortalView';
import { AdminUsersView } from '../components/AdminUsersView';
import { TicketsListView } from '../components/TicketsListView';
import { TicketDetailView } from '../components/TicketDetailView';
import { NoticesView } from '../components/NoticesView';
import { adminApi, announcementsApi, assistantApi, ticketsApi } from '../api/endpoints';
import { AppUser } from '../types';

const showFlashMock = vi.fn();
const refreshWorkspaceMetadataMock = vi.fn();
const refreshSummaryMock = vi.fn();

let mockCurrentUser: AppUser | null = null;

const mockDepartments = [
  { id: 'dept-it', name: 'IT Services', slug: 'it-services', description: 'Wi-Fi and labs' },
  { id: 'dept-fac', name: 'Facilities Management', slug: 'facilities', description: 'Buildings' },
];

const mockCategories = [
  {
    id: 'cat-wifi',
    name: 'IT & Wi-Fi',
    slug: 'it-wifi',
    departmentId: 'dept-it',
    departmentName: 'IT Services',
  },
];

vi.mock('../context/AppContext', () => ({
  useApp: () => ({
    currentUser: mockCurrentUser,
    departments: mockDepartments,
    categories: mockCategories,
    showFlash: showFlashMock,
    refreshWorkspaceMetadata: refreshWorkspaceMetadataMock,
    refreshSummary: refreshSummaryMock,
  }),
}));

vi.mock('../api/endpoints', () => ({
  adminApi: {
    getDashboard: vi.fn(),
    listUsers: vi.fn(),
    createUser: vi.fn(),
    updateUserAccess: vi.fn(),
    listAuditLogs: vi.fn(),
    createDepartment: vi.fn(),
    updateDepartment: vi.fn(),
    createCategory: vi.fn(),
    updateCategory: vi.fn(),
  },
  assistantApi: {
    categorize: vi.fn(),
  },
  ticketsApi: {
    list: vi.fn(),
    exportCsv: vi.fn(),
    getById: vi.fn(),
    listAssignableStaff: vi.fn(),
    triage: vi.fn(),
    updateStatus: vi.fn(),
    assignStaff: vi.fn(),
    addComment: vi.fn(),
  },
  announcementsApi: {
    list: vi.fn(),
    create: vi.fn(),
    delete: vi.fn(),
  },
}));

const studentUser: AppUser = {
  id: 'u-stu',
  fullName: 'Student User',
  email: 'student@university.edu',
  role: 'STUDENT',
  departmentId: null,
  departmentName: null,
  active: true,
  emailVerified: true,
  emailVerifiedAt: '2026-12-08T00:00:00Z',
  createdAt: '2026-12-08T00:00:00Z',
};

const staffUser: AppUser = {
  id: 'u-staff',
  fullName: 'Staff Operator',
  email: 'staff@university.edu',
  role: 'STAFF',
  departmentId: 'dept-it',
  departmentName: 'IT Services',
  active: true,
  emailVerified: true,
  emailVerifiedAt: '2026-12-08T00:00:00Z',
  createdAt: '2026-12-08T00:00:00Z',
};

const adminUser: AppUser = {
  id: 'u-admin',
  fullName: 'System Admin',
  email: 'admin@university.edu',
  role: 'ADMIN',
  departmentId: null,
  departmentName: null,
  active: true,
  emailVerified: true,
  emailVerifiedAt: '2026-12-08T00:00:00Z',
  createdAt: '2026-12-08T00:00:00Z',
};

describe('Staff & Admin Portal UI workflows and role boundaries', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    refreshWorkspaceMetadataMock.mockResolvedValue(undefined);
    refreshSummaryMock.mockResolvedValue(undefined);
    mockCurrentUser = staffUser;
  });

  it('blocks STUDENT users from StaffAdminPortalView and AdminUsersView', () => {
    mockCurrentUser = studentUser;

    render(
      <MemoryRouter initialEntries={['/portal']}>
        <Routes>
          <Route path="/portal" element={<StaffAdminPortalView />} />
        </Routes>
      </MemoryRouter>
    );
    expect(screen.getByText(/University Staff or Admin Access Required/i)).toBeInTheDocument();

    render(
      <MemoryRouter initialEntries={['/admin']}>
        <Routes>
          <Route path="/admin" element={<AdminUsersView />} />
        </Routes>
      </MemoryRouter>
    );
    expect(screen.getByText(/Staff or Administrator Access Required/i)).toBeInTheDocument();
  });

  it('renders campus portal metrics, department governance, AI categorizer, and audit logs for STAFF', async () => {
    const user = userEvent.setup();
    vi.mocked(adminApi.getDashboard).mockResolvedValueOnce({
      totalUsers: 18,
      totalStudents: 15,
      totalStaff: 2,
      totalAdmins: 1,
      activeUsers: 18,
      verifiedUsers: 17,
      totalTickets: 9,
      openTickets: 5,
      pendingTickets: 3,
      inProgressTickets: 2,
      resolvedTickets: 4,
      criticalTickets: 1,
      highTickets: 2,
      criticalAndHighTickets: 3,
      overdueTickets: 1,
      analytics: {
        totalTickets: 9,
        openTickets: 5,
        resolvedTickets: 4,
        overdueTickets: 1,
        averageResolutionHours: 14.5,
        categoryDistribution: [],
        departmentPerformance: [
          {
            departmentId: 'dept-it',
            departmentName: 'IT Services',
            totalTickets: 6,
            resolvedTickets: 3,
            overdueTickets: 0,
            averageResolutionHours: 10.2,
          },
        ],
        recurringIssues: [],
        monthlyTrends: [],
        includesDemoRecords: false,
      },
      recentTickets: [],
      recentAuditLogs: [],
    });

    vi.mocked(assistantApi.categorize).mockResolvedValueOnce({
      categoryId: 'cat-wifi',
      categoryName: 'IT & Wi-Fi',
      departmentId: 'dept-it',
      departmentName: 'IT Services',
      suggestedPriority: 'HIGH',
      rationale: 'Network backbone outage impacts academic labs.',
      model: 'gemini-4-hydrogen',
      generatedAt: '2026-12-08T01:00:00Z',
    });

    vi.mocked(adminApi.listAuditLogs).mockResolvedValueOnce({
      content: [
        {
          id: 'log-1',
          actorId: 'u-staff',
          actorEmail: 'staff@university.edu',
          actorRole: 'STAFF',
          action: 'TRIAGE_TICKET',
          targetType: 'TICKET',
          targetId: 'CP-1002',
          details: 'Escalated ticket priority to CRITICAL',
          createdAt: '2026-12-08T01:05:00Z',
        },
      ],
      page: 0,
      size: 15,
      totalElements: 1,
      totalPages: 1,
      last: true,
    });

    render(
      <MemoryRouter initialEntries={['/portal']}>
        <Routes>
          <Route path="/portal" element={<StaffAdminPortalView />} />
        </Routes>
      </MemoryRouter>
    );

    expect(await screen.findByText('18')).toBeInTheDocument();
    expect(screen.getByText('15 students · 2 staff · 1 admin')).toBeInTheDocument();

    // Switch to AI Ticket Categorizer tab
    await user.click(screen.getByRole('button', { name: /AI Ticket Categorizer/i }));
    await user.type(screen.getByPlaceholderText(/Exposed electrical cable/i), 'Science Wi-Fi down');
    await user.type(
      screen.getByPlaceholderText(/Describe the reported campus problem/i),
      'Access points in Science Hall lost connectivity for two classes.'
    );
    await user.click(screen.getByRole('button', { name: /Analyze & Categorize Issue/i }));

    expect(await screen.findByText(/Category: IT & Wi-Fi/i)).toBeInTheDocument();
    expect(screen.getByText(/Department: IT Services/i)).toBeInTheDocument();

    // Switch to Activity Audit Logs tab
    await user.click(screen.getByRole('button', { name: /Activity Audit Logs/i }));
    expect(await screen.findByText('TRIAGE_TICKET')).toBeInTheDocument();
    expect(screen.getByText(/Escalated ticket priority to CRITICAL/i)).toBeInTheDocument();
  });

  it('shows read-only directory to STAFF and exposes Create Staff + role controls only to ADMIN', async () => {
    const user = userEvent.setup();
    vi.mocked(adminApi.listUsers).mockResolvedValue({
      content: [studentUser, staffUser],
      page: 0,
      size: 20,
      totalElements: 2,
      totalPages: 1,
      last: true,
    });

    // STAFF view: sees read-only directory, no account-level security controls
    mockCurrentUser = staffUser;
    const { unmount } = render(
      <MemoryRouter initialEntries={['/admin']}>
        <Routes>
          <Route path="/admin" element={<AdminUsersView />} />
        </Routes>
      </MemoryRouter>
    );

    expect(await screen.findByText('Student User')).toBeInTheDocument();
    expect(screen.getByText('Registered Users Directory')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /Create Staff Account/i })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /Save Access/i })).not.toBeInTheDocument();
    // Only the role filter dropdown exists; zero per-user role/status mutation controls exist
    expect(screen.getAllByRole('combobox')).toHaveLength(1);
    unmount();

    // ADMIN view: can provision a new staff member and manage user access
    mockCurrentUser = adminUser;
    vi.mocked(adminApi.createUser).mockResolvedValueOnce({
      ...staffUser,
      id: 'u-staff-new',
      fullName: 'Jordan Patel',
      email: 'jordan@university.edu',
    });
    vi.mocked(adminApi.updateUserAccess).mockResolvedValueOnce({
      ...studentUser,
      role: 'STAFF',
      departmentId: 'dept-it',
      departmentName: 'IT Services',
    });

    render(
      <MemoryRouter initialEntries={['/admin']}>
        <Routes>
          <Route path="/admin" element={<AdminUsersView />} />
        </Routes>
      </MemoryRouter>
    );

    expect(await screen.findByRole('button', { name: /Create Staff Account/i })).toBeInTheDocument();
    expect(screen.getAllByRole('button', { name: /Save Access/i }).length).toBeGreaterThanOrEqual(2);
    await user.click(screen.getByRole('button', { name: /Create Staff Account/i }));

    await user.type(screen.getByPlaceholderText(/Jordan Patel/i), 'Jordan Patel');
    await user.type(screen.getByPlaceholderText(/jordan\.patel@university\.edu/i), 'jordan@university.edu');
    await user.type(screen.getByPlaceholderText(/At least 8 chars/i), 'SecurePass1');
    await user.click(screen.getByRole('button', { name: /^Create Account$/i }));

    await waitFor(() => {
      expect(adminApi.createUser).toHaveBeenCalledWith({
        fullName: 'Jordan Patel',
        email: 'jordan@university.edu',
        password: 'SecurePass1',
        role: 'STAFF',
        departmentId: null,
      });
    });

    const saveButtons = await screen.findAllByRole('button', { name: /Save Access/i });
    await user.click(saveButtons[0]);
    await waitFor(() => {
      expect(adminApi.updateUserAccess).toHaveBeenCalledWith(studentUser.id, {
        role: 'STUDENT',
        departmentId: null,
        active: true,
      });
    });
  });

  it('supports priority/department filtering and CSV export in TicketsListView for STAFF', async () => {
    const user = userEvent.setup();
    vi.mocked(ticketsApi.list).mockResolvedValue({
      content: [],
      page: 0,
      size: 10,
      totalElements: 0,
      totalPages: 0,
      last: true,
    });
    vi.mocked(ticketsApi.exportCsv).mockResolvedValueOnce(
      new Blob(['Ticket Number,Title\n'], { type: 'text/csv' })
    );

    const createObjectUrlSpy = vi.fn().mockReturnValue('blob:mock-csv');
    const revokeObjectUrlSpy = vi.fn();
    vi.stubGlobal('URL', {
      ...URL,
      createObjectURL: createObjectUrlSpy,
      revokeObjectURL: revokeObjectUrlSpy,
    });

    render(
      <MemoryRouter initialEntries={['/tickets']}>
        <Routes>
          <Route path="/tickets" element={<TicketsListView />} />
        </Routes>
      </MemoryRouter>
    );

    await user.selectOptions(screen.getByLabelText('Filter by priority'), 'CRITICAL');
    await waitFor(() => {
      expect(ticketsApi.list).toHaveBeenLastCalledWith(
        expect.objectContaining({ priority: 'CRITICAL' })
      );
    });

    await user.click(screen.getByRole('button', { name: /Export CSV/i }));
    await waitFor(() => {
      expect(ticketsApi.exportCsv).toHaveBeenCalled();
    });
  });

  it('allows STAFF to update priority and department triage in TicketDetailView and publish notices', async () => {
    const user = userEvent.setup();
    const ticket = {
      id: 't-100',
      ticketNumber: 'CP-1001',
      requesterId: 'u-stu',
      requesterName: 'Student User',
      requesterEmail: 'student@university.edu',
      categoryId: 'cat-wifi',
      categoryName: 'IT & Wi-Fi',
      categorySlug: 'it-wifi',
      departmentId: 'dept-it',
      departmentName: 'IT Services',
      assignedStaffId: null,
      assignedStaffName: null,
      title: 'Lab switch outage',
      description: 'Switches offline in lab 2.',
      location: 'Engineering Lab 2',
      impact: 'MANY' as const,
      urgency: 'URGENT' as const,
      priority: 'HIGH' as const,
      status: 'SUBMITTED' as const,
      demo: false,
      overdue: false,
      resolutionDeadline: '2026-12-09T12:00:00Z',
      resolvedAt: null,
      createdAt: '2026-12-08T12:00:00Z',
      updatedAt: '2026-12-08T12:00:00Z',
      history: [],
    };

    vi.mocked(ticketsApi.getById).mockResolvedValueOnce(ticket);
    vi.mocked(ticketsApi.listAssignableStaff).mockResolvedValueOnce([staffUser]);
    vi.mocked(ticketsApi.triage).mockResolvedValueOnce({
      ...ticket,
      priority: 'CRITICAL',
      departmentId: 'dept-fac',
      departmentName: 'Facilities Management',
    });

    render(
      <MemoryRouter initialEntries={['/tickets/t-100']}>
        <Routes>
          <Route path="/tickets/:id" element={<TicketDetailView />} />
        </Routes>
      </MemoryRouter>
    );

    await screen.findByText('Lab switch outage');
    await user.selectOptions(screen.getByLabelText('Ticket priority'), 'CRITICAL');
    await user.selectOptions(screen.getByLabelText('Assigned department'), 'dept-fac');
    await user.click(screen.getByRole('button', { name: /Apply Triage/i }));

    await waitFor(() => {
      expect(ticketsApi.triage).toHaveBeenCalledWith('t-100', {
        priority: 'CRITICAL',
        departmentId: 'dept-fac',
        note: undefined,
      });
    });

    vi.mocked(announcementsApi.list).mockResolvedValueOnce({
      content: [],
      page: 0,
      size: 10,
      totalElements: 0,
      totalPages: 0,
      last: true,
    });
    render(
      <MemoryRouter initialEntries={['/notices']}>
        <Routes>
          <Route path="/notices" element={<NoticesView />} />
        </Routes>
      </MemoryRouter>
    );
    expect(await screen.findByRole('button', { name: /Publish notice/i })).toBeInTheDocument();
  });
});
