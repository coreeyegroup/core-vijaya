import { expect, test, type Page } from '@playwright/test';

const as = (page: Page, who: string) => page.context().addCookies([{ name: 'mock_persona', value: who, url: 'http://localhost:4173' }]);

test('the administrator sees what is missing and ticks the opening list', async ({ page }) => {
  await as(page, 'kavya.admin');
  await page.goto('./opening');
  await expect(page.getByText('1 things are missing. You can still open')).toBeVisible();
  await page.getByLabel('UPI and card machine ready').click();
  await expect(page.getByText('1 of 16 done')).toBeVisible();
  await page.getByRole('tab', { name: 'Every day' }).click();
  await expect(page.getByText('0 of 8 done')).toBeVisible();
  await page.getByRole('tab', { name: 'Test list' }).click();
  await page.getByRole('button', { name: 'Does not work…' }).first().click();
  await page.getByLabel('What is wrong?').fill('The menu shows too much');
  await page.getByRole('button', { name: 'Save note' }).click();
  await expect(page.getByText('The menu shows too much')).toBeVisible();
  await page.getByRole('tab', { name: 'Both branches' }).click();
  await expect(page.getByText('10:30 Nagadevanahalli')).toBeVisible();
});

test('everybody can report a problem; somebody who runs the branch answers', async ({ page }) => {
  await as(page, 'priya.reception');
  await page.goto('./opening');
  await expect(page.getByRole('tab', { name: 'Ready to open' })).toHaveCount(0);
  await page.getByRole('button', { name: 'Report a problem' }).click();
  await page.getByLabel('What does not work?').fill('Printer is silent');
  await page.getByRole('button', { name: 'Report', exact: true }).click();
  await expect(page.getByText('Printer is silent')).toBeVisible();
  await expect(page.getByRole('button', { name: 'Solved…' })).toHaveCount(0);
  await as(page, 'kavya.admin');
  await page.goto('./opening?tab=problems');
  await page.getByRole('button', { name: 'Solved…' }).click();
  await page.getByLabel('Answer for everybody').fill('The cable was loose');
  await page.getByRole('button', { name: 'Solved', exact: true }).click();
  await expect(page.getByText('Answer: The cable was loose')).toBeVisible();
});
