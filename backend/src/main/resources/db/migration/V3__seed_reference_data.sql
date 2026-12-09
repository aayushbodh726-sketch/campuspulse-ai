-- Phase 3 Reference Data Migration
-- Seeds core campus departments, category-to-department mappings, and verified FAQs.
-- Note: User accounts are never hardcoded with plaintext passwords here.

INSERT INTO departments (name, slug, description)
SELECT 'IT Services', 'it-services', 'Campus Wi-Fi, networking, computer labs, and software infrastructure.'
WHERE NOT EXISTS (SELECT 1 FROM departments WHERE slug = 'it-services');

INSERT INTO departments (name, slug, description)
SELECT 'Facilities & Maintenance', 'facilities', 'Classroom AV equipment, electrical, plumbing, and hostel repairs.'
WHERE NOT EXISTS (SELECT 1 FROM departments WHERE slug = 'facilities');

INSERT INTO departments (name, slug, description)
SELECT 'Housekeeping', 'housekeeping', 'Campus cleanliness, sanitation, and waste management.'
WHERE NOT EXISTS (SELECT 1 FROM departments WHERE slug = 'housekeeping');

INSERT INTO departments (name, slug, description)
SELECT 'Campus Administration', 'administration', 'Campus safety, security coordination, and student services.'
WHERE NOT EXISTS (SELECT 1 FROM departments WHERE slug = 'administration');

INSERT INTO categories (name, slug, department_id)
SELECT 'IT & Wi-Fi', 'it-wifi', id
FROM departments
WHERE slug = 'it-services'
  AND NOT EXISTS (SELECT 1 FROM categories WHERE slug = 'it-wifi');

INSERT INTO categories (name, slug, department_id)
SELECT 'Classroom Equipment', 'classroom-equipment', id
FROM departments
WHERE slug = 'facilities'
  AND NOT EXISTS (SELECT 1 FROM categories WHERE slug = 'classroom-equipment');

INSERT INTO categories (name, slug, department_id)
SELECT 'Hostel Maintenance', 'hostel-maintenance', id
FROM departments
WHERE slug = 'facilities'
  AND NOT EXISTS (SELECT 1 FROM categories WHERE slug = 'hostel-maintenance');

INSERT INTO categories (name, slug, department_id)
SELECT 'Cleanliness & Sanitation', 'cleanliness', id
FROM departments
WHERE slug = 'housekeeping'
  AND NOT EXISTS (SELECT 1 FROM categories WHERE slug = 'cleanliness');

INSERT INTO categories (name, slug, department_id)
SELECT 'Campus Safety', 'campus-safety', id
FROM departments
WHERE slug = 'administration'
  AND NOT EXISTS (SELECT 1 FROM categories WHERE slug = 'campus-safety');

INSERT INTO categories (name, slug, department_id)
SELECT 'Other Campus Service', 'other-service', id
FROM departments
WHERE slug = 'administration'
  AND NOT EXISTS (SELECT 1 FROM categories WHERE slug = 'other-service');

INSERT INTO campus_faqs (question, answer, category)
SELECT
    'How do I report a campus issue?',
    'Open "Report an issue" from the sidebar, choose a category and location, describe the problem clearly, and submit. Keep your ticket number (e.g. CP-1001) to follow progress in real time.',
    'Getting started'
WHERE NOT EXISTS (SELECT 1 FROM campus_faqs WHERE question = 'How do I report a campus issue?');

INSERT INTO campus_faqs (question, answer, category)
SELECT
    'What details should I include in a report?',
    'Include a concise title, exact campus location (building, floor, lab or room number), what happened, and who or what is affected. Do not include passwords, government identifiers, or sensitive private information.',
    'Tickets'
WHERE NOT EXISTS (SELECT 1 FROM campus_faqs WHERE question = 'What details should I include in a report?');

INSERT INTO campus_faqs (question, answer, category)
SELECT
    'How is ticket priority calculated?',
    'CampusPulse suggests priority using explainable rules based on issue category, urgency, and affected student impact. Urgent safety issues trigger Critical priority with a 4-hour SLA. Staff can review and verify suggested priorities.',
    'Tickets'
WHERE NOT EXISTS (SELECT 1 FROM campus_faqs WHERE question = 'How is ticket priority calculated?');

INSERT INTO campus_faqs (question, answer, category)
SELECT
    'What does "in progress" mean?',
    'The responsible campus department (such as IT Services or Facilities) has acknowledged the report, assigned staff, and actively started work on the resolution.',
    'Tickets'
WHERE NOT EXISTS (SELECT 1 FROM campus_faqs WHERE question = 'What does "in progress" mean?');

INSERT INTO campus_faqs (question, answer, category)
SELECT
    'What departments handle which issues?',
    'IT Services handles Wi-Fi, computer labs, and networking; Facilities & Maintenance handles classroom equipment, electricity, and hostel repairs; Housekeeping manages cleanliness and sanitation; Campus Administration oversees campus safety and general services.',
    'Routing'
WHERE NOT EXISTS (SELECT 1 FROM campus_faqs WHERE question = 'What departments handle which issues?');

INSERT INTO campus_faqs (question, answer, category)
SELECT
    'How does recurring pattern detection work?',
    'CampusPulse analyzes reports within a 90-day window. When multiple reports share both the same category and physical location, the intelligence engine flags it as a recurring issue signal to encourage permanent structural fixes.',
    'Intelligence'
WHERE NOT EXISTS (SELECT 1 FROM campus_faqs WHERE question = 'How does recurring pattern detection work?');
