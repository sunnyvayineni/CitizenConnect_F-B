// Uses the running website like a person would.
// ./start.sh in one terminal, then: npm install --no-save playwright-core && node website-test.mjs
import assert from 'node:assert/strict';
import { chromium } from 'playwright-core';

const SITE = 'http://localhost:30702';
const email = `citizen-${Date.now()}@example.com`;

const browser = await chromium.launch({ channel: 'chrome' });
const page = await browser.newPage();
const problems = [];
page.on('pageerror', (error) => problems.push(error.message));

try {
  await page.goto(`${SITE}/signup`);
  await page.locator('input[type=text]').first().fill('Test Citizen');
  await page.locator('input[type=email]').fill(email);
  for (const field of await page.locator('input[type=password]').all()) await field.fill('password123');
  await page.locator('button[type=submit]').click();

  await page.waitForURL('**/onboarding');
  await page.locator('input[type=tel]').fill('9876543210');
  await page.locator('button[type=submit]').click();
  await page.waitForURL('**/dashboard');
  console.log('ok  sign up and onboarding');

  await page.goto(`${SITE}/citizen`);
  await page.waitForLoadState('networkidle');
  assert.equal(new URL(page.url()).pathname, '/citizen');
  assert.equal(await page.getByText(/Request failed|Unauthorized|Forbidden/).count(), 0);
  console.log('ok  citizen dashboard');

  await page.goto(`${SITE}/admin`);
  await page.waitForLoadState('networkidle');
  assert.notEqual(new URL(page.url()).pathname, '/admin');
  console.log('ok  citizens cannot open the admin page');

  // A token the server does not accept sends people back to the login
  await page.evaluate(() => {
    const user = JSON.parse(localStorage.getItem('cc_user'));
    localStorage.setItem('cc_user', JSON.stringify({ ...user, token: 'not-a-token' }));
  });
  await page.goto(`${SITE}/citizen`);
  await page.waitForURL('**/signin');
  console.log('ok  an ended session leads to the login');

  await page.locator('input[type=email]').fill(email);
  await page.locator('input[type=password]').fill('password123');
  await page.locator('button[type=submit]').click();
  await page.waitForURL('**/dashboard');
  console.log('ok  sign in again');

  assert.deepEqual(problems, []);
  console.log('All checks passed.');
} catch (error) {
  await page.screenshot({ path: 'website-test.png' });
  console.log('Page:', page.url(), problems, (await page.locator('body').innerText()).slice(0, 600));
  throw error;
} finally {
  await browser.close();
}
