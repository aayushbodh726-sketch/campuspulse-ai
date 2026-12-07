import React from 'react';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { NewTicketView } from '../components/NewTicketView';
import { ticketsApi } from '../api/endpoints';

const showFlashMock = vi.fn();
const refreshSummaryMock = vi.fn();

const mockDepartments = [
  { id: 'dept-it', name: 'IT Services', slug: 'it-services' },
  { id: 'dept-safety', name: 'Campus Safety', slug: 'campus-safety' },
];

const mockCategories = [
  {
    id: 'cat-wifi',
    name: 'IT & Wi-Fi',
    slug: 'it-wifi',
    departmentId: 'dept-it',
    departmentName: 'IT Services',
  },
  {
    id: 'cat-safety',
    name: 'Campus Safety',
    slug: 'campus-safety',
    departmentId: 'dept-safety',
    departmentName: 'Campus Safety',
  },
];

vi.mock('../context/AppContext', () => ({
  useApp: () => ({
    categories: mockCategories,
    departments: mockDepartments,
    showFlash: showFlashMock,
    refreshSummary: refreshSummaryMock,
  }),
}));

vi.mock('../api/endpoints', () => ({
  ticketsApi: {
    create: vi.fn(),
  },
}));

function renderNewTicket() {
  return render(
    <MemoryRouter initialEntries={['/new']}>
      <Routes>
        <Route path="/new" element={<NewTicketView />} />
        <Route path="/tickets/:id" element={<div>Ticket Detail Created</div>} />
      </Routes>
    </MemoryRouter>
  );
}

describe('NewTicketView component, routing, and validation', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    refreshSummaryMock.mockResolvedValue(undefined);
  });

  it('shows validation errors on incomplete submission without calling ticketsApi.create', async () => {
    const user = userEvent.setup();
    renderNewTicket();

    await user.click(screen.getByRole('button', { name: /submit report/i }));

    expect(screen.getByText('Title must be at least 5 characters long.')).toBeInTheDocument();
    expect(
      screen.getByText('Please specify where this issue is located on campus.')
    ).toBeInTheDocument();
    expect(
      screen.getByText('Please provide at least 15 characters describing what happened.')
    ).toBeInTheDocument();
    expect(ticketsApi.create).not.toHaveBeenCalled();
  });

  it('auto-routes department, updates SLA priority prediction, and submits valid ticket', async () => {
    const user = userEvent.setup();
    vi.mocked(ticketsApi.create).mockResolvedValueOnce({
      id: 'ticket-99',
      ticketNumber: 'CP-2026-0099',
      priority: 'CRITICAL',
    } as never);

    renderNewTicket();

    // Default routes to IT Services
    expect(screen.getByText('IT Services')).toBeInTheDocument();

    // Switch category to Campus Safety and urgency to URGENT -> Critical Priority & 4h SLA
    await user.selectOptions(screen.getByRole('combobox'), 'cat-safety');
    expect(screen.getAllByText('Campus Safety').length).toBeGreaterThanOrEqual(1);

    await user.click(screen.getByLabelText(/urgent \(needs quick attention\)/i));
    expect(screen.getByText('Suggested Critical Priority')).toBeInTheDocument();
    expect(screen.getByText('Target SLA: 4 hours')).toBeInTheDocument();

    await user.type(
      screen.getByPlaceholderText(/block b · computer lab/i),
      'South Hostel Main Gate'
    );
    await user.type(
      screen.getByPlaceholderText(/wi-fi drops repeatedly/i),
      'Main gate electronic lock fails to latch'
    );
    await user.type(
      screen.getByPlaceholderText(/what happened\?/i),
      'The magnetic gate latch remains open after midnight, leaving the hostel entrance unsecured.'
    );

    await user.click(screen.getByRole('button', { name: /submit report/i }));

    await waitFor(() => {
      expect(ticketsApi.create).toHaveBeenCalledWith({
        categoryId: 'cat-safety',
        location: 'South Hostel Main Gate',
        title: 'Main gate electronic lock fails to latch',
        description:
          'The magnetic gate latch remains open after midnight, leaving the hostel entrance unsecured.',
        impact: 'MANY',
        urgency: 'URGENT',
      });
      expect(refreshSummaryMock).toHaveBeenCalledTimes(1);
      expect(screen.getByText('Ticket Detail Created')).toBeInTheDocument();
    });
  });
});
