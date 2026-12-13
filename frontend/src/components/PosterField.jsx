import { useRef, useState } from 'react';
import { api } from '../api';
import { useApp } from '../context';
import Poster from './Poster';

/** Chọn poster cho phim: tải ảnh từ máy (lưu vào data/posters/) hoặc dán link ảnh. */
export default function PosterField({ value, onChange, title }) {
  const { toast } = useApp();
  const input = useRef(null);
  const [busy, setBusy] = useState(false);

  const pick = async (e) => {
    const file = e.target.files && e.target.files[0];
    e.target.value = '';
    if (!file) return;
    if (file.size > 5 * 1024 * 1024) {
      toast('Ảnh tối đa 5 MB', 'error');
      return;
    }
    setBusy(true);
    try {
      const fd = new FormData();
      fd.append('file', file);
      const r = await api.upload('/movies/poster', fd);
      onChange(r.url);
      toast('Đã tải poster lên', 'ok');
    } catch (ex) {
      toast(ex.message, 'error');
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="poster-field">
      <div className="poster-thumb big">
        <Poster key={value || 'none'} movie={{ title: title || 'Poster', posterUrl: value }} />
      </div>
      <div className="poster-field-body">
        <span className="label-text">Poster phim (JPG, PNG hoặc WEBP, tối đa 5 MB, nên tỉ lệ 2:3)</span>
        <div className="row">
          <button type="button" className="btn outline sm" disabled={busy} onClick={() => input.current && input.current.click()}>
            {busy ? 'Đang tải lên...' : 'Chọn ảnh từ máy'}
          </button>
          {value && <button type="button" className="btn outline sm" onClick={() => onChange('')}>Bỏ poster</button>}
          <input ref={input} type="file" accept="image/jpeg,image/png,image/webp" onChange={pick} hidden />
        </div>
        <label>Hoặc dán link ảnh
          <input value={value || ''} onChange={(e) => onChange(e.target.value)} placeholder="https://... hoặc /api/posters/ten-file.jpg" />
        </label>
      </div>
    </div>
  );
}
