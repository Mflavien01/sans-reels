// Injecté dans les sites mobiles d'Instagram, YouTube et TikTok avant leur chargement.
//
// Les classes CSS d'Instagram changent sans arrêt : on ne se fie qu'aux adresses et aux balises.
// Le temps, le code et les réglages sont tenus par l'app. Ce script lui dit ce qui est à l'écran, elle répond
// ce qui est ouvert : { reels, forYou, explore, shorts, tiktok }.
(() => {
  if (window.__sansReels) return;
  window.__sansReels = true;

  const site = /(^|\.)instagram\.com$/.test(location.hostname) ? 'instagram'
    : /(^|\.)youtube\.com$/.test(location.hostname) ? 'youtube'
    : /(^|\.)tiktok\.com$/.test(location.hostname) ? 'tiktok' : null;
  if (!site) return;

  // Le script peut démarrer avant la balise <html> : la racine est relue à chaque passage.
  let root = null;
  const TAB = 'a:is([href="/reels/"], [href="/reels"], [href^="/reels/?"])';
  // L'écran de connexion est aussi un <article> : seule une vraie publication a une date, une vidéo ou un lien.
  const POST = 'main article:has(time, video, a[href*="/p/"], a[href*="/reel/"])';
  const GRID = 'main :is(a[href*="/p/"], a[href*="/reel/"])';
  const SHORTS = [
    'ytm-pivot-bar-item-renderer:has(.pivot-shorts)', 'ytm-shorts-lockup-view-model', 'ytm-reel-shelf-renderer',
    ':is(grid-shelf-view-model, ytm-rich-section-renderer, ytm-rich-item-renderer, ytm-video-with-context-renderer):has(a[href^="/shorts/"])',
    'a[href^="/shorts/"]',
  ].join(', ');

  // TikTok : tout ce qui défile sans fin. Messages, suivis, recherche et profils restent ouverts.
  const FEED = /^\/(foryou|explore|discover|trending|shortdrama|live|tag|music|channel|topics)?(\/|$)/;
  const FEED_LINKS = ['foryou', 'explore', 'short-drama', 'live'].flatMap((name) => [
    `[data-e2e="nav-${name}"]`, `:is(a, button, [role="button"]):has([data-e2e="nav-${name}"])`,
  ]).join(', ');

  const CSS = `
    html { --sans-reels: 1 }
    html[data-sr-home] ${POST}, html[data-sr-explore] ${GRID} { visibility: hidden !important }
    html[data-sr-tab] ${TAB}, [data-sr-gone], a[href*="//applink.instagram.com"] { display: none !important }
    html[data-sr-shorts] :is(${SHORTS}) { display: none !important }
    html[data-sr-feed] :is(${FEED_LINKS}) { display: none !important }
    html[data-sr-cover] body { visibility: hidden !important }
    [data-sr-lock], [data-sr-solo] { overflow-y: hidden !important }
    [data-sr-wide] { width: 100vw !important; min-width: 100vw !important; max-width: none !important;
      aspect-ratio: auto !important; clip-path: none !important }
    video[data-sr-wide] { object-fit: cover !important }
    #sans-reels { position: fixed; left: 0; right: 0; z-index: 9; display: flex; flex-direction: column;
      align-items: center; justify-content: center; gap: 16px; padding: 24px; box-sizing: border-box;
      text-align: center; font: 15px/1.45 -apple-system, system-ui, sans-serif; touch-action: none }
    html[data-sr-cover] #sans-reels { visibility: visible }
    #sans-reels[hidden] { display: none }
    #sans-reels p { margin: 0; white-space: pre-line; opacity: .7 }
    #sans-reels button { border: 0; border-radius: 12px; padding: 12px 22px; background: #4a5df9; color: #fff;
      font: 600 15px -apple-system, system-ui, sans-serif }
  `;

  /** Feuille adoptée d'abord : Instagram interdit les balises <style> ajoutées. La balise ne sert que de secours. */
  function applyStyle() {
    const applied = () => getComputedStyle(root).getPropertyValue('--sans-reels') !== '';
    if (applied()) return;
    try {
      const sheet = new CSSStyleSheet();
      sheet.replaceSync(CSS);
      document.adoptedStyleSheets = [...document.adoptedStyleSheets, sheet];
    } catch {}
    if (applied() || document.getElementById('sans-reels-style')) return;
    const style = document.createElement('style');
    style.id = 'sans-reels-style';
    style.textContent = CSS;
    (document.head ?? root).append(style);
  }

  // Une page rechargée perd les variables, pas sessionStorage.
  const memory = {
    get: (key) => { try { return sessionStorage.getItem('sr.' + key); } catch { return null; } },
    set: (key, value) => { try { value == null ? sessionStorage.removeItem('sr.' + key) : sessionStorage.setItem('sr.' + key, value); } catch {} },
  };

  /** Ce que l'app autorise ; `null` tant qu'elle n'a pas répondu : tout est caché, mais on ne quitte aucune page. */
  let open = null;
  let leaving = false;
  let panel = null;

  function page() {
    const path = location.pathname;
    if (site === 'youtube') return path.startsWith('/shorts') ? { kind: 'short' } : { kind: 'other' };
    if (site === 'tiktok') {
      const video = path.match(/^\/@[^/]+\/(?:video|photo)\/(\d+)/);
      return video ? { kind: 'video', id: video[1] } : { kind: FEED.test(path) ? 'feed' : 'other' };
    }
    if (/^\/reels\/?$/.test(path)) return { kind: 'reel' };
    const reel = path.match(/^\/(?:[\w.]+\/)?reels?\/([\w-]+)/);
    if (reel) return { kind: 'reel', id: reel[1] };
    if (/^\/explore\/?$/.test(path)) return { kind: 'explore' };
    if (path === '/') {
      const variant = new URLSearchParams(location.search).get('variant');
      return { kind: variant === 'following' || variant === 'favorites' ? 'following' : 'home' };
    }
    return { kind: 'other' };
  }

  /** Page où revenir : jamais un fil caché ni l'écran de connexion, qui renverraient aussitôt ailleurs. */
  function remember(here) {
    if (here.kind !== 'feed' && !location.pathname.startsWith('/login')) memory.set('back', location.pathname + location.search);
    memory.set('shared', null);
  }

  /** TikTok : la vidéo choisie est autorisée, pas celle qui s'enchaîne derrière. */
  function isChosen(here) {
    if (memory.get('shared') === null) memory.set('shared', here.id);
    return memory.get('shared') === here.id;
  }

  /** Réel ouvert depuis une conversation : lui seul est autorisé, pas le suivant. */
  function isShared(here) {
    if (here.kind !== 'reel') {
      remember(here);
      return false;
    }
    if (memory.get('shared') === null) {
      memory.set('shared', (memory.get('back') ?? '').startsWith('/direct/') ? here.id ?? '' : '');
    }
    return !!here.id && memory.get('shared') === here.id;
  }

  /**
   * Vidéo ouverte depuis une conversation, ou `undefined`. L'adresse ne suffit pas : Instagram peut enchaîner
   * les réels sans la changer. Dans la conversation elle-même, un aperçu est bien plus petit que l'écran.
   */
  function soloVideo() {
    const path = location.pathname;
    if (memory.get('path') !== path) {
      memory.set('fromChat', (memory.get('path') ?? '').startsWith('/direct/') ? path : null);
      memory.set('path', path);
    }
    const chat = path.startsWith('/direct/') || memory.get('fromChat') === path;
    const { id } = page();
    if (!chat && !(id && memory.get('shared') === id)) return;
    return [...document.querySelectorAll('video')].find((v) => {
      const box = v.getBoundingClientRect();
      return (box.width >= innerWidth * 0.8 || box.height >= innerHeight * 0.75) && box.bottom > 0 && box.top < innerHeight
        && box.right > 0 && box.left < innerWidth;
    });
  }

  /** Fige la zone qui fait défiler les réels ; les commentaires, dans leur propre zone, restent libres. */
  function holdSolo() {
    const video = soloVideo();
    const scroller = video && scrollerOf(video);
    document.querySelectorAll('[data-sr-solo]').forEach((e) => e !== scroller && e.removeAttribute('data-sr-solo'));
    scroller?.setAttribute('data-sr-solo', '');
    if (video) widen(video);
  }

  /** Instagram cale le cadre de la vidéo en 9:16 sur la hauteur : sous notre barre, il est trop étroit et coupe la droite. */
  function widen(video) {
    for (let e = video; e && e !== document.body; e = e.parentElement) {
      const { width } = e.getBoundingClientRect();
      if (width > innerWidth / 2 && width < innerWidth - 1) e.setAttribute('data-sr-wide', '');
    }
  }

  // Certains lecteurs suivent le doigt sans défilement : le geste vertical est arrêté avant la page.
  let start = null;
  const point = (e) => e.touches?.[0] ?? e;
  function onStart(e) { const { clientX, clientY } = point(e); start = { x: clientX, y: clientY }; }
  function onMove(e) {
    if (site !== 'instagram' || !root) return;
    if (e.type !== 'wheel') {
      const { clientX, clientY } = point(e);
      if (!start || Math.abs(clientY - start.y) < Math.abs(clientX - start.x)) return;
    }
    const video = soloVideo();
    if (!video) return;
    for (let n = e.target; n instanceof Element && n !== document.body; n = n.parentElement) {
      if (n.scrollHeight > n.clientHeight + 1 && /auto|scroll/.test(getComputedStyle(n).overflowY) && !n.contains(video)) return;
    }
    if (e.cancelable) e.preventDefault();
    e.stopImmediatePropagation();
  }
  for (const type of ['touchstart', 'pointerdown']) addEventListener(type, onStart, { capture: true, passive: true });
  for (const type of ['touchmove', 'pointermove', 'wheel']) addEventListener(type, onMove, { capture: true, passive: false });

  function update() {
    root = document.documentElement;
    if (leaving || !root) return;
    applyStyle();

    const here = page();
    if (here.kind === 'short' || here.kind === 'reel') {
      const allowed = isShared(here) || (here.kind === 'reel' ? open?.reels : open?.shorts);
      root.toggleAttribute('data-sr-cover', !allowed);
      if (!allowed && open) return leave();
    } else if (here.kind === 'video') {
      const allowed = isChosen(here) || open?.tiktok;
      root.toggleAttribute('data-sr-cover', !allowed);
      if (!allowed && open) return leave();
    } else {
      remember(here);
      root.toggleAttribute('data-sr-cover', here.kind === 'feed' && !open?.tiktok);
    }
    if (site === 'instagram') holdSolo();

    root.toggleAttribute('data-sr-tab', !open?.reels);
    root.toggleAttribute('data-sr-shorts', !open?.shorts);
    root.toggleAttribute('data-sr-feed', !open?.tiktok);
    root.toggleAttribute('data-sr-home', here.kind === 'home' && !open?.forYou);
    root.toggleAttribute('data-sr-explore', here.kind === 'explore' && !open?.explore);
    if (site === 'instagram' && document.body) {
      closeTabGap();
      showPanel(here);
    }
    if (site === 'tiktok' && document.body) showFeedPanel();
    document.querySelectorAll('video').forEach(silence);
  }

  function leave() {
    leaving = true;
    document.querySelectorAll('video').forEach(silence);
    location.replace(memory.get('back') ?? (site === 'tiktok' ? '/messages' : '/'));
  }

  /** Une vidéo cachée ne doit pas continuer à jouer son son. */
  function silence(video) {
    if (!root) return;
    const covered = root.hasAttribute('data-sr-cover');
    const hidden = root.hasAttribute('data-sr-home') || root.hasAttribute('data-sr-explore');
    if (!video.paused && (covered || (hidden && getComputedStyle(video).visibility === 'hidden'))) video.pause();
  }

  /** Retire aussi la case qui entoure l'icône Réels, pour que les autres se resserrent. */
  function closeTabGap() {
    if (open?.reels) return document.querySelectorAll('[data-sr-gone]').forEach((e) => e.removeAttribute('data-sr-gone'));
    for (const link of document.querySelectorAll(TAB)) {
      let box = link;
      while (box.parentElement && box.parentElement !== document.body && box.parentElement.querySelectorAll('a').length === 1) box = box.parentElement;
      if (box !== link) box.setAttribute('data-sr-gone', '');
    }
  }

  function placePanel(buttons) {
    if (!panel) {
      panel = document.createElement('div');
      panel.id = 'sans-reels';
      panel.append(document.createElement('p'), ...buttons.map(([label, target]) => {
        const button = document.createElement('button');
        button.textContent = label;
        button.addEventListener('click', () => location.assign(target));
        return button;
      }));
      panel.addEventListener('touchmove', (e) => e.preventDefault(), { passive: false });
    }
    if (!panel.isConnected) document.body.append(panel);
  }

  /** TikTok : le fil entier est remplacé par deux portes de sortie. Pas de renvoi automatique, qui pourrait tourner en rond. */
  function showFeedPanel() {
    if (page().kind !== 'feed' || open?.tiktok) {
      if (panel) panel.hidden = true;
      return;
    }
    placePanel([['Ouvrir les messages', '/messages'], ['Voir les suivis', '/following']]);
    panel.firstChild.textContent = 'Fil « Pour toi » masqué.\nMessages, suivis et profils restent ouverts.';
    panel.style.inset = '0';
    paintPanel();
  }

  function showPanel(here) {
    const selector = root.hasAttribute('data-sr-home') ? POST : root.hasAttribute('data-sr-explore') ? GRID : null;
    const first = selector && [...document.querySelectorAll(selector)].find((e) => e.getBoundingClientRect().height > 0);
    const locked = document.querySelector('[data-sr-lock]');
    const searching = [...document.querySelectorAll('main input')].some((i) => i.value || i === document.activeElement);
    if (!first || (here.kind === 'explore' && searching) || dialogOpen()) {
      locked?.removeAttribute('data-sr-lock');
      if (panel) panel.hidden = true;
      return;
    }

    const scroller = scrollerOf(first);
    if (locked !== scroller) {
      locked?.removeAttribute('data-sr-lock');
      scroller.setAttribute('data-sr-lock', '');
    }
    if (scroller.scrollTop) scroller.scrollTop = 0;

    placePanel([['Voir les suivis', '/?variant=following']]);
    panel.firstChild.textContent = here.kind === 'home'
      ? 'Fil « Pour vous » masqué.\nLes stories restent en haut.'
      : 'Rien à faire défiler ici.\nLa recherche reste disponible en haut.';
    panel.lastChild.hidden = here.kind !== 'home';
    panel.style.top = Math.max(0, first.getBoundingClientRect().top) + 'px';
    panel.style.bottom = barHeight() + 'px';
    paintPanel();
  }

  function paintPanel() {
    const background = getComputedStyle(document.body).backgroundColor;
    const [r, g, b, a = 1] = (background.match(/[\d.]+/g) ?? [255, 255, 255]).map(Number);
    panel.style.background = a ? `rgb(${r}, ${g}, ${b})` : '#fff';
    panel.style.color = a && r + g + b < 384 ? '#f5f5f5' : '#0c1014';
    panel.hidden = false;
  }

  function scrollerOf(element) {
    for (let e = element.parentElement; e && e !== document.body; e = e.parentElement) {
      if (e.matches('[data-sr-lock], [data-sr-solo]') || /auto|scroll/.test(getComputedStyle(e).overflowY)) return e;
    }
    return document.scrollingElement ?? root;
  }

  /** Hauteur de la barre d'icônes du bas, qui doit rester utilisable. */
  function barHeight() {
    let top = innerHeight;
    for (const link of document.querySelectorAll('a[href^="/explore/"], a[href*="/direct/"]')) {
      for (let e = link; e && e !== document.body; e = e.parentElement) {
        const box = e.getBoundingClientRect();
        if (!box.height) continue;
        if (box.top < innerHeight * 0.8) break;
        top = Math.min(top, box.top);
      }
    }
    return innerHeight - top;
  }

  function dialogOpen() {
    return [...document.querySelectorAll('[role="dialog"]')].some((d) => {
      const box = d.getBoundingClientRect();
      return box.width && box.height && getComputedStyle(d).visibility !== 'hidden' && !d.querySelector('main');
    });
  }

  async function ask() {
    if (document.visibilityState !== 'visible') return;
    const here = page();
    const watching = here.kind === 'reel' && !!open?.reels && !isShared(here);
    try {
      open = await window.webkit.messageHandlers.sansReels.postMessage({ site, watching });
      update();
    } catch {
      // L'app n'a pas répondu : on garde la dernière règle connue.
    }
  }

  let seen = null;
  setInterval(() => {
    if (location.href === seen && root === document.documentElement) return;
    seen = location.href;
    update();
  }, 100);
  setInterval(ask, 500);
  addEventListener('pageshow', () => { leaving = false; update(); });
  document.addEventListener('play', (e) => e.target instanceof HTMLVideoElement && silence(e.target), true);
  update();
  ask();
})();
