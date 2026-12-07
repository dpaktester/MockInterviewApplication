import { Link } from 'react-router-dom';
import { useAuth } from '../hooks/useAuth';

interface ShortcutCard {
  to: string;
  title: string;
  description: string;
}

/**
 * The landing page after sign-in. What it offers is derived from the
 * signed-in roles, so a recruiter never sees an authoring shortcut and a
 * candidate never sees the review queue.
 */
export default function DashboardPage() {
  const { user, hasRole } = useAuth();

  const cards: ShortcutCard[] = [];

  if (hasRole('ROLE_CANDIDATE')) {
    cards.push(
      {
        to: '/profile',
        title: 'Complete your profile',
        description:
          'Target role, experience and declared skills. The selection engine uses all three.',
      },
      {
        to: '/interviews/new',
        title: 'Start a mock interview',
        description:
          'Pick a role, duration and focus areas; the engine builds a matched question set.',
      },
      {
        to: '/interviews',
        title: 'Your interviews and results',
        description:
          'Resume an open session, or review the breakdown of a completed one.',
      },
      {
        to: '/practice',
        title: 'Coding practice',
        description:
          'Work through challenges in the editor without starting a timed interview.',
      },
      {
        to: '/questions/new',
        title: 'Contribute a question',
        description:
          'Anyone except an interviewer can propose a question. Yours goes to review first.',
      },
    );
  }

  if (hasRole('ROLE_RECRUITER')) {
    cards.push(
      {
        to: '/recruiter/queue',
        title: 'Review queue',
        description:
          'Score written and behavioural answers against the rubric and leave feedback.',
      },
      {
        to: '/recruiter/candidates',
        title: 'Candidates',
        description: 'Progress and results for candidates in your organisation.',
      },
    );
  }

  if (hasRole('ROLE_ORG_MANAGER')) {
    cards.push({
      to: '/recruiter/candidates',
      title: 'Organization candidates',
      description: 'View candidate assessment summaries for your organization.',
    });
  }

  if (hasRole('ROLE_ADMIN')) {
    cards.push(
      {
        to: '/admin',
        title: 'Platform statistics',
        description: 'Usage, question bank health and scoring throughput.',
      },
      {
        to: '/admin/questions/review',
        title: 'Question approvals',
        description: 'Approve, reject or edit submitted questions.',
      },
      {
        to: '/admin/coverage',
        title: 'Coverage report',
        description: 'Approved question counts against the per-skill targets.',
      },
    );
  }

  return (
    <div className="nrp-stack">
      <header>
        <h1>Welcome back{user ? `, ${user.fullName.split(' ')[0]}` : ''}</h1>
        {user?.organizationName ? (
          <p className="nrp-text-muted">{user.organizationName}</p>
        ) : null}
      </header>
      <section className="nrp-grid" aria-label="Shortcuts">
        {cards.map((card) => (
          <article className="nrp-card" key={card.to}>
            <h2>
              <Link to={card.to}>{card.title}</Link>
            </h2>
            <p>{card.description}</p>
          </article>
        ))}
      </section>
    </div>
  );
}
