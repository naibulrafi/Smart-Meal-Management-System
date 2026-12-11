// Desktop sanity after the CSS changes: header layout intact, no page overflow.
export default async function run(page) {
  const base = 'http://127.0.0.1:8080';
  const out = { pages: [] };
  page.setDefaultTimeout(15000);

  await page.setViewportSize({ width: 1440, height: 900 });
  await page.goto(base + '/login', { waitUntil: 'commit' });
  await page.waitForSelector('#username', { state: 'attached' });
  await page.fill('#username', 'admin');
  await page.fill('#password', 'admin123');
  await Promise.all([page.waitForNavigation({ waitUntil: 'commit' }), page.click('button[type=submit]')]);

  for (const p of ['/admin/dashboard', '/members', '/meals', '/deposits', '/expenses', '/balances', '/reports', '/balance/2']) {
    await page.goto(base + p, { waitUntil: 'commit' });
    await page.waitForSelector('.topbar');
    out.pages.push(await page.evaluate((path) => {
      const de = document.documentElement;
      const inner = document.querySelector('.topbar-inner');
      const kids = [...inner.children];
      const brand = kids.find(c => c.classList.contains('brand'));
      const user = kids.find(c => c.classList.contains('user-menu'));
      const nav = kids.find(c => c.classList.contains('main-nav'));
      return {
        path,
        overflow: de.scrollWidth > de.clientWidth,
        oneRow: brand && user && nav &&
                Math.abs(brand.getBoundingClientRect().y - user.getBoundingClientRect().y) < 2 &&
                Math.abs(nav.getBoundingClientRect().y - brand.getBoundingClientRect().y) < 2,
        userVisible: user && getComputedStyle(user.querySelector('.user-id')).display !== 'none',
        brandHitsUser: brand && user ? brand.getBoundingClientRect().right > user.getBoundingClientRect().left : null
      };
    }, p));
  }
  await page.screenshot({ path: 'F:/Meal_Manager/mealspp_fixed/mealspp/qa-d.png', fullPage: true });
  return out;
}
