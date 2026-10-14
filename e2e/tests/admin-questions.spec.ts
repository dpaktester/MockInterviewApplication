import { expect, test } from '@playwright/test';
import { accessToken, apiBaseURL, signIn } from './support/accounts';

/**
 * Administrator question management — spec section 19, end-to-end item 7.
 */
test.describe('administrator question management', () => {
  test('browses the full question bank with its filters', async ({ page }) => {
    await signIn(page, 'admin');
    await page.getByRole('link', { name: 'Question bank' }).click();
    await page.waitForURL('**/admin/questions');

    await page.getByLabel('Review status').selectOption('APPROVED');
    await expect(page.getByRole('table')).toBeVisible();
  });

  test('opens the review queue', async ({ page }) => {
    await signIn(page, 'admin');
    await page.goto('/admin/questions/review');
    await expect(
      page.getByRole('heading', { level: 1, name: 'Question review' }),
    ).toBeVisible();
  });

  test('refuses to reject a question without a reason', async ({ page }) => {
    await signIn(page, 'admin');
    await page.goto('/admin/questions/review');

    const reject = page.getByRole('button', { name: 'Reject' }).first();
    if ((await reject.count()) === 0) {
      test.skip(true, 'The review queue is empty on this stack.');
    }
    await expect(reject).toBeDisabled();
  });

  test('validates an import file without saving anything', async ({ page }) => {
    await signIn(page, 'admin');
    await page.goto('/admin/import');

    await expect(
      page.getByLabel('Validate only — do not save anything'),
    ).toBeChecked();

    await page.getByLabel('Question file').setInputFiles({
      name: 'invalid.csv',
      mimeType: 'text/csv',
      buffer: Buffer.from('not,a,valid,header\n1,2,3,4\n'),
    });
    await page.getByRole('button', { name: 'Validate the file' }).click();

    await expect(page.getByText(/Rejected|rows/i).first()).toBeVisible();
  });

  test('a candidate-authored question needs approval before it is served', async ({
    request,
  }, testInfo) => {
    const base = apiBaseURL(testInfo);
    const token = await accessToken(request, base, 'candidate');
    const auth = { Authorization: `Bearer ${token}` };

    const skills = await request.get(`${base}/api/v1/catalog/skills?size=1`, {
      headers: auth,
    });
    expect(skills.ok()).toBeTruthy();
    const primarySkillId = (await skills.json()).content[0].id as string;

    const created = await request.post(`${base}/api/v1/questions`, {
      headers: auth,
      data: {
        questionText: 'E2E: the sky is blue on a clear day. True or false?',
        questionType: 'TRUE_FALSE',
        primarySkillId,
        difficulty: 'EASY',
        options: [
          { label: 'A', text: 'True', correct: true },
          { label: 'B', text: 'False', correct: false },
        ],
      },
    });
    expect(created.status()).toBe(201);
    expect((await created.json()).reviewStatus).toBe('DRAFT');
  });
});
