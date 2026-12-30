-- Fills the new program page fields using only facts already stated in each program's text.
UPDATE programs SET
  audience = 'Freshers, recent graduates and career changers looking for their first IT job.',
  eligibility = 'Basic familiarity with any programming language helps. Complete beginners may need extra self-study time.',
  program_format = 'Online. Plan for 8 to 10 hours a week, including live sessions, assignments and self-study.',
  sessions_info = '8 weekly live mentorship sessions and mock interview practice with feedback.',
  outcomes = '["A standout resume and GitHub portfolio","2 guided portfolio projects","Practice for technical interviews","A clear job search plan"]'
WHERE title = 'First IT Job Program' AND audience IS NULL;
UPDATE programs SET
  audience = 'Working professionals who want a better role, a new company or a new technology area.',
  eligibility = 'Designed for people with 1 to 10 years of experience. There is a separate track for career switchers.',
  program_format = 'Online, on weekends and evenings. Expect 6 to 8 hours a week, including assignments.',
  sessions_info = 'Weekly one-on-one mentorship and 3 mock interviews.',
  outcomes = '["A list of target roles and companies","A resume and LinkedIn profile ready for recruiters","Stronger technical and HR interview answers","A 6-month career action plan"]'
WHERE title = 'Job Switch Accelerator' AND audience IS NULL;
UPDATE programs SET
  audience = 'Experienced IT professionals aiming for Staff Engineer, Tech Lead, Engineering Manager or Architect roles.',
  eligibility = 'Best suited to people with 5 or more years of experience.',
  program_format = 'Online, with one-on-one video sessions every two weeks.',
  sessions_info = '6 one-on-one mentorship sessions and 4 mock interviews.',
  outcomes = '["Practice for system design and leadership rounds","Stronger communication and presentation skills","A choice between the technical and management tracks","A promotion readiness review and action plan"]'
WHERE title = 'Career Growth Masterclass' AND audience IS NULL;
-- The refund promise the website already shows for every program
UPDATE programs SET refund_terms = '7-day money-back guarantee, counted from your first mentorship session, if you are not fully satisfied.'
WHERE refund_terms IS NULL;
