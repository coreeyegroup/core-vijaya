import { expect, test } from '@playwright/test';

test('overview shows the demonstration notice and permission-driven navigation', async ({ page, isMobile }) => {
  await page.goto('./');
  await expect(page.getByRole('heading', { name: 'Welcome, Asha Admin' })).toBeVisible();
  await expect(page.getByText(/demonstration environment with synthetic people/i)).toBeVisible();
  if (isMobile) {
    await page.getByRole('button', { name: 'Open navigation' }).click();
  }
  await expect(page.getByRole('link', { name: 'Audit trail' })).toBeVisible();
});

test('centre workspace lists only that centre’s departments', async ({ page }) => {
  await page.goto('./centres');
  await page.getByRole('cell', { name: 'Indiranagar Eye Hospital' }).click();
  await expect(page.getByRole('heading', { name: 'Indiranagar Eye Hospital' })).toBeVisible();
  await expect(page.getByRole('cell', { name: 'Surgery and day-care' })).toBeVisible();
  await expect(page.getByRole('cell', { name: 'Optical manufacturing' })).toHaveCount(0);
});

test('an approver reviews and approves a pending request', async ({ page }) => {
  await page.goto('./approvals');
  await page.getByRole('button', { name: 'Approve…' }).click();
  await page.getByLabel('Decision note').fill('Confirmed with the centre manager');
  await page.getByRole('button', { name: 'Approve', exact: true }).click();
  await expect(page.getByText(/now has this access/)).toBeVisible();
});

test('a refused request shows the rule and its code', async ({ page }) => {
  await page.goto('./users/0195f000-0000-7000-8000-000000000002');
  await page.getByRole('button', { name: 'Request access…' }).click();
  await page.getByLabel('Reason').fill('test');
  await page.getByRole('button', { name: 'Submit request' }).click();
  await expect(page.getByText('iam.assignment.self')).toBeVisible();
});

test('role approval shows the impact before publishing', async ({ page }) => {
  await page.goto('./roles/0195f000-0000-7000-8000-000000000402');
  await page.getByRole('button', { name: 'Review and approve…' }).click();
  await expect(page.getByText(/changes the access of 1 user/)).toBeVisible();
  await expect(page.getByText('audit.read').last()).toBeVisible();
});

test('an administrator reads the organisation licence and its modules', async ({ page }) => {
  await page.goto('./licence');
  await expect(page.getByRole('heading', { name: 'Licence' })).toBeVisible();
  await expect(page.getByText('LIC-DEMO')).toBeVisible();
  await expect(page.getByText('21 in use of 25 licensed')).toBeVisible();
  await expect(page.getByRole('row', { name: /Optical manufacturing/ }).getByText('Licensed')).toBeVisible();
});

test('my profile opens from the account menu and saves contact details', async ({ page }) => {
  await page.goto('./');
  await page.getByRole('button', { name: 'Account menu' }).click();
  await page.getByRole('menuitem', { name: 'My profile' }).click();
  await expect(page.getByRole('heading', { name: 'My profile' })).toBeVisible();
  await expect(page.getByText('Dr. Kiran Reddy')).toBeVisible();
  await page.getByRole('button', { name: 'Edit my contact details' }).click();
  await page.getByLabel('Mobile').fill('98450 00009');
  await page.getByRole('button', { name: 'Save', exact: true }).click();
  await expect(page.getByText('Your details are saved')).toBeVisible();
});

test('an administrator edits a staff profile', async ({ page }) => {
  await page.goto('./people/0195f000-0000-7000-8000-000000000601');
  await expect(page.getByText('KMC 00000, Karnataka Medical Council')).toBeVisible();
  await page.getByRole('button', { name: 'Edit profile' }).click();
  await page.getByLabel('Qualification').fill('MBBS, MS, FICO');
  await page.getByRole('button', { name: 'Save profile' }).click();
  await expect(page.getByText('Profile saved')).toBeVisible();
});

test('branch details show the address and can be edited', async ({ page }) => {
  await page.goto('./centres');
  await page.getByRole('cell', { name: 'Indiranagar Eye Hospital' }).click();
  await page.getByRole('tab', { name: 'Details' }).click();
  await expect(page.getByText('1 Sample Road, Bengaluru 560040, Karnataka')).toBeVisible();
  await page.getByRole('button', { name: 'Edit details' }).click();
  await expect(page.getByLabel('GSTIN')).toBeVisible();
  await page.getByRole('button', { name: 'Save details' }).click();
  await expect(page.getByText('Branch details saved')).toBeVisible();
});

test('staff and access: a branch is added and switched off again', async ({ page }) => {
  await page.goto('./staff-access');
  const second = page.getByRole('switch', { name: /^Reception at .* for Kiran Reddy$/ });
  await expect(second).toHaveCount(1);
  await expect(page.getByLabel('Locked: You cannot change your own access')).toBeVisible();
  await page.getByRole('button', { name: 'Add role…' }).click();
  await page.getByRole('combobox', { name: 'Branch' }).click();
  await page.getByRole('option').nth(1).click();
  await page.getByRole('combobox', { name: 'Role' }).click();
  await page.getByRole('option', { name: 'Reception' }).click();
  await page.getByRole('button', { name: 'Switch on' }).click();
  await expect(second).toHaveCount(2);
  await second.nth(1).click();
  await expect(second.nth(1)).not.toBeChecked();
});

test('staff and access: a new employee gets a login in one step', async ({ page }) => {
  await page.goto('./staff-access');
  await page.getByRole('button', { name: 'Add staff' }).click();
  await page.getByLabel('First name').fill('New');
  await page.getByLabel('Last name').fill('Person');
  await page.getByLabel('Email').fill('new@example.invalid');
  await page.getByRole('combobox', { name: 'Branch' }).click();
  await page.getByRole('option').first().click();
  await page.getByRole('combobox', { name: 'Role' }).click();
  await page.getByRole('option', { name: 'Reception' }).click();
  await page.getByRole('button', { name: 'Add and create login' }).click();
  await expect(page.getByText('E10099')).toBeVisible();
  await expect(page.getByText('Mock1234Password')).toBeVisible();
});

test('set-up screens are behind More', async ({ page, isMobile }) => {
  await page.goto('./');
  if (isMobile) {
    await page.getByRole('button', { name: 'Open navigation' }).click();
  }
  await expect(page.getByRole('link', { name: 'Staff and access' })).toBeVisible();
  await expect(page.getByRole('link', { name: 'Position library' })).toHaveCount(0);
  await page.getByRole('button', { name: 'More set-up screens' }).click();
  await expect(page.getByRole('link', { name: 'Position library' })).toBeVisible();
});
