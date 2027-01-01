import { expect, test } from '@playwright/test';

const visit = './visits/0195f000-0000-7000-8000-000000004000';

test.beforeEach(async ({ context }) => {
  await context.addCookies([
    { name: 'mock_persona', value: 'dr.vijay', url: 'http://localhost:4173' },
    { name: 'mock_real', value: '1', url: 'http://localhost:4173' },
  ]);
});

test('staff switch one tab to test patients: marked on the screen and on paper, other tabs stay real', async ({ page, context }) => {
  await page.goto('./');
  await expect(page.getByText('made-up patients only')).toHaveCount(0);
  await page.getByRole('button', { name: 'Account menu' }).click();
  await page.getByRole('menuitem', { name: 'Practise with test patients' }).click();
  await expect(page.getByText('made-up patients only')).toBeVisible();

  await page.goto(visit);
  await expect(page.getByRole('heading', { name: /^Token T\d+ / })).toBeVisible();
  await page.getByRole('link', { name: 'Print prescription' }).click();
  await expect(page.getByText(/Patient no\. TEST\d+/)).toBeVisible();
  await page.emulateMedia({ media: 'print' });
  await expect(page.getByText('made-up patients only')).toBeVisible();
  await expect(page.getByRole('button', { name: 'Back to real patients' })).toBeHidden();
  await page.emulateMedia({ media: 'screen' });

  const other = await context.newPage();
  await other.goto(visit);
  await expect(other.getByRole('heading', { name: /^Token \d+ / })).toBeVisible();
  await expect(other.getByText('made-up patients only')).toHaveCount(0);

  await page.getByRole('button', { name: 'Back to real patients' }).click();
  await expect(page.getByText('made-up patients only')).toHaveCount(0);
});

test('a new sign-in on the same computer starts with real patients', async ({ page }) => {
  await page.goto('./');
  await page.evaluate("sessionStorage.setItem('core-vijaya.test-patients', 'on')");
  await page.reload();
  await expect(page.getByText('made-up patients only')).toBeVisible();
  await page.getByRole('button', { name: 'Account menu' }).click();
  await page.evaluate('HTMLFormElement.prototype.submit = () => undefined');
  await page.getByRole('menuitem', { name: 'Sign out' }).click();
  await page.reload();
  await expect(page.getByText('made-up patients only')).toHaveCount(0);
});
