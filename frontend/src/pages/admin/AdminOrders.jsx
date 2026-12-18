import { useState, useEffect } from 'react';
import { toast } from 'react-toastify';
import { FileText, Clock, ChevronDown, ChevronUp, Search, User as UserIcon } from 'lucide-react';
import api from '../../services/api';
import adminService from '../../services/admin.service';
import { errorMessage, money, parseImages, PAYMENT_LABELS, RETURN_LABELS, statusInfo as getStatusInfo, statusLabel } from '../../utils/order';
import { connectSocket } from '../../utils/socket';

// Các nhóm cần xử lý ngoài trạng thái giao hàng
const TASK_FILTERS = {
  RETURN_PENDING: { label: 'Yêu cầu trả hàng', match: o => ['PENDING', 'APPROVED'].includes(o.returnRequest?.status) },
  REFUND_PENDING: { label: 'Chờ hoàn tiền', match: o => o.paymentStatus === 'REFUND_PENDING' },
};
const STATUSES = ['ALL', 'PENDING', 'PAID', 'CONFIRMED', 'SHIPPING', 'DELIVERED', 'CANCELLED', 'RETURNED'];

const matchFilter = (order, filter) =>
  filter === 'ALL' || (TASK_FILTERS[filter] ? TASK_FILTERS[filter].match(order) : order.status?.toUpperCase() === filter);

const AdminOrders = () => {
  const [orders, setOrders] = useState([]);
  const [loading, setLoading] = useState(true);
  const [expandedId, setExpandedId] = useState(null);
  const [filter, setFilter] = useState('ALL');
  const [searchQuery, setSearchQuery] = useState('');

  const fetchOrders = async () => {
    try {
      const res = await api.get('/admin/orders');
      setOrders(res.data);
    } catch (err) {
      toast.error('Lỗi tải danh sách đơn hàng');
      console.error(err);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchOrders();

    const socket = connectSocket();
    socket.on('adminNotification', () => {
      fetchOrders();
    });
    return () => { socket.disconnect(); };
  }, []);

  // Chạy một thao tác rồi tải lại danh sách; lỗi nghiệp vụ hiện đúng lý do server trả về
  const run = async (action, success) => {
    try {
      await action();
      toast.success(success);
    } catch (err) {
      toast.error(errorMessage(err, 'Thao tác không thành công'));
    }
    fetchOrders();
  };

  const handleUpdateStatus = (id, newStatus) => {
    let reason;
    if (newStatus === 'CANCELLED') {
      reason = window.prompt('Lý do hủy đơn (khách sẽ nhìn thấy):', 'Sản phẩm tạm hết hàng');
      if (!reason?.trim()) return;
    }
    run(() => adminService.updateOrderStatus(id, newStatus, reason), 'Cập nhật trạng thái thành công!');
  };

  const handleRefund = (order) => {
    const note = window.prompt(`Xác nhận ĐÃ chuyển ${money(order.refundAmount)} cho khách. Mã giao dịch hoặc ghi chú:`, '');
    if (note === null) return;
    run(() => adminService.confirmRefund(order.id, note), 'Đã ghi nhận hoàn tiền');
  };

  const handleReturn = (order, action) => {
    const data = {};
    if (action === 'approve') {
      const amount = window.prompt('Số tiền sẽ hoàn cho khách (đ):', String(Math.round(order.total)));
      if (amount === null) return;
      data.refundAmount = Number(amount.replace(/[^0-9]/g, ''));
    } else if (action === 'reject') {
      data.note = window.prompt('Lý do từ chối (khách sẽ nhìn thấy):', '');
      if (!data.note?.trim()) return;
    } else {
      if (!window.confirm('Xác nhận đã nhận lại hàng từ khách?')) return;
      data.restock = window.confirm('Hàng còn bán được? OK = nhập lại kho, Cancel = hàng lỗi, không nhập kho.');
    }
    run(() => adminService.handleReturn(order.returnRequest.id, action, data), 'Đã cập nhật yêu cầu trả hàng');
  };

  const filtered = orders.filter(o => {
    if (!matchFilter(o, filter)) return false;

    if (!searchQuery) return true;

    // Tìm kiếm theo ID đơn hàng, Số điện thoại, Email khách hoặc Địa chỉ
    const query = searchQuery.toLowerCase();
    const matchId = String(o.id).includes(query);
    const matchPhone = o.phone && o.phone.toLowerCase().includes(query);
    const matchEmail = o.user?.email && o.user.email.toLowerCase().includes(query);
    const matchAddress = o.address && o.address.toLowerCase().includes(query);

    return matchId || matchPhone || matchEmail || matchAddress;
  }).sort((a, b) => new Date(b.createdAt) - new Date(a.createdAt));


  return (
    <div className="space-y-6">
      <div className="flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div className="flex items-center gap-3">
          <FileText className="w-7 h-7 text-brand-600" />
          <h1 className="font-display text-3xl sm:text-4xl leading-none text-zinc-950">Đơn hàng</h1>
          <span className="bg-brand-100 text-brand-700 text-sm px-3 py-1 rounded-full font-medium">
            {filtered.length} đơn hàng
          </span>
        </div>

        {/* Thanh tìm kiếm */}
        <div className="relative md:w-80">
          <div className="absolute inset-y-0 left-0 pl-3 flex items-center pointer-events-none">
            <Search className="h-5 w-5 text-zinc-400" />
          </div>
          <input
            type="text"
            className="block w-full pl-10 pr-3 py-2 border border-zinc-300 rounded-xl leading-5 bg-white placeholder-zinc-500 focus:outline-none focus:placeholder-zinc-400 focus:ring-1 focus:ring-brand-500 focus:border-brand-500 sm:text-sm shadow-sm transition"
            placeholder="Tìm mã đơn, SĐT, Email, Địa chỉ..."
            value={searchQuery}
            onChange={(e) => setSearchQuery(e.target.value)}
          />
        </div>
      </div>

      {/* Filter Tabs */}
      <div className="flex gap-2 flex-wrap">
        {[...STATUSES, ...Object.keys(TASK_FILTERS)].map(s => (
          <button
            key={s}
            onClick={() => setFilter(s)}
            className={`px-4 py-2 rounded-lg text-sm font-medium transition ${
              filter === s
                ? 'bg-brand-600 text-white shadow'
                : 'bg-white text-zinc-600 border border-zinc-200 hover:bg-zinc-50'
            }`}
          >
            {s === 'ALL' ? 'Tất cả' : (TASK_FILTERS[s]?.label || statusLabel(s))}
            {s !== 'ALL' && (
              <span className="ml-1.5 text-xs opacity-75">
                ({orders.filter(o => matchFilter(o, s)).length})
              </span>
            )}
          </button>
        ))}
      </div>

      {/* Orders List */}
      <div className="space-y-4">
        {loading ? (
          <div className="bg-white rounded-xl p-12 text-center text-zinc-400 border shadow-sm">Đang tải...</div>
        ) : filtered.length === 0 ? (
          <div className="bg-white rounded-xl p-12 text-center text-zinc-400 border shadow-sm">Không có đơn hàng nào</div>
        ) : filtered.map(order => {
          const statusInfo = getStatusInfo(order);
          const StatusIcon = statusInfo.icon;
          const isExpanded = expandedId === order.id;

          return (
            <div key={order.id} className="bg-white rounded-xl border border-zinc-100 shadow-sm overflow-hidden">
              <div
                className="flex flex-col md:flex-row md:items-center justify-between p-5 cursor-pointer hover:bg-zinc-50/70 transition gap-4"
                onClick={() => setExpandedId(isExpanded ? null : order.id)}
              >
                <div className="flex items-center gap-4">
                  <div className="flex-shrink-0 bg-brand-50 p-3 rounded-lg">
                    <FileText className="w-6 h-6 text-brand-600" />
                  </div>
                  <div>
                    <h3 className="font-bold text-zinc-900 text-lg">Đơn hàng #{order.id}</h3>
                    <p className="text-sm text-zinc-500 mt-1 flex items-center gap-1">
                      <Clock className="w-4 h-4" />
                      {order.createdAt ? new Date(order.createdAt).toLocaleString('vi-VN') : '—'}
                    </p>
                    <div className="flex items-center gap-2 mt-1.5 text-sm">
                       <UserIcon className="w-4 h-4 text-zinc-400" />
                       <span className="font-medium text-zinc-700">{order.user?.email || 'Khách vãng lai'}</span>
                       <span className="text-zinc-300">|</span>
                       <span className="text-zinc-600">{order.phone || 'Chưa cập nhật SĐT'}</span>
                    </div>
                  </div>
                </div>

                <div className="flex items-center gap-4 border-t md:border-t-0 pt-4 md:pt-0">
                  <div className="text-right">
                    <p className="text-sm text-zinc-500 mb-1">Tổng thanh toán</p>
                    <span className="text-xl font-bold text-brand-600">
                      {(order.total || order.totalAmount || 0).toLocaleString('vi-VN')} ₫
                    </span>
                  </div>
                  <div className="flex flex-col items-end gap-2">
                    <span className={`flex items-center gap-1.5 px-3 py-1.5 rounded-md whitespace-nowrap text-xs font-semibold ${statusInfo.badge}`}>
                      <StatusIcon className="w-3.5 h-3.5" />
                      {statusInfo.label}
                    </span>
                    {isExpanded ? <ChevronUp className="w-5 h-5 text-zinc-400" /> : <ChevronDown className="w-5 h-5 text-zinc-400" />}
                  </div>
                </div>
              </div>

              {isExpanded && (
                <div className="border-t border-zinc-100 p-5 bg-zinc-50/50">
                  <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-6 mb-6 text-sm">
                    <div className="bg-white p-3 rounded-lg border border-zinc-100 shadow-sm">
                      <p className="text-zinc-500 mb-1 text-xs font-semibold">Khách hàng</p>
                      <p className="font-medium text-zinc-800">{order.user?.email || '—'}</p>
                    </div>
                    <div className="bg-white p-3 rounded-lg border border-zinc-100 shadow-sm">
                      <p className="text-zinc-500 mb-1 text-xs font-semibold">Liên hệ</p>
                      <p className="font-medium text-zinc-800">{order.phone || '—'}</p>
                    </div>
                    <div className="bg-white p-3 rounded-lg border border-zinc-100 shadow-sm">
                      <p className="text-zinc-500 mb-1 text-xs font-semibold">Giao hàng đến</p>
                      <p className="font-medium text-zinc-800">{order.address || '—'}</p>
                    </div>
                    <div className="bg-white p-3 rounded-lg border border-zinc-100 shadow-sm">
                      <p className="text-zinc-500 mb-1 text-xs font-semibold">Thanh toán</p>
                      <p className="font-medium text-zinc-800">{order.paymentMethod || 'COD'}: {PAYMENT_LABELS[order.paymentStatus]}</p>
                    </div>
                    {(order.couponCode || order.shippingCouponCode || order.note || order.cancelReason) && (
                      <div className="lg:col-span-4 bg-yellow-50 p-3 rounded-lg border border-yellow-100 flex flex-wrap gap-6">
                        {order.couponCode && <div><span className="text-zinc-500 font-medium">Mã giảm giá:</span> <span className="font-bold text-yellow-700">{order.couponCode} (-{money(order.discount)})</span></div>}
                        {order.shippingCouponCode && <div><span className="text-zinc-500 font-medium">Mã freeship:</span> <span className="font-bold text-yellow-700">{order.shippingCouponCode} (-{money(order.shippingDiscount)})</span></div>}
                        {order.cancelReason && <div><span className="text-zinc-500 font-medium">Lý do hủy:</span> <span className="text-red-600">{order.cancelReason}</span></div>}
                        {order.note && <div><span className="text-zinc-500 font-medium">Ghi chú của khách:</span> <span className="italic text-zinc-700">"{order.note}"</span></div>}
                      </div>
                    )}
                  </div>

                  {order.orderItems?.length > 0 && (
                    <div className="space-y-2 mb-4">
                      <p className="text-sm font-semibold text-zinc-700 mb-2">Chi tiết sản phẩm:</p>
                      {order.orderItems.map((d, i) => (
                        <div key={i} className="flex justify-between items-center bg-white rounded-lg p-3 border border-zinc-100">
                          <div>
                              <span className="font-medium text-zinc-700">{d.product?.name || `Sản phẩm #${d.productId || ''}`}</span>
                              {(d.color || d.size) && (
                                  <p className="text-xs text-zinc-500 mt-1">
                                      Phân loại: {d.color} {d.color && d.size ? ',' : ''} {d.size}
                                  </p>
                              )}
                          </div>
                          <div className="flex items-center gap-4 text-sm">
                            <span className="text-zinc-500">x{d.quantity}</span>
                            <span className="font-semibold text-zinc-800">
                              {((d.price || d.product?.price || 0) * d.quantity).toLocaleString('vi-VN')} đ
                            </span>
                          </div>
                        </div>
                      ))}
                    </div>
                  )}

                  {order.returnRequest && (
                    <div className="bg-orange-50 border border-orange-100 rounded-lg p-4 text-sm space-y-2">
                      <p className="font-semibold text-orange-800">{RETURN_LABELS[order.returnRequest.status]} (hoàn {money(order.returnRequest.refundAmount)})</p>
                      <p className="text-zinc-700">Lý do của khách: {order.returnRequest.reason}</p>
                      {order.returnRequest.adminNote && <p className="text-zinc-700">Ghi chú của cửa hàng: {order.returnRequest.adminNote}</p>}
                      <div className="flex gap-2">
                        {parseImages(order.returnRequest.images).map(url => (
                          <a key={url} href={url} target="_blank" rel="noreferrer"><img src={url} alt="Minh chứng" className="w-16 h-16 object-cover rounded border" /></a>
                        ))}
                      </div>
                      <div className="flex gap-2">
                        {order.returnRequest.status === 'PENDING' && (
                          <>
                            <button onClick={() => handleReturn(order, 'approve')} className="px-3 py-1.5 bg-green-600 text-white rounded-lg">Duyệt trả hàng</button>
                            <button onClick={() => handleReturn(order, 'reject')} className="px-3 py-1.5 border border-red-500 text-red-600 rounded-lg">Từ chối</button>
                          </>
                        )}
                        {order.returnRequest.status === 'APPROVED' && (
                          <button onClick={() => handleReturn(order, 'receive')} className="px-3 py-1.5 bg-brand-600 text-white rounded-lg">Đã nhận lại hàng</button>
                        )}
                      </div>
                    </div>
                  )}

                  {/* Actions for Admin Workflow */}
                  <div className="flex justify-end gap-3 mt-4 pt-4 border-t border-zinc-200">
                    {order.paymentStatus === 'REFUND_PENDING' && (
                      <button onClick={() => handleRefund(order)} className="px-4 py-2 bg-orange-500 text-white rounded-lg hover:bg-orange-600 text-sm font-medium">Xác nhận đã hoàn {money(order.refundAmount)}</button>
                    )}
                    {(order.status?.toUpperCase() === 'PENDING') && (
                      <>
                        <button onClick={() => handleUpdateStatus(order.id, 'CONFIRMED')} className="px-4 py-2 bg-brand-600 text-white rounded-lg hover:bg-brand-700 text-sm font-medium">Xác nhận đơn</button>
                        <button onClick={() => handleUpdateStatus(order.id, 'CANCELLED')} className="px-4 py-2 border border-red-500 text-red-600 rounded-lg hover:bg-red-50 text-sm font-medium">Hủy đơn</button>
                      </>
                    )}
                    {order.status?.toUpperCase() === 'PAID' && (
                      <>
                        <span className="text-xs text-teal-600 font-semibold bg-teal-50 px-3 py-2 rounded-lg">💰 Đã thanh toán VNPay</span>
                        <button onClick={() => handleUpdateStatus(order.id, 'CONFIRMED')} className="px-4 py-2 bg-brand-600 text-white rounded-lg hover:bg-brand-700 text-sm font-medium">Xác nhận & Chuẩn bị</button>
                        <button onClick={() => handleUpdateStatus(order.id, 'CANCELLED')} className="px-4 py-2 border border-red-500 text-red-600 rounded-lg hover:bg-red-50 text-sm font-medium">Hủy đơn (Hoàn tiền)</button>
                      </>
                    )}
                    {order.status?.toUpperCase() === 'CONFIRMED' && (
                      <>
                        <button onClick={() => handleUpdateStatus(order.id, 'SHIPPING')} className="px-4 py-2 bg-purple-600 text-white rounded-lg hover:bg-purple-700 text-sm font-medium">Giao hàng (Shipping)</button>
                        <button onClick={() => handleUpdateStatus(order.id, 'CANCELLED')} className="px-4 py-2 border border-red-500 text-red-600 rounded-lg hover:bg-red-50 text-sm font-medium">Hủy đơn</button>
                      </>
                    )}
                    {order.status?.toUpperCase() === 'SHIPPING' && (
                      <>
                        <button onClick={() => handleUpdateStatus(order.id, 'DELIVERED')} className="px-4 py-2 bg-green-600 text-white rounded-lg hover:bg-green-700 text-sm font-medium">Xác nhận đã giao (Delivered)</button>
                        <button onClick={() => handleUpdateStatus(order.id, 'CANCELLED')} className="px-4 py-2 border border-red-500 text-red-600 rounded-lg hover:bg-red-50 text-sm font-medium">Giao không thành công</button>
                      </>
                    )}
                  </div>
                </div>
              )}
            </div>
          );
        })}
      </div>
    </div>
  );
};

export default AdminOrders;
