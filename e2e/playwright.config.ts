import { defineConfig, devices } from '@playwright/test';

/**
 * Playwright configuration for Next Round Prep.
 *
 * These tests run against an already-running stack. Start it first:
 *   docker compose -f docker-compose.yml -f docker-compose.dev.yml up -d --build
 *
 * Override the targets with E2E_BASE_URL / E2E_API_BASE_URL when testing a
 * deployed environment.
 */
const baseURL = process.env.E2E_BASE_URL ?? 'http://localhost:8081';
const apiBaseURL = process.env.E2E_API_BASE_URL ?? 'http://localhost:8080';
const isCI = !!process.env.CI;

export default defineConfig({
  testDir: './tests',
  testMatch: '**/*.spec.ts',

  // A failing assessment flow is almost always a real bug, not flake, so keep
  // retries low and surface the failure.
  retries: isCI ? 1 : 0,
  workers: isCI ? 1 : undefined,
  fullyParallel: false,

  timeout: 60_000,
  expect: { timeout: 10_000 },

  forbidOnly: isCI,
  reporter: isCI
    ? [['github'], ['html', { open: 'never' }]]
    : [['list'], ['html', { open: 'never' }]],

  use: {
    baseURL,
    actionTimeout: 15_000,
    navigationTimeout: 30_000,
    trace: 'retain-on-failure',
    screenshot: 'only-on-failure',
    video: 'retain-on-failure',
    extraHTTPHeaders: {
      Accept: 'application/json, text/html',
    },
  },

  projects: [
    {
      name: 'chromium',
      use: { ...devices['Desktop Chrome'] },
    },
    {
      name: 'mobile-chrome',
      use: { ...devices['Pixel 7'] },
      // Responsive-layout checks only; the coding IDE is desktop-oriented.
      testMatch: '**/responsive.spec.ts',
    },
  ],

  // Expose the API base URL to tests that call the backend directly.
  metadata: { apiBaseURL },
});
