import { screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import App from '../App';
import { renderWithProviders, fakeUser, withRoles } from './testUtils';

describe('App shell', () => {
  it('renders the landing page at the root route', () => {
    renderWithProviders(<App />, { route: '/' });
    expect(
      screen.getByRole('heading', { level: 1, name: 'Next Round Prep' }),
    ).toBeInTheDocument();
  });

  it('exposes a skip link for keyboard users', () => {
    renderWithProviders(<App />, { route: '/' });
    expect(
      screen.getByRole('link', { name: 'Skip to main content' }),
    ).toHaveAttribute('href', '#main-content');
  });

  it('renders a not-found page for unknown routes', () => {
    renderWithProviders(<App />, { route: '/this-route-does-not-exist' });
    expect(
      screen.getByRole('heading', { level: 1, name: 'Page not found' }),
    ).toBeInTheDocument();
  });

  it('sends an anonymous visitor from a protected route to sign in', () => {
    renderWithProviders(<App />, { route: '/dashboard' });
    expect(
      screen.getByRole('heading', { level: 1, name: 'Sign in' }),
    ).toBeInTheDocument();
  });

  it('shows the dashboard to a signed-in candidate', () => {
    renderWithProviders(<App />, { route: '/dashboard', user: fakeUser() });
    expect(
      screen.getByRole('heading', { level: 1, name: /Welcome back, Casey/ }),
    ).toBeInTheDocument();
  });
});

describe('role-aware navigation', () => {
  it('offers a candidate a way to contribute a question', () => {
    renderWithProviders(<App />, { route: '/dashboard', user: fakeUser() });
    expect(
      screen.getByRole('link', { name: 'Write a question' }),
    ).toBeInTheDocument();
  });

  it('never offers the question bank to an interviewer', () => {
    // The specification forbids the recruiter/interviewer role from authoring
    // questions. The server enforces it; this asserts the UI does not even
    // suggest it.
    renderWithProviders(<App />, {
      route: '/dashboard',
      user: withRoles('ROLE_RECRUITER'),
    });
    expect(screen.queryByRole('link', { name: 'Question bank' })).toBeNull();
    expect(screen.queryByRole('link', { name: 'Write a question' })).toBeNull();
    expect(
      screen.queryByRole('link', { name: /Contribute a question/ }),
    ).toBeNull();
    // Both the sidebar and the dashboard shortcut link to it.
    expect(
      screen.getAllByRole('link', { name: 'Review queue' }).length,
    ).toBeGreaterThan(0);
  });

  it('shows administration only to an administrator', () => {
    renderWithProviders(<App />, {
      route: '/dashboard',
      user: withRoles('ROLE_ADMIN'),
    });
    expect(
      screen.getByRole('link', { name: 'Administration' }),
    ).toBeInTheDocument();
    expect(screen.queryByRole('link', { name: 'Review queue' })).toBeNull();
  });
});
