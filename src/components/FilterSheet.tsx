import React, { useEffect, useState } from 'react';
import { AnimatePresence, motion } from 'motion/react';
import {
  ChevronDown,
  ChevronUp,
  ExternalLink,
  RefreshCw,
  Search,
  X,
} from 'lucide-react';
import type { Category, SourceItem } from '../types/oracle';
import { formatRelativeTime } from '../utils/oracleLogic';

export type ThemePreference = 'system' | 'light' | 'dark';

interface FilterSheetProps {
  open: boolean;
  searchQuery: string;
  selectedCategoryId: string | null;
  selectedSpeakerName: string | null;
  categories: Category[];
  categoryCounts: Record<string, number>;
  sources: SourceItem[];
  predictionCountsBySource: Record<string, number>;
  lastSyncMs: number | null;
  isSyncing: boolean;
  themePref: ThemePreference;
  onSearchChange: (q: string) => void;
  onSelectCategory: (catId: string | null) => void;
  onSelectSpeaker: (sourceId: string | null) => void;
  onResetAll: () => void;
  onRefreshNow: () => void;
  onThemeChange: (pref: ThemePreference) => void;
  onClose: () => void;
}

const PRIORITY_LABELS: Record<string, string> = {
  VERY_HIGH: 'Priorité très haute',
  HIGH: 'Priorité haute',
  MEDIUM: 'Priorité moyenne',
};

export const FilterSheet: React.FC<FilterSheetProps> = ({
  open,
  searchQuery,
  selectedCategoryId,
  selectedSpeakerName,
  categories,
  categoryCounts,
  sources,
  predictionCountsBySource,
  lastSyncMs,
  isSyncing,
  themePref,
  onSearchChange,
  onSelectCategory,
  onSelectSpeaker,
  onResetAll,
  onRefreshNow,
  onThemeChange,
  onClose,
}) => {
  const [showAbout, setShowAbout] = useState(false);
  const [showSourcesDirectory, setShowSourcesDirectory] = useState(false);

  useEffect(() => {
    if (!open) return;
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onClose();
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [open, onClose]);

  return (
    <AnimatePresence>
      {open && (
        <div
          className="fixed inset-0 z-50 flex items-end sm:items-center justify-center sm:p-6"
          role="dialog"
          aria-modal="true"
          aria-labelledby="filter-sheet-title"
        >
          <motion.div
            initial={{ opacity: 0 }}
            animate={{ opacity: 1 }}
            exit={{ opacity: 0 }}
            transition={{ duration: 0.18 }}
            onClick={onClose}
            className="fixed inset-0 bg-[#111016]/55 backdrop-blur-[2px]"
          />

          <motion.div
            initial={{ y: 48, opacity: 0 }}
            animate={{ y: 0, opacity: 1 }}
            exit={{ y: 48, opacity: 0 }}
            transition={{ type: 'spring', stiffness: 420, damping: 34 }}
            className="relative z-10 w-full max-w-xl max-h-[88dvh] flex flex-col rounded-t-[32px] sm:rounded-[32px] bg-[#FFFFFF] dark:bg-[#1C1A23] text-[#17151F] dark:text-[#F5F4F8] shadow-2xl overflow-hidden"
          >
            <div className="pt-3 pb-1 flex justify-center sm:hidden">
              <div className="w-10 h-1.5 rounded-full bg-[#17151F]/15 dark:bg-[#F5F4F8]/20" />
            </div>

            <div className="px-6 pt-4 pb-3 flex items-center justify-between border-b border-[#17151F]/8 dark:border-[#F5F4F8]/10">
              <h2 id="filter-sheet-title" className="font-display font-bold text-2xl tracking-[-0.02em]">
                Filtres
              </h2>
              <div className="flex items-center gap-2">
                <button
                  type="button"
                  onClick={onResetAll}
                  className="min-h-[44px] px-3 text-sm font-semibold text-[#66636F] dark:text-[#A5A1B0] hover:text-[#17151F] dark:hover:text-[#F5F4F8] transition-colors whitespace-nowrap"
                >
                  Réinitialiser
                </button>
                <button
                  type="button"
                  onClick={onClose}
                  aria-label="Fermer les filtres"
                  className="min-h-[44px] min-w-[44px] flex items-center justify-center rounded-xl hover:bg-[#F7F6F3] dark:hover:bg-[#262330] transition-colors"
                >
                  <X className="w-5 h-5" />
                </button>
              </div>
            </div>

            <div className="flex-1 overflow-y-auto px-6 py-5 space-y-6">
              {/* Recherche instantanée */}
              <div className="relative">
                <Search
                  className="w-4 h-4 text-[#66636F] dark:text-[#A5A1B0] absolute left-4 top-1/2 -translate-y-1/2 pointer-events-none"
                  aria-hidden="true"
                />
                <input
                  type="search"
                  value={searchQuery}
                  onChange={(e) => onSearchChange(e.target.value)}
                  placeholder="Titre, résumé, intervenant, date, catégorie…"
                  className="w-full min-h-[48px] pl-11 pr-4 py-3 rounded-2xl bg-[#F7F6F3] dark:bg-[#262330] text-sm placeholder:text-[#66636F] dark:placeholder:text-[#A5A1B0] focus:outline-none focus:ring-2 focus:ring-[#17151F] dark:focus:ring-[#F5F4F8]"
                />
              </div>

              {selectedSpeakerName && (
                <div className="flex items-center justify-between rounded-2xl bg-[#F7F6F3] dark:bg-[#262330] px-4 py-3 text-sm">
                  <span>
                    Intervenant actif : <strong>{selectedSpeakerName}</strong>
                  </span>
                  <button
                    type="button"
                    onClick={() => onSelectSpeaker(null)}
                    className="text-xs font-semibold underline underline-offset-4 min-h-[36px] px-2"
                  >
                    Retirer
                  </button>
                </div>
              )}

              {/* Univers avec compteurs en direct */}
              <section className="space-y-2">
                <h3 className="text-xs font-semibold text-[#66636F] dark:text-[#A5A1B0]">
                  Univers
                </h3>
                <div className="space-y-1">
                  {categories.map((cat) => {
                    const selected = selectedCategoryId === cat.id;
                    const count = categoryCounts[cat.id] ?? 0;
                    return (
                      <button
                        key={cat.id}
                        type="button"
                        onClick={() => onSelectCategory(selected ? null : cat.id)}
                        className={`w-full min-h-[48px] px-3.5 py-2.5 rounded-2xl flex items-center justify-between gap-3 text-left transition-colors ${
                          selected
                            ? 'bg-[#F7F6F3] dark:bg-[#2A2736] font-semibold'
                            : 'hover:bg-[#F7F6F3]/70 dark:hover:bg-[#262330]/70'
                        }`}
                      >
                        <span className="flex items-center gap-3 min-w-0">
                          <span
                            style={{ backgroundColor: cat.colorHex }}
                            className="w-4 h-4 rounded-full shrink-0"
                            aria-hidden="true"
                          />
                          <span className="text-sm truncate">{cat.label}</span>
                        </span>
                        <span className="text-sm tabular-nums text-[#66636F] dark:text-[#A5A1B0]">
                          {count}
                        </span>
                      </button>
                    );
                  })}
                </div>
              </section>

              {/* Répertoire complet des 38 sources suivies */}
              <section className="pt-4 border-t border-[#17151F]/8 dark:border-[#F5F4F8]/10">
                <button
                  type="button"
                  onClick={() => setShowSourcesDirectory((v) => !v)}
                  aria-expanded={showSourcesDirectory}
                  className="w-full min-h-[48px] flex items-center justify-between text-left"
                >
                  <span className="text-sm font-semibold tabular-nums">
                    Sources suivies ({sources.length})
                  </span>
                  {showSourcesDirectory ? (
                    <ChevronUp className="w-4 h-4 text-[#66636F] dark:text-[#A5A1B0]" />
                  ) : (
                    <ChevronDown className="w-4 h-4 text-[#66636F] dark:text-[#A5A1B0]" />
                  )}
                </button>

                {showSourcesDirectory && (
                  <div className="mt-3 space-y-4">
                    {(['VERY_HIGH', 'HIGH', 'MEDIUM'] as const).map((tier) => {
                      const tierSources = sources.filter((s) => s.priority === tier);
                      if (tierSources.length === 0) return null;
                      return (
                        <div key={tier} className="space-y-1.5">
                          <p className="text-xs font-semibold text-[#66636F] dark:text-[#A5A1B0]">
                            {PRIORITY_LABELS[tier]} ({tierSources.length})
                          </p>
                          <div className="divide-y divide-[#17151F]/6 dark:divide-[#F5F4F8]/8">
                            {tierSources.map((src) => {
                              const cardCount = predictionCountsBySource[src.id] ?? 0;
                              return (
                                <div
                                  key={src.id}
                                  className="py-2.5 flex items-center justify-between gap-3"
                                >
                                  <div className="min-w-0">
                                    <p className="text-sm font-medium truncate">{src.name}</p>
                                    <p className="text-xs text-[#66636F] dark:text-[#A5A1B0] truncate">
                                      {src.type}
                                      {cardCount > 0 && ` · ${cardCount} carte${cardCount > 1 ? 's' : ''}`}
                                    </p>
                                  </div>
                                  <div className="flex items-center gap-2 shrink-0">
                                    {cardCount > 0 && (
                                      <button
                                        type="button"
                                        onClick={() => {
                                          onSelectSpeaker(src.id);
                                          onClose();
                                        }}
                                        className="min-h-[36px] px-3 rounded-xl bg-[#F7F6F3] dark:bg-[#262330] text-xs font-semibold hover:opacity-85"
                                      >
                                        Filtrer
                                      </button>
                                    )}
                                    {src.links[0] && (
                                      <a
                                        href={src.links[0].url}
                                        target="_blank"
                                        rel="noopener noreferrer"
                                        aria-label={`Ouvrir ${src.name}`}
                                        className="min-h-[36px] min-w-[36px] flex items-center justify-center rounded-xl hover:bg-[#F7F6F3] dark:hover:bg-[#262330]"
                                      >
                                        <ExternalLink className="w-3.5 h-3.5 text-[#66636F] dark:text-[#A5A1B0]" />
                                      </a>
                                    )}
                                  </div>
                                </div>
                              );
                            })}
                          </div>
                        </div>
                      );
                    })}
                  </div>
                )}
              </section>

              {/* Apparence (suit le système par défaut) */}
              <section className="pt-4 border-t border-[#17151F]/8 dark:border-[#F5F4F8]/10 space-y-2.5">
                <p className="text-xs font-semibold text-[#66636F] dark:text-[#A5A1B0]">
                  Apparence
                </p>
                <div className="grid grid-cols-3 gap-1.5 p-1 rounded-2xl bg-[#F7F6F3] dark:bg-[#262330]">
                  {(
                    [
                      { id: 'system', label: 'Système' },
                      { id: 'light', label: 'Clair' },
                      { id: 'dark', label: 'Sombre' },
                    ] as const
                  ).map((opt) => (
                    <button
                      key={opt.id}
                      type="button"
                      onClick={() => onThemeChange(opt.id)}
                      className={`min-h-[40px] rounded-xl text-xs font-semibold transition-colors ${
                        themePref === opt.id
                          ? 'bg-[#FFFFFF] dark:bg-[#1C1A23] text-[#17151F] dark:text-[#F5F4F8] shadow-xs'
                          : 'text-[#66636F] dark:text-[#A5A1B0]'
                      }`}
                    >
                      {opt.label}
                    </button>
                  ))}
                </div>
              </section>

              {/* Synchronisation & À propos */}
              <section className="pt-4 border-t border-[#17151F]/8 dark:border-[#F5F4F8]/10 space-y-3">
                <p className="text-sm text-[#66636F] dark:text-[#A5A1B0] tabular-nums">
                  Dernière mise à jour : {formatRelativeTime(lastSyncMs)}
                </p>

                <div className="flex items-center gap-3">
                  <button
                    type="button"
                    onClick={onRefreshNow}
                    disabled={isSyncing}
                    className="flex-1 min-h-[48px] px-4 py-3 rounded-2xl bg-[#17151F] text-[#FFFFFF] dark:bg-[#F5F4F8] dark:text-[#111016] text-sm font-semibold inline-flex items-center justify-center gap-2 disabled:opacity-60 hover:opacity-92 transition-opacity"
                  >
                    <RefreshCw
                      className={`w-4 h-4 ${isSyncing ? 'animate-spin' : ''}`}
                      aria-hidden="true"
                    />
                    <span>{isSyncing ? 'Actualisation…' : 'Actualiser'}</span>
                  </button>
                  <button
                    type="button"
                    onClick={() => setShowAbout((v) => !v)}
                    className="min-h-[48px] px-5 py-3 rounded-2xl border border-[#17151F]/15 dark:border-[#F5F4F8]/18 text-sm font-semibold hover:bg-[#F7F6F3] dark:hover:bg-[#262330] transition-colors whitespace-nowrap"
                  >
                    À propos
                  </button>
                </div>

                {showAbout && (
                  <div className="rounded-2xl bg-[#F7F6F3] dark:bg-[#262330] p-4 space-y-2 text-xs leading-relaxed text-[#66636F] dark:text-[#A5A1B0]">
                    <p className="font-semibold text-[#17151F] dark:text-[#F5F4F8]">
                      À propos d’ORACLE
                    </p>
                    <p>
                      Les prédictions publiées dans ORACLE sont les propos de leurs auteurs
                      respectifs : ORACLE est un observatoire éditorial neutre et ne les valide pas.
                    </p>
                    <p>
                      Les cotes Polymarket sont affichées à titre purement informatif, sans aucune
                      incitation à parier.
                    </p>
                  </div>
                )}
              </section>
            </div>
          </motion.div>
        </div>
      )}
    </AnimatePresence>
  );
};
