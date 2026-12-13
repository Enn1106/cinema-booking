import { Fragment, useCallback, useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { api } from '../api';
import { useApp } from '../context';
import { fmtDateTime, money } from '../format';

const MAX = 8;

export default function Book() {
  const { showtimeId } = useParams();
  const nav = useNavigate();
  const { user, setAuthModal, toast } = useApp();
  const [show, setShow] = useState(null);
  const [taken, setTaken] = useState([]);
  const [hold, setHold] = useState(10);
  const [sel, setSel] = useState([]);
  const [busy, setBusy] = useState(false);
  const [err, setErr] = useState('');

  const loadSeats = useCallback(() => {
    api.get('/bookings/showtimes/' + showtimeId + '/seats').then((r) => {
      setTaken(r.taken);
      setHold(r.holdMinutes);
      setSel((cur) => cur.filter((s) => !r.taken.includes(s)));
    }).catch(() => {});
  }, [showtimeId]);

  useEffect(() => {
    api.get('/showtimes/' + showtimeId).then(setShow).catch((e) => setErr(e.message));
    loadSeats();
    const t = setInterval(loadSeats, 8000);
    return () => clearInterval(t);
  }, [showtimeId, loadSeats]);

  if (err) return <p className="error" role="alert">{err}</p>;
  if (!show) return <p className="muted">Đang tải sơ đồ phòng chiếu...</p>;
  if (!show.available) {
    return (
      <div className="panel">
        <p className="error" style={{ margin: 0 }}>
          Suất chiếu này đã bắt đầu hoặc đã bị hủy. <Link className="link" to={'/movies/' + show.movieId}>Chọn suất khác</Link>
        </p>
      </div>
    );
  }

  const toggle = (code) => {
    setSel((cur) => {
      if (cur.includes(code)) return cur.filter((c) => c !== code);
      if (cur.length >= MAX) {
        toast('Tối đa ' + MAX + ' ghế mỗi đơn', 'error');
        return cur;
      }
      return [...cur, code];
    });
  };

  const submit = async () => {
    if (!user) {
      setAuthModal('login');
      toast('Đăng nhập để đặt vé');
      return;
    }
    setBusy(true);
    try {
      const b = await api.post('/bookings', { showtimeId: Number(showtimeId), seats: sel });
      toast('Đã giữ ghế ' + b.seats + '. Hãy thanh toán trong ' + hold + ' phút.', 'ok');
      nav('/tickets/' + b.id);
    } catch (e) {
      toast(e.message, 'error');
      if (e.code === 'SEAT_TAKEN') loadSeats();
    } finally {
      setBusy(false);
    }
  };

  const rows = Array.from({ length: show.seatRows }, (_, r) => String.fromCharCode(65 + r));
  const cols = Array.from({ length: show.seatCols }, (_, c) => c + 1);
  const aisleAfter = show.seatCols >= 6 ? Math.floor(show.seatCols / 2) : -1;
  const sorted = [...sel].sort((a, b) => a.charCodeAt(0) - b.charCodeAt(0) || Number(a.slice(1)) - Number(b.slice(1)));

  return (
    <>
      <p className="muted crumbs">
        <Link to="/">Phim</Link> / <Link to={'/movies/' + show.movieId}>{show.movieTitle}</Link> / <span>Chọn ghế</span>
      </p>
      <h1 className="title">Chọn ghế ngồi</h1>
      <div className="book">
        <section className="panel seatmap">
          <div className="screen-wrap">
            <svg className="screen-svg" viewBox="0 0 400 28" aria-hidden="true">
              <path
                d="M 16 24 Q 200 2 384 24"
                fill="none"
                stroke="#C83E2B"
                strokeWidth="4"
                strokeLinecap="round"
              />
              <path
                d="M 16 24 Q 200 2 384 24 L 368 28 Q 200 10 32 28 Z"
                fill="rgba(200, 62, 43, 0.08)"
              />
            </svg>
            <span className="eyebrow">Màn hình chiếu</span>
          </div>

          <div className="seats" role="group" aria-label="Sơ đồ ghế">
            {rows.map((r) => (
              <div key={r} className="seat-row">
                <span className="row-label">{r}</span>
                {cols.map((c) => {
                  const code = r + c;
                  const isTaken = taken.includes(code);
                  const on = sel.includes(code);
                  return (
                    <Fragment key={code}>
                      <button
                        type="button"
                        className={'seat' + (isTaken ? ' taken' : '') + (on ? ' on' : '')}
                        disabled={isTaken}
                        aria-pressed={on}
                        aria-label={'Ghế ' + code + (isTaken ? ', đã có người đặt' : on ? ', đang chọn' : ', còn trống')}
                        onClick={() => toggle(code)}
                      >
                        {isTaken ? '×' : c}
                      </button>
                      {c === aisleAfter && <span className="aisle" aria-hidden="true" />}
                    </Fragment>
                  );
                })}
                <span className="row-label">{r}</span>
              </div>
            ))}
          </div>

          <div className="legend">
            <span><i className="seat sm" /> Trống</span>
            <span><i className="seat sm on" /> Đang chọn</span>
            <span><i className="seat sm taken" /> Đã đặt / đang giữ</span>
          </div>
        </section>

        <aside className="panel summary">
          <div>
            <p className="eyebrow">Thông tin đặt vé</p>
            <h2 style={{ marginTop: 4 }}>{show.movieTitle}</h2>
          </div>
          <dl>
            <dt>Suất chiếu</dt><dd className="mono">{fmtDateTime(show.startTime)}</dd>
            <dt>Rạp</dt><dd>{show.cinemaName}</dd>
            <dt>Phòng</dt><dd>{show.room}</dd>
            <dt>Định dạng</dt><dd>{show.format || '2D'}</dd>
            <dt>Đơn giá</dt><dd className="mono">{money(show.price)}</dd>
            <dt>Ghế ({sorted.length}/{MAX})</dt>
            <dd>
              {sorted.length ? (
                <div className="seat-chips">
                  {sorted.map((s) => (
                    <button
                      key={s}
                      type="button"
                      className="seat-chip"
                      title="Bấm để bỏ chọn"
                      onClick={() => toggle(s)}
                    >
                      {s} ×
                    </button>
                  ))}
                </div>
              ) : (
                <span className="muted">Chưa chọn</span>
              )}
            </dd>
          </dl>
          <p className="total"><span>Tổng tiền</span><b>{money(show.price * sel.length)}</b></p>
          <p className="muted small" style={{ margin: 0 }}>
            Ghế sẽ được giữ trong <b>{hold} phút</b> để bạn hoàn tất thanh toán.
          </p>
          <button className="btn wide" disabled={busy || sel.length === 0} onClick={submit}>
            {busy ? 'Đang giữ ghế...' : 'Giữ ghế và thanh toán'}
          </button>
        </aside>
      </div>
    </>
  );
}
