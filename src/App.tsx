import { useCallback, useEffect, useMemo, useState } from 'react';
import { ArrowLeft, ArrowRight, SlidersHorizontal, X } from 'lucide-react';
import type {
  Category,
  ContentManifest,
  EnrichedPrediction,
  Prediction,
  SourceItem,
  TimeFilter,
} from './types/oracle';
import {
  matchesSearch,
  matchesTimeFilter,
  sortAndEnrichPredictions,
} from './utils/oracleLogic';
import { CardStack } from './components/CardStack';
import { DetailSheet } from './components/DetailSheet';
import { FilterSheet, type ThemePreference } from './components/FilterSheet';

const CONTENT_CACHE_KEY = 'oracle_content_cache_v1';
const USER_PREFS_KEY = 'oracle_user_prefs_v1';

interface CachedContent {
  manifest: ContentManifest | null;
  categories: Category[];
  sources: SourceItem[];
  predictions: Prediction[];
}

interface StoredUserPrefs {
  readIds: string[];
  newIds: string[];
  lastSyncMs: number | null;
  lastContentVersion: string;
  hasSeenSwipeHint: boolean;
  themePref: ThemePreference;
}

const DEFAULT_PREFS: StoredUserPrefs = {
  readIds: [],
  newIds: [],
  lastSyncMs: null,
  lastContentVersion: '',
  hasSeenSwipeHint: false,
  themePref: 'system',
};

const TIME_TABS: { id: TimeFilter; label: string }[] = [
  { id: 'ALL', label: 'Toutes' },
  { id: 'UPCOMING', label: 'À venir' },
  { id: 'UNDATED', label: 'Sans date' },
  { id: 'PAST', label: 'Passées' },
];

function loadJsonStorage<T>(key: string, fallback: T): T {
  try {
    const raw = window.localStorage.getItem(key);
    return raw ? ({ ...fallback, ...JSON.parse(raw) } as T) : fallback;
  } catch {
    return fallback;
  }
}

export default function App() {
  const [content, setContent] = useState<CachedContent>(() =>
    loadJsonStorage<CachedContent>(CONTENT_CACHE_KEY, {
      manifest: null,
      categories: [],
      sources: [],
      predictions: [],
    })
  );

  const [prefs, setPrefs] = useState<StoredUserPrefs>(() =>
    loadJsonStorage<StoredUserPrefs>(USER_PREFS_KEY, DEFAULT_PREFS)
  );

  const [isDark, setIsDark] = useState(false);
  const [isSyncing, setIsSyncing] = useState(false);
  const [syncError, setSyncError] = useState<string | null>(null);
  const [recentNewCount, setRecentNewCount] = useState(0);

  const [timeFilter, setTimeFilter] = useState<TimeFilter>('ALL');
  const [selectedCategoryId, setSelectedCategoryId] = useState<string | null>(null);
  const [selectedSpeakerSourceId, setSelectedSpeakerSourceId] = useState<string | null>(null);
  const [searchQuery, setSearchQuery] = useState('');
  const [currentIndex, setCurrentIndex] = useState(0);

  const [filterOpen, setFilterOpen] = useState(false);
  const [detailCard, setDetailCard] = useState<EnrichedPrediction | null>(null);

  // Persistance isolée des préférences utilisateur (jamais écrasée par une synchro)
  useEffect(() => {
    try {
      window.localStorage.setItem(USER_PREFS_KEY, JSON.stringify(prefs));
    } catch {
      // Ignore quota errors
    }
  }, [prefs]);

  // Suivi automatique du thème système (avec possibilité de forcer clair/sombre dans Filtres)
  useEffect(() => {
    const mq = window.matchMedia('(prefers-color-scheme: dark)');
    const apply = () => {
      const dark =
        prefs.themePref === 'dark' || (prefs.themePref === 'system' && mq.matches);
      setIsDark(dark);
      document.documentElement.classList.toggle('dark', dark);
    };
    apply();
    mq.addEventListener('change', apply);
    return () => mq.removeEventListener('change', apply);
  }, [prefs.themePref]);

  // Synchronisation du contenu depuis /content/ (généré par scripts/build-content.mjs)
  const syncContent = useCallback(async (force = false) => {
    setIsSyncing(true);
    setSyncError(null);
    try {
      const bust = force ? `?t=${Date.now()}` : '';
      const manifestRes = await fetch(`/content/manifest.json${bust}`, { cache: 'no-store' });
      if (!manifestRes.ok) throw new Error('Manifeste indisponible');
      const manifest = (await manifestRes.json()) as ContentManifest;

      const [catsRes, srcsRes, predsRes] = await Promise.all([
        fetch(`/content/categories.json${bust}`, { cache: 'no-store' }),
        fetch(`/content/sources.json${bust}`, { cache: 'no-store' }),
        fetch(`/content/predictions.json${bust}`, { cache: 'no-store' }),
      ]);

      if (!catsRes.ok || !srcsRes.ok || !predsRes.ok) {
        throw new Error('Fichiers de contenu inaccessibles');
      }

      const [catsData, srcsData, predsData] = await Promise.all([
        catsRes.json(),
        srcsRes.json(),
        predsRes.json(),
      ]);

      const nextCategories: Category[] = Array.isArray(catsData.categories)
        ? catsData.categories
        : [];
      const nextSources: SourceItem[] = Array.isArray(srcsData.sources)
        ? srcsData.sources
        : [];
      const nextPredictions: Prediction[] = Array.isArray(predsData.predictions)
        ? predsData.predictions
        : [];

      setContent((prev) => {
        const hadPrior = prev.predictions.length > 0;
        const prevIds = new Set(prev.predictions.map((p) => p.id));
        const newlyAdded = hadPrior
          ? nextPredictions.map((p) => p.id).filter((id) => !prevIds.has(id))
          : [];

        if (newlyAdded.length > 0) {
          setRecentNewCount(newlyAdded.length);
          setPrefs((p) => ({
            ...p,
            newIds: Array.from(new Set([...p.newIds, ...newlyAdded])).filter(
              (id) => !p.readIds.includes(id)
            ),
            lastSyncMs: Date.now(),
            lastContentVersion: manifest.contentVersion,
          }));
        } else {
          setPrefs((p) => ({
            ...p,
            lastSyncMs: Date.now(),
            lastContentVersion: manifest.contentVersion,
          }));
        }

        const updated: CachedContent = {
          manifest,
          categories: nextCategories,
          sources: nextSources,
          predictions: nextPredictions,
        };
        try {
          window.localStorage.setItem(CONTENT_CACHE_KEY, JSON.stringify(updated));
        } catch {
          // Ignore storage quota errors
        }
        return updated;
      });
    } catch {
      setSyncError('Mode hors ligne — affichage du cache local.');
    } finally {
      setIsSyncing(false);
    }
  }, []);

  useEffect(() => {
    void syncContent(false);
  }, [syncContent]);

  const categoriesById = useMemo(
    () => new Map(content.categories.map((c) => [c.id, c])),
    [content.categories]
  );

  const sourcesById = useMemo(
    () => new Map(content.sources.map((s) => [s.id, s])),
    [content.sources]
  );

  const readSet = useMemo(() => new Set(prefs.readIds), [prefs.readIds]);
  const newSet = useMemo(() => new Set(prefs.newIds), [prefs.newIds]);

  const allSorted = useMemo(
    () =>
      sortAndEnrichPredictions(
        content.predictions,
        categoriesById,
        newSet,
        readSet
      ),
    [content.predictions, categoriesById, newSet, readSet]
  );

  const predictionCountsBySource = useMemo(() => {
    const counts: Record<string, number> = {};
    for (const item of allSorted) {
      counts[item.prediction.sourceId] = (counts[item.prediction.sourceId] ?? 0) + 1;
    }
    return counts;
  }, [allSorted]);

  const filteredBeforeCategory = useMemo(
    () =>
      allSorted.filter(
        (item) =>
          matchesTimeFilter(item.horizon.status, timeFilter) &&
          matchesSearch(item, searchQuery, sourcesById) &&
          (!selectedSpeakerSourceId || item.prediction.sourceId === selectedSpeakerSourceId)
      ),
    [allSorted, timeFilter, searchQuery, sourcesById, selectedSpeakerSourceId]
  );

  const categoryCounts = useMemo(() => {
    const counts: Record<string, number> = {};
    for (const item of filteredBeforeCategory) {
      counts[item.prediction.categoryId] = (counts[item.prediction.categoryId] ?? 0) + 1;
    }
    return counts;
  }, [filteredBeforeCategory]);

  const filteredCards = useMemo(
    () =>
      filteredBeforeCategory.filter(
        (item) => !selectedCategoryId || item.prediction.categoryId === selectedCategoryId
      ),
    [filteredBeforeCategory, selectedCategoryId]
  );

  useEffect(() => {
    setCurrentIndex(0);
  }, [timeFilter, selectedCategoryId, selectedSpeakerSourceId, searchQuery]);

  const safeIndex = Math.min(currentIndex, Math.max(0, filteredCards.length - 1));

  const activeFilterCount =
    (selectedCategoryId ? 1 : 0) +
    (selectedSpeakerSourceId ? 1 : 0) +
    (searchQuery.trim() ? 1 : 0);

  const resetAllFilters = useCallback(() => {
    setTimeFilter('ALL');
    setSelectedCategoryId(null);
    setSelectedSpeakerSourceId(null);
    setSearchQuery('');
    setCurrentIndex(0);
  }, []);

  const goNext = useCallback(() => {
    setCurrentIndex((i) => Math.min(i + 1, Math.max(0, filteredCards.length - 1)));
  }, [filteredCards.length]);

  const goPrevious = useCallback(() => {
    setCurrentIndex((i) => Math.max(0, i - 1));
  }, []);

  const markSwipeHintSeen = useCallback(() => {
    setPrefs((p) => (p.hasSeenSwipeHint ? p : { ...p, hasSeenSwipeHint: true }));
  }, []);

  const handleOpenDetail = useCallback((item: EnrichedPrediction) => {
    setDetailCard(item);
    setPrefs((p) => ({
      ...p,
      readIds: p.readIds.includes(item.prediction.id)
        ? p.readIds
        : [...p.readIds, item.prediction.id],
      newIds: p.newIds.filter((id) => id !== item.prediction.id),
    }));
  }, []);

  // Navigation clavier flèches gauche/droite (hors modale ou saisie)
  useEffect(() => {
    const onKeyDown = (e: KeyboardEvent) => {
      if (detailCard || filterOpen) return;
      const target = e.target as HTMLElement | null;
      if (target && (target.tagName === 'INPUT' || target.tagName === 'TEXTAREA')) return;
      if (e.key === 'ArrowRight') {
        markSwipeHintSeen();
        goNext();
      } else if (e.key === 'ArrowLeft') {
        markSwipeHintSeen();
        goPrevious();
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [detailCard, filterOpen, goNext, goPrevious, markSwipeHintSeen]);

  const selectedSpeakerName = selectedSpeakerSourceId
    ? sourcesById.get(selectedSpeakerSourceId)?.name ?? null
    : null;

  return (
    <div className="min-h-dvh bg-[#F7F6F3] dark:bg-[#111016] text-[#17151F] dark:text-[#F5F4F8] transition-colors duration-200">
      <div className="max-w-6xl mx-auto px-5 sm:px-8 py-4 sm:py-6 flex flex-col min-h-dvh">
        {/* Barre supérieure : logo ORACLE à gauche (réinitialise les filtres), Filtres à droite */}
        <header className="flex items-center justify-between gap-4">
          <button
            type="button"
            onClick={resetAllFilters}
            className="min-h-[48px] px-1 text-left font-display font-extrabold text-2xl sm:text-[28px] tracking-[-0.035em] whitespace-nowrap shrink-0 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#17151F] dark:focus-visible:ring-[#F5F4F8] rounded-xl"
            aria-label="ORACLE — Réinitialiser les filtres"
          >
            ORACLE
          </button>

          <button
            type="button"
            onClick={() => setFilterOpen(true)}
            className="min-h-[48px] px-4 py-2.5 rounded-2xl bg-[#FFFFFF] dark:bg-[#1C1A23] border border-[#17151F]/8 dark:border-[#F5F4F8]/10 text-sm font-semibold inline-flex items-center gap-2 whitespace-nowrap shrink-0 hover:opacity-90 transition-opacity"
          >
            <SlidersHorizontal className="w-4 h-4" aria-hidden="true" />
            <span className="tabular-nums">
              {activeFilterCount > 0 ? `Filtres (${activeFilterCount})` : 'Filtres'}
            </span>
          </button>
        </header>

        {/* Sélecteur segmenté : Toutes, À venir, Sans date, Passées */}
        <div className="mt-3 flex flex-wrap items-center justify-between gap-3">
          <div
            role="tablist"
            aria-label="Filtrer par horizon temporel"
            className="w-full sm:w-auto sm:min-w-[380px] grid grid-cols-4 gap-1 p-1 rounded-[18px] bg-[#FFFFFF] dark:bg-[#1C1A23] border border-[#17151F]/8 dark:border-[#F5F4F8]/10"
          >
            {TIME_TABS.map((tab) => {
              const active = timeFilter === tab.id;
              return (
                <button
                  key={tab.id}
                  type="button"
                  role="tab"
                  aria-selected={active}
                  onClick={() => setTimeFilter(tab.id)}
                  className={`min-h-[42px] px-2.5 rounded-[14px] text-xs sm:text-sm font-semibold whitespace-nowrap transition-colors ${
                    active
                      ? 'bg-[#17151F] text-[#FFFFFF] dark:bg-[#F5F4F8] dark:text-[#111016]'
                      : 'text-[#66636F] dark:text-[#A5A1B0] hover:text-[#17151F] dark:hover:text-[#F5F4F8]'
                  }`}
                >
                  {tab.label}
                </button>
              );
            })}
          </div>

          {/* Filtres actifs rapides / Nouvelles prédictions */}
          <div className="flex items-center gap-3 text-sm">
            {recentNewCount > 0 && (
              <button
                type="button"
                onClick={() => setRecentNewCount(0)}
                className="min-h-[40px] px-3.5 rounded-xl bg-[#17151F] text-[#FFFFFF] dark:bg-[#F5F4F8] dark:text-[#111016] text-xs font-semibold tabular-nums"
              >
                {recentNewCount === 1
                  ? '1 nouvelle prédiction'
                  : `${recentNewCount} nouvelles prédictions`}
              </button>
            )}

            {selectedSpeakerName && (
              <button
                type="button"
                onClick={() => setSelectedSpeakerSourceId(null)}
                className="min-h-[40px] px-3 rounded-xl bg-[#FFFFFF] dark:bg-[#1C1A23] border border-[#17151F]/10 dark:border-[#F5F4F8]/12 text-xs font-semibold inline-flex items-center gap-1.5"
              >
                <span>{selectedSpeakerName}</span>
                <X className="w-3.5 h-3.5" aria-hidden="true" />
              </button>
            )}
          </div>
        </div>

        {syncError && content.predictions.length === 0 && (
          <div className="mt-6 rounded-2xl bg-[#FFFFFF] dark:bg-[#1C1A23] p-6 text-center space-y-3">
            <p className="text-sm text-[#66636F] dark:text-[#A5A1B0]">{syncError}</p>
            <button
              type="button"
              onClick={() => void syncContent(true)}
              className="min-h-[48px] px-5 rounded-2xl bg-[#17151F] text-[#FFFFFF] dark:bg-[#F5F4F8] dark:text-[#111016] text-sm font-semibold"
            >
              Réessayer
            </button>
          </div>
        )}

        {/* Contenu principal : scène centrale sur mobile, grille équilibrée 12 colonnes sur desktop */}
        <main className="flex-1 mt-6 sm:mt-8 grid grid-cols-1 lg:grid-cols-12 gap-8 lg:gap-10 items-start">
          {/* Scène centrale : pile tactile de cartes */}
          <section
            aria-label="Pile des prédictions"
            className="lg:col-span-7 flex flex-col items-center justify-center"
          >
            {filteredCards.length === 0 ? (
              <div className="w-full max-w-[460px] h-[440px] rounded-[34px] bg-[#FFFFFF] dark:bg-[#1C1A23] border border-[#17151F]/8 dark:border-[#F5F4F8]/10 p-8 flex flex-col items-center justify-center text-center space-y-4">
                <p className="font-display font-bold text-xl">
                  Aucune prédiction pour ces critères
                </p>
                <p className="text-sm text-[#66636F] dark:text-[#A5A1B0] max-w-xs">
                  Modifiez votre recherche ou réinitialisez les filtres pour revenir à l’ensemble de
                  l’observatoire.
                </p>
                <button
                  type="button"
                  onClick={resetAllFilters}
                  className="min-h-[48px] px-5 rounded-2xl bg-[#17151F] text-[#FFFFFF] dark:bg-[#F5F4F8] dark:text-[#111016] text-sm font-semibold"
                >
                  Réinitialiser les filtres
                </button>
              </div>
            ) : (
              <>
                <CardStack
                  cards={filteredCards}
                  currentIndex={safeIndex}
                  isDark={isDark}
                  onNext={goNext}
                  onPrevious={goPrevious}
                  onOpenDetail={handleOpenDetail}
                  onFirstInteraction={markSwipeHintSeen}
                />

                {/* Indication unique du geste au premier lancement */}
                {!prefs.hasSeenSwipeHint && filteredCards.length > 1 && (
                  <p className="mt-8 text-xs font-medium text-[#66636F] dark:text-[#A5A1B0] text-center">
                    Glissez la carte à gauche ou à droite · Touchez pour consulter la fiche
                  </p>
                )}

                {/* Boutons Précédent / Suivant discrets (zones tactiles >= 48px) */}
                <div className="mt-7 w-full max-w-[460px] flex items-center justify-between">
                  <button
                    type="button"
                    onClick={() => {
                      markSwipeHintSeen();
                      goPrevious();
                    }}
                    disabled={safeIndex === 0}
                    aria-label="Prédiction précédente"
                    className="min-h-[48px] min-w-[48px] px-4 rounded-2xl bg-[#FFFFFF] dark:bg-[#1C1A23] border border-[#17151F]/8 dark:border-[#F5F4F8]/10 inline-flex items-center gap-2 text-sm font-medium disabled:opacity-35 hover:opacity-90 transition-opacity"
                  >
                    <ArrowLeft className="w-4 h-4" aria-hidden="true" />
                    <span className="hidden sm:inline">Précédent</span>
                  </button>

                  <span className="text-sm font-semibold tabular-nums text-[#66636F] dark:text-[#A5A1B0]">
                    {safeIndex + 1} / {filteredCards.length}
                  </span>

                  <button
                    type="button"
                    onClick={() => {
                      markSwipeHintSeen();
                      goNext();
                    }}
                    disabled={safeIndex >= filteredCards.length - 1}
                    aria-label="Prédiction suivante"
                    className="min-h-[48px] min-w-[48px] px-4 rounded-2xl bg-[#FFFFFF] dark:bg-[#1C1A23] border border-[#17151F]/8 dark:border-[#F5F4F8]/10 inline-flex items-center gap-2 text-sm font-medium disabled:opacity-35 hover:opacity-90 transition-opacity"
                  >
                    <span className="hidden sm:inline">Suivant</span>
                    <ArrowRight className="w-4 h-4" aria-hidden="true" />
                  </button>
                </div>
              </>
            )}
          </section>

          {/* Index éditorial latéral sur grand écran : aperçu calme et accès direct aux cartes */}
          <aside
            aria-label="Chronologie des prédictions"
            className="hidden lg:flex lg:col-span-5 flex-col rounded-[28px] bg-[#FFFFFF] dark:bg-[#1C1A23] border border-[#17151F]/8 dark:border-[#F5F4F8]/10 overflow-hidden max-h-[600px]"
          >
            <div className="px-6 py-4 border-b border-[#17151F]/8 dark:border-[#F5F4F8]/10 flex items-center justify-between">
              <h2 className="font-display font-bold text-lg tracking-[-0.02em]">
                Horizon éditorial
              </h2>
              <span className="text-xs font-medium text-[#66636F] dark:text-[#A5A1B0] tabular-nums">
                {filteredCards.length} carte{filteredCards.length > 1 ? 's' : ''} · {content.sources.length} sources
              </span>
            </div>

            <div className="flex-1 overflow-y-auto divide-y divide-[#17151F]/6 dark:divide-[#F5F4F8]/8">
              {filteredCards.map((item, idx) => {
                const isActive = idx === safeIndex;
                const isPast = item.horizon.status === 'PAST';
                return (
                  <button
                    key={item.prediction.id}
                    type="button"
                    onClick={() => {
                      markSwipeHintSeen();
                      setCurrentIndex(idx);
                    }}
                    className={`w-full px-6 py-4 text-left flex items-start justify-between gap-4 transition-colors ${
                      isActive
                        ? 'bg-[#F7F6F3] dark:bg-[#262330]'
                        : 'hover:bg-[#F7F6F3]/60 dark:hover:bg-[#262330]/60'
                    }`}
                  >
                    <div className="min-w-0 space-y-1">
                      <div className="flex items-center gap-2 text-xs text-[#66636F] dark:text-[#A5A1B0]">
                        <span
                          style={{
                            backgroundColor: isPast
                              ? '#8D8A96'
                              : item.category?.colorHex ?? '#D5D2DC',
                          }}
                          className="w-2.5 h-2.5 rounded-full shrink-0"
                          aria-hidden="true"
                        />
                        <span className="truncate">{item.prediction.speakerName}</span>
                        <span aria-hidden="true">·</span>
                        <span className="tabular-nums shrink-0">{item.prediction.dateLabel}</span>
                      </div>
                      <p className="text-sm font-semibold leading-snug truncate">
                        {item.prediction.shortTitle}
                      </p>
                      <p className="text-xs text-[#66636F] dark:text-[#A5A1B0] line-clamp-1">
                        {item.prediction.fullTitle}
                      </p>
                    </div>
                    <span className="font-display font-bold text-sm tabular-nums whitespace-nowrap shrink-0 pt-0.5">
                      {item.horizon.countdownText}
                    </span>
                  </button>
                );
              })}
            </div>
          </aside>
        </main>
      </div>

      {/* Tiroir de filtres (Bottom Sheet) */}
      <FilterSheet
        open={filterOpen}
        searchQuery={searchQuery}
        selectedCategoryId={selectedCategoryId}
        selectedSpeakerName={selectedSpeakerName}
        categories={content.categories}
        categoryCounts={categoryCounts}
        sources={content.sources}
        predictionCountsBySource={predictionCountsBySource}
        lastSyncMs={prefs.lastSyncMs}
        isSyncing={isSyncing}
        themePref={prefs.themePref}
        onSearchChange={setSearchQuery}
        onSelectCategory={setSelectedCategoryId}
        onSelectSpeaker={setSelectedSpeakerSourceId}
        onResetAll={resetAllFilters}
        onRefreshNow={() => void syncContent(true)}
        onThemeChange={(themePref) => setPrefs((p) => ({ ...p, themePref }))}
        onClose={() => setFilterOpen(false)}
      />

      {/* Panneau détaillé coulissant au toucher d’une carte */}
      <DetailSheet
        item={detailCard}
        source={detailCard ? sourcesById.get(detailCard.prediction.sourceId) ?? null : null}
        relaySource={
          detailCard?.prediction.platformSourceId
            ? sourcesById.get(detailCard.prediction.platformSourceId) ?? null
            : null
        }
        isDark={isDark}
        onFilterBySpeaker={(sourceId) => setSelectedSpeakerSourceId(sourceId)}
        onClose={() => setDetailCard(null)}
      />
    </div>
  );
}
