import { expect, test, type BrowserContext } from '@playwright/test';

async function as(context: BrowserContext, username: string) {
  await context.addCookies([{ name: 'mock_persona', value: username, url: 'http://localhost:4173' }]);
}
const visit = (n: number) => `./visits/0195f000-0000-7000-8000-00000000${n}`;

test('the doctor writes medicines row by row and sends the patient to checkout', async ({ page, context }) => {
  await as(context, 'dr.vijay');
  await page.goto(visit(4003));
  await page.getByRole('button', { name: 'Add a medicine' }).click();
  await page.getByLabel('Medicine 1', { exact: true }).fill('Timolol 0.5% eye drops');
  await page.getByLabel('Dose').fill('1 drop');
  await page.getByLabel('Where').click();
  await page.getByRole('option', { name: 'Left eye' }).click();
  await page.getByLabel('How often').fill('twice a day');
  await page.getByLabel('How long').fill('1 month');
  await page.keyboard.press('Escape');
  await page.getByRole('button', { name: 'Add a medicine' }).click();
  await page.getByLabel('Dose').nth(1).fill('5 ml');
  await expect(page.getByText(/Write the name of every medicine/)).toBeVisible();
  await expect(page.getByRole('button', { name: 'Complete and send to checkout' })).toBeDisabled();
  await page.getByRole('button', { name: 'Remove medicine 2' }).click();
  const sent = page.waitForRequest((r) => r.method() === 'PUT' && r.url().endsWith('/consultation'));
  await page.getByRole('button', { name: 'Complete and send to checkout' }).click();
  expect((await sent).postDataJSON()).toMatchObject({ medications: 'Timolol 0.5% eye drops | 1 drop | Left eye | twice a day | 1 month', complete: true });
});

test('the prescription and glasses papers carry the branch, the doctor and the next visit', async ({ page, context }) => {
  await as(context, 'dr.vijay');
  await page.goto(visit(4000));
  await page.getByRole('link', { name: 'Print prescription' }).click();
  await expect(page.getByText('1 Sample Road, Bengaluru 560040, Karnataka')).toBeVisible();
  await expect(page.getByRole('row', { name: /Carboxymethylcellulose 0.5% eye drops 1 drop Both eyes four times a day 1 month/ })).toBeVisible();
  await expect(page.getByText('Warm compress at night')).toBeVisible();
  await expect(page.getByText('Reg. no. KMC 00000')).toBeVisible();
  await expect(page.getByText('Next visit:')).toBeVisible();
  await expect(page.getByText('Emergency: 080 0000 0000')).toBeVisible();
  await page.emulateMedia({ media: 'print' });
  await expect(page.getByRole('button', { name: 'Print' })).toBeHidden();
  await page.emulateMedia({ media: 'screen' });
  await page.goto(`${visit(4000)}/print/glasses`);
  await expect(page.getByRole('row', { name: 'Right eye -1.25 -0.75 90° +1.50 6/6' })).toBeVisible();
  await expect(page.getByRole('row', { name: 'Left eye Plano — — +1.50 6/6' })).toBeVisible();
});

test('reception sees unpaid patients, prints the token slip and books a missed follow-up', async ({ page, context }) => {
  await as(context, 'priya.reception');
  await page.goto('./reception');
  await page.getByRole('tab', { name: /Today's queue/ }).click();
  await expect(page.getByText('Not paid')).toHaveCount(1);
  await page.getByRole('tab', { name: 'Follow-ups due (2)' }).click();
  await expect(page.getByText('Missed', { exact: true })).toHaveCount(1);
  await page.getByRole('button', { name: 'Book', exact: true }).first().click();
  await expect(page.getByRole('dialog').getByText('Review', { exact: true })).toBeVisible();
  await page.getByRole('dialog').getByRole('button', { name: 'Book' }).click();
  await expect(page.getByText(/Appointment booked for/)).toBeVisible();
  await page.goto(`${visit(4004)}/print/token`);
  await expect(page.getByRole('heading', { name: '5', exact: true })).toBeVisible();
});
