INSERT INTO programs (title, category, description, price, currency, duration_in_weeks, deliverables, faqs, direct_enrollment_enabled, published, created_at, updated_at)
VALUES
(
    'First IT Job Program',
    'FIRST_IT_JOB',
    'Kickstart your IT career with our comprehensive 8-week program designed for freshers and career changers. This hands-on program covers everything you need to land your first IT job — from building a standout resume and GitHub portfolio to cracking technical interviews. You will work on real-world projects, receive personalised feedback from industry mentors, and gain the confidence to navigate the job market successfully. Whether you are a recent graduate or switching from a non-tech background, this program gives you a structured path to your first offer letter.',
    4999.00,
    'INR',
    8,
    '["Professional resume and LinkedIn profile review", "2 guided portfolio projects (web app + API)", "Weekly live mentorship sessions (8 sessions)", "Technical interview preparation — DSA fundamentals and system design basics", "Mock interview with detailed feedback", "Job search strategy and application tracker", "Private community access for peer support", "Certificate of completion"]',
    '[{"question": "Do I need prior coding experience?", "answer": "Basic familiarity with any programming language is helpful, but we start from fundamentals and build up. Complete beginners may need to invest extra self-study time."}, {"question": "What technologies will be covered?", "answer": "The program focuses on Java/Python fundamentals, REST APIs, Git & GitHub, SQL basics, and deployment essentials."}, {"question": "Will I get a job guarantee?", "answer": "We do not offer a job guarantee, but our structured approach, mentor guidance, and mock interviews have helped over 80% of past participants land interviews within 3 months of completion."}, {"question": "What is the time commitment per week?", "answer": "Plan for 8–10 hours per week, including live sessions, assignments, and self-study."}]',
    true,
    true,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
),
(
    'Job Switch Accelerator',
    'JOB_SWITCH',
    'Ready to make your next career move? The Job Switch Accelerator is a focused 10-week program for working professionals who want to transition to a better role, a higher package, or a new technology domain. We help you identify target roles, revamp your resume for ATS and recruiter appeal, sharpen your technical and behavioural interview skills, and build a strategic career plan. With weekly one-on-one mentorship sessions and realistic mock interviews, you will approach your job switch with clarity and confidence.',
    7999.00,
    'INR',
    10,
    '["In-depth resume overhaul and optimisation for ATS", "LinkedIn profile transformation and networking strategy", "Target role identification and company shortlisting", "Technical interview deep-dive — DSA, system design, and domain-specific prep", "3 mock interviews with industry professionals", "Behavioural and HR interview coaching (STAR method)", "Salary negotiation and offer evaluation guidance", "Career roadmap document with 6-month action plan", "Private Slack community for ongoing support"]',
    '[{"question": "I have 3 years of experience. Is this program right for me?", "answer": "Absolutely. This program is designed for professionals with 1–10 years of experience looking to level up or switch domains."}, {"question": "Can I do this while working full-time?", "answer": "Yes. Sessions are held on weekends and evenings. Expect 6–8 hours per week including assignments."}, {"question": "What if I want to switch from non-tech to tech?", "answer": "We have a tailored track for career switchers that includes foundational technical skill-building alongside interview preparation."}, {"question": "Do you help with international job applications?", "answer": "Our primary focus is the Indian job market, but the resume and interview skills are universally applicable. We can provide guidance on international applications on request."}]',
    true,
    true,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
),
(
    'Career Growth Masterclass',
    'CAREER_GROWTH',
    'Designed for mid-to-senior IT professionals who want to accelerate their career trajectory, the Career Growth Masterclass is an intensive 12-week program that goes beyond job hunting. You will work on advanced technical interview preparation (system design, architecture, and leadership rounds), develop executive communication skills, learn how to navigate promotions and role transitions within your organisation, and receive personalised one-on-one mentorship from senior tech leaders. This program is ideal if you are targeting Staff Engineer, Tech Lead, Engineering Manager, or Architect roles.',
    12999.00,
    'INR',
    12,
    '["Advanced system design and architecture interview prep", "Leadership and behavioural round coaching", "Executive communication and presentation skills workshop", "Personal brand building — conference talks, blog, open source", "4 mock interviews with senior industry leaders", "One-on-one bi-weekly mentorship sessions (6 sessions)", "Role progression strategy — IC vs Management track guidance", "Promotion readiness assessment and action plan", "Networking introductions to senior professionals", "Lifetime access to alumni community and resources"]',
    '[{"question": "What experience level is this program for?", "answer": "This program is best suited for professionals with 5+ years of experience who are targeting senior, staff, lead, or management positions."}, {"question": "I am already a Tech Lead. Will I still benefit?", "answer": "Yes. Many of our participants are existing leads or senior engineers looking to break into Staff/Principal Engineer or Engineering Manager roles. The mentorship and mock interviews are tailored to your level."}, {"question": "How is this different from the Job Switch Accelerator?", "answer": "The Job Switch Accelerator focuses on transitioning roles and companies, while the Career Growth Masterclass focuses on upward mobility — advanced interviews, leadership skills, and strategic career planning at the senior level."}, {"question": "What is the format of mentorship sessions?", "answer": "You will be matched with a senior tech leader (10+ years experience) for bi-weekly one-on-one video sessions. These are personalised to your career goals and challenges."}]',
    false,
    true,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
);
