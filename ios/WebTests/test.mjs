// node test.mjs [webkit|chromium] : règles d'Instagram et de TikTok sur les faux sites.
import assert from 'node:assert/strict';
import { readFileSync, mkdirSync } from 'node:fs';
import { createRequire } from 'node:module';
import { instagram, login, tiktok } from './fake.js';

const require = createRequire(process.env.PLAYWRIGHT_DIR ? process.env.PLAYWRIGHT_DIR + '/' : import.meta.url);
const playwright = require('playwright');
const engine = process.argv[2] ?? 'webkit';
const script = readFileSync(new URL('../SansReels/Web/sansreels.js', import.meta.url), 'utf8');
const shots = new URL('./shots/', import.meta.url).pathname;
mkdirSync(shots, { recursive: true });

const browser = await playwright[engine].launch();
const CLOSED = { reels: false, forYou: false, explore: false, shorts: false, tiktok: false };
let failed = 0;

async function test(name, run, { rules = CLOSED, html = instagram, origin = 'https://www.instagram.com', colorScheme = 'light' } = {}) {
  const context = await browser.newContext({ ...playwright.devices['iPhone 15'], colorScheme });
  const asked = [];
  const app = { rules, asked };
  await context.exposeFunction('__app', (m) => { asked.push(m); return app.rules; });
  await context.addInitScript(() => { window.webkit = { messageHandlers: { sansReels: { postMessage: (m) => window.__app(m) } } }; });
  await context.addInitScript(script);
  await context.route('**/*', (r) => r.fulfill({ contentType: 'text/html', body: html }));
  const page = await context.newPage();
  const errors = [];
  page.on('pageerror', (e) => errors.push(String(e)));
  const go = async (path) => { await page.goto(origin + path); await page.waitForTimeout(700); };
  const visible = (sel) => page.locator(sel).first().evaluate((e) => {
    const s = getComputedStyle(e), b = e.getBoundingClientRect();
    return s.visibility === 'visible' && b.width > 0 && b.height > 0;
  });
  const wait = (ms = 900) => page.waitForTimeout(ms);
  const path = () => new URL(page.url()).pathname;
  try {
    await run({ page, go, visible, wait, path, app });
    assert.deepEqual(errors, []);
    console.log('ok   ', name);
  } catch (e) {
    failed++;
    console.log('ÉCHEC', name, '\n      ', String(e.message).split('\n').slice(0, 4).join('\n       '));
    await page.screenshot({ path: shots + 'echec.png' }).catch(() => {});
  }
  await context.close();
}

await test('accueil : « Pour vous » caché, stories et barre utilisables', async ({ page, go, visible }) => {
  await go('/');
  assert.equal(await visible('article'), false);
  assert.equal(await visible('#stories'), true);
  const panel = await page.locator('#sans-reels').boundingBox();
  const stories = await page.locator('#stories').boundingBox();
  const nav = await page.locator('#nav').boundingBox();
  assert.ok(panel.y >= stories.y + stories.height - 1, 'le panneau couvre les stories');
  assert.ok(panel.y + panel.height <= nav.y + 1, 'le panneau couvre la barre');
  await page.screenshot({ path: shots + 'accueil.png' });
});

await test('accueil : impossible de faire défiler, donc pas de chargement sans fin', async ({ page, go }) => {
  await go('/');
  for (let i = 0; i < 5; i++) { await page.evaluate(() => { document.querySelector('#s').scrollTop = 9999; }); await page.waitForTimeout(600); }
  assert.equal(await page.evaluate(() => document.querySelector('#s').scrollTop), 0);
  assert.ok(await page.evaluate(() => window.loads) <= 5);
});

await test('« Voir les suivis » ouvre le fil des suivis, entier et défilable', async ({ page, go, visible, wait }) => {
  await go('/');
  await page.locator('#sans-reels button').click();
  await wait();
  assert.equal(new URL(page.url()).search, '?variant=following');
  assert.equal(await visible('article'), true);
  assert.equal(await page.locator('#sans-reels').count() ? await visible('#sans-reels') : false, false);
  await page.evaluate(() => { document.querySelector('#s').scrollTop = 600; });
  await wait();
  assert.equal(await page.evaluate(() => document.querySelector('#s').scrollTop), 600);
  await page.screenshot({ path: shots + 'suivis.png' });
});

await test('icône Réels retirée, les autres se resserrent', async ({ page, go, visible }) => {
  await go('/');
  assert.equal(await visible('a[href="/reels/"]'), false);
  const widths = await page.locator('#nav > div').evaluateAll((d) => d.map((e) => Math.round(e.getBoundingClientRect().width)));
  assert.equal(widths[2], 0);
  assert.ok(widths[0] > 90);
});

await test('icône Réels rendue quand il reste du temps', async ({ go, visible, app, wait }) => {
  await go('/');
  app.rules = { ...CLOSED, reels: true };
  await wait(1200);
  assert.equal(await visible('a[href="/reels/"]'), true);
});

await test('réel ouvert depuis un profil : refermé, retour au profil', async ({ page, go, wait, path }) => {
  await go('/ami/');
  await page.locator('a[href="/reel/PROFILE/"]').click();
  await wait();
  assert.equal(path(), '/ami/');
});

await test('adresse /reels/ ouverte directement : renvoyée à l’accueil', async ({ go, wait, path }) => {
  await go('/reels/');
  await wait();
  assert.equal(path(), '/');
});

await test('réel reçu : lisible seul, non décompté, le suivant ramène à la conversation', async ({ page, go, wait, path, visible, app }) => {
  await go('/direct/t/123/');
  await page.locator('#shared').click();
  await wait(1500);
  assert.equal(path(), '/reels/SHARED1/');
  assert.equal(await visible('.reel'), true);
  assert.ok(app.asked.every((m) => !m.watching));
  await page.evaluate(() => { document.querySelector('#s').scrollTop = innerHeight; });
  await wait();
  assert.equal(path(), '/direct/t/123/');
});

/** Glisse le doigt vers le haut. Vrai geste dans Chromium ; ailleurs, on vérifie que l'événement est refusé et la zone figée. */
async function swipe(page, selector, y) {
  if (engine === 'chromium') {
    const cdp = await page.context().newCDPSession(page);
    const move = (type, at) => cdp.send('Input.dispatchTouchEvent', { type, touchPoints: type === 'touchEnd' ? [] : [{ x: 190, y: at }] });
    await move('touchStart', y);
    for (let i = 1; i <= 15; i++) { await move('touchMove', y - i * 10); await page.waitForTimeout(16); }
    await move('touchEnd');
    await page.waitForTimeout(900);
    return page.locator(selector).evaluate((e) => e.scrollTop > 20);
  }
  return page.evaluate(({ selector, y }) => {
    const target = document.elementFromPoint(190, y);
    const fire = (type, at) => {
      const e = new Event(type, { bubbles: true, cancelable: true });
      Object.defineProperty(e, 'touches', { value: [{ clientX: 190, clientY: at }] });
      return target.dispatchEvent(e);
    };
    fire('touchstart', y);
    return fire('touchmove', y - 80) && getComputedStyle(document.querySelector(selector)).overflowY !== 'hidden';
  }, { selector, y });
}

await test('lecteur sans changement d’adresse : pas de réel suivant, commentaires libres', async ({ page, go, wait }) => {
  await go('/direct/t/lecteur/');
  assert.equal(await swipe(page, '#s', 400), true, 'la conversation doit défiler');
  await page.evaluate(() => document.querySelector('#ouvrir').click());
  await wait();
  assert.equal(await swipe(page, '#coms', 600), true, 'les commentaires doivent défiler');
  assert.equal(await swipe(page, '#lecteur', 300), false, 'le réel suivant est accessible');
  await page.evaluate(() => document.querySelector('#lecteur').remove());
  await wait();
  await page.evaluate(() => { document.querySelector('#s').scrollTop = 0; });
  assert.equal(await swipe(page, '#s', 400), true, 'la conversation est restée figée');
});

// Vidéo aussi étroite que son cadre, ou plus large que lui et donc coupée : c'est le cas vu sur le vrai site.
for (const [width, height, video] of [[402, 740, '100%'], [402, 740, '100vw'], [375, 560, '100vw']]) {
  const viewport = { width, height };
  await test(`réel reçu trop étroit (${width} × ${height}, vidéo ${video}) : élargi, sans suivant`, async ({ page, go, wait }) => {
    await page.setViewportSize(viewport);
    await go('/direct/t/lecteur/');
    const box = (sel) => page.locator(sel).first().boundingBox();
    const preview = await box('.fil video');
    await page.evaluate((video) => { const b = document.querySelector('#etroit'); b.dataset.video = video; b.click(); }, video);
    const before = await box('.cadre');
    assert.ok(before.width < viewport.width - 5, 'le faux lecteur devrait être étroit');
    await wait();
    const after = await box('.cadre');
    assert.deepEqual([after.x, after.width], [0, viewport.width]);
    assert.ok(Math.abs(after.height - before.height) < 1, 'la hauteur a changé');
    assert.equal((await box('#lecteur video')).width, viewport.width);
    assert.equal(await page.evaluate(() => {
      const e = document.elementFromPoint(innerWidth - 3, innerHeight * 0.3);
      return !!e.closest('.cadre');
    }), true, 'la droite de l’écran est encore vide');
    assert.equal((await box('.fil video')).width, preview.width);
    await page.screenshot({ path: shots + 'elargi.png' });
    assert.equal(await swipe(page, '#lecteur', 300), false);
  });
}

await test('réel reçu ouvert comme une publication : pas de suivant', async ({ page, go, wait }) => {
  await go('/direct/t/lien/');
  await page.locator('#shared').click();
  await wait();
  assert.equal(await swipe(page, '#s', 400), false);
});

await test('même publication ouverte depuis un profil, et fil des suivis : défilent', async ({ page, go }) => {
  await go('/p/VIDEO/');
  assert.equal(await swipe(page, '#s', 400), true);
  await go('/?variant=following');
  assert.equal(await swipe(page, '#s', 400), true);
});

await test('réel reçu : reste lisible après un rechargement de la page', async ({ page, go, wait, path }) => {
  await go('/direct/t/123/');
  await page.locator('#shared').click();
  await wait();
  await page.reload();
  await wait();
  assert.equal(path(), '/reels/SHARED1/');
});

await test('temps restant : réels ouverts et décomptés, puis refermés à zéro', async ({ page, go, wait, path, app }) => {
  await go('/');
  await wait();
  await page.locator('a[href="/reels/"]').click();
  await wait(1500);
  assert.ok(path().startsWith('/reels/'));
  assert.ok(app.asked.some((m) => m.watching));
  app.rules = CLOSED;
  await wait(1500);
  assert.equal(path(), '/');
}, { rules: { ...CLOSED, reels: true } });

await test('Explorer : grille cachée, recherche utilisable', async ({ page, go, visible, wait }) => {
  await go('/explore/');
  assert.equal(await visible('.grid a'), false);
  assert.equal(await visible('input'), true);
  assert.equal(await visible('#sans-reels'), true);
  await page.screenshot({ path: shots + 'explorer.png' });
  await page.locator('input').click();
  await page.keyboard.type('ami');
  await wait();
  assert.equal(await visible('#sans-reels'), false);
});

await test('pause : tout est rendu', async ({ go, visible }) => {
  await go('/');
  assert.equal(await visible('article'), true);
  assert.equal(await visible('a[href="/reels/"]'), true);
}, { rules: { reels: true, forYou: true, explore: true, shorts: true } });

await test('écran de connexion : jamais caché', async ({ page, go, visible }) => {
  await go('/');
  assert.equal(await visible('button'), true);
  assert.equal(await page.locator('#sans-reels').count(), 0);
}, { html: login });

const onTikTok = { html: tiktok, origin: 'https://www.tiktok.com' };

for (const feed of ['/', '/foryou', '/explore', '/tag/chat', '/live']) {
  await test(`TikTok : ${feed} masqué`, async ({ page, go, visible, path }) => {
    await go(feed);
    assert.equal(await visible('main'), false);
    assert.equal(await visible('#sans-reels'), true);
    assert.equal(path(), feed);
    if (feed === '/') {
      assert.equal(await page.locator('video').first().evaluate((v) => v.paused), true);
      await page.screenshot({ path: shots + 'tiktok.png' });
    }
  }, onTikTok);
}

await test('TikTok : le panneau mène aux messages, puis aux suivis', async ({ page, go, visible, wait, path }) => {
  await go('/');
  await page.locator('#sans-reels button').first().click();
  await wait();
  assert.equal(path(), '/messages');
  assert.equal(await visible('#recue'), true);
  assert.equal(await page.locator('#sans-reels').count(), 0);
  await go('/');
  await page.locator('#sans-reels button').last().click();
  await wait();
  assert.equal(path(), '/following');
  assert.equal(await visible('video'), true);
}, onTikTok);

await test('TikTok : entrées des fils retirées du menu, les autres restent', async ({ go, visible }) => {
  await go('/messages');
  assert.equal(await visible('a[href="/"]'), false);
  assert.equal(await visible('[data-e2e="nav-explore"]'), false);
  assert.equal(await visible('[data-e2e="nav-live"]'), false);
  assert.equal(await visible('[data-e2e="nav-search"]'), true);
  assert.equal(await visible('[data-e2e="nav-following"]'), true);
}, onTikTok);

for (const [from, link] of [['/messages', '#recue'], ['/@ami', '.v']]) {
  await test(`TikTok : vidéo choisie depuis ${from}, pas la suivante`, async ({ page, go, visible, wait, path }) => {
    await go(from);
    await page.locator(link).click();
    await wait();
    assert.match(path(), /^\/@ami\/video/);
    assert.equal(await visible('video'), true);
    assert.equal(await visible('#comments'), true);
    await page.locator('#next').click();
    await wait(1500);
    assert.equal(path(), from);
  }, onTikTok);
}

await test('TikTok : pas de boucle après la connexion', async ({ page, go, wait, path, visible }) => {
  await go('/login');
  await go('/');
  await wait(1500);
  assert.equal(path(), '/');
  assert.equal(await visible('#sans-reels'), true);
}, onTikTok);

await test('TikTok : tout est rendu en pause', async ({ go, visible }) => {
  await go('/');
  assert.equal(await visible('video'), true);
  assert.equal(await visible('[data-e2e="nav-explore"]'), true);
}, { ...onTikTok, rules: { ...CLOSED, tiktok: true } });

await browser.close();
console.log(failed ? `${failed} échec(s)` : `Tout passe (${engine})`);
process.exit(failed ? 1 : 0);
