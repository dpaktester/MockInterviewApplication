import { expect, test } from '@playwright/test';

/**
 * Smoke tests: the stack is up, the SPA is served, and the API answers.
 * Everything else in this suite assumes these pass.
 */
test.describe('smoke', () => {
  test('serves the landing page', async ({ page }) => {
    await page.goto('/');
    await expect(
      page.getByRole('heading', { level: 1, name: 'Next Round Prep' }),
    ).toBeVisible();
  });

  test('serves the SPA fallback for a client-side route', async ({ page }) => {
    const response = await page.goto('/login');
    expect(response?.status()).toBe(200);
    await expect(page.locator('#root')).not.toBeEmpty();
  });

  test('exposes a frontend health endpoint', async ({ request }) => {
    const response = await request.get('/healthz');
    expect(response.ok()).toBeTruthy();
    expect((await response.text()).trim()).toBe('ok');
  });

  test('backend reports readiness', async ({ request }, testInfo) => {
    const apiBaseURL = testInfo.config.metadata.apiBaseURL as string;
    const response = await request.get(`${apiBaseURL}/actuator/health/readiness`);
    expect(response.ok()).toBeTruthy();
    expect((await response.json()).status).toBe('UP');
  });

  test('rejects an unauthenticated request to a protected endpoint', async ({
    request,
  }, testInfo) => {
    const apiBaseURL = testInfo.config.metadata.apiBaseURL as string;
    const response = await request.get(`${apiBaseURL}/api/v1/users/me`);
    expect(response.status()).toBe(401);
  });
});
