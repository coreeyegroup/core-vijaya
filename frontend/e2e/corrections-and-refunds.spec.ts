import { expect, test, type BrowserContext } from '@playwright/test';

async function as(context: BrowserContext, username: string) {
  await context.addCookies([{ name: 'mock_persona', value: username, url: 'http://localhost:4173' }]);
}
const uuid = (n: number) => `0195f000-0000-7000-8000-00000000${n}`;

test('a refund goes through request, approval by somebody else, and money returned', async ({ page, context }) => {
  await page.request.get(`/core-vijaya/api/v1/bills/${uuid(7900)}?reset=1`);
  await as(context, 'priya.reception');
  await page.goto(`./bills/${uuid(7900)}`);
  await page.getByRole('button', { name: 'Request refund…' }).click();
  await page.getByLabel(/Lower the bill by/).fill('250');
  await expect(page.getByText('Money to return to the patient: ₹250.00')).toBeVisible();
  await page.getByLabel('Reason').fill('Test was not done');
  await page.getByRole('button', { name: 'Request', exact: true }).click();
  await expect(page.getByText(/a manager must approve it/)).toBeVisible();
  await expect(page.getByRole('button', { name: 'Decide refund…' })).toHaveCount(0);

  await as(context, 'shobha.accounts');
  await page.goto(`./bills/${uuid(7900)}`);
  await page.getByRole('button', { name: 'Decide refund…' }).click();
  await page.getByRole('button', { name: 'Approve', exact: true }).click();
  await expect(page.getByText('Approved: credit note VEC/C26-27/00001')).toBeVisible();

  await as(context, 'priya.reception');
  await page.goto(`./bills/${uuid(7900)}`);
  await page.getByRole('button', { name: 'Return ₹250.00' }).click();
  await page.getByRole('button', { name: 'Money returned' }).click();
  await expect(page.getByText('CASH (returned)')).toBeVisible();

  await page.getByRole('link', { name: 'Print', exact: true }).click();
  await expect(page.getByRole('heading', { name: 'Bill of supply' })).toBeVisible();
  await expect(page.getByText('GSTIN: 29ABCDE1234F1Z5')).toBeVisible();
  await expect(page.getByText(/Credit note VEC\/C26-27\/00001/)).toBeVisible();
  await page.goto(`./credit-notes/${uuid(7950)}/print`);
  await expect(page.getByText(/VEC\/26-27\/000009 of/)).toBeVisible();
});

test('the doctor corrects a completed consultation with a reason', async ({ page, context }) => {
  await as(context, 'dr.vijay');
  await page.goto(`./visits/${uuid(4002)}`);
  await expect(page.getByLabel('Advice')).toBeDisabled();
  await page.getByRole('button', { name: 'Correct this consultation…' }).click();
  await page.getByLabel('Advice').fill('New advice');
  await page.getByRole('button', { name: 'Save correction…' }).click();
  await page.getByLabel('What was wrong?').fill('Wrong advice');
  const sent = page.waitForRequest((r) => r.url().endsWith('/consultation/correct'));
  await page.getByRole('button', { name: 'Save correction', exact: true }).click();
  expect((await sent).postDataJSON()).toMatchObject({ reason: 'Wrong advice', values: { advice: 'New advice', complete: false } });
  await expect(page.getByText('Advice: Old advice → New advice')).toBeVisible();
  await expect(page.getByLabel('Advice')).toBeDisabled();
});

test('two records of one patient are compared before they are joined', async ({ page, context }) => {
  await as(context, 'radhika.director');
  await page.goto(`./patients/${uuid(2000)}`);
  await page.getByRole('button', { name: 'Join duplicate…' }).click();
  const dialog = page.getByRole('dialog');
  await expect(dialog.getByRole('columnheader', { name: 'Is closed' })).toBeVisible();
  await dialog.getByLabel('Reason').fill('Registered twice');
  let asked = false;
  page.on('request', (r) => { asked ||= r.url().endsWith('/merge'); });
  await dialog.getByRole('button', { name: 'Join records' }).click();
  await expect(dialog.getByText(/tick this box first/)).toBeVisible();
  expect(asked).toBe(false);
  await dialog.getByRole('checkbox').check();
  await dialog.getByRole('button', { name: 'Join records' }).click();
  await expect(page.getByText(/Records joined under/)).toBeVisible();
});

test('consent is recorded and the form prints', async ({ page, context }) => {
  await as(context, 'priya.reception');
  await page.goto(`./patients/${uuid(2001)}`);
  await page.getByRole('button', { name: 'Record…' }).click();
  await page.getByRole('button', { name: 'Record', exact: true }).click();
  await expect(page.getByText('Examination, treatment and keeping records: Yes')).toBeVisible();
  await page.getByRole('link', { name: 'Print form' }).click();
  await expect(page.getByRole('heading', { name: 'Consent for eye care and records' })).toBeVisible();
});

test('a manager resets a login and sees the one-time password once', async ({ page }) => {
  await page.goto('./staff-access');
  await page.getByRole('button', { name: 'Reset login…' }).click();
  await page.getByLabel(/Lost or changed the phone/).check();
  await page.getByLabel('Reason').fill('New phone');
  await page.getByRole('button', { name: 'Reset', exact: true }).click();
  await expect(page.getByText('Reset1234Password')).toBeVisible();
});

test('both branches stand side by side and download for Excel', async ({ page, context }) => {
  await as(context, 'radhika.director');
  await page.goto('./reports');
  await expect(page.getByRole('row', { name: 'Collected ₹28,000.00 ₹15,000.00 ₹43,000.00' })).toBeVisible();
  await expect(page.getByRole('row', { name: 'Visits 41 22 63' })).toBeVisible();
  const file = page.waitForEvent('download');
  await page.getByRole('button', { name: 'Download for Excel' }).click();
  expect((await file).suggestedFilename()).toMatch(/^branches-.*\.csv$/);
});

test('an unused computer warns, then signs out', async ({ page }) => {
  await page.clock.install();
  await page.goto('./');
  await expect(page.getByRole('button', { name: 'Account menu' })).toBeVisible();
  await page.clock.runFor(29 * 60_000 + 30_000);
  await expect(page.getByText('Are you still there?')).toBeVisible();
  await page.getByRole('button', { name: 'Stay signed in' }).click();
  await expect(page.getByText('Are you still there?')).toBeHidden();
  const out = page.waitForRequest((r) => r.url().endsWith('/logout') && r.method() === 'POST');
  await page.clock.runFor(31 * 60_000);
  await out;
  // The mock server has one session for all tests.
  await page.request.get('/core-vijaya/api/oauth2/authorization/keycloak');
});

test('blank paper forms are ready for a day without internet', async ({ page, context }) => {
  await page.goto('./paper-forms');
  await expect(page.getByRole('heading', { name: 'Visit sheet (no internet)' })).toBeVisible();
  await context.setOffline(true);
  await expect(page.getByText(/No internet\. Nothing is saved now/)).toBeVisible();
});
