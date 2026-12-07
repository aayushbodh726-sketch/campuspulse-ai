-- Phase 3 Reference Data Migration
-- Seeds core campus departments, category-to-department mappings, and verified FAQs.
-- Note: User accounts are never hardcoded with plaintext passwords here.

INSERT INTO departments (name, slug, description)
VALUES
    ('IT Services', 'it-services', 'Campus Wi-Fi, networking, computer labs, and software infrastructure.'),
    ('Facilities & Maintenance', 'facilities', 'Classroom AV equipment, electrical, plumbing, and hostel repairs.'),
    ('Housekeeping', 'housekeeping', 'Campus cleanliness, sanitation, and waste management.'),
    ('Campus Administration', 'administration', 'Campus safety, security coordination, and student services.')
ON CONFLICT (slug) DO NOTHING;

INSERT INTO categories (name, slug, department_id)
SELECT 'IT & Wi-Fi', 'it-wifi', id FROM departments WHERE slug = 'it-services'
ON CONFLICT (slug) DO NOTHING;

INSERT INTO categories (name, slug, department_id)
SELECT 'Classroom Equipment', 'classroom-equipment', id FROM departments WHERE slug = 'facilities'
ON CONFLICT (slug) DO NOTHING;

INSERT INTO categories (name, slug, department_id)
SELECT 'Hostel Maintenance', 'hostel-maintenance', id FROM departments WHERE slug = 'facilities'
ON CONFLICT (slug) DO NOTHING;

INSERT INTO categories (name, slug, department_id)
SELECT 'Cleanliness & Sanitation', 'cleanliness', id FROM departments WHERE slug = 'housekeeping'
ON CONFLICT (slug) DO NOTHING;

INSERT INTO categories (name, slug, department_id)
SELECT 'Campus Safety', 'campus-safety', id FROM departments WHERE slug = 'administration'
ON CONFLICT (slug) DO NOTHING;

INSERT INTO categories (name, slug, department_id)
SELECT 'Other Campus Service', 'other-service', id FROM departments WHERE slug = 'administration'
ON CONFLICT (slug) DO NOTHING;

INSERT INTO campus_faqs (question, answer, category)
VALUES
    (
        'How do I report a campus issue?',
        'Open "Report an issue" from the sidebar, choose a category and location, describe the problem clearly, and submit. Keep your ticket number (e.g. CP-1001) to follow progress in real time.',
        'Getting started'
    ),
    (
        'What details should I include in a report?',
        'Include a concise title, exact campus location (building, floor, lab or room number), what happened, and who or what is affected. Do not include passwords, government identifiers, or sensitive private information.',
        'Tickets'
    ),
    (
        'How is ticket priority calculated?',
        'CampusPulse suggests priority using explainable rules based on issue category, urgency, and affected student impact. Urgent safety issues trigger Critical priority with a 4-hour SLA. Staff can review and verify suggested priorities.',
        'Tickets'
    ),
    (
        'What does "in progress" mean?',
        'The responsible campus department (such as IT Services or Facilities) has acknowledged the report, assigned staff, and actively started work on the resolution.',
        'Tickets'
    ),
    (
        'What departments handle which issues?',
        'IT Services handles Wi-Fi, computer labs, and networking; Facilities & Maintenance handles classroom equipment, electricity, and hostel repairs; Housekeeping manages cleanliness and sanitation; Campus Administration oversees campus safety and general services.',
        'Routing'
    ),
    (
        'How does recurring pattern detection work?',
        'CampusPulse analyzes reports within a 90-day window. When multiple reports share both the same category and physical location, the intelligence engine flags it as a recurring issue signal to encourage permanent structural fixes.',
        'Intelligence'
    )
ON CONFLICT (question) DO NOTHING;
