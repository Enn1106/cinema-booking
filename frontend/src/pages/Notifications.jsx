import { useCallback, useEffect, useState } from 'react';
import { api } from '../api';
import { useApp } from '../context';
import { fmtDateTime } from '../format';

export default function Notifications() {
  const { user, setAuthModal, refreshUnread, toast } = useApp();
  const [list, setList] = useState(null);
  const [err, setErr] = useState('');

  const load = useCallback(() => {
    api.get('/notifications').then(setList).catch((e) => setErr(e.message));
  }, []);

  useEffect(() => {
    if (user) load();
  }, [user, load]);

  if (!user) {
    return (
      <div className="panel">
        <p className="muted" style={{ margin: 0 }}>
          Bạn cần đăng nhập để xem thông báo. <button type="button" className="link" onClick={() => setAuthModal('login')}>Đăng nhập</button>
        </p>
      </div>
    );
  }

  const readOne = async (n) => {
    if (n.read) return;
    try {
      await api.patch('/notifications/' + n.id + '/read');
      setList((cur) => (cur || []).map((x) => (x.id === n.id ? { ...x, read: true } : x)));
      refreshUnread();
    } catch (ex) {
      toast(ex.message, 'error');
    }
  };

  const readAll = async () => {
    try {
      await api.patch('/notifications/read-all');
      await load();
      refreshUnread();
      toast('Đã đánh dấu tất cả là đã đọc', 'ok');
    } catch (ex) {
      toast(ex.message, 'error');
    }
  };

  const unreadCount = (list || []).filter((n) => !n.read).length;

  return (
    <>
      <div className="section-head" style={{ marginTop: 0 }}>
        <div>
          <h1 className="title" style={{ margin: 0 }}>Thông báo</h1>
          {list && <p className="muted small" style={{ margin: '4px 0 0' }}>{unreadCount} chưa đọc · Bấm vào thông báo để đánh dấu đã đọc</p>}
        </div>
        {unreadCount > 0 && (
          <button type="button" className="btn outline sm" onClick={readAll}>Đánh dấu đã đọc tất cả</button>
        )}
      </div>

      {err && <p className="error" role="alert">{err}</p>}
      {!list && !err && <p className="muted">Đang tải thông báo...</p>}
      {list && list.length === 0 && (
        <div className="panel"><p className="muted" style={{ margin: 0 }}>Chưa có thông báo nào.</p></div>
      )}

      <div className="list">
        {(list || []).map((n) => (
          <div
            key={n.id}
            role="button"
            tabIndex={0}
            className={'panel notif' + (n.read ? '' : ' unread')}
            onClick={() => readOne(n)}
            onKeyDown={(e) => { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); readOne(n); } }}
          >
            <div className="between">
              <h3 style={{ fontSize: 17 }}>
                {n.title}
                {!n.read && <span className="dot" aria-label="chưa đọc" />}
              </h3>
              <span className="muted small mono">{fmtDateTime(n.createdAt)}</span>
            </div>
            <p style={{ margin: '6px 0 0', color: 'var(--ink-2)' }}>{n.content}</p>
          </div>
        ))}
      </div>
    </>
  );
}
