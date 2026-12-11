import React, { useEffect, useState } from 'react';
import { AnimatePresence, motion } from 'motion/react';
import { ChevronDown, ChevronUp, ExternalLink, X } from 'lucide-react';
import type { EnrichedPrediction, SourceItem } from '../types/oracle';
import {
  formatFrenchDate,
  formatIsoRelativeHours,
  formatPrecisionLabel,
} from '../utils/oracleLogic';
import { UniverseIllustration } from './UniverseIllustration';

interface DetailSheetProps {
  item: EnrichedPrediction | null;
  source: SourceItem | null;
  relaySource: SourceItem | null;
  isDark: boolean;
  onFilterBySpeaker: (sourceId: string) => void;
  onClose: () => void;
}

export const DetailSheet: React.FC<DetailSheetProps> = ({
  item,
  source,
  relaySource,
  isDark,
  onFilterBySpeaker,
  onClose,
}) => {
  const [sourceExpanded, setSourceExpanded] = useState(false);

  useEffect(() => {
    setSourceExpanded(false);
  }, [item?.prediction.id]);

  useEffect(() => {
    if (!item) return;
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onClose();
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [item, onClose]);

  const isPast = item?.horizon.status === 'PAST';
  const bannerBg = isPast
    ? isDark
      ? '#34313D'
      : '#DCDADF'
    : item?.category?.colorHex ?? '#D5D2DC';
  const bannerInk = isPast && isDark ? '#F5F4F8' : '#17151F';

  return (
    <AnimatePresence>
      {item && (
        <div
          className="fixed inset-0 z-50 flex items-end sm:items-center justify-center sm:p-6"
          role="dialog"
          aria-modal="true"
          aria-labelledby="detail-sheet-title"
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
            className="relative z-10 w-full max-w-2xl max-h-[90dvh] flex flex-col rounded-t-[32px] sm:rounded-[32px] bg-[#FFFFFF] dark:bg-[#1C1A23] text-[#17151F] dark:text-[#F5F4F8] shadow-2xl overflow-hidden"
          >
            {/* Poignée mobile */}
            <div className="pt-3 pb-1 flex justify-center sm:hidden">
              <div className="w-10 h-1.5 rounded-full bg-[#17151F]/15 dark:bg-[#F5F4F8]/20" />
            </div>

            {/* Corps défilant respectant strictement l’ordre des 8 sections */}
            <div className="flex-1 overflow-y-auto px-6 sm:px-8 pt-4 sm:pt-7 pb-8 space-y-6">
              {/* 1. Bannière en couleur (grise si passée) : catégorie, statut, titre court */}
              <div
                style={{ backgroundColor: bannerBg, color: bannerInk }}
                className="relative rounded-[24px] p-6 overflow-hidden"
              >
                <div className="pointer-events-none absolute -right-4 -top-4 opacity-85">
                  <UniverseIllustration
                    illustrationKey={item.category?.illustrationKey ?? 'default'}
                    inkColor={bannerInk}
                    className="w-32 h-32"
                  />
                </div>
                <div className="relative z-10 pr-24">
                  <p className="text-xs sm:text-sm font-semibold opacity-80">
                    {item.category?.label ?? 'Observatoire'}
                    <span aria-hidden="true"> · </span>
                    {item.horizon.statusBadge}
                  </p>
                  <h2
                    id="detail-sheet-title"
                    className="mt-1.5 font-display font-extrabold text-2xl sm:text-3xl tracking-[-0.025em]"
                  >
                    {item.prediction.shortTitle}
                  </h2>
                  <p className="mt-1 font-display font-bold text-lg tabular-nums opacity-90">
                    {item.horizon.countdownText}
                  </p>
                </div>
              </div>

              {/* 2. Date ou fenêtre, précision, sous-catégorie (+ cote Polymarket) */}
              <div className="space-y-3">
                <p className="text-sm font-medium text-[#66636F] dark:text-[#A5A1B0] tabular-nums">
                  <span>{item.prediction.dateLabel}</span>
                  <span aria-hidden="true"> · </span>
                  <span>{formatPrecisionLabel(item.prediction.dateType)}</span>
                  {item.prediction.subCategory && (
                    <>
                      <span aria-hidden="true"> · </span>
                      <span>{item.prediction.subCategory}</span>
                    </>
                  )}
                </p>

                {item.prediction.polymarket && (
                  <div className="rounded-2xl bg-[#F7F6F3] dark:bg-[#262330] p-4 space-y-1">
                    <p className="text-sm font-semibold tabular-nums">
                      {item.prediction.polymarket.currentProbability != null
                        ? `${item.prediction.polymarket.leadingOutcome ?? item.prediction.polymarket.marketLabel ?? 'Issue principale'} : ${item.prediction.polymarket.currentProbability} %`
                        : 'Cote relevée automatiquement par le workflow Polymarket'}
                    </p>
                    <p className="text-xs text-[#66636F] dark:text-[#A5A1B0]">
                      {(() => {
                        const rel = formatIsoRelativeHours(item.prediction.polymarket?.updatedAt);
                        return rel
                          ? `Cote relevée ${rel} · Informatif, sans aucune incitation à parier`
                          : 'API publique Polymarket · Affichage purement informatif, sans incitation à parier';
                      })()}
                    </p>
                  </div>
                )}
              </div>

              {/* 3. Titre complet et résumé */}
              <section className="space-y-2.5">
                <h3 className="font-display font-bold text-xl sm:text-2xl leading-snug tracking-[-0.02em] [text-wrap:balance]">
                  {item.prediction.fullTitle}
                </h3>
                <p className="text-[15px] sm:text-base leading-relaxed text-[#17151F]/88 dark:text-[#F5F4F8]/88">
                  {item.prediction.summary}
                </p>
              </section>

              {/* 4. Extrait & formulation d’origine en italique */}
              {item.prediction.originalExcerpt && (
                <section className="space-y-1.5 pt-2 border-t border-[#17151F]/8 dark:border-[#F5F4F8]/10">
                  <h4 className="text-sm font-semibold">Extrait & formulation d’origine</h4>
                  <p className="italic text-[15px] leading-relaxed text-[#66636F] dark:text-[#A5A1B0]">
                    {item.prediction.originalExcerpt}
                  </p>
                </section>
              )}

              {/* 5. Conditions & nuances (si applicable) + Historique des révisions */}
              {item.prediction.conditions && (
                <section className="space-y-1.5 pt-2 border-t border-[#17151F]/8 dark:border-[#F5F4F8]/10">
                  <h4 className="text-sm font-semibold">Conditions & nuances</h4>
                  <p className="text-sm leading-relaxed text-[#66636F] dark:text-[#A5A1B0]">
                    {item.prediction.conditions}
                  </p>
                </section>
              )}

              {item.prediction.revisions && item.prediction.revisions.length > 0 && (
                <section className="space-y-2 pt-2 border-t border-[#17151F]/8 dark:border-[#F5F4F8]/10">
                  <h4 className="text-sm font-semibold">Historique des révisions</h4>
                  <ul className="space-y-1.5 text-sm text-[#66636F] dark:text-[#A5A1B0]">
                    {item.prediction.revisions.map((rev, idx) => (
                      <li key={`${rev.date}-${idx}`}>
                        <span className="font-medium text-[#17151F] dark:text-[#F5F4F8] tabular-nums">
                          {formatFrenchDate(rev.date)}
                        </span>
                        <span aria-hidden="true"> — </span>
                        {rev.note}
                      </li>
                    ))}
                  </ul>
                </section>
              )}

              {/* 6. Référence & document source */}
              <section className="space-y-3 pt-2 border-t border-[#17151F]/8 dark:border-[#F5F4F8]/10">
                <h4 className="text-sm font-semibold">Référence & document source</h4>
                <div className="space-y-1">
                  <p className="text-[15px] font-semibold">
                    {item.prediction.sourceReference.title}
                  </p>
                  <p className="text-sm text-[#66636F] dark:text-[#A5A1B0] tabular-nums">
                    {[
                      item.prediction.sourceReference.mediaType,
                      formatFrenchDate(item.prediction.sourceReference.publishedDate),
                      item.prediction.sourceReference.chapterOrTimestamp,
                    ]
                      .filter(Boolean)
                      .join(' · ')}
                  </p>
                </div>
                <a
                  href={item.prediction.sourceReference.url}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="inline-flex w-full items-center justify-center gap-2 min-h-[48px] px-5 py-3 rounded-2xl border border-[#17151F]/15 dark:border-[#F5F4F8]/18 text-sm font-semibold hover:bg-[#F7F6F3] dark:hover:bg-[#262330] transition-colors"
                >
                  <span>Consulter la source d’origine</span>
                  <ExternalLink className="w-4 h-4 shrink-0" aria-hidden="true" />
                </a>
              </section>

              {/* 7. À propos de la source (replié par défaut) */}
              {source && (
                <section className="pt-2 border-t border-[#17151F]/8 dark:border-[#F5F4F8]/10">
                  <button
                    type="button"
                    onClick={() => setSourceExpanded((prev) => !prev)}
                    aria-expanded={sourceExpanded}
                    className="w-full min-h-[56px] flex items-center justify-between gap-3 py-2 text-left rounded-xl focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#17151F] dark:focus-visible:ring-[#F5F4F8]"
                  >
                    <div className="flex items-center gap-3 min-w-0">
                      <span className="w-10 h-10 rounded-full bg-[#F7F6F3] dark:bg-[#262330] flex items-center justify-center text-xs font-bold shrink-0">
                        {source.initials}
                      </span>
                      <div className="min-w-0">
                        <p className="text-xs text-[#66636F] dark:text-[#A5A1B0]">
                          À propos de la source
                        </p>
                        <p className="text-sm font-semibold truncate">
                          {source.name}
                          <span aria-hidden="true"> · </span>
                          {source.type}
                        </p>
                      </div>
                    </div>
                    {sourceExpanded ? (
                      <ChevronUp className="w-5 h-5 text-[#66636F] dark:text-[#A5A1B0] shrink-0" />
                    ) : (
                      <ChevronDown className="w-5 h-5 text-[#66636F] dark:text-[#A5A1B0] shrink-0" />
                    )}
                  </button>

                  {sourceExpanded && (
                    <div className="pt-3 pb-1 space-y-3 text-sm">
                      <p className="text-xs text-[#66636F] dark:text-[#A5A1B0] tabular-nums">
                        Langue : {source.language}
                        <span aria-hidden="true"> · </span>
                        Dernière veille : {formatFrenchDate(source.lastWatchedDate)}
                      </p>
                      <p className="leading-relaxed text-[#17151F]/90 dark:text-[#F5F4F8]/90">
                        {source.bio}
                      </p>
                      {source.domains.length > 0 && (
                        <p className="text-[#66636F] dark:text-[#A5A1B0]">
                          <span className="font-medium text-[#17151F] dark:text-[#F5F4F8]">
                            Domaines :{' '}
                          </span>
                          {source.domains.join(', ')}
                        </p>
                      )}
                      {source.lastWatchedSummary && (
                        <p className="text-[#66636F] dark:text-[#A5A1B0]">
                          <span className="font-medium text-[#17151F] dark:text-[#F5F4F8]">
                            Dernière veille analysée :{' '}
                          </span>
                          {source.lastWatchedSummary}
                        </p>
                      )}
                      {source.links.length > 0 && (
                        <div className="flex flex-wrap gap-2 pt-1">
                          {source.links.map((link) => (
                            <a
                              key={link.url}
                              href={link.url}
                              target="_blank"
                              rel="noopener noreferrer"
                              className="inline-flex items-center gap-1.5 min-h-[44px] px-4 py-2 rounded-xl bg-[#F7F6F3] dark:bg-[#262330] text-xs font-semibold hover:opacity-85 transition-opacity"
                            >
                              <span>{link.label}</span>
                              <ExternalLink className="w-3.5 h-3.5" aria-hidden="true" />
                            </a>
                          ))}
                        </div>
                      )}
                    </div>
                  )}
                </section>
              )}

              {/* 8. Diffusé sur la chaîne relais (si applicable) */}
              {relaySource && (
                <section className="rounded-2xl bg-[#F7F6F3] dark:bg-[#262330] p-4 space-y-1">
                  <p className="text-xs font-medium text-[#66636F] dark:text-[#A5A1B0]">
                    Diffusé sur la chaîne relais
                  </p>
                  <p className="text-sm font-semibold">{relaySource.name}</p>
                  <p className="text-xs leading-relaxed text-[#66636F] dark:text-[#A5A1B0]">
                    Prédiction attribuée à {item.prediction.speakerName}. {relaySource.name} agit
                    uniquement comme média d’accueil.
                  </p>
                </section>
              )}
            </div>

            {/* Pied fixe : Cartes de [Intervenant] + Fermer */}
            <div className="px-6 sm:px-8 py-4 border-t border-[#17151F]/8 dark:border-[#F5F4F8]/10 bg-[#FFFFFF] dark:bg-[#1C1A23] flex items-center gap-3">
              <button
                type="button"
                onClick={() => {
                  onFilterBySpeaker(item.prediction.sourceId);
                  onClose();
                }}
                className="flex-1 min-h-[48px] px-4 py-3 rounded-2xl bg-[#17151F] text-[#FFFFFF] dark:bg-[#F5F4F8] dark:text-[#111016] text-sm font-semibold truncate hover:opacity-92 transition-opacity"
              >
                Cartes de {item.prediction.speakerName}
              </button>
              <button
                type="button"
                onClick={onClose}
                className="min-h-[48px] px-5 py-3 rounded-2xl border border-[#17151F]/15 dark:border-[#F5F4F8]/18 text-sm font-semibold hover:bg-[#F7F6F3] dark:hover:bg-[#262330] transition-colors inline-flex items-center gap-1.5 whitespace-nowrap shrink-0"
              >
                <X className="w-4 h-4 sm:hidden" aria-hidden="true" />
                <span>Fermer</span>
              </button>
            </div>
          </motion.div>
        </div>
      )}
    </AnimatePresence>
  );
};
