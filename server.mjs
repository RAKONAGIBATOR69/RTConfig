import http from 'node:http';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const ASSETS_DIR = path.join(__dirname, '.github', 'assets');
const PORT = Number(process.env.PORT) || 3000;

const MIME = {
  '.html': 'text/html; charset=utf-8',
  '.svg': 'image/svg+xml',
  '.png': 'image/png',
  '.jpg': 'image/jpeg',
  '.jpeg': 'image/jpeg',
  '.gif': 'image/gif',
  '.mp4': 'video/mp4',
  '.webp': 'image/webp',
  '.json': 'application/json; charset=utf-8',
  '.md': 'text/plain; charset=utf-8',
};

const PAGE_HTML = `<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1" />
  <title>RTConfig — Preview</title>
  <style>
    * { box-sizing: border-box; margin: 0; padding: 0; }
    :root {
      color-scheme: dark;
      --bg: #06060b;
      --glass: rgba(20, 20, 32, 0.56);
      --border: rgba(255, 255, 255, 0.12);
      --ruby: #e11d48;
      --violet: #a855f7;
      --text: #f4f4f5;
      --muted: #a1a1aa;
    }
    body {
      min-height: 100vh;
      font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
      color: var(--text);
      background:
        radial-gradient(circle at 18% 12%, rgba(225, 29, 72, 0.22), transparent 42%),
        radial-gradient(circle at 82% 18%, rgba(168, 85, 247, 0.22), transparent 45%),
        radial-gradient(circle at 50% 85%, rgba(56, 189, 248, 0.12), transparent 48%),
        var(--bg);
      padding: 28px 18px 64px;
      line-height: 1.55;
    }
    .wrap {
      max-width: 1040px;
      margin: 0 auto;
      display: flex;
      flex-direction: column;
      gap: 24px;
    }
    .topbar {
      display: flex;
      justify-content: space-between;
      align-items: center;
      gap: 10px;
      padding: 10px 14px;
      border-radius: 16px;
      background: var(--glass);
      border: 1px solid var(--border);
      backdrop-filter: blur(18px);
      -webkit-backdrop-filter: blur(18px);
    }
    .brand {
      display: flex;
      align-items: center;
      gap: 8px;
      font-weight: 700;
      font-size: 14px;
      letter-spacing: 0.3px;
      min-width: 0;
      overflow: hidden;
      text-overflow: ellipsis;
      white-space: nowrap;
    }
    .brand img {
      width: 26px;
      height: 26px;
      flex-shrink: 0;
    }
    .lang {
      display: flex;
      gap: 6px;
      flex-shrink: 0;
    }
    .lang button {
      border: 1px solid var(--border);
      background: rgba(255, 255, 255, 0.04);
      color: var(--muted);
      padding: 6px 12px;
      border-radius: 10px;
      font-weight: 600;
      font-size: 12px;
      cursor: pointer;
      transition: all 0.2s ease;
    }
    .lang button.active {
      color: #fff;
      background: linear-gradient(135deg, var(--ruby), var(--violet));
      border-color: transparent;
    }
    .hero {
      text-align: center;
      padding: 28px 20px 24px;
      border-radius: 24px;
      background: var(--glass);
      border: 1px solid var(--border);
      backdrop-filter: blur(22px);
      -webkit-backdrop-filter: blur(22px);
      box-shadow: 0 24px 60px rgba(0, 0, 0, 0.45);
    }
    .hero-logo {
      width: 72px;
      height: 72px;
      margin-bottom: 8px;
      filter: drop-shadow(0 0 18px rgba(168, 85, 247, 0.45));
    }
    .hero h1 {
      font-size: 40px;
      letter-spacing: 0.5px;
      margin-bottom: 6px;
    }
    .hero p {
      color: var(--muted);
      margin-bottom: 20px;
    }
    .media {
      width: 100%;
      border-radius: 16px;
      border: 1px solid rgba(255, 255, 255, 0.14);
      display: block;
      background: #05050a;
    }
    .card {
      padding: 24px;
      border-radius: 22px;
      background: var(--glass);
      border: 1px solid var(--border);
      backdrop-filter: blur(20px);
      -webkit-backdrop-filter: blur(20px);
    }
    .card h2 {
      text-align: center;
      font-size: 22px;
      margin-bottom: 8px;
    }
    .card .sub {
      text-align: center;
      color: var(--muted);
      font-size: 14px;
      margin-bottom: 18px;
    }
    .grid {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(300px, 1fr));
      gap: 18px;
    }
    .item h3 {
      margin: 12px 0 6px;
      font-size: 17px;
    }
    .item p {
      color: var(--muted);
      font-size: 13.5px;
    }
    .divider { width: 100%; display: block; }
  </style>
</head>
<body>
  <div class="wrap">
    <div class="topbar">
      <div class="brand">
        <img src="/assets/rtc_logo_transparent.png" alt="RTC" />
        <span>RTConfig · v0.2.2-α248</span>
      </div>
      <div class="lang">
        <button id="btn-en" class="active" onclick="setLang('en')">EN</button>
        <button id="btn-ru" onclick="setLang('ru')">RU</button>
      </div>
    </div>

    <section class="hero">
      <img class="hero-logo" src="/assets/rtc_logo_transparent.png" alt="RTConfig Logo" />
      <h1>RTConfig</h1>
      <p data-en="Config, HUD & Visual Suite for Minecraft 1.8.9 (Forge)"
         data-ru="Конфиг, HUD и визуальный набор для Minecraft 1.8.9 (Forge)">Config, HUD &amp; Visual Suite for Minecraft 1.8.9 (Forge)</p>
      <img class="media" src="/assets/banner.jpg" alt="RTConfig Hero Banner" />
      <div style="margin-top: 16px;">
        <img id="specs-svg" src="/assets/glass_specs.svg" alt="Specs" style="width:100%;display:block;" />
      </div>
    </section>

    <img class="divider" src="/assets/glass_divider.svg" alt="" />

    <section class="card">
      <h2 data-en="Three Menu Versions" data-ru="Три версии меню">Three Menu Versions</h2>
      <p class="sub" data-en="Switch anytime between Old, Normal, and New right from the top bar."
         data-ru="Переключается в любой момент между Старое, Обычное и Новое.">Switch anytime between Old, Normal, and New right from the top bar.</p>
      <img class="media" src="/assets/menu_versions.jpg" alt="Menu Versions" />
    </section>

    <section class="card">
      <div class="grid">
        <div class="item">
          <h3 data-en="HUD & Gameplay" data-ru="HUD и геймплей">HUD &amp; Gameplay</h3>
          <p data-en="FPS, CPS, Ping, Coordinates, Keystrokes, Armor, BedWars Resources, FastBuy, Auto-GG, Reconnect & live Edit HUD."
             data-ru="FPS, CPS, Ping, координаты, Keystrokes, броня, ресурсы BedWars, FastBuy, Auto-GG, Reconnect и Edit HUD.">FPS, CPS, Ping, Coordinates, Keystrokes, Armor, BedWars Resources, FastBuy, Auto-GG, Reconnect &amp; live Edit HUD.</p>
        </div>
        <div class="item">
          <h3 data-en="Menus, Editors & Media" data-ru="Меню, редакторы и медиа">Menus, Editors &amp; Media</h3>
          <p data-en="Global Cyrillic Font, Main Menu Layout Editor, Crosshair animation editor, Skin & Cape Manager, Custom Cursor & Gallery."
             data-ru="Общий шрифт с кириллицей, редактор главного меню, редактор прицела, скины и плащи, курсор и галерея.">Global Cyrillic Font, Main Menu Layout Editor, Crosshair animation editor, Skin &amp; Cape Manager, Custom Cursor &amp; Gallery.</p>
        </div>
      </div>
    </section>

    <img class="divider" src="/assets/glass_divider.svg" alt="" />

    <section class="card">
      <h2 data-en="Themes & Glow" data-ru="Темы и свечение">Themes &amp; Glow</h2>
      <p class="sub" data-en="13 built-in themes + Full RGB, Transparent, and per-profile button glow modes."
         data-ru="13 встроенных тем + RGB, прозрачный стиль и режимы свечения кнопок.">13 built-in themes + Full RGB, Transparent, and per-profile button glow modes.</p>
      <img class="media" src="/assets/themes_palette.jpg" alt="Themes" />
      <div style="margin-top: 16px;">
        <img src="/assets/glass_themes.svg" alt="All 13 Themes" style="width:100%;display:block;" />
      </div>
    </section>

    <img src="/assets/glass_footer.svg" alt="RTConfig Footer" style="width:100%;display:block;" />
  </div>

  <script>
    function setLang(lang) {
      document.documentElement.lang = lang;
      document.getElementById('btn-en').classList.toggle('active', lang === 'en');
      document.getElementById('btn-ru').classList.toggle('active', lang === 'ru');
      document.getElementById('specs-svg').src = lang === 'ru'
        ? '/assets/glass_specs_ru.svg'
        : '/assets/glass_specs.svg';
      document.querySelectorAll('[data-en]').forEach((el) => {
        el.textContent = el.getAttribute(lang === 'ru' ? 'data-ru' : 'data-en');
      });
    }
  </script>
</body>
</html>`;

function serveFile(req, res, filePath) {
  const stat = fs.statSync(filePath);
  const ext = path.extname(filePath).toLowerCase();
  const contentType = MIME[ext] || 'application/octet-stream';
  const range = req.headers.range;

  if (range && ext === '.mp4') {
    const match = /^bytes=(\d*)-(\d*)$/.exec(range);
    if (!match) {
      res.writeHead(416, { 'Content-Range': `bytes */${stat.size}` });
      res.end();
      return;
    }
    const start = match[1] ? Number(match[1]) : 0;
    const end = match[2] ? Math.min(Number(match[2]), stat.size - 1) : stat.size - 1;
    if (start > end || start >= stat.size) {
      res.writeHead(416, { 'Content-Range': `bytes */${stat.size}` });
      res.end();
      return;
    }
    res.writeHead(206, {
      'Content-Type': contentType,
      'Content-Range': `bytes ${start}-${end}/${stat.size}`,
      'Accept-Ranges': 'bytes',
      'Content-Length': end - start + 1,
    });
    fs.createReadStream(filePath, { start, end }).pipe(res);
    return;
  }

  res.writeHead(200, {
    'Content-Type': contentType,
    'Content-Length': stat.size,
    'Cache-Control': 'public, max-age=300',
    ...(ext === '.mp4' ? { 'Accept-Ranges': 'bytes' } : {}),
  });
  fs.createReadStream(filePath).pipe(res);
}

const server = http.createServer((req, res) => {
  const urlPath = decodeURIComponent((req.url || '/').split('?')[0]);

  if (urlPath === '/' || urlPath === '/index.html') {
    res.writeHead(200, { 'Content-Type': 'text/html; charset=utf-8' });
    res.end(PAGE_HTML);
    return;
  }

  if (urlPath === '/health') {
    res.writeHead(200, { 'Content-Type': 'application/json; charset=utf-8' });
    res.end(JSON.stringify({ ok: true }));
    return;
  }

  if (urlPath.startsWith('/assets/') || urlPath.startsWith('/.github/assets/')) {
    const rel = urlPath.replace(/^\/(?:\.github\/)?assets\//, '');
    const resolved = path.resolve(ASSETS_DIR, rel);
    if (!resolved.startsWith(ASSETS_DIR + path.sep) || !fs.existsSync(resolved) || !fs.statSync(resolved).isFile()) {
      res.writeHead(404);
      res.end('Not found');
      return;
    }
    serveFile(req, res, resolved);
    return;
  }

  if (urlPath === '/README.md' || urlPath === '/README.ru.md') {
    const mdPath = path.join(__dirname, urlPath.slice(1));
    if (fs.existsSync(mdPath)) {
      serveFile(req, res, mdPath);
      return;
    }
  }

  res.writeHead(404);
  res.end('Not found');
});

server.listen(PORT, '0.0.0.0', () => {
  console.log(`RTConfig preview server listening on http://0.0.0.0:${PORT}`);
});
