import { useState, useEffect } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { Package, ArrowLeft } from 'lucide-react';
import api from '../services/api';
import { useAuth } from '../context/AuthContext';
import { HISTORY_LABELS, money, PAYMENT_LABELS, RETURN_LABELS, statusInfo as getStatusInfo } from '../utils/order';

const SingleOrder = () => {
  const { id } = useParams();
  const [order, setOrder] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const navigate = useNavigate();
  const { token } = useAuth();

  useEffect(() => {
    if (!token) {
      navigate('/login');
      return;
    }

    const fetchDetail = async () => {
      try {
        setLoading(true);
        const res = await api.get(`/orders/${id}`);
        setOrder(res.data);
      } catch (e) {
        setError('Không tìm thấy đơn hàng hoặc bạn không có quyền xem!');
      } finally {
        setLoading(false);
      }
    };
    fetchDetail();
  }, [id, token, navigate]);

  if (loading) return <div className="text-center py-20 text-zinc-500">Đang tải đơn hàng...</div>;

  if (error || !order) return (
    <div className="max-w-4xl mx-auto text-center py-20 border border-dashed border-zinc-300 rounded-xl">
      <p className="text-red-500 font-medium mb-4">{error}</p>
      <button onClick={() => navigate('/orders')} className="font-semibold text-zinc-950 underline underline-offset-4">Quay lại danh sách</button>
    </div>
  );

  const statusInfo = getStatusInfo(order);
  const StatusIcon = statusInfo.icon;
  const orderItems = order.orderItems || order.orderDetails || [];

  return (
    <div className="max-w-4xl mx-auto">
      <button onClick={() => navigate('/orders')} className="inline-flex items-center gap-1.5 text-sm text-zinc-600 hover:text-zinc-950 mb-5">
         <ArrowLeft className="w-4 h-4" /> Đơn mua
      </button>

      <div className="">
        <div className="flex flex-col md:flex-row justify-between items-start md:items-center gap-4 border-b border-zinc-200 pb-6">
          <div>
            <h1 className="page-title">Đơn #{order.id}</h1>
            <p className="text-sm text-zinc-600 mt-2">
              Ngày đặt: {new Date(order.createdAt || order.orderDate).toLocaleString('vi-VN')}
            </p>
          </div>
          <div className={`flex items-center gap-2 px-3 py-1.5 rounded-md text-sm ${statusInfo.badge}`}>
            <StatusIcon className="w-5 h-5" />
            <span className="font-semibold">{statusInfo.label}</span>
          </div>
        </div>

        <div className="divide-y divide-zinc-200 mb-6">
          {orderItems.map((detail, idx) => (
            <div key={idx} className="flex justify-between items-start gap-4 py-5">
              <div className="flex items-start gap-4 min-w-0">
                 <div className="w-20 h-20 bg-zinc-100 rounded-lg overflow-hidden flex-shrink-0 flex items-center justify-center">
                     {detail.product?.imageUrl ? <img src={detail.product.imageUrl} alt={detail.product.name} className="w-full h-full object-cover" /> : <Package className="w-8 h-8 text-zinc-300" />}
                 </div>
                 <div>
                  <div className="text-[15px] font-medium">{detail.product?.name || 'Sản phẩm'}</div>
                  {(detail.color || detail.size) && <div className="text-sm text-zinc-500 mt-1">{[detail.color, detail.size].filter(Boolean).join(', ')}</div>}
                  <div className="text-sm text-zinc-500 mt-1">{(detail.price || detail.product?.price || 0).toLocaleString('vi-VN')} ₫ x{detail.quantity}</div>
                 </div>
              </div>
              <span className="font-semibold whitespace-nowrap">
                {((detail.price || detail.product?.price || 0) * detail.quantity).toLocaleString('vi-VN')} ₫
              </span>
            </div>
          ))}
        </div>

        <div className="bg-zinc-50 rounded-xl p-5 grid md:grid-cols-2 gap-4 text-sm">
          <div><span className="text-zinc-500">Giao đến:</span> <span className="ml-2 font-medium">{order.address || '—'}</span></div>
          <div><span className="text-zinc-500">Điện thoại:</span> <span className="ml-2 font-medium">{order.phone || '—'}</span></div>
          <div><span className="text-zinc-500">Thanh toán:</span> <span className="ml-2 font-medium">{order.paymentMethod} ({PAYMENT_LABELS[order.paymentStatus]})</span></div>
          {order.note && <div className="md:col-span-2"><span className="text-zinc-500">Ghi chú:</span> <span className="ml-2 font-medium">{order.note}</span></div>}
        </div>

        <div className="grid md:grid-cols-2 gap-8 md:gap-12 mt-8">
          <div>
            <h2 className="text-base mb-4">Lịch sử đơn hàng</h2>
            <ol className="border-l border-zinc-300 space-y-5 pl-5 ml-1">
              {(order.history || []).map((h, idx) => (
                <li key={idx} className="relative text-sm before:absolute before:-left-[25px] before:top-1.5 before:w-2.5 before:h-2.5 before:rounded-full before:bg-zinc-950">
                  <p className="font-semibold text-zinc-800">{HISTORY_LABELS[h.status] || h.status}</p>
                  {h.note && h.note !== HISTORY_LABELS[h.status] && <p className="text-zinc-600">{h.note}</p>}
                  <p className="text-xs text-zinc-400">{new Date(h.createdAt).toLocaleString('vi-VN')}</p>
                </li>
              ))}
            </ol>
          </div>
          <div className="text-sm space-y-3 text-zinc-700">
            <div className="flex justify-between"><span>Tiền hàng</span><span>{money(order.subtotal)}</span></div>
            {order.discount > 0 && <div className="flex justify-between text-green-700"><span>Mã giảm giá {order.couponCode}</span><span>-{money(order.discount)}</span></div>}
            <div className="flex justify-between"><span>Phí vận chuyển</span><span>{money(order.shippingFee)}</span></div>
            {order.shippingDiscount > 0 && <div className="flex justify-between text-green-700"><span>Giảm phí ship {order.shippingCouponCode}</span><span>-{money(order.shippingDiscount)}</span></div>}
            {order.paymentStatus?.startsWith('REFUND') && <div className="flex justify-between font-semibold text-amber-700"><span>{PAYMENT_LABELS[order.paymentStatus]}</span><span>{money(order.refundAmount)}</span></div>}
            {order.returnRequest && <p className="bg-amber-50 text-amber-900 rounded-lg p-3">{RETURN_LABELS[order.returnRequest.status]}. Lý do: {order.returnRequest.reason}</p>}
            <div className="flex justify-between items-baseline pt-4 border-t border-zinc-200 font-semibold text-zinc-950">
              <span className="text-base">Tổng cộng</span>
              <span className="text-2xl">{money(order.totalAmount || order.total)}</span>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
};

export default SingleOrder;
