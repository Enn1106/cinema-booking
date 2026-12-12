function hash(str) {
  let h = 2166136261;
  for (const c of str) {
    h ^= c.charCodeAt(0);
    h = Math.imul(h, 16777619);
  }
  return h >>> 0;
}

/** Mã QR MINH HỌA (không quét được): họa tiết sinh từ mã vé. Rạp thật sẽ dùng thư viện QR. */
export default function QR({ value, size = 140 }) {
  const n = 21;
  let seed = hash(value || '');
  const rnd = () => {
    seed = (Math.imul(seed, 1664525) + 1013904223) >>> 0;
    return seed / 4294967296;
  };
  const finder = (x, y) => (x < 7 && y < 7) || (x >= n - 7 && y < 7) || (x < 7 && y >= n - 7);
  const finderOn = (x, y) => {
    const fx = x < 7 ? x : x >= n - 7 ? x - (n - 7) : -1;
    const fy = y < 7 ? y : y >= n - 7 ? y - (n - 7) : -1;
    if (fx < 0 || fy < 0) return false;
    const edge = fx === 0 || fx === 6 || fy === 0 || fy === 6;
    const core = fx >= 2 && fx <= 4 && fy >= 2 && fy <= 4;
    return edge || core;
  };
  const cells = [];
  for (let y = 0; y < n; y++) {
    for (let x = 0; x < n; x++) {
      const on = finder(x, y) ? finderOn(x, y) : rnd() > 0.5;
      if (on) cells.push(<rect key={x + '-' + y} x={x} y={y} width="1" height="1" />);
    }
  }
  return (
    <svg width={size} height={size} viewBox={`-1 -1 ${n + 2} ${n + 2}`} role="img" aria-label={'Mã QR minh họa của vé ' + value} className="qr">
      <rect x="-1" y="-1" width={n + 2} height={n + 2} fill="#ffffff" />
      <g fill="#161512">{cells}</g>
    </svg>
  );
}
