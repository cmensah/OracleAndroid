import React from 'react';

interface UniverseIllustrationProps {
  illustrationKey: string;
  className?: string;
  inkColor?: string;
}

/**
 * Illustrations vectorielles géométriques intégrées pour les 6 univers Horizon Pop
 * (formes simples et généreuses, zéro texte, zéro emoji).
 */
export const UniverseIllustration: React.FC<UniverseIllustrationProps> = ({
  illustrationKey,
  className = 'w-44 h-44',
  inkColor = '#17151F',
}) => {
  switch (illustrationKey) {
    case 'ringed_planet':
      return (
        <svg viewBox="0 0 200 200" fill="none" className={className} aria-hidden="true">
          <g transform="rotate(-18 112 100)">
            <ellipse cx="112" cy="100" rx="76" ry="22" fill={inkColor} fillOpacity="0.12" />
          </g>
          <circle cx="112" cy="100" r="46" fill={inkColor} fillOpacity="0.24" />
          <circle cx="112" cy="100" r="46" stroke={inkColor} strokeWidth="5" strokeOpacity="0.88" />
          <g transform="rotate(-18 112 100)">
            <path
              d="M 38 104 A 76 22 0 0 0 186 96"
              stroke={inkColor}
              strokeWidth="6"
              strokeLinecap="round"
              strokeOpacity="0.9"
            />
          </g>
          <circle cx="44" cy="54" r="7" fill={inkColor} fillOpacity="0.85" />
          <circle cx="164" cy="44" r="4" fill={inkColor} fillOpacity="0.45" />
        </svg>
      );

    case 'monument_columns':
      return (
        <svg viewBox="0 0 200 200" fill="none" className={className} aria-hidden="true">
          <rect x="28" y="36" width="144" height="18" rx="7" fill={inkColor} fillOpacity="0.25" />
          <rect x="28" y="36" width="144" height="18" rx="7" stroke={inkColor} strokeWidth="4.5" strokeOpacity="0.86" />
          {[42, 88, 134].map((x) => (
            <g key={x}>
              <rect x={x} y="54" width="24" height="106" rx="5" fill={inkColor} fillOpacity="0.14" />
              <rect
                x={x}
                y="54"
                width="24"
                height="106"
                rx="5"
                stroke={inkColor}
                strokeWidth="4.5"
                strokeOpacity="0.86"
              />
            </g>
          ))}
          <line
            x1="20"
            y1="164"
            x2="180"
            y2="164"
            stroke={inkColor}
            strokeWidth="6"
            strokeLinecap="round"
            strokeOpacity="0.9"
          />
        </svg>
      );

    case 'prism':
      return (
        <svg viewBox="0 0 200 200" fill="none" className={className} aria-hidden="true">
          <polygon points="100,28 164,158 36,158" fill={inkColor} fillOpacity="0.14" />
          <polygon points="100,28 164,158 100,134" fill={inkColor} fillOpacity="0.24" />
          <polygon
            points="100,28 164,158 36,158"
            stroke={inkColor}
            strokeWidth="5"
            strokeLinejoin="round"
            strokeOpacity="0.88"
          />
          <line x1="100" y1="28" x2="100" y2="134" stroke={inkColor} strokeWidth="4" strokeOpacity="0.7" />
          <line
            x1="14"
            y1="108"
            x2="64"
            y2="96"
            stroke={inkColor}
            strokeWidth="5"
            strokeLinecap="round"
            strokeOpacity="0.9"
          />
          <line
            x1="136"
            y1="92"
            x2="188"
            y2="72"
            stroke={inkColor}
            strokeWidth="5"
            strokeLinecap="round"
            strokeOpacity="0.9"
          />
          <line
            x1="142"
            y1="108"
            x2="188"
            y2="114"
            stroke={inkColor}
            strokeWidth="4.5"
            strokeLinecap="round"
            strokeOpacity="0.45"
          />
        </svg>
      );

    case 'lake_eclipse':
      return (
        <svg viewBox="0 0 200 200" fill="none" className={className} aria-hidden="true">
          <circle cx="100" cy="76" r="46" fill={inkColor} fillOpacity="0.14" />
          <circle cx="100" cy="76" r="34" fill={inkColor} fillOpacity="0.88" />
          <circle cx="109" cy="72" r="24" fill="#FFFFFF" fillOpacity="0.28" />
          <line
            x1="24"
            y1="120"
            x2="176"
            y2="120"
            stroke={inkColor}
            strokeWidth="5"
            strokeLinecap="round"
            strokeOpacity="0.88"
          />
          <line
            x1="44"
            y1="138"
            x2="156"
            y2="138"
            stroke={inkColor}
            strokeWidth="5"
            strokeLinecap="round"
            strokeOpacity="0.42"
          />
          <line
            x1="62"
            y1="154"
            x2="138"
            y2="154"
            stroke={inkColor}
            strokeWidth="5"
            strokeLinecap="round"
            strokeOpacity="0.28"
          />
          <line
            x1="80"
            y1="170"
            x2="120"
            y2="170"
            stroke={inkColor}
            strokeWidth="5"
            strokeLinecap="round"
            strokeOpacity="0.18"
          />
        </svg>
      );

    case 'cloud_volcano':
      return (
        <svg viewBox="0 0 200 200" fill="none" className={className} aria-hidden="true">
          <circle cx="70" cy="54" r="24" fill={inkColor} fillOpacity="0.14" />
          <circle cx="104" cy="44" r="30" fill={inkColor} fillOpacity="0.14" />
          <circle cx="136" cy="56" r="22" fill={inkColor} fillOpacity="0.14" />
          <path
            d="M 74 44 A 28 24 0 0 1 130 44"
            stroke={inkColor}
            strokeWidth="4.5"
            strokeLinecap="round"
            strokeOpacity="0.82"
          />
          <polygon points="28,168 82,76 118,76 172,168" fill={inkColor} fillOpacity="0.24" />
          <polygon
            points="28,168 82,76 118,76 172,168"
            stroke={inkColor}
            strokeWidth="5"
            strokeLinejoin="round"
            strokeOpacity="0.88"
          />
          <line
            x1="82"
            y1="76"
            x2="118"
            y2="76"
            stroke={inkColor}
            strokeWidth="6"
            strokeLinecap="round"
            strokeOpacity="0.92"
          />
        </svg>
      );

    case 'astronaut_visor':
      return (
        <svg viewBox="0 0 200 200" fill="none" className={className} aria-hidden="true">
          <circle cx="100" cy="102" r="64" fill={inkColor} fillOpacity="0.14" />
          <circle cx="100" cy="102" r="64" stroke={inkColor} strokeWidth="5" strokeOpacity="0.88" />
          <rect x="54" y="74" width="92" height="54" rx="27" fill={inkColor} fillOpacity="0.28" />
          <rect
            x="54"
            y="74"
            width="92"
            height="54"
            rx="27"
            stroke={inkColor}
            strokeWidth="5"
            strokeOpacity="0.9"
          />
          <path
            d="M 72 90 Q 82 82 98 84"
            stroke="#FFFFFF"
            strokeWidth="5"
            strokeLinecap="round"
            strokeOpacity="0.5"
          />
        </svg>
      );

    default:
      return (
        <svg viewBox="0 0 200 200" fill="none" className={className} aria-hidden="true">
          <circle cx="100" cy="100" r="62" fill={inkColor} fillOpacity="0.14" />
          <circle cx="100" cy="100" r="46" stroke={inkColor} strokeWidth="5" strokeOpacity="0.85" />
          <circle cx="100" cy="100" r="16" fill={inkColor} fillOpacity="0.3" />
        </svg>
      );
  }
};
