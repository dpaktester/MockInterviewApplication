import { render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { describe, expect, it } from 'vitest';
import App from '../App';

function renderAt(path: string) {
  return render(
    <MemoryRouter initialEntries={[path]}>
      <App />
    </MemoryRouter>,
  );
}

describe('App shell', () => {
  it('renders the landing page at the root route', () => {
    renderAt('/');
    expect(
      screen.getByRole('heading', { level: 1, name: 'Next Round Prep' }),
    ).toBeInTheDocument();
  });

  it('exposes a skip link for keyboard users', () => {
    renderAt('/');
    expect(
      screen.getByRole('link', { name: 'Skip to main content' }),
    ).toHaveAttribute('href', '#main-content');
  });

  it('renders a not-found page for unknown routes', () => {
    renderAt('/this-route-does-not-exist');
    expect(
      screen.getByRole('heading', { level: 1, name: 'Page not found' }),
    ).toBeInTheDocument();
  });
});
