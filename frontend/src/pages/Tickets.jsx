import { useCallback, useEffect, useRef, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { api } from '../api';
import QR from '../components/QR';
import { useApp } from '../context';
import { fmtDateTime, METHODS, money, STATUS } from '../format';

export function StatusBadge({ status }) {
  const s = STATUS[status] || { label: status, kind: 'muted' };
  return <span className={'status ' + s.kind}>{s.label}</span>;
}

function NeedLogin() {
  const { setAuthModal } = useApp();
  return (
    <div className="panel">
      <p className="muted" style={{ margin: 0 }}>
        Bạn cần đăng nhập để xem vé. <button type="button" className="link" onClick={() => setAuthModal('login')}>Đăng nhập ngay</button>
      </p>
    </div>
  );
}

const FILTER_TABS = [
  ['ALL', 'Tất cả'],
  ['PENDING_PAYMENT', 'Chờ thanh toán'],
  ['PAID', 'Đã thanh toán'],
  ['USED', 'Đã sử dụng'],
  ['CANCELLED', 'Đã hủy'],
  ['EXPIRED', 'Hết hạn'],
];

export function MyTickets() {
  const { user } = useApp();
  const [list, setList] = useState(null);
  const [filter, setFilter] = useState('ALL');
  const [err, setErr] = useState('');

  useEffect(() => {
    if (!user) return;
    api.get('/bookings/mine').then(setList).catch((e) => setErr(e.message));
  }, [user]);

  if (!user) return <NeedLogin />;

  const filtered = (list || []).filter((b) => filter === 'ALL' || b.status === filter);

  return (
    <>
      <div className="section-head" style={{ marginTop: 0 }}>
        <h1 className="title" style={{ margin: 0 }}>Vé của tôi</h1>
        {list && <span className="muted small">{list.length} đơn đặt vé</span>}
      </div>

      <div className="tabs" role="tablist">
        {FILTER_TABS.map(([k, label]) => (
          <button
            key={k}
            role="tab"
            aria-selected={filter === k}
            className={'tab' + (filter === k ? ' on' : '')}
            onClick={() => setFilter(k)}
          >
            {label}
          </button>
        ))}
      </div>

      {err && <p className="error" role="alert">{err}</p>}
      {!list && !err && <p className="muted">Đang tải danh sách vé...</p>}
      {list && filtered.length === 0 && (
        <div className="panel">
          <p className="muted" style={{ margin: 0 }}>
            {list.length === 0 ? <>Bạn chưa đặt vé nào. <Link className="link" to="/">Chọn phim ngay</Link></> : 'Không có vé ở trạng thái này.'}
          </p>
        </div>
      )}

      <div className="list">
        {filtered.map((b) => (
          <Link key={b.id} to={'/tickets/' + b.id} className="panel row-card">
            <div>
              <p className="eyebrow">Đơn #{b.id}{b.ticketCode ? ' · ' + b.ticketCode : ''}</p>
              <h3 style={{ marginTop: 4 }}>{b.movieTitle}</h3>
              <p className="muted small" style={{ margin: '4px 0' }}>
                {fmtDateTime(b.startTime)} · {b.cinemaName} · {b.room}
              </p>
              <p className="small" style={{ margin: 0 }}>
                Ghế <span className="mono">{b.seats}</span> · <b className="mono">{money(b.totalAmount)}</b>
              </p>
            </div>
            <StatusBadge status={b.status} />
          </Link>
        ))}
      </div>
    </>
  );
}

export function Ticket() {
  const { id } = useParams();
  const nav = useNavigate();
  const { user, toast, refreshUnread } = useApp();
  const [data, setData] = useState(null);
  const [hist, setHist] = useState([]);
  const [method, setMethod] = useState('MOMO');
  const [busy, setBusy] = useState(false);
  const [now, setNow] = useState(Date.now());
  const [err, setErr] = useState('');
  const reloaded = useRef(false);

  const load = useCallback(() => {
    api.get('/bookings/' + id).then(setData).catch((e) => setErr(e.message));
    api.get('/bookings/' + id + '/history').then(setHist).catch(() => {});
  }, [id]);

  useEffect(() => {
    reloaded.current = false;
    if (user) load();
  }, [user, load]);

  const status = data?.booking?.status;
  const expiresAt = data?.booking?.expiresAt;
  const pending = status === 'PENDING_PAYMENT';
  const left = expiresAt ? Math.max(0, Math.floor((new Date(expiresAt).getTime() - now) / 1000)) : 0;

  // Chỉ chạy đồng hồ đếm ngược khi đơn đang chờ thanh toán.
  useEffect(() => {
    if (!pending) return undefined;
    setNow(Date.now());
    const t = setInterval(() => setNow(Date.now()), 1000);
    return () => clearInterval(t);
  }, [pending]);

  // Khi hết giờ giữ ghế, tự tải lại để đồng bộ trạng thái EXPIRED từ ExpiryJob.
  useEffect(() => {
    if (pending && expiresAt && left === 0 && !reloaded.current) {
      reloaded.current = true;
      const t = setTimeout(load, 2000);
      return () => clearTimeout(t);
    }
    return undefined;
  }, [pending, expiresAt, left, load]);

  if (!user) return <NeedLogin />;
  if (err) return <p className="error" role="alert">{err}</p>;
  if (!data) return <p className="muted">Đang tải thông tin vé...</p>;

  const b = data.booking;

  const act = async (fn, okMsg) => {
    setBusy(true);
    try {
      await fn();
      if (okMsg) toast(okMsg, 'ok');
    } catch (e) {
      toast(e.message, 'error');
    } finally {
      setBusy(false);
      load();
      refreshUnread();
    }
  };

  const pay = (success) => act(() => api.post('/bookings/' + id + '/pay', { method, success }), success ? 'Thanh toán thành công' : null);
  const cancel = () => {
    if (!window.confirm('Bạn chắc chắn muốn hủy đơn này?')) return;
    act(() => api.patch('/bookings/' + id + '/cancel', { reason: 'Khách hủy' }), 'Đã hủy đơn');
  };

  const mm = String(Math.floor(left / 60)).padStart(2, '0');
  const ss = String(left % 60).padStart(2, '0');
  const hasTicket = b.status === 'PAID' || b.status === 'USED';

  return (
    <>
      <p className="muted crumbs">
        <button type="button" className="link" onClick={() => nav('/tickets')}>Vé của tôi</button> / <span>Đơn #{b.id}</span>
      </p>
      <div className="ticket-wrap">
        <section className="ticket-stub">
          <div className="ticket-stub-top">
            <div className="ticket-head">
              <div>
                <p className="eyebrow">CinemaGo E-Ticket · #{b.id}</p>
                <h1 style={{ marginTop: 4 }}>{b.movieTitle}</h1>
                <p className="muted small" style={{ margin: '4px 0 0' }}>{b.cinemaName} · {b.room}</p>
              </div>
              <StatusBadge status={b.status} />
            </div>
            <dl>
              <dt>Suất chiếu</dt><dd className="mono">{fmtDateTime(b.startTime)}</dd>
              <dt>Ghế ngồi</dt><dd className="mono">{b.seats}</dd>
              <dt>Số lượng</dt><dd>{b.seatCount} vé</dd>
              <dt>Tổng thanh toán</dt><dd className="mono"><b>{money(b.totalAmount)}</b></dd>
            </dl>
          </div>

          <div className="ticket-perforation" aria-hidden="true">
            <div className="ticket-perforation-line" />
          </div>

          <div className="ticket-stub-bottom">
            {hasTicket && (
              <div className="ticket-code">
                <QR value={b.ticketCode} />
                <div>
                  <p className="eyebrow">Mã soát vé tại rạp</p>
                  <p className="code">{b.ticketCode}</p>
                  <p className="muted small" style={{ margin: 0 }}>
                    Đưa mã này cho nhân viên rạp khi vào phòng. (Mã QR chỉ mang tính minh họa.)
                  </p>
                </div>
              </div>
            )}

            {pending && (
              <div className="pay">
                <p className="countdown" role="timer" aria-live="off">
                  {left > 0 ? <>Thời gian giữ ghế còn lại: <b>{mm}:{ss}</b></> : 'Đã hết thời gian giữ ghế, đang cập nhật trạng thái...'}
                </p>
                <label>
                  Phương thức thanh toán (giả lập)
                  <select value={method} onChange={(e) => setMethod(e.target.value)}>
                    {METHODS.map((m) => <option key={m.id} value={m.id}>{m.label}</option>)}
                  </select>
                </label>
                <div className="row">
                  <button className="btn" disabled={busy || left === 0} onClick={() => pay(true)}>
                    Thanh toán {money(b.totalAmount)}
                  </button>
                  <button className="btn outline" disabled={busy || left === 0} onClick={() => pay(false)}>
                    Mô phỏng thất bại
                  </button>
                </div>
              </div>
            )}

            {(b.status === 'CANCELLED' || b.status === 'EXPIRED') && (
              <p className="muted" style={{ margin: 0 }}>
                Ghế đã được giải phóng. <Link className="link" to="/">Đặt vé khác</Link>
              </p>
            )}

            {(pending || b.status === 'PAID') && (
              <div>
                <button className="btn danger sm" disabled={busy} onClick={cancel}>Hủy đơn vé</button>
              </div>
            )}
          </div>
        </section>

        <aside className="panel timeline">
          <h2>Lịch sử trạng thái</h2>
          <ol>
            {hist.map((h, i) => (
              <li key={i}>
                <StatusBadge status={h.to} />
                <span className="muted small">
                  {h.from ? 'Từ ' + (STATUS[h.from]?.label || h.from) + ' · ' : ''}
                  {fmtDateTime(h.changedAt)}
                </span>
              </li>
            ))}
          </ol>
          {data.payments.length > 0 && (
            <>
              <h2 style={{ marginTop: 8 }}>Giao dịch thanh toán</h2>
              <ul className="plain">
                {data.payments.map((p) => (
                  <li key={p.id} className="small">
                    <span className="tag">{p.method}</span>{' '}
                    <b>{p.status}</b>{' '}
                    <span className="muted mono">{p.transactionId}</span>
                  </li>
                ))}
              </ul>
            </>
          )}
        </aside>
      </div>
    </>
  );
}
