import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../api';
import { useApp } from '../context';
import { fmtDateTime, MOVIE_STATUS, money, STATUS } from '../format';
import { StatusBadge } from './Tickets';

const TABS = [
  ['overview', 'Tổng quan'],
  ['movies', 'Phim'],
  ['cinemas', 'Rạp chiếu'],
  ['showtimes', 'Suất chiếu'],
  ['bookings', 'Đơn vé & Soát vé'],
];

function Overview() {
  const [s, setS] = useState(null);
  useEffect(() => {
    api.get('/bookings/admin/stats').then(setS).catch(() => {});
  }, []);
  if (!s) return <p className="muted">Đang tải số liệu...</p>;

  const maxRev = Math.max(1, ...(s.topMovies || []).map((m) => Number(m.revenue) || 0));

  return (
    <>
      <div className="stats">
        <div className="panel stat primary"><span className="muted small">Doanh thu</span><b>{money(s.revenue)}</b></div>
        <div className="panel stat"><span className="muted small">Ghế đã bán</span><b>{s.seatsSold}</b></div>
        <div className="panel stat"><span className="muted small">Tổng đơn vé</span><b>{s.totalBookings}</b></div>
      </div>
      <div className="stats">
        {Object.entries(s.byStatus).map(([k, v]) => (
          <div key={k} className="panel stat">
            <span className="muted small">{STATUS[k]?.label || k}</span>
            <b>{v}</b>
          </div>
        ))}
      </div>
      <div className="panel">
        <h2 style={{ marginBottom: 14 }}>Phim doanh thu cao nhất</h2>
        {s.topMovies.length === 0 && <p className="muted" style={{ margin: 0 }}>Chưa có đơn thanh toán.</p>}
        {s.topMovies.map((m) => {
          const pct = Math.round(((Number(m.revenue) || 0) / maxRev) * 100);
          return (
            <div key={m.title} className="bar-row">
              <div>
                <b>{m.title}</b>
                <div className="muted small">{m.seats} ghế đã bán</div>
              </div>
              <div className="bar-track" aria-hidden="true">
                <div className="bar-fill" style={{ width: pct + '%' }} />
              </div>
              <b className="mono">{money(m.revenue)}</b>
            </div>
          );
        })}
      </div>
    </>
  );
}

const EMPTY_MOVIE = {
  title: '',
  genre: '',
  durationMinutes: 100,
  rating: 0,
  ageRating: 'T13',
  status: 'NOW_SHOWING',
  description: '',
  posterUrl: '',
  trailerUrl: '',
};

function moviePayload(f) {
  return {
    title: f.title,
    genre: f.genre,
    durationMinutes: Number(f.durationMinutes),
    rating: Number(f.rating),
    ageRating: f.ageRating,
    status: f.status,
    description: f.description,
    posterUrl: f.posterUrl || null,
    trailerUrl: f.trailerUrl || null,
  };
}

function Movies() {
  const { toast } = useApp();
  const [list, setList] = useState([]);
  const [f, setF] = useState(EMPTY_MOVIE);
  const [editing, setEditing] = useState(null);
  const load = useCallback(() => api.get('/movies').then(setList).catch(() => {}), []);
  useEffect(() => {
    load();
  }, [load]);
  const set = (k) => (e) => setF({ ...f, [k]: e.target.value });

  const add = async (e) => {
    e.preventDefault();
    try {
      await api.post('/movies', moviePayload(f));
      toast('Đã thêm phim mới', 'ok');
      setF(EMPTY_MOVIE);
      load();
    } catch (ex) {
      toast(ex.message, 'error');
    }
  };

  const saveEdit = async (e) => {
    e.preventDefault();
    try {
      await api.put('/movies/' + editing.id, moviePayload(editing));
      toast('Đã cập nhật thông tin phim', 'ok');
      setEditing(null);
      load();
    } catch (ex) {
      toast(ex.message, 'error');
    }
  };

  const setStatus = async (m, status) => {
    try {
      const { id, createdAt, ...body } = m;
      await api.put('/movies/' + id, { ...body, status });
      toast('Đã cập nhật trạng thái phim', 'ok');
      load();
    } catch (ex) {
      toast(ex.message, 'error');
    }
  };

  const del = async (m) => {
    if (!window.confirm('Xóa phim "' + m.title + '"?')) return;
    try {
      await api.del('/movies/' + m.id);
      toast('Đã xóa phim', 'ok');
      load();
    } catch (ex) {
      toast(ex.message, 'error');
    }
  };

  return (
    <>
      <form className="panel form grid2" onSubmit={add}>
        <h2 className="span2">Thêm phim mới</h2>
        <label>Tên phim<input value={f.title} onChange={set('title')} required /></label>
        <label>Thể loại<input value={f.genre} onChange={set('genre')} placeholder="Tâm lý, Hành động..." /></label>
        <label>Thời lượng (phút)<input type="number" min="1" value={f.durationMinutes} onChange={set('durationMinutes')} required /></label>
        <label>Đánh giá (0–10)<input type="number" min="0" max="10" step="0.1" value={f.rating} onChange={set('rating')} /></label>
        <label>Độ tuổi<select value={f.ageRating} onChange={set('ageRating')}><option>P</option><option>T13</option><option>T16</option><option>T18</option></select></label>
        <label>Trạng thái<select value={f.status} onChange={set('status')}>{Object.entries(MOVIE_STATUS).map(([k, v]) => <option key={k} value={k}>{v}</option>)}</select></label>
        <label>Link ảnh poster (tùy chọn)<input value={f.posterUrl} onChange={set('posterUrl')} placeholder="https://..." /></label>
        <label>Link trailer (tùy chọn)<input value={f.trailerUrl} onChange={set('trailerUrl')} placeholder="https://..." /></label>
        <label className="span2">Mô tả<textarea rows="3" value={f.description} onChange={set('description')} /></label>
        <div className="span2"><button className="btn">Thêm phim</button></div>
      </form>

      <div className="table-wrap">
        <table>
          <thead><tr><th>Tên phim</th><th>Thể loại</th><th>Thời lượng</th><th>Độ tuổi</th><th>Trạng thái</th><th>Thao tác</th></tr></thead>
          <tbody>
            {list.map((m) => (
              <tr key={m.id}>
                <td><b>{m.title}</b></td>
                <td>{m.genre || '-'}</td>
                <td className="mono">{m.durationMinutes}p</td>
                <td><span className="tag">{m.ageRating || '-'}</span></td>
                <td>
                  <select aria-label={'Trạng thái của ' + m.title} value={m.status} onChange={(e) => setStatus(m, e.target.value)}>
                    {Object.entries(MOVIE_STATUS).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
                  </select>
                </td>
                <td>
                  <div className="row">
                    <button type="button" className="btn outline sm" onClick={() => setEditing({ ...EMPTY_MOVIE, ...m, posterUrl: m.posterUrl || '', trailerUrl: m.trailerUrl || '', description: m.description || '', genre: m.genre || '' })}>Sửa</button>
                    <button type="button" className="btn danger sm" onClick={() => del(m)}>Xóa</button>
                  </div>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {editing && (
        <div className="overlay" onClick={() => setEditing(null)}>
          <div className="modal wide" role="dialog" aria-modal="true" aria-label="Sửa thông tin phim" onClick={(e) => e.stopPropagation()}>
            <div className="between">
              <h2>Sửa phim: {editing.title}</h2>
              <button type="button" className="btn outline sm" onClick={() => setEditing(null)}>✕</button>
            </div>
            <form className="form grid2" style={{ marginBottom: 0 }} onSubmit={saveEdit}>
              <label>Tên phim<input value={editing.title} onChange={(e) => setEditing({ ...editing, title: e.target.value })} required /></label>
              <label>Thể loại<input value={editing.genre} onChange={(e) => setEditing({ ...editing, genre: e.target.value })} /></label>
              <label>Thời lượng (phút)<input type="number" min="1" value={editing.durationMinutes} onChange={(e) => setEditing({ ...editing, durationMinutes: e.target.value })} required /></label>
              <label>Đánh giá (0–10)<input type="number" min="0" max="10" step="0.1" value={editing.rating ?? 0} onChange={(e) => setEditing({ ...editing, rating: e.target.value })} /></label>
              <label>Độ tuổi<select value={editing.ageRating || 'T13'} onChange={(e) => setEditing({ ...editing, ageRating: e.target.value })}><option>P</option><option>T13</option><option>T16</option><option>T18</option></select></label>
              <label>Trạng thái<select value={editing.status} onChange={(e) => setEditing({ ...editing, status: e.target.value })}>{Object.entries(MOVIE_STATUS).map(([k, v]) => <option key={k} value={k}>{v}</option>)}</select></label>
              <label>Link ảnh poster<input value={editing.posterUrl} onChange={(e) => setEditing({ ...editing, posterUrl: e.target.value })} /></label>
              <label>Link trailer<input value={editing.trailerUrl} onChange={(e) => setEditing({ ...editing, trailerUrl: e.target.value })} /></label>
              <label className="span2">Mô tả<textarea rows="3" value={editing.description} onChange={(e) => setEditing({ ...editing, description: e.target.value })} /></label>
              <div className="span2 row">
                <button className="btn">Lưu thay đổi</button>
                <button type="button" className="btn outline" onClick={() => setEditing(null)}>Hủy</button>
              </div>
            </form>
          </div>
        </div>
      )}
    </>
  );
}

function Cinemas() {
  const { toast } = useApp();
  const [list, setList] = useState([]);
  const [f, setF] = useState({ name: '', address: '', city: 'TP. Hồ Chí Minh' });
  const load = useCallback(() => api.get('/cinemas').then(setList).catch(() => {}), []);
  useEffect(() => {
    load();
  }, [load]);
  const set = (k) => (e) => setF({ ...f, [k]: e.target.value });

  const add = async (e) => {
    e.preventDefault();
    try {
      await api.post('/cinemas', f);
      toast('Đã thêm rạp mới', 'ok');
      setF({ name: '', address: '', city: 'TP. Hồ Chí Minh' });
      load();
    } catch (ex) {
      toast(ex.message, 'error');
    }
  };

  return (
    <>
      <form className="panel form grid2" onSubmit={add}>
        <h2 className="span2">Thêm rạp chiếu</h2>
        <label>Tên rạp<input value={f.name} onChange={set('name')} placeholder="CinemaGo..." required /></label>
        <label>Thành phố<input value={f.city} onChange={set('city')} placeholder="Hà Nội, TP. Hồ Chí Minh..." /></label>
        <label className="span2">Địa chỉ<input value={f.address} onChange={set('address')} placeholder="Số nhà, đường, quận..." /></label>
        <div className="span2"><button className="btn">Thêm rạp</button></div>
      </form>

      <div className="table-wrap">
        <table>
          <thead><tr><th>#</th><th>Tên rạp</th><th>Thành phố</th><th>Địa chỉ</th></tr></thead>
          <tbody>
            {list.map((c) => (
              <tr key={c.id}>
                <td className="mono">{c.id}</td>
                <td><b>{c.name}</b></td>
                <td>{c.city || '-'}</td>
                <td>{c.address || '-'}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </>
  );
}

function Showtimes() {
  const { toast } = useApp();
  const [movies, setMovies] = useState([]);
  const [cinemas, setCinemas] = useState([]);
  const [list, setList] = useState([]);
  const [limit, setLimit] = useState(30);
  const [f, setF] = useState({ movieId: '', cinemaId: '', room: 'Phòng 1', startTime: '', price: 90000, seatRows: 6, seatCols: 10 });
  const load = useCallback(() => api.get('/showtimes/all').then(setList).catch(() => {}), []);
  useEffect(() => {
    api.get('/movies').then(setMovies).catch(() => {});
    api.get('/cinemas').then(setCinemas).catch(() => {});
    load();
  }, [load]);
  const set = (k) => (e) => setF({ ...f, [k]: e.target.value });

  const add = async (e) => {
    e.preventDefault();
    try {
      await api.post('/showtimes', {
        movieId: Number(f.movieId),
        cinemaId: Number(f.cinemaId),
        room: f.room,
        startTime: f.startTime,
        price: Number(f.price),
        seatRows: Number(f.seatRows),
        seatCols: Number(f.seatCols),
      });
      toast('Đã thêm suất chiếu', 'ok');
      load();
    } catch (ex) {
      toast(ex.message, 'error');
    }
  };

  const cancel = async (s) => {
    if (!window.confirm('Hủy suất chiếu này?')) return;
    try {
      await api.patch('/showtimes/' + s.id + '/cancel');
      toast('Đã hủy suất chiếu', 'ok');
      load();
    } catch (ex) {
      toast(ex.message, 'error');
    }
  };

  return (
    <>
      <form className="panel form grid2" onSubmit={add}>
        <h2 className="span2">Thêm suất chiếu</h2>
        <label>Phim<select value={f.movieId} onChange={set('movieId')} required><option value="">Chọn phim</option>{movies.filter((m) => m.status !== 'ENDED').map((m) => <option key={m.id} value={m.id}>{m.title}</option>)}</select></label>
        <label>Rạp<select value={f.cinemaId} onChange={set('cinemaId')} required><option value="">Chọn rạp</option>{cinemas.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}</select></label>
        <label>Phòng<input value={f.room} onChange={set('room')} required /></label>
        <label>Giờ chiếu<input type="datetime-local" value={f.startTime} onChange={set('startTime')} required /></label>
        <label>Giá vé (đ)<input type="number" min="1000" step="1000" value={f.price} onChange={set('price')} required /></label>
        <label>Số hàng ghế<input type="number" min="1" max="26" value={f.seatRows} onChange={set('seatRows')} /></label>
        <label>Số ghế mỗi hàng<input type="number" min="1" max="30" value={f.seatCols} onChange={set('seatCols')} /></label>
        <div className="span2"><button className="btn">Thêm suất chiếu</button></div>
      </form>

      <div className="table-wrap">
        <table>
          <thead><tr><th>Phim</th><th>Rạp / Phòng</th><th>Giờ chiếu</th><th>Sơ đồ</th><th>Giá</th><th>Trạng thái</th><th /></tr></thead>
          <tbody>
            {list.slice(0, limit).map((s) => (
              <tr key={s.id}>
                <td><b>{s.movieTitle}</b></td>
                <td>{s.cinemaName} · {s.room}</td>
                <td className="mono">{fmtDateTime(s.startTime)}</td>
                <td className="mono">{s.seatRows}×{s.seatCols}</td>
                <td className="mono">{money(s.price)}</td>
                <td>
                  <span className={'status ' + (s.status === 'ACTIVE' ? 'ok' : 'bad')}>
                    {s.status === 'ACTIVE' ? 'Hoạt động' : 'Đã hủy'}
                  </span>
                </td>
                <td>{s.status === 'ACTIVE' && <button type="button" className="btn danger sm" onClick={() => cancel(s)}>Hủy</button>}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      {list.length > limit && (
        <div className="center" style={{ marginTop: 14 }}>
          <button type="button" className="btn outline sm" onClick={() => setLimit((n) => n + 30)}>
            Xem thêm ({list.length - limit} suất nữa)
          </button>
        </div>
      )}
    </>
  );
}

function Bookings() {
  const { toast } = useApp();
  const [list, setList] = useState([]);
  const [code, setCode] = useState('');
  const [filter, setFilter] = useState('ALL');
  const [q, setQ] = useState('');
  const load = useCallback(() => api.get('/bookings/admin/all').then(setList).catch(() => {}), []);
  useEffect(() => {
    load();
  }, [load]);

  const checkin = async (e) => {
    e.preventDefault();
    try {
      const b = await api.patch('/bookings/checkin/' + encodeURIComponent(code.trim()));
      toast('Soát vé thành công: ' + b.movieTitle + ', ghế ' + b.seats, 'ok');
      setCode('');
      load();
    } catch (ex) {
      toast(ex.message, 'error');
    }
  };

  const key = q.trim().toLowerCase();
  const filtered = list.filter((b) => {
    if (filter !== 'ALL' && b.status !== filter) return false;
    if (!key) return true;
    return [b.ticketCode, b.userName, b.movieTitle, String(b.id)].some((v) => String(v || '').toLowerCase().includes(key));
  });

  return (
    <>
      <form className="panel form row" style={{ marginBottom: 18 }} onSubmit={checkin}>
        <label className="grow">
          Soát vé tại quầy bằng mã vé
          <input value={code} onChange={(e) => setCode(e.target.value)} placeholder="Nhập mã vé, ví dụ CG-XXXXXXXX" required />
        </label>
        <button className="btn">Xác nhận soát vé</button>
      </form>

      <div className="filter-bar">
        <input
          style={{ minWidth: 240, flex: '1 1 240px' }}
          value={q}
          onChange={(e) => setQ(e.target.value)}
          placeholder="Tìm theo mã vé, tên khách, tên phim..."
        />
        <select value={filter} onChange={(e) => setFilter(e.target.value)}>
          <option value="ALL">Tất cả trạng thái</option>
          {Object.entries(STATUS).map(([k, v]) => <option key={k} value={k}>{v.label}</option>)}
        </select>
      </div>

      <div className="table-wrap">
        <table>
          <thead><tr><th>#</th><th>Khách</th><th>Phim</th><th>Suất chiếu</th><th>Ghế</th><th>Tiền</th><th>Mã vé</th><th>Trạng thái</th></tr></thead>
          <tbody>
            {filtered.map((b) => (
              <tr key={b.id}>
                <td className="mono"><Link className="link" to={'/tickets/' + b.id}>#{b.id}</Link></td>
                <td>{b.userName}</td>
                <td><b>{b.movieTitle}</b></td>
                <td className="mono">{fmtDateTime(b.startTime)}</td>
                <td className="mono">{b.seats}</td>
                <td className="mono">{money(b.totalAmount)}</td>
                <td className="mono">{b.ticketCode || '-'}</td>
                <td><StatusBadge status={b.status} /></td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </>
  );
}

export default function Admin() {
  const { user, setAuthModal } = useApp();
  const [tab, setTab] = useState('overview');
  if (!user) {
    return (
      <div className="panel">
        <p className="muted" style={{ margin: 0 }}>
          Bạn cần đăng nhập. <button type="button" className="link" onClick={() => setAuthModal('login')}>Đăng nhập</button>
        </p>
      </div>
    );
  }
  if (user.role !== 'ADMIN') return <div className="panel"><p className="error" style={{ margin: 0 }}>Chỉ quản trị viên mới vào được trang này.</p></div>;

  return (
    <>
      <div className="section-head" style={{ marginTop: 0 }}>
        <div>
          <p className="eyebrow">CinemaGo Backoffice</p>
          <h1 className="title" style={{ margin: '4px 0 0' }}>Quản trị rạp</h1>
        </div>
      </div>

      <div className="tabs" role="tablist" style={{ marginBottom: 22 }}>
        {TABS.map(([k, v]) => (
          <button key={k} role="tab" aria-selected={tab === k} className={'tab' + (tab === k ? ' on' : '')} onClick={() => setTab(k)}>
            {v}
          </button>
        ))}
      </div>

      {tab === 'overview' && <Overview />}
      {tab === 'movies' && <Movies />}
      {tab === 'cinemas' && <Cinemas />}
      {tab === 'showtimes' && <Showtimes />}
      {tab === 'bookings' && <Bookings />}
    </>
  );
}
