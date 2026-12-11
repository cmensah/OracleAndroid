#!/usr/bin/env node
/**
 * ORACLE — Script de validation, fusion de lots, veille Polymarket et génération GitHub Pages.
 * Usage :
 *   node scripts/build-content.mjs                          # Valide + génère public/content et app/src/main/assets/content
 *   node scripts/build-content.mjs --pages                  # Génère aussi dist-pages/ pour GitHub Pages
 *   node scripts/build-content.mjs --pages --refresh-polymarket
 */

import crypto from 'node:crypto';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const ROOT = path.resolve(__dirname, '..');

const CONTENT_DIR = path.join(ROOT, 'content');
const LOTS_DIR = path.join(CONTENT_DIR, 'lots');
const PUBLIC_CONTENT_DIR = path.join(ROOT, 'public', 'content');
const ANDROID_ASSETS_DIR = path.join(ROOT, 'app', 'src', 'main', 'assets', 'content');
const PAGES_OUT_DIR = path.join(ROOT, 'dist-pages');
const HISTORY_FILE = path.join(CONTENT_DIR, 'polymarket-history.json');

const args = new Set(process.argv.slice(2));
const shouldGeneratePages = args.has('--pages');
const shouldRefreshPolymarket = args.has('--refresh-polymarket');

const VALID_DATE_TYPES = new Set(['DATE_ANNOUNCED', 'AI_ESTIMATE', 'UNSPECIFIED']);
const VALID_PRIORITIES = new Set(['VERY_HIGH', 'HIGH', 'MEDIUM']);

function readJson(filePath) {
  const raw = fs.readFileSync(filePath, 'utf8');
  try {
    return JSON.parse(raw);
  } catch (err) {
    throw new Error(`JSON invalide dans ${path.relative(ROOT, filePath)} : ${err.message}`);
  }
}

function sha256(content) {
  return crypto.createHash('sha256').update(content, 'utf8').digest('hex');
}

function ensureDir(dirPath) {
  fs.mkdirSync(dirPath, { recursive: true });
}

function validateCategories(data) {
  if (!data || !Array.isArray(data.categories) || data.categories.length === 0) {
    throw new Error('categories.json doit contenir un tableau "categories" non vide.');
  }
  const ids = new Set();
  for (const cat of data.categories) {
    if (!cat.id || !cat.label || !cat.colorHex) {
      throw new Error(`Catégorie incomplète : ${JSON.stringify(cat)}`);
    }
    if (!/^#[0-9A-Fa-f]{6}$/.test(cat.colorHex)) {
      throw new Error(`Couleur hex invalide pour la catégorie ${cat.id} : ${cat.colorHex}`);
    }
    if (ids.has(cat.id)) {
      throw new Error(`Identifiant de catégorie en double : ${cat.id}`);
    }
    ids.add(cat.id);
  }
  return ids;
}

function validateSources(data) {
  if (!data || !Array.isArray(data.sources) || data.sources.length === 0) {
    throw new Error('sources.json doit contenir un tableau "sources" non vide.');
  }
  const ids = new Set();
  for (const src of data.sources) {
    if (!src.id || !src.name || !src.type) {
      throw new Error(`Source incomplète : ${JSON.stringify(src)}`);
    }
    if (src.priority && !VALID_PRIORITIES.has(src.priority)) {
      throw new Error(`Priorité invalide pour ${src.id} : ${src.priority}`);
    }
    if (ids.has(src.id)) {
      throw new Error(`Identifiant de source en double : ${src.id}`);
    }
    ids.add(src.id);
  }
  return ids;
}

function loadAndMergeLots(sourceIds) {
  if (!fs.existsSync(LOTS_DIR)) {
    throw new Error('Le dossier content/lots/ est introuvable.');
  }
  const lotFiles = fs
    .readdirSync(LOTS_DIR)
    .filter((f) => f.endsWith('.json'))
    .sort((a, b) => a.localeCompare(b));

  if (lotFiles.length === 0) {
    throw new Error('Aucun fichier de lot trouvé dans content/lots/.');
  }

  const merged = new Map();
  let latestCreatedAt = '2026-12-11T00:00:00Z';

  for (const fileName of lotFiles) {
    const filePath = path.join(LOTS_DIR, fileName);
    const lot = readJson(filePath);
    if (!Array.isArray(lot.predictions)) {
      throw new Error(`Le lot ${fileName} doit contenir un tableau "predictions".`);
    }
    if (lot.createdAt && lot.createdAt > latestCreatedAt) {
      latestCreatedAt = lot.createdAt;
    }

    for (const item of lot.predictions) {
      if (!item.id || typeof item.id !== 'string') {
        throw new Error(`Prédiction sans identifiant stable dans ${fileName}.`);
      }

      if (item.deleted === true) {
        merged.delete(item.id);
        continue;
      }

      // Validation stricte des champs obligatoires
      const requiredFields = ['shortTitle', 'fullTitle', 'summary', 'speakerName', 'sourceId', 'categoryId', 'dateType', 'dateLabel'];
      for (const field of requiredFields) {
        if (!item[field] || typeof item[field] !== 'string') {
          throw new Error(`Champ obligatoire manquant (${field}) pour la prédiction "${item.id}" dans ${fileName}.`);
        }
      }
      if (!VALID_DATE_TYPES.has(item.dateType)) {
        throw new Error(`dateType invalide ("${item.dateType}") pour "${item.id}" dans ${fileName}.`);
      }
      if (!sourceIds.has(item.sourceId)) {
        throw new Error(`sourceId inconnu ("${item.sourceId}") pour "${item.id}" dans ${fileName}.`);
      }
      if (item.platformSourceId && !sourceIds.has(item.platformSourceId)) {
        throw new Error(`platformSourceId inconnu ("${item.platformSourceId}") pour "${item.id}" dans ${fileName}.`);
      }
      if (!item.sourceReference || !item.sourceReference.title || !item.sourceReference.url) {
        throw new Error(`sourceReference incomplète pour "${item.id}" dans ${fileName}.`);
      }

      const previous = merged.get(item.id);
      merged.set(item.id, {
        ...previous,
        ...item,
        lotId: lot.lotId || fileName.replace(/\.json$/, ''),
      });
    }
  }

  return {
    predictions: Array.from(merged.values()),
    latestCreatedAt,
    lotCount: lotFiles.length,
  };
}

async function fetchPolymarketSnapshot(polyConfig) {
  const query = polyConfig.slug
    ? `https://gamma-api.polymarket.com/events?slug=${encodeURIComponent(polyConfig.slug)}&limit=1`
    : `https://gamma-api.polymarket.com/events?active=true&closed=false&limit=20`;

  const response = await fetch(query, {
    headers: { Accept: 'application/json', 'User-Agent': 'ORACLE-Observatoire/1.0' },
  });
  if (!response.ok) {
    throw new Error(`HTTP ${response.status} depuis gamma-api.polymarket.com`);
  }
  const events = await response.json();
  if (!Array.isArray(events) || events.length === 0) return null;

  let chosenEvent = events[0];
  if (!polyConfig.slug && polyConfig.searchQuery) {
    const terms = polyConfig.searchQuery.toLowerCase().split(/\s+/).filter((w) => w.length > 2);
    const scored = events
      .map((ev) => {
        const hay = `${ev.title || ''} ${ev.slug || ''}`.toLowerCase();
        const score = terms.reduce((acc, term) => acc + (hay.includes(term) ? 1 : 0), 0);
        return { ev, score };
      })
      .sort((a, b) => b.score - a.score);
    if (scored[0] && scored[0].score >= Math.min(2, terms.length)) {
      chosenEvent = scored[0].ev;
    } else {
      return null;
    }
  }

  const markets = Array.isArray(chosenEvent.markets) ? chosenEvent.markets : [];
  if (markets.length === 0) return null;

  let bestOutcome = null;
  let bestProb = -1;

  for (const market of markets) {
    try {
      const outcomes = typeof market.outcomes === 'string' ? JSON.parse(market.outcomes) : market.outcomes;
      const prices = typeof market.outcomePrices === 'string' ? JSON.parse(market.outcomePrices) : market.outcomePrices;
      if (!Array.isArray(outcomes) || !Array.isArray(prices)) continue;

      if (outcomes.length === 2 && outcomes[0] === 'Yes') {
        const prob = Number.parseFloat(prices[0]);
        if (!Number.isNaN(prob) && prob > bestProb) {
          bestProb = prob;
          bestOutcome = market.groupItemTitle || market.question || chosenEvent.title;
        }
      } else {
        outcomes.forEach((label, idx) => {
          const prob = Number.parseFloat(prices[idx]);
          if (!Number.isNaN(prob) && prob > bestProb) {
            bestProb = prob;
            bestOutcome = String(label);
          }
        });
      }
    } catch {
      // Ignore unparseable market row
    }
  }

  if (bestProb < 0) return null;

  return {
    probability: Math.round(bestProb * 1000) / 10, // pourcentage à 1 décimale
    leadingOutcome: bestOutcome,
    eventUrl: chosenEvent.slug ? `https://polymarket.com/event/${chosenEvent.slug}` : 'https://polymarket.com/',
    fetchedAt: new Date().toISOString(),
  };
}

async function applyPolymarketRefresh(predictions) {
  let historyStore = {};
  if (fs.existsSync(HISTORY_FILE)) {
    try {
      historyStore = readJson(HISTORY_FILE);
    } catch {
      historyStore = {};
    }
  }

  let updatedCount = 0;

  for (const pred of predictions) {
    if (!pred.polymarket) continue;
    const savedHistory = Array.isArray(historyStore[pred.id]) ? historyStore[pred.id] : [];
    pred.polymarket.history = savedHistory;

    if (shouldRefreshPolymarket) {
      try {
        const snap = await fetchPolymarketSnapshot(pred.polymarket);
        if (snap) {
          pred.polymarket.currentProbability = snap.probability;
          pred.polymarket.leadingOutcome = snap.leadingOutcome;
          pred.polymarket.updatedAt = snap.fetchedAt;
          if (snap.eventUrl) {
            pred.sourceReference.url = snap.eventUrl;
          }
          const nextHistory = [
            ...savedHistory,
            {
              recordedAt: snap.fetchedAt,
              probability: snap.probability,
              leadingOutcome: snap.leadingOutcome,
            },
          ].slice(-90);
          pred.polymarket.history = nextHistory;
          historyStore[pred.id] = nextHistory;
          updatedCount += 1;
        }
      } catch (err) {
        console.warn(`[Polymarket] Impossible d’actualiser ${pred.id} : ${err.message}`);
      }
    } else if (savedHistory.length > 0 && pred.polymarket.currentProbability == null) {
      const latest = savedHistory[savedHistory.length - 1];
      pred.polymarket.currentProbability = latest.probability;
      pred.polymarket.leadingOutcome = latest.leadingOutcome;
      pred.polymarket.updatedAt = latest.recordedAt;
    }
  }

  if (shouldRefreshPolymarket && updatedCount > 0) {
    fs.writeFileSync(HISTORY_FILE, JSON.stringify(historyStore, null, 2) + '\n', 'utf8');
  }

  return updatedCount;
}

function buildDownloadPageHtml({ apkUrl, contentVersion, predictionCount, sourceCount }) {
  const safeApkUrl = apkUrl || 'https://github.com/PSEUDO/DEPOT/releases/latest/download/oracle.apk';
  return `<!doctype html>
<html lang="fr">
  <head>
    <meta charset="UTF-8" />
    <meta name="viewport" content="width=device-width, initial-scale=1.0" />
    <title>ORACLE — Télécharger l’application Android</title>
    <meta name="description" content="Observatoire éditorial des prédictions du futur pour Android. Téléchargez ORACLE (APK signé)." />
    <link rel="preconnect" href="https://fonts.googleapis.com" />
    <link rel="preconnect" href="https://fonts.gstatic.com" crossorigin />
    <link href="https://fonts.googleapis.com/css2?family=Bricolage+Grotesque:wght@600;700;800&family=Figtree:wght@400;500;600&display=swap" rel="stylesheet" />
    <style>
      :root {
        --bg: #F7F6F3;
        --surface: #FFFFFF;
        --ink: #17151F;
        --muted: #66636F;
        --border: rgba(23, 21, 31, 0.08);
      }
      @media (prefers-color-scheme: dark) {
        :root {
          --bg: #111016;
          --surface: #1C1A23;
          --ink: #F5F4F8;
          --muted: #A5A1B0;
          --border: rgba(245, 244, 248, 0.1);
        }
      }
      * { box-sizing: border-box; }
      body {
        margin: 0;
        background: var(--bg);
        color: var(--ink);
        font-family: 'Figtree', system-ui, -apple-system, sans-serif;
        line-height: 1.55;
      }
      .wrap {
        max-width: 780px;
        margin: 0 auto;
        padding: 40px 20px 72px;
      }
      header {
        display: flex;
        align-items: center;
        justify-content: space-between;
        margin-bottom: 40px;
      }
      .brand {
        font-family: 'Bricolage Grotesque', sans-serif;
        font-weight: 800;
        letter-spacing: -0.03em;
        font-size: 1.5rem;
      }
      .meta {
        font-size: 0.875rem;
        color: var(--muted);
        font-variant-numeric: tabular-nums;
      }
      .hero {
        background: var(--surface);
        border: 1px solid var(--border);
        border-radius: 32px;
        padding: 36px 28px;
        display: grid;
        gap: 28px;
        grid-template-columns: 1fr;
      }
      @media (min-width: 680px) {
        .hero {
          grid-template-columns: 1.3fr 0.7fr;
          align-items: center;
          padding: 44px 40px;
        }
      }
      h1 {
        font-family: 'Bricolage Grotesque', sans-serif;
        font-size: clamp(2rem, 4.5vw, 3rem);
        line-height: 1.05;
        letter-spacing: -0.03em;
        margin: 0 0 14px;
      }
      .lead {
        color: var(--muted);
        margin: 0 0 28px;
        font-size: 1.05rem;
      }
      .cta {
        display: inline-flex;
        align-items: center;
        justify-content: center;
        min-height: 54px;
        padding: 14px 28px;
        border-radius: 18px;
        background: var(--ink);
        color: var(--bg);
        text-decoration: none;
        font-weight: 600;
        font-size: 1rem;
        transition: transform 150ms ease, opacity 150ms ease;
      }
      .cta:hover { opacity: 0.92; transform: translateY(-1px); }
      .qr-box {
        background: #FFFFFF;
        color: #17151F;
        border-radius: 24px;
        padding: 18px;
        text-align: center;
        border: 1px solid rgba(23, 21, 31, 0.08);
      }
      .qr-box canvas {
        width: 168px;
        height: 168px;
        display: block;
        margin: 0 auto 10px;
      }
      .qr-caption {
        font-size: 0.8rem;
        color: #66636F;
      }
      .swatches {
        display: grid;
        grid-template-columns: repeat(6, 1fr);
        gap: 8px;
        margin: 28px 0;
      }
      .swatch { height: 10px; border-radius: 999px; }
      .steps {
        display: grid;
        gap: 16px;
        margin-top: 32px;
      }
      @media (min-width: 680px) {
        .steps { grid-template-columns: repeat(3, 1fr); }
      }
      .step {
        background: var(--surface);
        border: 1px solid var(--border);
        border-radius: 24px;
        padding: 22px;
      }
      .step-num {
        font-family: 'Bricolage Grotesque', sans-serif;
        font-weight: 800;
        font-size: 1.4rem;
        margin-bottom: 8px;
      }
      .step h2 {
        font-family: 'Bricolage Grotesque', sans-serif;
        font-size: 1.05rem;
        margin: 0 0 6px;
      }
      .step p {
        margin: 0;
        font-size: 0.92rem;
        color: var(--muted);
      }
      footer {
        margin-top: 36px;
        font-size: 0.85rem;
        color: var(--muted);
        display: flex;
        flex-wrap: wrap;
        gap: 12px;
        justify-content: space-between;
      }
      footer a { color: inherit; }
    </style>
  </head>
  <body>
    <main class="wrap">
      <header>
        <div class="brand">ORACLE</div>
        <div class="meta">${predictionCount} prédictions · ${sourceCount} sources</div>
      </header>

      <section class="hero">
        <div>
          <h1>L’observatoire des prédictions du futur.</h1>
          <p class="lead">
            Application Android native, sobre et hors ligne. Les nouvelles prédictions se synchronisent automatiquement sans réinstaller l’application.
          </p>
          <a class="cta" href="${safeApkUrl}" download="oracle.apk">
            Télécharger ORACLE (APK)
          </a>
        </div>
        <div class="qr-box">
          <canvas id="qr-canvas" width="168" height="168" aria-label="QR code de téléchargement ORACLE"></canvas>
          <div class="qr-caption">Scannez depuis votre téléphone Android</div>
        </div>
      </section>

      <div class="swatches" aria-hidden="true">
        <div class="swatch" style="background:#BBA7FF"></div>
        <div class="swatch" style="background:#8CC8FF"></div>
        <div class="swatch" style="background:#D6F45B"></div>
        <div class="swatch" style="background:#FF9FCB"></div>
        <div class="swatch" style="background:#6EE2B0"></div>
        <div class="swatch" style="background:#FFA55C"></div>
      </div>

      <section class="steps" aria-label="Installation en 3 étapes">
        <article class="step">
          <div class="step-num">01</div>
          <h2>Téléchargez l’APK</h2>
          <p>Touchez le bouton « Télécharger ORACLE » ou scannez le QR code depuis votre téléphone Android.</p>
        </article>
        <article class="step">
          <div class="step-num">02</div>
          <h2>Autorisez l’installation</h2>
          <p>Ouvrez le fichier <strong>oracle.apk</strong>. Si Android le demande, autorisez l’installation depuis votre navigateur.</p>
        </article>
        <article class="step">
          <div class="step-num">03</div>
          <h2>Explorez sans compte</h2>
          <p>Lancez ORACLE : aucun compte requis. Le contenu se met ensuite à jour tout seul en arrière-plan.</p>
        </article>
      </section>

      <footer>
        <span>Dernière publication contenu : ${contentVersion}</span>
        <span>
          <a href="./manifest.json">manifest.json</a> ·
          <a href="./predictions.json">predictions.json</a> ·
          <a href="./sources.json">sources.json</a>
        </span>
      </footer>
    </main>

    <!-- Générateur QR autonome (léger, sans serveur tiers) -->
    <script src="https://cdn.jsdelivr.net/npm/qrcode-generator@1.4.4/qrcode.min.js"></script>
    <script>
      (function () {
        var url = ${JSON.stringify(safeApkUrl)};
        var canvas = document.getElementById('qr-canvas');
        if (!canvas || typeof qrcode !== 'function') return;
        var qr = qrcode(0, 'M');
        qr.addData(url);
        qr.make();
        var count = qr.getModuleCount();
        var ctx = canvas.getContext('2d');
        var size = canvas.width;
        var cell = size / (count + 4);
        ctx.fillStyle = '#FFFFFF';
        ctx.fillRect(0, 0, size, size);
        ctx.fillStyle = '#17151F';
        for (var r = 0; r < count; r++) {
          for (var c = 0; c < count; c++) {
            if (qr.isDark(r, c)) {
              ctx.fillRect(Math.floor((c + 2) * cell), Math.floor((r + 2) * cell), Math.ceil(cell), Math.ceil(cell));
            }
          }
        }
      })();
    </script>
  </body>
</html>
`;
}

async function main() {
  const categoriesData = readJson(path.join(CONTENT_DIR, 'categories.json'));
  const sourcesData = readJson(path.join(CONTENT_DIR, 'sources.json'));

  const categoryIds = validateCategories(categoriesData);
  const sourceIds = validateSources(sourcesData);
  const { predictions, latestCreatedAt, lotCount } = loadAndMergeLots(sourceIds);

  for (const pred of predictions) {
    if (!categoryIds.has(pred.categoryId)) {
      console.warn(`[Avertissement] Catégorie "${pred.categoryId}" absente de categories.json (un visuel par défaut sera utilisé).`);
    }
  }

  const polymarketUpdated = await applyPolymarketRefresh(predictions);

  const contentVersion =
    process.env.ORACLE_CONTENT_VERSION ||
    (polymarketUpdated > 0 ? new Date().toISOString() : latestCreatedAt);

  const latestAppVersionCode = Number.parseInt(process.env.ORACLE_LATEST_VERSION_CODE || '1', 10) || 1;
  const repoSlug = process.env.GITHUB_REPOSITORY || 'PSEUDO/DEPOT';
  const apkUrl =
    process.env.ORACLE_APK_URL ||
    `https://github.com/${repoSlug}/releases/latest/download/oracle.apk`;

  const categoriesJson = JSON.stringify(categoriesData, null, 2) + '\n';
  const sourcesJson = JSON.stringify(sourcesData, null, 2) + '\n';
  const predictionsPayload = {
    schemaVersion: 1,
    contentVersion,
    totalCount: predictions.length,
    predictions,
  };
  const predictionsJson = JSON.stringify(predictionsPayload, null, 2) + '\n';

  const manifestPayload = {
    schemaVersion: 1,
    contentVersion,
    files: {
      'predictions.json': sha256(predictionsJson),
      'sources.json': sha256(sourcesJson),
      'categories.json': sha256(categoriesJson),
    },
    latestAppVersionCode,
    apkUrl,
  };
  const manifestJson = JSON.stringify(manifestPayload, null, 2) + '\n';

  const outputDirs = [PUBLIC_CONTENT_DIR, ANDROID_ASSETS_DIR];
  if (shouldGeneratePages) {
    outputDirs.push(PAGES_OUT_DIR);
  }

  for (const dir of outputDirs) {
    ensureDir(dir);
    fs.writeFileSync(path.join(dir, 'categories.json'), categoriesJson, 'utf8');
    fs.writeFileSync(path.join(dir, 'sources.json'), sourcesJson, 'utf8');
    fs.writeFileSync(path.join(dir, 'predictions.json'), predictionsJson, 'utf8');
    fs.writeFileSync(path.join(dir, 'manifest.json'), manifestJson, 'utf8');
  }

  if (shouldGeneratePages) {
    const html = buildDownloadPageHtml({
      apkUrl,
      contentVersion,
      predictionCount: predictions.length,
      sourceCount: sourcesData.sources.length,
    });
    fs.writeFileSync(path.join(PAGES_OUT_DIR, 'index.html'), html, 'utf8');
    fs.writeFileSync(path.join(PAGES_OUT_DIR, '.nojekyll'), '', 'utf8');
  }

  console.log(
    `[ORACLE] Validation OK : ${predictions.length} prédictions (${lotCount} lot(s)), ` +
      `${sourcesData.sources.length} sources, ${categoriesData.categories.length} univers.` +
      (polymarketUpdated > 0 ? ` (${polymarketUpdated} cote(s) Polymarket actualisée(s))` : '')
  );
}

main().catch((err) => {
  console.error(`[ORACLE] ÉCHEC DE VALIDATION : ${err.message}`);
  process.exit(1);
});
