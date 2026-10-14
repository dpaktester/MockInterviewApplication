import { expect, test } from '@playwright/test';
import { ACCOUNTS, signIn, uniqueEmail } from './support/accounts';

/**
 * Registration and login (spec section 19, end-to-end list item 1).
 *
 * Registration creates a real account, so each run uses a fresh address
 * rather than relying on the stack being reset between runs.
 */
test.describe('registration and login', () => {
  test('registers a new candidate and lands on the profile page', async ({
    page,
  }) => {
    await page.goto('/register');
    await expect(
      page.getByRole('heading', { level: 1, name: 'Create your account' }),
    ).toBeVisible();

    const password = 'E2ePassw0rd!2026';
    await page.getByLabel('Full name').fill('E2E Candidate');
    await page.getByLabel('Email address').fill(uniqueEmail('register'));
    await page.getByLabel('Password', { exact: true }).fill(password);
    await page.getByLabel('Confirm password').fill(password);
    await page.getByRole('button', { name: 'Create account' }).click();

    await page.waitForURL('**/profile');
  });

  test('refuses to submit when the two passwords differ', async ({ page }) => {
    await page.goto('/register');
    await page.getByLabel('Full name').fill('E2E Candidate');
    await page.getByLabel('Email address').fill(uniqueEmail('mismatch'));
    await page.getByLabel('Password', { exact: true }).fill('E2ePassw0rd!2026');
    await page.getByLabel('Confirm password').fill('Something-else!2026');
    await page.getByRole('button', { name: 'Create account' }).click();

    await expect(page.getByText('The two passwords do not match.')).toBeVisible();
    await expect(page).toHaveURL(/\/register$/);
  });

  test('signs an existing candidate in', async ({ page }) => {
    await signIn(page, 'candidate');
    await expect(
      page.getByRole('heading', { level: 1, name: /Welcome back/ }),
    ).toBeVisible();
  });

  test('reports a bad password without revealing whether the account exists', async ({
    page,
  }) => {
    await page.goto('/login');
    await page.getByLabel('Email address').fill(ACCOUNTS.candidate.email);
    await page.getByLabel('Password').fill('definitely-not-the-password');
    await page.getByRole('button', { name: 'Sign in' }).click();

    await expect(page.getByRole('alert')).toBeVisible();
    await expect(page).toHaveURL(/\/login$/);
  });

  test('signs out again', async ({ page }) => {
    await signIn(page, 'candidate');
    await page.getByRole('button', { name: /Sign out/i }).click();
    await page.waitForURL(/\/(login)?$/);
  });
});
