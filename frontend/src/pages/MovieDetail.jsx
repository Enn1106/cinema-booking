import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { api } from '../api';
import Poster from '../components/Poster';
import { fmtDate, fmtTime, money, MOVIE_STATUS } from '../format';

export default function MovieDetail() {
  const { id } = useParams();
  const [movie, setMovie] = useState(null);
  const [shows, setShows] = useState(null);
  const [cinema, setCinema] = useState('');
  const [selectedDay, setSelectedDay] = useState('');
  const [err, setErr] = useState('');

  useEffect(() => {
    setMovie(null);
    setShows(null);
    setCinema('');
    setSelectedDay('');
    setErr('');
    api.get('/movies/' + id).then(setMovie).catch((e) => setErr(e.message));
    api.get('/showtimes?movieId=' + id).then(setShows).catch((e) => setErr(e.message));
  }, [id]);

  if (err) return <p className="error" role="alert">{err}</p>;
  if (!movie) return <p className="muted">Đang tải thông tin phim...</p>;

  const cinemas = [...new Set((shows || []).map((s) => s.cinemaName).filter(Boolean))];
  const byCinema = (shows || []).filter((s) => !cinema || s.cinemaName === cinema);
  const allDays = [...new Set(byCinema.map((s) => s.startTime.slice(0, 10)))].sort();
  const activeDay = selectedDay && allDays.includes(selectedDay) ? selectedDay : '';

  // Nhóm theo ngày rồi theo rạp.
  const days = {};
  byCinema
    .filter((s) => !activeDay || s.startTime.slice(0, 10) === activeDay)
    .forEach((s) => {
      const d = s.startTime.slice(0, 10);
      days[d] = days[d] || {};
      (days[d][s.cinemaName] = days[d][s.cinemaName] || []).push(s);
    });

  return (
    <>
      <p className="muted crumbs"><Link to="/">Phim</Link> / <span>{movie.title}</span></p>
      <section className="detail">
        <div className="detail-poster"><Poster movie={movie} /></div>
        <div className="detail-info">
          <p className="eyebrow">{MOVIE_STATUS[movie.status]}</p>
          <h1>{movie.title}</h1>
          <p className="meta">
            {movie.ageRating && <span className="tag accent">{movie.ageRating}</span>}
            {movie.genre && <span className="tag">{movie.genre}</span>}
            {movie.durationMinutes && <span className="muted">{movie.durationMinutes} phút</span>}
            {movie.rating > 0 && <span className="gold">★ {movie.rating} / 10</span>}
          </p>
          <p className="desc">{movie.description || 'Chưa có mô tả chi tiết cho phim này.'}</p>
          {movie.trailerUrl && (
            <div>
              <a className="btn outline sm" href={movie.trailerUrl} target="_blank" rel="noreferrer">
                Xem trailer ↗
              </a>
            </div>
          )}
        </div>
      </section>

      <section className="section">
        <div className="section-head">
          <h2>Lịch chiếu</h2>
          {cinemas.length > 1 && (
            <div className="pills" style={{ margin: 0 }} role="group" aria-label="Lọc theo rạp">
              <button type="button" className={'pill' + (cinema === '' ? ' on' : '')} onClick={() => setCinema('')}>
                Tất cả rạp
              </button>
              {cinemas.map((c) => (
                <button key={c} type="button" className={'pill' + (cinema === c ? ' on' : '')} onClick={() => setCinema(c)}>
                  {c}
                </button>
              ))}
            </div>
          )}
        </div>

        {allDays.length > 1 && (
          <div className="tabs" role="tablist" style={{ marginBottom: 18 }}>
            <button role="tab" aria-selected={activeDay === ''} className={'tab' + (activeDay === '' ? ' on' : '')} onClick={() => setSelectedDay('')}>
              Tất cả ngày
            </button>
            {allDays.map((d) => (
              <button
                key={d}
                role="tab"
                aria-selected={activeDay === d}
                className={'tab' + (activeDay === d ? ' on' : '')}
                onClick={() => setSelectedDay(d)}
              >
                {fmtDate(d + 'T00:00:00')}
              </button>
            ))}
          </div>
        )}

        {movie.status === 'COMING_SOON' && (
          <div className="panel"><p className="muted" style={{ margin: 0 }}>Phim sắp công chiếu, chưa mở bán vé.</p></div>
        )}
        {shows && shows.length === 0 && movie.status !== 'COMING_SOON' && (
          <div className="panel"><p className="muted" style={{ margin: 0 }}>Hiện chưa có suất chiếu nào cho phim này.</p></div>
        )}

        {Object.keys(days).sort().map((d) => (
          <div key={d} className="day-card">
            <h3>{fmtDate(d + 'T00:00:00')}</h3>
            {Object.entries(days[d]).map(([name, ss]) => (
              <div key={name} className="cinema-row">
                <div className="cinema-meta">
                  <strong>{name}</strong>
                  {ss[0]?.cinemaAddress && <span className="muted small">{ss[0].cinemaAddress}</span>}
                </div>
                <div className="chips">
                  {ss.map((s) => (
                    <Link
                      key={s.id}
                      to={'/book/' + s.id}
                      className="chip"
                      aria-label={fmtTime(s.startTime) + ', ' + (s.format || '') + ', ' + s.room + ', ' + money(s.price)}
                    >
                      <b>{fmtTime(s.startTime)}</b>
                      <small>{s.format ? s.format + ' · ' : ''}{s.room} · {money(s.price)}</small>
                    </Link>
                  ))}
                </div>
              </div>
            ))}
          </div>
        ))}
      </section>
    </>
  );
}
