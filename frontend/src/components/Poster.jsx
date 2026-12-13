import { useState } from 'react';

const PALETTES = [
  { bg: '#F4EDE2', ink: '#1E1B16', orb: '#C83E2B' },
  { bg: '#EAEFF2', ink: '#172128', orb: '#2F6580' },
  { bg: '#F2EAEB', ink: '#25171A', orb: '#A13A4B' },
  { bg: '#EDF0E7', ink: '#1B2216', orb: '#4D6B3C' },
  { bg: '#EFEBE4', ink: '#211C14', orb: '#9A701C' },
  { bg: '#E9ECF4', ink: '#171C2B', orb: '#3D508A' },
];

/** Poster minh họa phong cách tạp chí: dùng ảnh nếu hợp lệ, nếu không vẽ bìa nghệ thuật theo mã phim. */
export default function Poster({ movie }) {
  const [imgErr, setImgErr] = useState(false);

  if (movie.posterUrl && !imgErr) {
    return (
      <img
        className="poster"
        src={movie.posterUrl}
        alt={movie.title}
        onError={() => setImgErr(true)}
      />
    );
  }

  const p = PALETTES[(movie.id || 0) % PALETTES.length];
  return (
    <div
      className="poster-art"
      style={{ background: p.bg, color: p.ink }}
      role="img"
      aria-label={movie.title}
    >
      <div className="poster-art-top">
        <span>{movie.genre || 'Ci Gi Vi'}</span>
        <span>{movie.ageRating || 'PG'}</span>
      </div>
      <div
        className="poster-art-circle"
        style={{ background: `radial-gradient(circle at 35% 35%, ${p.orb}, ${p.ink})` }}
        aria-hidden="true"
      />
      <div className="poster-art-title">{movie.title}</div>
    </div>
  );
}
