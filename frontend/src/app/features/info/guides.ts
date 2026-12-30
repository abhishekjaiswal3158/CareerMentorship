export interface Guide {
  slug: string;
  title: string;
  summary: string;
  sections: { heading: string; text?: string; list?: string[] }[];
}

export const GUIDES: Guide[] = [
  {
    slug: 'first-it-job-resume',
    title: 'How to write a resume for your first IT job',
    summary: 'What to put on the page when you have projects but no work experience.',
    sections: [
      { heading: 'Lead with projects', text: 'Without a job history, your projects are your experience. Put them above education and give each one two or three lines.', list: ['What it does, in one plain sentence', 'What you built yourself, and with which tools', 'A result someone can check, such as a live link or code on GitHub'] },
      { heading: 'Match the job post', text: 'Read the post and underline the skills it repeats. If you truly have a skill, use the same word for it. If you do not, leave it out, because every line can become an interview question.' },
      { heading: 'Keep the layout simple', list: ['One page, one column, normal headings', 'No tables, icons or skill bars, which some hiring software cannot read', 'Save as a PDF with text you can select'] },
      { heading: 'Before you send it', text: 'Read it aloud once, open every link, and ask someone to tell you what job they think you want. If they cannot say, make your target role clearer at the top.' }
    ]
  },
  {
    slug: 'support-to-developer',
    title: 'Moving from IT support to a developer role',
    summary: 'Turn the work you already do into proof that you can build software.',
    sections: [
      { heading: 'Start inside your current job', text: 'Look for a task you repeat every week and write a small script for it. A tool your own team uses says more than a course certificate.' },
      { heading: 'Pick one path', text: 'Choose one language and one kind of role, such as Java backend or test automation. Learn it well enough to build something small from start to finish before adding more.' },
      { heading: 'Rewrite your support work', text: 'Support shows skills that developers need. Describe it that way, using only facts that are true for you.', list: ['Finding the cause of a problem, not only closing the ticket', 'Reading logs and writing database queries', 'Explaining a fix clearly to people who are not technical'] },
      { heading: 'Ask for a bridge', text: 'Talk to your manager about bug fixes, internal tools or testing. An internal move is often easier than a new company, because people already trust you.' }
    ]
  },
  {
    slug: 'prepare-mock-interview',
    title: 'How to get the most from a mock interview',
    summary: 'Prepare, take the feedback, and improve before the real one.',
    sections: [
      { heading: 'The week before', list: ['Send the mentor your resume and a real job post', 'Prepare a one-minute introduction', 'Pick two projects you can explain in depth, including what went wrong'] },
      { heading: 'During the interview', text: 'Treat it as real. Keep your camera on, think aloud and do not look up answers. When you are stuck, say what you know and what you would try next.' },
      { heading: 'For experience questions', text: 'Use four steps: the situation, your task, what you did, and the result. Spend most of the time on what you did.' },
      { heading: 'After it', text: 'Write down the three weakest answers the same day. Fix those first, then book the next one. Repeating interviews without fixing anything only repeats the mistakes.' }
    ]
  },
  {
    slug: 'linkedin-for-it',
    title: 'Set up a LinkedIn profile recruiters can find',
    summary: 'Small changes to your headline, summary and skills that make your profile clear.',
    sections: [
      { heading: 'Headline', text: 'Say the role you want and your main skills, for example "Java Developer, Spring Boot, SQL". Avoid only writing "Looking for opportunities", because nobody searches for that.' },
      { heading: 'About', text: 'Write four or five short lines: what you do, what you have built, which tools you use and what you are looking for.' },
      { heading: 'Experience and skills', list: ['Use the same job titles and dates as your resume', 'Add links to projects or code', 'List the skills your target jobs ask for, if you have them'] },
      { heading: 'Contacting people', text: 'Send short personal messages. Mention the role, one reason you fit, and one clear question. Follow up once after a week, then move on.' }
    ]
  }
];
