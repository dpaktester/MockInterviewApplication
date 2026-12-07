import type { APIRequestContext, Page, TestInfo } from '@playwright/test';

/**
 * Demo accounts loaded by the seed migrations when NRP_SEED_DEMO_DATA=true.
 * See backend/src/main/resources/db/seed and database/seed/README.md.
 */
export const ACCOUNTS = {
  admin: { email: 'admin@nextroundprep.dev', password: 'DevAdmin!2026' },
  manager: { email: 'manager@nextroundprep.dev', password: 'DevManager!2026' },
  recruiter: {
    email: 'recruiter@nextroundprep.dev',
    password: 'DevRecruiter!2026',
  },
  candidate: {
    email: 'candidate@nextroundprep.dev',
    password: 'DevCandidate!2026',
  },
} as const;

export type AccountName = keyof typeof ACCOUNTS;

export function apiBaseURL(testInfo: TestInfo): string {
  return testInfo.config.metadata.apiBaseURL as string;
}

/** Signs in through the real form so the SPA stores its tokens itself. */
export async function signIn(page: Page, account: AccountName): Promise<void> {
  const { email, password } = ACCOUNTS[account];
  await page.goto('/login');
  await page.getByLabel('Email address').fill(email);
  await page.getByLabel('Password').fill(password);
  await page.getByRole('button', { name: 'Sign in' }).click();
  await page.waitForURL(/\/(dashboard|admin|recruiter)/);
}

/** Obtains an access token straight from the API, for direct HTTP checks. */
export async function accessToken(
  request: APIRequestContext,
  baseUrl: string,
  account: AccountName,
): Promise<string> {
  const response = await request.post(`${baseUrl}/api/v1/auth/login`, {
    data: ACCOUNTS[account],
  });
  if (!response.ok()) {
    throw new Error(
      `Login failed for ${account}: ${response.status()} ${await response.text()}`,
    );
  }
  return (await response.json()).accessToken as string;
}

/** A unique address, so a registration test can be re-run against one stack. */
export function uniqueEmail(prefix = 'e2e'): string {
  return `${prefix}-${Date.now()}-${Math.floor(Math.random() * 1_000)}@example.test`;
}
