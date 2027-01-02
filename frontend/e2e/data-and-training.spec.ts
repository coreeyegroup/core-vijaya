import { expect, test, type Page } from '@playwright/test';
import { readSheet } from 'read-excel-file/node';
import writeXlsxFile from 'write-excel-file/node';

const as = (page: Page, who: string) => page.context().addCookies([{ name: 'mock_persona', value: who, url: 'http://localhost:4173' }]);

test('old patients from a real Excel file: headings found, checked, saved, taken back', async ({ page }) => {
  await as(page, 'kavya.admin');
  await page.goto('./import');
  await page.getByRole('tab', { name: 'Old patients' }).click();
  const text = (value: string) => ({ value, type: String });
  const buffer = await writeXlsxFile([[text('Our old register')], [text('MRN'), text('Patient name'), text('Phone')], [text('45'), text('Ravi Kumar'), text('9000000001')],
    [text('46'), text('Asha'), text('')], [text('47'), text(''), text('9000000002')]]).toBuffer();
  await page.getByLabel('Excel file').setInputFiles({ name: 'register.xlsx', mimeType: 'application/octet-stream', buffer });
  await expect(page.getByText('register.xlsx: 3 lines')).toBeVisible();
  await expect(page.getByLabel('Full name (needed)')).toHaveText('Patient name');
  await page.getByRole('button', { name: 'Check the file' }).click();
  await expect(page.getByText('New: 2')).toBeVisible();
  await expect(page.getByText('Full name is missing')).toBeVisible();
  await page.getByRole('button', { name: 'Save 2 lines' }).click();
  await expect(page.getByRole('heading', { name: 'Saved' })).toBeVisible();
  await page.getByRole('button', { name: 'Take back…' }).first().click();
  await page.getByRole('button', { name: 'Take back', exact: true }).click();
  await expect(page.getByText('2 lines taken back.')).toBeVisible();
});

test('the template can be filled and read again, and an old .xls is explained', async ({ page }) => {
  await as(page, 'kavya.admin');
  await page.goto('./import');
  const waiting = page.waitForEvent('download');
  await page.getByRole('button', { name: 'Download template' }).click();
  const path = await (await waiting).path();
  expect((await readSheet(path))[0]).toEqual(['Name', 'Price', 'GST %']);
  await page.getByLabel('Excel file').setInputFiles({ name: 'old.xls', mimeType: 'application/octet-stream', buffer: Buffer.from('x') });
  await expect(page.getByText('Save as, Excel workbook')).toBeVisible();
  await page.getByLabel('Excel file').setInputFiles({ name: 'broken.xlsx', mimeType: 'application/octet-stream', buffer: Buffer.from('x') });
  await expect(page.getByText('This file could not be read')).toBeVisible();
});

test('a receptionist practises, the administrator confirms', async ({ page }) => {
  await as(page, 'priya.reception');
  await page.goto('./training');
  await expect(page.getByRole('heading', { name: 'Reception: how to work' })).toBeVisible();
  await expect(page.getByRole('tab', { name: 'Who is ready' })).toHaveCount(0);
  await expect(page.getByRole('link', { name: 'Data from Excel' })).toHaveCount(0);
  await page.getByLabel('Register a new test patient').click();
  await expect(page.getByLabel('Register a new test patient')).toBeChecked();
  await page.reload();
  await expect(page.getByLabel('Register a new test patient')).toBeChecked();
  await as(page, 'kavya.admin');
  await page.goto('./training');
  await page.getByRole('tab', { name: 'Who is ready' }).click();
  await page.getByRole('button', { name: 'Confirm ready' }).click();
  await expect(page.getByText('1 of 1 are ready')).toBeVisible();
});
