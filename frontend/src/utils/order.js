import { CheckCircle, Clock, Package, RotateCcw, XCircle } from 'lucide-react';

export const money = (value) => `${Math.round(value || 0).toLocaleString('vi-VN')} ₫`;

export const errorMessage = (err, fallback) => err.response?.data?.message || err.response?.data?.error || fallback;

const STATUS_MAP = {
  PENDING:   { label: 'Chờ xác nhận',   color: 'text-yellow-600', badge: 'bg-yellow-100 text-yellow-700', icon: Clock },
  PAID:      { label: 'Đã thanh toán',  color: 'text-teal-600',   badge: 'bg-teal-100 text-teal-700',     icon: CheckCircle },
  CONFIRMED: { label: 'Đang chuẩn bị',  color: 'text-blue-600',   badge: 'bg-blue-100 text-blue-700',     icon: CheckCircle },
  SHIPPING:  { label: 'Đang giao',      color: 'text-purple-600', badge: 'bg-purple-100 text-purple-700', icon: Package },
  DELIVERED: { label: 'Đã giao',        color: 'text-green-600',  badge: 'bg-green-100 text-green-700',   icon: CheckCircle },
  CANCELLED: { label: 'Đã hủy',         color: 'text-red-500',    badge: 'bg-red-100 text-red-700',       icon: XCircle },
  RETURNED:  { label: 'Đã trả hàng',    color: 'text-orange-600', badge: 'bg-orange-100 text-orange-700', icon: RotateCcw },
};

export const statusInfo = (order) => {
  const status = order.status?.toUpperCase();
  if (status === 'PENDING' && order.paymentMethod === 'VNPAY') {
    return { ...STATUS_MAP.PENDING, label: 'Chờ thanh toán' };
  }
  return STATUS_MAP[status] || STATUS_MAP.PENDING;
};

export const statusLabel = (status) => STATUS_MAP[status]?.label || status;

export const PAYMENT_LABELS = {
  UNPAID: 'Chưa thanh toán',
  PAID: 'Đã thanh toán',
  REFUND_PENDING: 'Chờ hoàn tiền',
  REFUNDED: 'Đã hoàn tiền',
};

export const RETURN_LABELS = {
  PENDING: 'Chờ cửa hàng duyệt trả hàng',
  APPROVED: 'Đã duyệt, chờ gửi hàng về',
  REJECTED: 'Từ chối trả hàng',
  RECEIVED: 'Cửa hàng đã nhận lại hàng',
};

export const HISTORY_LABELS = {
  PENDING: 'Đặt hàng',
  PAID: 'Thanh toán thành công',
  CONFIRMED: 'Cửa hàng đã xác nhận',
  SHIPPING: 'Đang giao hàng',
  DELIVERED: 'Giao hàng thành công',
  CANCELLED: 'Đã hủy đơn',
  RETURN_REQUESTED: 'Yêu cầu trả hàng',
  RETURN_APPROVED: 'Chấp nhận trả hàng',
  RETURN_REJECTED: 'Từ chối trả hàng',
  RETURNED: 'Đã nhận lại hàng',
  PAID_LATE: 'Nhận tiền sau khi đơn đã hủy',
  REFUNDED: 'Đã hoàn tiền',
};

export const parseImages = (text) => {
  if (!text) return [];
  try { return JSON.parse(text); } catch { return [text]; }
};

// Mô tả ngắn một mã giảm giá, dùng chung cho kho voucher, thanh toán và trang quản trị
export const describeCoupon = (c) => {
  const cap = c.maxDiscount ? ` tối đa ${money(c.maxDiscount)}` : '';
  if (c.type === 'FIXED') return `Giảm ${money(c.discountAmount)}`;
  if (c.type === 'FREE_SHIPPING') return c.maxDiscount ? `Giảm phí ship${cap}` : 'Miễn phí vận chuyển';
  return `Giảm ${c.discountPercent}%${cap}`;
};
