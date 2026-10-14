import { expect, test } from '@playwright/test';
import { signIn } from './support/accounts';

/**
 * Candidate onboarding, interview configuration, the objective assessment,
 * the coding IDE, submission and the result dashboard — spec section 19,
 * end-to-end list items 2 to 6.
 *
 * The whole journey is one serial test: each step depends on the session
 * created by the previous one.
 */
test.describe.configure({ mode: 'serial' });

test.describe('candidate interview journey', () => {
  test('completes onboarding on the profile page', async ({ page }) => {
    await signIn(page, 'candidate');
    await page.goto('/profile');
    await expect(
      page.getByRole('heading', { level: 1, name: 'Your profile' }),
    ).toBeVisible();

    await page.getByLabel('Headline').fill('Automation engineer');
    await page.getByLabel('Years of experience').fill('4');
    await page.getByRole('button', { name: 'Save profile' }).click();

    await expect(page.getByRole('status').or(page.getByRole('alert'))).toBeVisible();
  });

  test('configures, runs and submits an interview, then reads the result', async ({
    page,
  }) => {
    await signIn(page, 'candidate');

    // --- configuration ----------------------------------------------------
    await page.goto('/interviews/new');
    await expect(
      page.getByRole('heading', { level: 1, name: 'Start a mock interview' }),
    ).toBeVisible();

    const family = page.getByLabel('Job family');
    await family.selectOption({ index: 1 });
    const role = page.getByLabel('Role');
    await expect(role.locator('option')).not.toHaveCount(0);
    await role.selectOption({ index: 1 });
    await page.getByRole('button', { name: 'Continue' }).click();

    // Skills step: take whatever the role suggests.
    await page.getByRole('button', { name: 'Continue' }).click();

    // Format step.
    await page.getByLabel('Duration').selectOption({ index: 0 });
    await page.getByRole('button', { name: 'Continue' }).click();

    await expect(
      page.getByRole('heading', { level: 2, name: 'Ready to start' }),
    ).toBeVisible();
    await page.getByRole('button', { name: 'Create interview' }).click();

    await page.waitForURL(/\/interviews\/[0-9a-f-]{36}$/);
    const sessionUrl = page.url();

    // --- objective assessment --------------------------------------------
    await page.getByRole('button', { name: 'Start the interview' }).click();
    await expect(
      page.getByRole('navigation', { name: 'Question navigation' }),
    ).toBeVisible();

    // Answer the first question when it is a choice question, then walk on.
    const firstChoice = page.getByRole('radio').first();
    if (await firstChoice.isVisible().catch(() => false)) {
      await firstChoice.check();
    }
    await page.getByRole('button', { name: 'Flag for review' }).click();
    await page.getByRole('button', { name: 'Unflag' }).click();
    await page.getByRole('button', { name: 'Next' }).click();

    // --- submission -------------------------------------------------------
    await page.getByRole('button', { name: 'Review & submit' }).click();
    await expect(
      page.getByRole('heading', { level: 1, name: 'Review before you submit' }),
    ).toBeVisible();
    await page.getByRole('button', { name: 'Submit interview' }).click();
    await page.getByRole('button', { name: 'Yes, submit now' }).click();

    // --- result dashboard -------------------------------------------------
    await page.waitForURL(/\/results\/[0-9a-f-]{36}$/);
    await expect(page.getByRole('heading', { level: 2, name: 'Skills' })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Export CSV' })).toBeVisible();

    // A submitted session is read-only: reopening the runner must not allow
    // further answering.
    await page.goto(sessionUrl);
    await expect(
      page.getByRole('button', { name: 'Start the interview' }),
    ).toHaveCount(0);
  });

  test('lists the finished interview and its result', async ({ page }) => {
    await signIn(page, 'candidate');
    await page.goto('/interviews');
    await expect(page.getByRole('table')).toBeVisible();

    await page.goto('/progress');
    await expect(
      page.getByRole('heading', { level: 1, name: /progress/i }),
    ).toBeVisible();
  });
});

/**
 * The coding IDE. Skipped unless the isolated runner is configured, because
 * Run/Submit deliberately returns "execution runner not configured" when
 * NRP_RUNNER_ENABLED=false.
 */
test.describe('coding workspace', () => {
  test.skip(
    !process.env.E2E_RUNNER_ENABLED,
    'Set E2E_RUNNER_ENABLED=1 when the Judge0 runner is up.',
  );

  test('runs sample tests from the editor', async ({ page }) => {
    await signIn(page, 'candidate');
    await page.goto('/practice');
    await page.getByRole('button', { name: /Start practice/i }).click();
    await page.waitForURL(/\/interviews\/[0-9a-f-]{36}$/);
    await page.getByRole('button', { name: 'Start the interview' }).click();

    const runButton = page.getByRole('button', { name: 'Run samples' });
    await expect(runButton).toBeVisible();
    await runButton.click();
    await expect(page.getByText(/passed|failed/i).first()).toBeVisible();
  });
});
