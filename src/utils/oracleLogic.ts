import type {
  Category,
  ComputedHorizon,
  DateType,
  EnrichedPrediction,
  Prediction,
  SourceItem,
  TemporalStatus,
  TimeFilter,
} from '../types/oracle';

const DAY_MS = 86_400_000;

function parseIsoDay(raw?: string | null): Date | null {
  if (!raw) return null;
  const match = /^(\d{4})-(\d{2})-(\d{2})/.exec(raw.trim());
  if (!match) return null;
  const year = Number(match[1]);
  const month = Number(match[2]) - 1;
  const day = Number(match[3]);
  return new Date(Date.UTC(year, month, day));
}

function getTodayUtc(): Date {
  const now = new Date();
  return new Date(Date.UTC(now.getUTCFullYear(), now.getUTCMonth(), now.getUTCDate()));
}

function formatRemaining(from: Date, to: Date): string {
  const days = Math.max(0, Math.round((to.getTime() - from.getTime()) / DAY_MS));
  if (days === 0) return 'Aujourd’hui';
  if (days === 1) return '1 jour';
  if (days < 365) return `${days} jours`;
  if (days < 540) {
    const months = Math.max(12, Math.round(days / 30.4375));
    return `${months} mois`;
  }
  const years = Math.max(2, Math.round(days / 365.25));
  return `${years} ans`;
}

function formatElapsed(pastDate: Date, today: Date): string {
  const days = Math.max(1, Math.round((today.getTime() - pastDate.getTime()) / DAY_MS));
  if (days === 1) return 'Il y a 1 jour';
  if (days < 60) return `Il y a ${days} jours`;
  if (days < 365) {
    const months = Math.max(2, Math.round(days / 30.4375));
    return `Il y a ${months} mois`;
  }
  const years = Math.max(1, Math.round(days / 365.25));
  return years === 1 ? 'Il y a 1 an' : `Il y a ${years} ans`;
}

export function computeHorizon(prediction: Prediction, today: Date = getTodayUtc()): ComputedHorizon {
  if (prediction.dateType === 'UNSPECIFIED') {
    return {
      status: 'UNDATED',
      countdownText: 'Horizon ouvert',
      statusBadge: 'Sans date',
      sortAnchorMs: Number.MAX_SAFE_INTEGER / 2,
    };
  }

  const target = parseIsoDay(prediction.targetDate);
  const start = parseIsoDay(prediction.windowStart) ?? target;
  const end = parseIsoDay(prediction.windowEnd) ?? target ?? start;

  if (!start && !end) {
    return {
      status: 'UNDATED',
      countdownText: 'Horizon ouvert',
      statusBadge: 'Sans date',
      sortAnchorMs: Number.MAX_SAFE_INTEGER / 2,
    };
  }

  const effectiveStart = start ?? end!;
  const effectiveEnd = end ?? start!;

  if (effectiveEnd.getTime() < today.getTime()) {
    return {
      status: 'PAST',
      countdownText: formatElapsed(effectiveEnd, today),
      statusBadge: 'Passée',
      sortAnchorMs: effectiveEnd.getTime(),
    };
  }

  if (effectiveStart.getTime() <= today.getTime() && effectiveEnd.getTime() >= today.getTime()) {
    return {
      status: 'ONGOING',
      countdownText: 'En cours',
      statusBadge: 'En cours',
      sortAnchorMs: effectiveEnd.getTime(),
    };
  }

  const anchor = target && target.getTime() >= today.getTime() ? target : effectiveStart;
  return {
    status: 'UPCOMING',
    countdownText: formatRemaining(today, anchor),
    statusBadge: 'À venir',
    sortAnchorMs: anchor.getTime(),
  };
}

const STATUS_RANK: Record<TemporalStatus, number> = {
  ONGOING: 0,
  UPCOMING: 1,
  UNDATED: 2,
  PAST: 3,
};

export function sortAndEnrichPredictions(
  predictions: Prediction[],
  categoriesById: Map<string, Category>,
  newIds: Set<string>,
  readIds: Set<string>,
  today: Date = getTodayUtc()
): EnrichedPrediction[] {
  const items: EnrichedPrediction[] = predictions.map((prediction) => ({
    prediction,
    horizon: computeHorizon(prediction, today),
    category: categoriesById.get(prediction.categoryId) ?? null,
    isNew: newIds.has(prediction.id) && !readIds.has(prediction.id),
  }));

  items.sort((a, b) => {
    const rankDiff = STATUS_RANK[a.horizon.status] - STATUS_RANK[b.horizon.status];
    if (rankDiff !== 0) return rankDiff;
    if (a.horizon.status === 'PAST') {
      // Passées : de la plus récente à la plus ancienne
      const timeDiff = b.horizon.sortAnchorMs - a.horizon.sortAnchorMs;
      if (timeDiff !== 0) return timeDiff;
    } else {
      // En cours & À venir : de la plus proche à la plus lointaine
      const timeDiff = a.horizon.sortAnchorMs - b.horizon.sortAnchorMs;
      if (timeDiff !== 0) return timeDiff;
    }
    return a.prediction.shortTitle.localeCompare(b.prediction.shortTitle, 'fr');
  });

  return items;
}

export function matchesTimeFilter(status: TemporalStatus, filter: TimeFilter): boolean {
  switch (filter) {
    case 'ALL':
      return true;
    case 'UPCOMING':
      return status === 'ONGOING' || status === 'UPCOMING';
    case 'UNDATED':
      return status === 'UNDATED';
    case 'PAST':
      return status === 'PAST';
  }
}

export function matchesSearch(
  item: EnrichedPrediction,
  query: string,
  sourcesById: Map<string, SourceItem>
): boolean {
  const q = query.trim().toLowerCase();
  if (!q) return true;
  const p = item.prediction;
  const relayName = p.platformSourceId ? sourcesById.get(p.platformSourceId)?.name ?? '' : '';
  const haystack = [
    p.shortTitle,
    p.fullTitle,
    p.summary,
    p.speakerName,
    relayName,
    p.dateLabel,
    p.subCategory ?? '',
    item.category?.label ?? '',
  ]
    .join(' ')
    .toLowerCase();
  return haystack.includes(q);
}

export function formatPrecisionLabel(dateType: DateType): string {
  switch (dateType) {
    case 'DATE_ANNOUNCED':
      return 'Date annoncée';
    case 'AI_ESTIMATE':
      return 'Horizon estimé';
    case 'UNSPECIFIED':
      return 'Sans date fixe';
  }
}

export function formatRelativeTime(timestampMs: number | null): string {
  if (!timestampMs) return 'contenu local';
  const diffMs = Math.max(0, Date.now() - timestampMs);
  const mins = Math.floor(diffMs / 60_000);
  const hours = Math.floor(diffMs / 3_600_000);
  if (mins < 2) return 'à l’instant';
  if (hours < 1) return `il y a ${mins} min`;
  return `il y a ${hours} h`;
}

export function formatIsoRelativeHours(iso?: string | null): string | null {
  if (!iso) return null;
  const parsed = Date.parse(iso);
  if (Number.isNaN(parsed)) return null;
  const hours = Math.max(0, Math.floor((Date.now() - parsed) / 3_600_000));
  return hours < 1 ? 'il y a moins d’1 h' : `il y a ${hours} h`;
}

export function formatFrenchDate(iso?: string | null): string {
  if (!iso) return '';
  const date = parseIsoDay(iso);
  if (!date) return iso;
  return new Intl.DateTimeFormat('fr-FR', {
    day: 'numeric',
    month: 'long',
    year: 'numeric',
    timeZone: 'UTC',
  }).format(date);
}
