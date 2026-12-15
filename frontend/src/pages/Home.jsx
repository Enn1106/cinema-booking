import { useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import { api, qs } from '../api';
import Poster from '../components/Poster';
import { MOVIE_STATUS } from '../format';

export default function Home() {
  const [tab, setTab] = useState('NOW_SHOWING');
  const [genre, setGenre] = useState('');
  const [q, setQ] = useState('');
  const [movies, setMovies] = useState(null);
  const [allGenres, setAllGenres] = useState([]);
  const [spotlight, setSpotlight] = useState(null);
  const [err, setErr] = useState('');

  // Tải danh sách thể loại & phim nổi bật một lần theo tab trạng thái.
  useEffect(() => {
    api.get('/movies' + qs({ status: tab }))
      .then((list) => {
        const gs = [...new Set(list.flatMap((m) => (m.genre || '').split(', ')).filter(Boolean))].sort((a, b) => a.localeCompare(b, 'vi'));
        setAllGenres(gs);
        if (tab === 'NOW_SHOWING' && list.length > 0) {
          const top = [...list].sort((a, b) => (b.rating || 0) - (a.rating || 0))[0];
          setSpotlight(top);
        }
      })
      .catch(() => {});
  }, [tab]);

  useEffect(() => {
    let alive = true;
    const t = setTimeout(() => {
      setMovies(null);
      setErr('');
      api.get('/movies' + qs({ status: tab, q, genre }))
        .then((d) => alive && setMovies(d))
        .catch((e) => alive && setErr(e.message));
    }, 200);
    return () => {
      alive = false;
      clearTimeout(t);
    };
  }, [tab, q, genre]);

  const switchTab = (next) => {
    setTab(next);
    setGenre('');
  };

  const resultLabel = useMemo(() => {
    if (!movies) return '';
    return movies.length + ' phim';
  }, [movies]);

  return (
    <>
      <section className="hero-editorial">
        <div className="hero-copy">
          <p className="eyebrow">Lịch chiếu & Đặt vé trực tuyến</p>
          <h1>Điện ảnh trong <em>từng khung hình</em>.</h1>
          <p className="hero-sub">
            Xem lịch chiếu theo rạp, chọn ghế trực tiếp trên sơ đồ phòng và nhận mã vé điện tử trong vài giây.
          </p>
          <div className="search-box">
            <span className="search-icon" aria-hidden="true">⌕</span>
            <label className="sr" htmlFor="movie-search">Tìm phim</label>
            <input
              id="movie-search"
              value={q}
              onChange={(e) => setQ(e.target.value)}
              placeholder="Tìm phim theo tên (không cần gõ dấu)..."
            />
            {q && (
              <button type="button" className="search-clear" onClick={() => setQ('')} aria-label="Xóa tìm kiếm">
                ✕
              </button>
            )}
          </div>
        </div>

        {spotlight && (
          <Link to={'/movies/' + spotlight.id} className="hero-spotlight">
            <div className="hero-spotlight-poster">
              <Poster movie={spotlight} />
            </div>
            <div className="hero-spotlight-info">
              <span className="eyebrow">Tâm điểm tuần này</span>
              <h3>{spotlight.title}</h3>
              <p className="meta">
                {spotlight.ageRating && <span className="tag accent">{spotlight.ageRating}</span>}
                <span className="muted small">{[spotlight.genre, spotlight.durationMinutes && spotlight.durationMinutes + ' phút'].filter(Boolean).join(' · ')}</span>
                {spotlight.rating > 0 && <span className="gold small">★ {spotlight.rating}</span>}
              </p>
              <p className="hero-spotlight-desc">{spotlight.description}</p>
              <span className="link small">Xem suất chiếu →</span>
            </div>
          </Link>
        )}
      </section>

      <section className="section">
        <div className="section-head">
          <div>
            <h2>Danh mục phim</h2>
            {resultLabel && <p className="muted small" style={{ margin: 0 }}>{resultLabel}</p>}
          </div>
          <div className="tabs" role="tablist" style={{ margin: 0 }}>
            {['NOW_SHOWING', 'COMING_SOON'].map((s) => (
              <button
                key={s}
                role="tab"
                aria-selected={tab === s}
                className={'tab' + (tab === s ? ' on' : '')}
                onClick={() => switchTab(s)}
              >
                {MOVIE_STATUS[s]}
              </button>
            ))}
          </div>
        </div>

        {allGenres.length > 0 && (
          <div className="pills" role="group" aria-label="Lọc theo thể loại">
            <button type="button" className={'pill' + (genre === '' ? ' on' : '')} onClick={() => setGenre('')}>
              Tất cả thể loại
            </button>
            {allGenres.map((g) => (
              <button
                key={g}
                type="button"
                className={'pill' + (genre === g ? ' on' : '')}
                onClick={() => setGenre(genre === g ? '' : g)}
              >
                {g}
              </button>
            ))}
          </div>
        )}

        {err && <p className="error" role="alert">{err}</p>}
        {!movies && !err && <p className="muted">Đang tải danh sách phim...</p>}
        {movies && movies.length === 0 && (
          <div className="panel center">
            <p className="muted" style={{ margin: 0 }}>Không tìm thấy phim phù hợp với bộ lọc hiện tại.</p>
          </div>
        )}

        <div className="grid">
          {(movies || []).map((m) => (
            <Link key={m.id} to={'/movies/' + m.id} className="card">
              <div className="card-poster-wrap">
                <Poster movie={m} />
              </div>
              <div className="card-body">
                <p className="meta">
                  {m.ageRating && <span className="tag accent">{m.ageRating}</span>}
                  <span className="muted small">{m.genre}</span>
                  {m.rating > 0 && <span className="gold small" style={{ marginLeft: 'auto' }}>★ {m.rating}</span>}
                </p>
                <h3>{m.title}</h3>
                <p className="muted small" style={{ margin: 0 }}>{m.durationMinutes ? m.durationMinutes + ' phút' : 'Chưa có thời lượng'}</p>
              </div>
            </Link>
          ))}
        </div>
      </section>
    </>
  );
}
