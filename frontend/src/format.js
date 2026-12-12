export const money = (n) => new Intl.NumberFormat('vi-VN').format(Math.round(Number(n) || 0)) + 'đ';

export const fmtTime = (iso) =>
  new Date(iso).toLocaleTimeString('vi-VN', { hour: '2-digit', minute: '2-digit', hour12: false });

export const fmtDate = (iso) =>
  new Date(iso).toLocaleDateString('vi-VN', { weekday: 'short', day: '2-digit', month: '2-digit' });

export const fmtDateTime = (iso) => fmtTime(iso) + ' ' + new Date(iso).toLocaleDateString('vi-VN');

export const STATUS = {
  PENDING_PAYMENT: { label: 'Chờ thanh toán', kind: 'warn' },
  PAID: { label: 'Đã thanh toán', kind: 'ok' },
  USED: { label: 'Đã sử dụng', kind: 'muted' },
  CANCELLED: { label: 'Đã hủy', kind: 'bad' },
  EXPIRED: { label: 'Hết hạn', kind: 'bad' },
};

export const MOVIE_STATUS = { NOW_SHOWING: 'Đang chiếu', COMING_SOON: 'Sắp chiếu', ENDED: 'Ngừng chiếu' };

export const METHODS = [
  { id: 'MOMO', label: 'Ví MoMo' },
  { id: 'VNPAY', label: 'VNPay' },
  { id: 'CARD', label: 'Thẻ tín dụng' },
  { id: 'BANKING', label: 'Chuyển khoản' },
];
