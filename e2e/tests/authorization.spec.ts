import { expect, test } from '@playwright/test';
import { accessToken, apiBaseURL, signIn } from './support/accounts';

/**
 * Unauthorized-access prevention — spec section 19, end-to-end item 8, plus
 * the answer-key protection rules of section 9.
 */
test.describe('unauthorized access is prevented', () => {
  test('sends an anonymous visitor to the login page', async ({ page }) => {
    await page.goto('/dashboard');
    await page.waitForURL(/\/login/);
  });

  test('stops a candidate reaching the administration console', async ({
    page,
  }) => {
    await signIn(page, 'candidate');
    await page.goto('/admin');
    await expect(
      page.getByRole('heading', {
        level: 1,
        name: 'You do not have access to this page',
      }),
    ).toBeVisible();
  });

  test('stops a recruiter reaching the administration console', async ({
    page,
  }) => {
    await signIn(page, 'recruiter');
    await page.goto('/admin/settings');
    await expect(
      page.getByRole('heading', {
        level: 1,
        name: 'You do not have access to this page',
      }),
    ).toBeVisible();
  });

  test('never offers a recruiter a way to author a question', async ({ page }) => {
    await signIn(page, 'recruiter');
    await expect(
      page.getByRole('link', { name: 'Write a question' }),
    ).toHaveCount(0);
    await expect(page.getByRole('link', { name: 'Question bank' })).toHaveCount(0);

    await page.goto('/questions');
    await expect(
      page.getByRole('heading', {
        level: 1,
        name: 'You do not have access to this page',
      }),
    ).toBeVisible();
  });

  test('rejects a recruiter authoring a question at the API', async ({
    request,
  }, testInfo) => {
    const base = apiBaseURL(testInfo);
    const token = await accessToken(request, base, 'recruiter');
    const auth = { Authorization: `Bearer ${token}` };

    const skills = await request.get(`${base}/api/v1/catalog/skills?size=1`, {
      headers: auth,
    });
    const primarySkillId = (await skills.json()).content[0].id as string;

    const response = await request.post(`${base}/api/v1/questions`, {
      headers: auth,
      data: {
        questionText: 'E2E: a recruiter must never be able to create this.',
        questionType: 'TRUE_FALSE',
        primarySkillId,
        difficulty: 'EASY',
        options: [
          { label: 'A', text: 'True', correct: true },
          { label: 'B', text: 'False', correct: false },
        ],
      },
    });
    expect(response.status()).toBe(403);
  });

  test('rejects a recruiter importing questions at the API', async ({
    request,
  }, testInfo) => {
    const base = apiBaseURL(testInfo);
    const token = await accessToken(request, base, 'recruiter');

    const response = await request.post(
      `${base}/api/v1/admin/questions/import?dryRun=true`,
      {
        headers: { Authorization: `Bearer ${token}` },
        multipart: {
          file: {
            name: 'questions.csv',
            mimeType: 'text/csv',
            buffer: Buffer.from('questionText\nnope\n'),
          },
        },
      },
    );
    expect(response.status()).toBe(403);
  });

  test('rejects a tampered and a missing bearer token', async ({
    request,
  }, testInfo) => {
    const base = apiBaseURL(testInfo);
    const token = await accessToken(request, base, 'candidate');

    const tampered = await request.get(`${base}/api/v1/users/me`, {
      headers: { Authorization: `Bearer ${token.slice(0, -2)}xx` },
    });
    expect(tampered.status()).toBe(401);

    const missing = await request.get(`${base}/api/v1/users/me`);
    expect(missing.status()).toBe(401);
  });

  test('hides another candidate session behind a 404', async ({
    request,
  }, testInfo) => {
    const base = apiBaseURL(testInfo);
    const token = await accessToken(request, base, 'candidate');

    // A well-formed id that belongs to nobody must look exactly like one that
    // belongs to somebody else: the API must not confirm existence.
    const response = await request.get(
      `${base}/api/v1/assessments/00000000-0000-4000-8000-000000000000`,
      { headers: { Authorization: `Bearer ${token}` } },
    );
    expect(response.status()).toBe(404);
  });
});
