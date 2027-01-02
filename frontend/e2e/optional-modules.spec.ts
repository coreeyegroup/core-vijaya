import { expect, test, type Page } from '@playwright/test';

const as = (page: Page, who: string) => page.context().addCookies([{ name: 'mock_persona', value: who, url: 'http://localhost:4173' }]);

test('the doctor notes an allergy and is warned about a medicine of the same group', async ({ page }) => {
  await as(page, 'dr.vijay');
  await page.goto('./visits/0195f000-0000-7000-8000-000000004003');
  const bar = page.getByRole('region', { name: 'Allergies' });
  await expect(bar).toContainText('not asked yet');
  await bar.getByRole('button', { name: 'Add…' }).click();
  await page.getByLabel('Allergic to').fill('Sulfa');
  await page.getByLabel('What happens?').fill('Rash');
  await page.getByRole('button', { name: 'Save', exact: true }).click();
  await expect(bar).toContainText('Allergy: Sulfa (Rash)');
  await page.getByRole('button', { name: 'Add a medicine' }).click();
  const names = page.getByRole('group', { name: 'Medicines' }).getByLabel(/^Medicine \d+$/);
  await names.last().fill('Dorzolamide 2% eye drops');
  await expect(page.getByText('Dorzolamide 2% eye drops is related to sulfa medicines. The patient has: Sulfa.')).toBeVisible();
  await bar.getByRole('button', { name: 'Remove…' }).click();
  await page.getByLabel('Why is this not right?').fill('Other patient');
  await page.getByRole('dialog').getByRole('button', { name: 'Remove' }).click();
  await expect(bar).toContainText('not asked yet');
});

test('a purchase order needs another person, then goods are received against it', async ({ page }) => {
  await as(page, 'nagaraj.stores');
  await page.goto('./inventory');
  await page.getByRole('tab', { name: 'Suppliers' }).click();
  await page.getByRole('button', { name: 'Add supplier' }).click();
  await page.getByLabel('Name').fill('City Medicals');
  await page.getByRole('button', { name: 'Save', exact: true }).click();
  await expect(page.getByRole('cell', { name: 'City Medicals' })).toBeVisible();
  await page.getByRole('tab', { name: 'Purchase orders' }).click();
  await page.getByRole('button', { name: 'New order' }).click();
  const dialog = page.getByRole('dialog');
  await dialog.getByRole('combobox', { name: 'Supplier' }).click();
  await page.getByRole('option', { name: 'City Medicals' }).click();
  await dialog.getByRole('combobox', { name: 'Item' }).fill('Moxi');
  await page.getByRole('option', { name: /Moxifloxacin/ }).click();
  await dialog.getByLabel('Quantity').fill('10');
  await dialog.getByLabel('Unit cost').fill('90');
  await dialog.getByRole('button', { name: 'Send for approval' }).click();
  await expect(page.getByText('Waiting for approval')).toBeVisible();
  await expect(page.getByRole('button', { name: 'Approve' })).toHaveCount(0);

  await as(page, 'radhika.director');
  await page.reload();
  await page.getByRole('tab', { name: 'Purchase orders' }).click();
  await page.getByRole('button', { name: 'Approve' }).click();
  await expect(page.getByText('Approved, order it')).toBeVisible();

  await as(page, 'nagaraj.stores');
  await page.reload();
  await page.getByRole('tab', { name: 'Purchase orders' }).click();
  const sent = page.waitForRequest((r) => r.method() === 'POST' && /receipts/.test(r.url()));
  await page.getByRole('button', { name: 'Receive', exact: true }).click();
  await expect(dialog.getByRole('textbox', { name: /^Supplier(?! invoice)/ })).toHaveValue('City Medicals');
  await dialog.getByLabel('Supplier invoice no.').fill('INV-1');
  await dialog.getByLabel('Batch').fill('B1');
  await dialog.getByLabel('MRP').fill('150');
  await dialog.getByRole('button', { name: 'Post goods receipt' }).click();
  expect((await sent).postDataJSON()).toMatchObject({ purchaseOrderId: expect.any(String), lines: [{ quantity: 10, unitCost: 90 }] });
  await expect(page.getByText('Received', { exact: true })).toBeVisible();
});

test('the counsellor follows an insurance claim', async ({ page }) => {
  await as(page, 'lata.counselling');
  await page.goto('./insurance');
  await page.getByRole('tab', { name: 'Insurers' }).click();
  await page.getByRole('button', { name: 'Add insurer' }).click();
  await page.getByLabel('Name').fill('Star Health');
  await page.getByRole('button', { name: 'Save', exact: true }).click();
  await expect(page.getByRole('cell', { name: 'Star Health' })).toBeVisible();
  await page.getByRole('tab', { name: 'Claims' }).click();
  await page.getByRole('button', { name: 'New claim' }).click();
  const dialog = page.getByRole('dialog');
  await dialog.getByRole('combobox', { name: 'Patient' }).fill('La');
  await page.getByRole('option').first().click();
  await dialog.getByRole('combobox', { name: 'Insurer' }).click();
  await page.getByRole('option', { name: 'Star Health' }).click();
  await dialog.getByLabel('Treatment').fill('Cataract surgery');
  await dialog.getByLabel('Amount asked').fill('30000');
  await dialog.getByRole('button', { name: 'Save' }).click();
  await page.getByRole('cell', { name: 'Approval asked' }).click();
  await dialog.getByRole('combobox', { name: 'What happened?' }).click();
  await page.getByRole('option', { name: 'Approved', exact: true }).click();
  await dialog.getByLabel('Amount approved').fill('25000');
  await dialog.getByRole('button', { name: 'Save' }).click();
  await expect(page.getByRole('cell', { name: 'Approved', exact: true })).toBeVisible();
});

test('reception reminds only patients who agreed', async ({ page }) => {
  await as(page, 'priya.reception');
  await page.addInitScript('window.open = (url) => { window.opened = String(url); return null; }');
  await page.goto('./reminders');
  await expect(page.getByRole('button', { name: 'WhatsApp' })).toHaveCount(1);
  await expect(page.getByText('Ask first: may we send messages?')).toBeVisible();
  await expect(page.getByRole('button', { name: 'Change the text' })).toHaveCount(0);
  await page.getByRole('button', { name: 'WhatsApp' }).click();
  await expect(page.getByText(/^WhatsApp · /)).toBeVisible();
  expect(await page.evaluate('window.opened')).toContain('https://wa.me/919845000001?text=Dear%20Lakshmi');
});
