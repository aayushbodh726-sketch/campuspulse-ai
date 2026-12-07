import { CampusFaq } from '../types';

export const CAMPUS_FAQS: CampusFaq[] = [
  {
    id: 'faq-1',
    question: 'How do I report a campus issue?',
    answer:
      'Open "Report an issue" from the sidebar, choose a category and location, describe the problem clearly, and submit. Keep your ticket number (e.g. CP-1001) to follow progress in real-time.',
    category: 'Getting started',
  },
  {
    id: 'faq-2',
    question: 'What details should I include in a report?',
    answer:
      'Include a concise title, exact campus location (building, floor, lab or room number), what happened, and who or what is affected. Do not include passwords, government identifiers, or sensitive private information.',
    category: 'Tickets',
  },
  {
    id: 'faq-3',
    question: 'How is ticket priority calculated?',
    answer:
      'CampusPulse suggests priority using explainable rules based on issue category, urgency, and affected student impact. For example, urgent safety issues trigger Critical priority with a 4-hour SLA. Staff can review and adjust suggestions as needed.',
    category: 'Tickets',
  },
  {
    id: 'faq-4',
    question: 'What does "in progress" mean?',
    answer:
      'The responsible campus department (such as IT Services or Facilities) has acknowledged the report, assigned technicians, and actively started work on the resolution.',
    category: 'Tickets',
  },
  {
    id: 'faq-5',
    question: 'What departments handle which issues?',
    answer:
      'IT Services handles Wi-Fi, computer labs, and networking; Facilities & Maintenance handles classroom equipment, lighting, and hostel repairs; Housekeeping manages cleanliness and sanitation; Campus Administration oversees safety and general campus policies.',
    category: 'Routing',
  },
  {
    id: 'faq-6',
    question: 'How does recurring pattern detection work?',
    answer:
      'CampusPulse analyzes reports within a 90-day window. When multiple reports share both the same category and physical location, our intelligence engine flags it as a recurring issue signal to encourage permanent structural fixes.',
    category: 'Intelligence',
  },
];
