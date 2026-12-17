// BillBuster's own mascot characters, drawn as SVG (no image files needed).
// mascot('engineer') returns an <svg> string. Kinds: engineer, spark, droplet, worried, calc, scanner, sleepy.

const SKIN = '#FFE1CC';
const INK = '#2B2A3A';

function eyes(cx, cy, gap, r = 7) {
  const one = (x) => `
    <ellipse cx="${x}" cy="${cy}" rx="${r}" ry="${r * 1.25}" fill="${INK}"/>
    <circle cx="${x + r * 0.35}" cy="${cy - r * 0.5}" r="${r * 0.42}" fill="#fff"/>
    <circle cx="${x - r * 0.35}" cy="${cy + r * 0.45}" r="${r * 0.18}" fill="#fff" opacity=".8"/>`;
  return one(cx - gap) + one(cx + gap);
}

function blush(cx, cy, gap) {
  return `<ellipse cx="${cx - gap}" cy="${cy}" rx="7" ry="4" fill="#FF8FA3" opacity=".55"/>
          <ellipse cx="${cx + gap}" cy="${cy}" rx="7" ry="4" fill="#FF8FA3" opacity=".55"/>`;
}

const smile = (cx, cy, w = 7) =>
  `<path d="M${cx - w} ${cy} Q${cx} ${cy + w} ${cx + w} ${cy}" stroke="${INK}" stroke-width="2.6" fill="none" stroke-linecap="round"/>`;
const worry = (cx, cy, w = 6) =>
  `<path d="M${cx - w} ${cy + 3} Q${cx} ${cy - 4} ${cx + w} ${cy + 3}" stroke="${INK}" stroke-width="2.6" fill="none" stroke-linecap="round"/>`;

// Round chibi head with a yellow hard hat and blue goggles: the BillBuster engineer.
function engineerHead({ mood = 'happy' } = {}) {
  return `
    <ellipse cx="60" cy="72" rx="34" ry="31" fill="${SKIN}"/>
    <path d="M28 66 Q30 50 44 47 L76 47 Q90 50 92 66 Z" fill="#5B3A29"/>
    <path d="M24 52 Q26 20 60 18 Q94 20 96 52 Z" fill="#FFC93C"/>
    <rect x="18" y="49" width="84" height="9" rx="4.5" fill="#F2A900"/>
    <rect x="55" y="20" width="10" height="29" rx="3" fill="#FFDE7A"/>
    <rect x="27" y="40" width="66" height="5" rx="2.5" fill="#2E6FD8" opacity=".85"/>
    <circle cx="45" cy="38" r="9" fill="#9FD3FF" stroke="#2E6FD8" stroke-width="3"/>
    <circle cx="75" cy="38" r="9" fill="#9FD3FF" stroke="#2E6FD8" stroke-width="3"/>
    <circle cx="48" cy="35" r="2.6" fill="#fff"/><circle cx="78" cy="35" r="2.6" fill="#fff"/>
    ${eyes(60, 74, 13)}
    ${blush(60, 86, 22)}
    ${mood === 'worried' ? worry(60, 90) : smile(60, 89)}`;
}

const KINDS = {
  engineer: `
    ${engineerHead()}
    <g transform="translate(88 78) rotate(35)">
      <rect x="-3" y="0" width="7" height="30" rx="3" fill="#8A97AD"/>
      <path d="M-9 -2 a9 9 0 1 1 19 0 l-5 0 l0 6 l-9 0 l0 -6 z" fill="#8A97AD"/>
    </g>`,

  spark: `
    <path d="M66 6 L22 66 L52 66 L40 114 L98 46 L66 46 L80 6 Z" fill="#FFC93C" stroke="#F2A900" stroke-width="4" stroke-linejoin="round"/>
    ${eyes(58, 58, 10, 5.5)}
    ${blush(58, 70, 17)}
    ${smile(58, 71, 6)}`,

  droplet: `
    <path d="M60 8 C60 8 22 54 22 78 A38 38 0 0 0 98 78 C98 54 60 8 60 8 Z" fill="#5AB0FF" stroke="#1E88E5" stroke-width="4"/>
    <path d="M40 64 Q42 50 52 40" stroke="#fff" stroke-width="5" fill="none" stroke-linecap="round" opacity=".7"/>
    ${eyes(60, 80, 12, 6)}
    ${blush(60, 93, 21)}
    ${smile(60, 94, 6)}`,

  worried: `
    <path d="M60 8 C60 8 22 54 22 78 A38 38 0 0 0 98 78 C98 54 60 8 60 8 Z" fill="#FF8A80" stroke="#E5484D" stroke-width="4"/>
    <path d="M102 34 C102 34 94 46 94 51 A8 8 0 0 0 110 51 C110 46 102 34 102 34 Z" fill="#9FD3FF"/>
    <path d="M44 66 L54 70 M76 66 L66 70" stroke="${INK}" stroke-width="2.6" stroke-linecap="round"/>
    ${eyes(60, 80, 12, 6)}
    ${worry(60, 96, 7)}`,

  calc: `
    ${engineerHead()}
    <g transform="translate(70 80) rotate(-8)">
      <rect x="0" y="0" width="34" height="42" rx="6" fill="#3B4A6B"/>
      <rect x="5" y="5" width="24" height="10" rx="2" fill="#B8F5C8"/>
      ${[0, 1, 2].map((r) => [0, 1, 2].map((c) =>
        `<rect x="${5 + c * 8.5}" y="${19 + r * 7.5}" width="6" height="5" rx="1.5" fill="${r === 2 && c === 2 ? '#FFC93C' : '#C9D4EA'}"/>`).join('')).join('')}
    </g>`,

  scanner: `
    ${engineerHead()}
    <g transform="translate(66 74) rotate(10)">
      <rect x="-6" y="-6" width="52" height="58" rx="10" fill="#9FD3FF" opacity=".45"/>
      <rect x="0" y="0" width="40" height="46" rx="4" fill="#fff" stroke="#2E6FD8" stroke-width="2.5"/>
      <rect x="6" y="8" width="22" height="3.5" rx="1.7" fill="#2E6FD8"/>
      <rect x="6" y="16" width="28" height="3" rx="1.5" fill="#C9D4EA"/>
      <rect x="6" y="23" width="24" height="3" rx="1.5" fill="#C9D4EA"/>
      <rect x="6" y="34" width="16" height="5" rx="2" fill="#FFC93C"/>
      <rect x="-4" y="28" width="48" height="2.5" fill="#FF6B6B" opacity=".8"/>
    </g>`,

  sleepy: `
    ${engineerHead()}
    <text x="92" y="28" font-family="Baloo 2, sans-serif" font-weight="800" font-size="22" fill="#2E6FD8">?</text>`,
};

export function mascot(kind = 'engineer', { size = 96, label = '' } = {}) {
  const body = KINDS[kind] ?? KINDS.engineer;
  const a11y = label ? `role="img" aria-label="${label}"` : 'aria-hidden="true"';
  return `<svg class="mascot" ${a11y} width="${size}" height="${size}" viewBox="0 0 120 120" xmlns="http://www.w3.org/2000/svg">${body}</svg>`;
}
