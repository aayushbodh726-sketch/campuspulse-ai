import { describe, expect, it } from 'vitest';
import {
  getAllowedTransitionsForRole,
  getDeadlineHours,
  suggestPriority,
} from '../services/ticketPolicy';

describe('ticketPolicy', () => {
  it('assigns CRITICAL priority with 4h SLA for urgent campus safety reports', () => {
    const priority = suggestPriority('campus-safety', 'INDIVIDUAL', 'URGENT');
    expect(priority).toBe('CRITICAL');
    expect(getDeadlineHours(priority)).toBe(4);
  });

  it('assigns HIGH, MEDIUM, and LOW priorities deterministically with matching SLA hours', () => {
    expect(suggestPriority('it-wifi', 'MANY', 'ROUTINE')).toBe('HIGH');
    expect(getDeadlineHours('HIGH')).toBe(24);

    expect(suggestPriority('it-wifi', 'INDIVIDUAL', 'SOON')).toBe('MEDIUM');
    expect(getDeadlineHours('MEDIUM')).toBe(72);

    expect(suggestPriority('it-wifi', 'INDIVIDUAL', 'ROUTINE')).toBe('LOW');
    expect(getDeadlineHours('LOW')).toBe(120);
  });

  it('enforces role-based status transitions matching backend workflow policy', () => {
    expect(getAllowedTransitionsForRole('SUBMITTED', 'STUDENT')).toEqual(['CANCELLED']);
    expect(getAllowedTransitionsForRole('RESOLVED', 'STUDENT')).toEqual(['CLOSED', 'REOPENED']);
    expect(getAllowedTransitionsForRole('ACKNOWLEDGED', 'STAFF')).toEqual([
      'IN_PROGRESS',
      'CANCELLED',
    ]);
    expect(getAllowedTransitionsForRole('RESOLVED', 'STAFF')).toEqual([
      'CLOSED',
      'REOPENED',
    ]);
    expect(getAllowedTransitionsForRole('SUBMITTED', 'ADMIN')).toEqual([
      'ACKNOWLEDGED',
      'IN_PROGRESS',
      'CANCELLED',
    ]);
  });
});
