import React, { useEffect, useRef, useState } from 'react';
import { motion, useMotionValue, useTransform, type PanInfo } from 'motion/react';
import type { EnrichedPrediction } from '../types/oracle';
import { UniverseIllustration } from './UniverseIllustration';

interface CardStackProps {
  cards: EnrichedPrediction[];
  currentIndex: number;
  isDark: boolean;
  onNext: () => void;
  onPrevious: () => void;
  onOpenDetail: (item: EnrichedPrediction) => void;
  onFirstInteraction: () => void;
}

const SWIPE_THRESHOLD = 110;

export const CardStack: React.FC<CardStackProps> = ({
  cards,
  currentIndex,
  isDark,
  onNext,
  onPrevious,
  onOpenDetail,
  onFirstInteraction,
}) => {
  const safeIndex = Math.min(Math.max(0, currentIndex), Math.max(0, cards.length - 1));
  const dragX = useMotionValue(0);
  const rotate = useTransform(dragX, [-260, 0, 260], [-8, 0, 8]);
  const dragProgress = useTransform(dragX, (v) => Math.min(1, Math.abs(v) / SWIPE_THRESHOLD));
  const peek1Scale = useTransform(dragProgress, [0, 1], [0.94, 0.98]);
  const peek1Y = useTransform(dragProgress, [0, 1], [22, 10]);
  const peek2Scale = useTransform(dragProgress, [0, 1], [0.88, 0.92]);
  const peek2Y = useTransform(dragProgress, [0, 1], [42, 30]);

  const thresholdCrossedRef = useRef(false);
  const wasDraggingRef = useRef(false);
  const [exitDirection, setExitDirection] = useState<'left' | 'right' | null>(null);

  useEffect(() => {
    dragX.set(0);
    thresholdCrossedRef.current = false;
    setExitDirection(null);
  }, [safeIndex, dragX]);

  if (cards.length === 0) return null;

  const activeCard = cards[safeIndex];
  const peekCard1 = cards[safeIndex + 1] ?? null;
  const peekCard2 = cards[safeIndex + 2] ?? null;
  const hasNext = safeIndex < cards.length - 1;
  const hasPrevious = safeIndex > 0;

  const handleDrag = (_: MouseEvent | TouchEvent | PointerEvent, info: PanInfo) => {
    if (Math.abs(info.offset.x) > 8) {
      wasDraggingRef.current = true;
    }
    const crossed =
      Math.abs(info.offset.x) >= SWIPE_THRESHOLD &&
      ((info.offset.x < 0 && hasNext) || (info.offset.x > 0 && hasPrevious));

    if (crossed && !thresholdCrossedRef.current) {
      thresholdCrossedRef.current = true;
      if (typeof navigator !== 'undefined' && typeof navigator.vibrate === 'function') {
        navigator.vibrate(12);
      }
    } else if (!crossed) {
      thresholdCrossedRef.current = false;
    }
  };

  const handleDragEnd = (_: MouseEvent | TouchEvent | PointerEvent, info: PanInfo) => {
    const offset = info.offset.x;
    const velocity = info.velocity.x;

    if ((offset <= -SWIPE_THRESHOLD || velocity <= -500) && hasNext) {
      onFirstInteraction();
      setExitDirection('left');
      window.setTimeout(() => {
        onNext();
      }, 130);
    } else if ((offset >= SWIPE_THRESHOLD || velocity >= 500) && hasPrevious) {
      onFirstInteraction();
      setExitDirection('right');
      window.setTimeout(() => {
        onPrevious();
      }, 130);
    }

    window.setTimeout(() => {
      wasDraggingRef.current = false;
    }, 60);
  };

  const handleCardTap = () => {
    if (wasDraggingRef.current) return;
    onFirstInteraction();
    onOpenDetail(activeCard);
  };

  return (
    <div className="relative w-full max-w-[460px] mx-auto h-[490px] sm:h-[530px] select-none touch-pan-y">
      {peekCard2 && (
        <motion.div
          key={`peek2-${peekCard2.prediction.id}`}
          style={{ scale: peek2Scale, y: peek2Y }}
          className="absolute inset-0 pointer-events-none opacity-60"
          aria-hidden="true"
        >
          <CardSurface
            item={peekCard2}
            positionLabel={`${safeIndex + 3} / ${cards.length}`}
            isDark={isDark}
          />
        </motion.div>
      )}

      {peekCard1 && (
        <motion.div
          key={`peek1-${peekCard1.prediction.id}`}
          style={{ scale: peek1Scale, y: peek1Y }}
          className="absolute inset-0 pointer-events-none opacity-88"
          aria-hidden="true"
        >
          <CardSurface
            item={peekCard1}
            positionLabel={`${safeIndex + 2} / ${cards.length}`}
            isDark={isDark}
          />
        </motion.div>
      )}

      <motion.div
        key={`active-${activeCard.prediction.id}`}
        drag="x"
        dragConstraints={{ left: 0, right: 0 }}
        dragElastic={0.85}
        style={{ x: dragX, rotate }}
        animate={
          exitDirection === 'left'
            ? { x: -460, opacity: 0, rotate: -10 }
            : exitDirection === 'right'
              ? { x: 460, opacity: 0, rotate: 10 }
              : { x: 0, opacity: 1 }
        }
        transition={{ type: 'spring', stiffness: 420, damping: 30 }}
        onDrag={handleDrag}
        onDragEnd={handleDragEnd}
        className="absolute inset-0 cursor-grab active:cursor-grabbing"
      >
        <button
          type="button"
          onClick={handleCardTap}
          className="w-full h-full text-left rounded-[34px] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-offset-4 focus-visible:ring-[#17151F] dark:focus-visible:ring-[#F5F4F8]"
          aria-label={`Ouvrir la prédiction ${activeCard.prediction.shortTitle} par ${activeCard.prediction.speakerName}`}
        >
          <CardSurface
            item={activeCard}
            positionLabel={`${safeIndex + 1} / ${cards.length}`}
            isDark={isDark}
          />
        </button>
      </motion.div>
    </div>
  );
};

interface CardSurfaceProps {
  item: EnrichedPrediction;
  positionLabel: string;
  isDark: boolean;
}

const CardSurface: React.FC<CardSurfaceProps> = ({ item, positionLabel, isDark }) => {
  const [imageError, setImageError] = useState(false);
  const isPast = item.horizon.status === 'PAST';
  const bgColor = isPast
    ? isDark
      ? '#34313D'
      : '#DCDADF'
    : item.category?.colorHex ?? '#D5D2DC';

  const inkColor = isPast && isDark ? '#F5F4F8' : '#17151F';
  const universeLabel = item.category?.label ?? 'Observatoire';
  const showRemoteImage = Boolean(item.prediction.imageUrl) && !imageError;

  return (
    <article
      style={{ backgroundColor: bgColor, color: inkColor }}
      className="relative w-full h-full rounded-[34px] p-7 sm:p-8 flex flex-col justify-between overflow-hidden shadow-[0_18px_42px_-22px_rgba(23,21,31,0.34)] transition-colors duration-200"
    >
      {/* Illustration vectorielle géométrique ou image distante optionnelle */}
      <div className="pointer-events-none absolute top-14 right-3 sm:right-4">
        {showRemoteImage ? (
          <img
            src={item.prediction.imageUrl ?? ''}
            alt=""
            referrerPolicy="no-referrer"
            onError={() => setImageError(true)}
            className={`w-40 h-40 object-cover rounded-[24px] opacity-90 ${isPast ? 'grayscale' : ''}`}
          />
        ) : (
          <UniverseIllustration
            illustrationKey={item.category?.illustrationKey ?? 'default'}
            inkColor={inkColor}
            className="w-44 h-44 sm:w-48 sm:h-48"
          />
        )}
      </div>

      {/* Haut de carte : Univers + indicateurs Nouveau / Passée */}
      <div className="relative z-10 flex items-center justify-between gap-3">
        <span className="text-sm font-semibold tracking-tight truncate">
          {universeLabel}
        </span>

        <div className="flex items-center gap-2 shrink-0">
          {item.isNew && (
            <span
              style={{ backgroundColor: inkColor, color: bgColor }}
              className="px-2.5 py-1 rounded-lg text-xs font-semibold leading-none"
            >
              Nouveau
            </span>
          )}
          {isPast && (
            <span
              style={{ backgroundColor: isDark ? 'rgba(245,244,248,0.16)' : 'rgba(23,21,31,0.14)' }}
              className="px-2.5 py-1 rounded-lg text-xs font-semibold leading-none"
            >
              Passée
            </span>
          )}
        </div>
      </div>

      {/* Élément signature : compte à rebours géant */}
      <div className="relative z-10 my-auto pt-6 pb-3 max-w-[82%]">
        <p className="font-display font-extrabold tabular-nums text-[46px] sm:text-[56px] leading-[0.98] tracking-[-0.035em] [text-wrap:balance]">
          {item.horizon.countdownText}
        </p>
        <p className="mt-2.5 text-sm font-semibold opacity-75 tabular-nums">
          {item.prediction.dateLabel}
        </p>
      </div>

      {/* Bas de carte : titre court, titre complet (3 lignes max), intervenant et compteur */}
      <div className="relative z-10 space-y-2">
        <h2 className="font-display font-bold text-2xl sm:text-[26px] leading-tight tracking-[-0.02em] truncate">
          {item.prediction.shortTitle}
        </h2>
        <p className="text-[15px] sm:text-base font-medium leading-snug opacity-90 line-clamp-3">
          {item.prediction.fullTitle}
        </p>

        <div className="pt-4 flex items-center justify-between gap-4 text-sm font-semibold">
          <span className="truncate">{item.prediction.speakerName}</span>
          <span className="tabular-nums opacity-75 shrink-0">{positionLabel}</span>
        </div>
      </div>
    </article>
  );
};
