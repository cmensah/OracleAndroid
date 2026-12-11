export type DateType = 'DATE_ANNOUNCED' | 'AI_ESTIMATE' | 'UNSPECIFIED';
export type SourcePriority = 'VERY_HIGH' | 'HIGH' | 'MEDIUM';
export type TemporalStatus = 'ONGOING' | 'UPCOMING' | 'UNDATED' | 'PAST';
export type TimeFilter = 'ALL' | 'UPCOMING' | 'UNDATED' | 'PAST';

export interface Category {
  id: string;
  label: string;
  shortLabel?: string;
  colorHex: string;
  textColorHex?: string;
  illustrationKey: string;
  order?: number;
}

export interface SourceLink {
  label: string;
  url: string;
}

export interface SourceItem {
  id: string;
  name: string;
  initials: string;
  type: string;
  priority: SourcePriority;
  language: string;
  lastWatchedDate: string;
  lastWatchedSummary: string;
  bio: string;
  domains: string[];
  links: SourceLink[];
}

export interface SourceReference {
  title: string;
  mediaType: string;
  publishedDate: string;
  chapterOrTimestamp: string;
  url: string;
}

export interface PolymarketHistoryPoint {
  recordedAt: string;
  probability: number;
  leadingOutcome?: string | null;
}

export interface PolymarketInfo {
  slug?: string | null;
  searchQuery?: string | null;
  marketLabel?: string | null;
  currentProbability?: number | null;
  leadingOutcome?: string | null;
  updatedAt?: string | null;
  history?: PolymarketHistoryPoint[];
}

export interface RevisionItem {
  date: string;
  note: string;
}

export interface Prediction {
  id: string;
  shortTitle: string;
  fullTitle: string;
  summary: string;
  originalExcerpt?: string;
  conditions?: string | null;
  speakerName: string;
  sourceId: string;
  platformSourceId?: string | null;
  sourceReference: SourceReference;
  categoryId: string;
  subCategory?: string;
  dateType: DateType;
  targetDate?: string | null;
  windowStart?: string | null;
  windowEnd?: string | null;
  dateLabel: string;
  imageUrl?: string | null;
  polymarket?: PolymarketInfo | null;
  revisions?: RevisionItem[];
}

export interface ContentManifest {
  schemaVersion: number;
  contentVersion: string;
  files: Record<string, string>;
  latestAppVersionCode: number;
  apkUrl: string;
}

export interface ComputedHorizon {
  status: TemporalStatus;
  countdownText: string;
  statusBadge: string;
  sortAnchorMs: number;
}

export interface EnrichedPrediction {
  prediction: Prediction;
  horizon: ComputedHorizon;
  category: Category | null;
  isNew: boolean;
}
