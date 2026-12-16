import { useState, useEffect, useRef } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { Package } from 'lucide-react';
import orderService from '../services/order.service';
import { useAuth } from '../context/AuthContext';
import { jwtDecode } from 'jwt-decode';
import { toast } from 'react-toastify';
import api from '../services/api';
import { Star, X, Upload } from 'lucide-react';
import { connectSocket } from '../utils/socket';
import { errorMessage, PAYMENT_LABELS, RETURN_LABELS, statusInfo as getStatusInfo } from '../utils/order';
import EmptyState from '../components/EmptyState';
import ReturnRequestModal from '../components/ReturnRequestModal';

const Orders = () => {
  const [orders, setOrders] = useState([]);
  const [loading, setLoading] = useState(true);
  const [, setError] = useState(null);
  const [cancelingId, setCancelingId] = useState(null);
  const [myReviews, setMyReviews] = useState({});
  const [returningOrder, setReturningOrder] = useState(null);
  const [activeTab, setActiveTab] = useState('ALL');

  const TABS = [
    { id: 'ALL', label: 'Tất cả' },
    { id: 'PROCESSING', label: 'Chờ xử lý' },
    { id: 'SHIPPING', label: 'Đang giao' },
    { id: 'COMPLETED', label: 'Hoàn thành' },
    { id: 'CANCELLED', label: 'Đã hủy' },
    { id: 'RETURN', label: 'Trả hàng' }
  ];

  const getFilteredOrders = () => {
    if (activeTab === 'ALL') return orders;
    return orders.filter(order => {
      const status = order.status?.toUpperCase();
      if (activeTab === 'PROCESSING') return ['PENDING', 'PAID', 'CONFIRMED'].includes(status);
      if (activeTab === 'SHIPPING') return status === 'SHIPPING';
      if (activeTab === 'COMPLETED') return status === 'DELIVERED';
      if (activeTab === 'CANCELLED') return status === 'CANCELLED';
      if (activeTab === 'RETURN') return Boolean(order.returnRequest);
      return true;
    });
  };

  const [reviewModalOpen, setReviewModalOpen] = useState(false);
  const [reviewingItem, setReviewingItem] = useState(null);
  const [reviewData, setReviewData] = useState({ id: null, rating: 5, comment: '', images: '' });
  const [submittingReview, setSubmittingReview] = useState(false);
  const [uploadingImage, setUploadingImage] = useState(false);

  const { token } = useAuth();
  const navigate = useNavigate();
  const socketRef = useRef(null);

  const fetchOrders = async () => {
    try {
      setLoading(true);
      const [data, reviewsRes] = await Promise.all([
        orderService.getMyOrders(),
        api.get('/reviews/my')
      ]);
      setOrders(data.sort((a,b) => new Date(b.createdAt || b.orderDate) - new Date(a.createdAt || a.orderDate)));
      if (reviewsRes.data) {
        const reviewMap = {};
        reviewsRes.data.forEach(r => { if (r.orderItemId) reviewMap[r.orderItemId] = r; });
        setMyReviews(reviewMap);
      }
    } catch (err) {
      console.error(err);
      setError('Không thể tải lịch sử đơn hàng.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    if (!token) { navigate('/login'); return; }
    fetchOrders();

    const socket = connectSocket();
    socketRef.current = socket;

    try {
      const decoded = jwtDecode(token);
      const uid = decoded.userId || decoded.id || decoded.sub;
      if (uid) {
        socket.on('connect', () => socket.emit('register', uid));
        socket.on('receiveNotification', () => fetchOrders());
      }
    } catch (e) {}

    return () => { socket.disconnect(); };
  }, [token, navigate]);

  const handleCancelOrder = async (orderId) => {
    const reason = window.prompt(`Lý do bạn muốn hủy đơn hàng #${orderId}?`, 'Đổi ý, không mua nữa');
    if (reason === null) return;
    try {
      setCancelingId(orderId);
      await orderService.cancelOrder(orderId, reason);
      toast.success('Đã hủy đơn hàng thành công');
      fetchOrders();
    } catch (err) {
      toast.error(errorMessage(err, 'Không thể hủy đơn hàng này'));
    } finally {
      setCancelingId(null);
    }
  };

  const handleImageUpload = async (e) => {
    const files = Array.from(e.target.files);
    if (!files.length) return;
    setUploadingImage(true);
    try {
      let currentImages = [];
      try { if (reviewData.images) currentImages = JSON.parse(reviewData.images); } catch (err) { currentImages = reviewData.images ? [reviewData.images] : []; }
      for (let i = 0; i < files.length; i++) {
          const formData = new FormData();
          formData.append('image', files[i]);
          const res = await api.post('/upload/image', formData, { headers: { 'Content-Type': 'multipart/form-data' } });
          currentImages.push(res.data.url);
      }
      setReviewData({ ...reviewData, images: JSON.stringify(currentImages) });
      toast.success('Tải ảnh thành công!');
    } catch (err) {
      toast.error('Lỗi khi tải ảnh lên');
    } finally {
      setUploadingImage(false);
    }
  };

  const openReviewModal = (order, item, existingReview = null) => {
    let variationStr = '';
    if (item.color || item.size) variationStr = `Phân loại: ${item.color || ''} ${(item.color && item.size) ? ',' : ''} ${item.size || ''}`;
    setReviewingItem({ order, item, variation: variationStr });
    if (existingReview) {
      setReviewData({ id: existingReview.id, rating: existingReview.rating, comment: existingReview.comment, images: existingReview.images || '' });
    } else {
      setReviewData({ id: null, rating: 5, comment: '', images: '' });
    }
    setReviewModalOpen(true);
  };

  const handleReviewSubmit = async (e) => {
    e.preventDefault();
    try {
      setSubmittingReview(true);
      if (reviewData.id) {
         await api.put(`/reviews/${reviewData.id}`, { rating: reviewData.rating, comment: reviewData.comment, images: reviewData.images });
      } else {
         await api.post('/reviews', { productId: reviewingItem.item.product.id, rating: reviewData.rating, comment: reviewData.comment, images: reviewData.images, variation: reviewingItem.variation, orderItemId: reviewingItem.item.id });
      }
      setReviewModalOpen(false);
      fetchOrders();
    } catch (err) {
      toast.error(errorMessage(err, 'Có lỗi xảy ra khi gửi đánh giá'));
    } finally {
      setSubmittingReview(false);
    }
  };

  if (loading) return <div className="text-center py-20 text-zinc-500">Đang tải lịch sử mua hàng...</div>;

  return (
    <div className="max-w-4xl mx-auto">
      <h1 className="page-title mb-6">Đơn mua</h1>

      {/* Tabs UI */}
      <div className="flex gap-6 overflow-x-auto hide-scrollbar mb-6 border-b border-zinc-200">
        {TABS.map((tab) => (
          <button
            key={tab.id}
            onClick={() => setActiveTab(tab.id)}
            className={`-mb-px py-3 text-sm font-medium whitespace-nowrap border-b-2 transition-colors ${
              activeTab === tab.id
                ? 'border-track-600 text-zinc-950'
                : 'border-transparent text-zinc-600 hover:text-zinc-950'
            }`}
          >
            {tab.label}
          </button>
        ))}
      </div>

      {getFilteredOrders().length === 0 ? (
        <EmptyState
          icon={Package}
          title={activeTab === 'ALL' ? 'Bạn chưa có đơn hàng nào' : 'Không có đơn nào ở mục này'}
          action={activeTab === 'ALL' && <Link to="/" className="btn-primary">Xem sản phẩm</Link>}
        />
      ) : (
        <div className="space-y-5">
          {getFilteredOrders().map((order) => {
            const statusInfo = getStatusInfo(order);
            const StatusIcon = statusInfo.icon;
            const orderItems = order.orderItems || order.orderDetails || [];
            const canCancel = ['PENDING', 'PAID', 'CONFIRMED'].includes(order.status?.toUpperCase());
            const canReview = ['DELIVERED'].includes(order.status?.toUpperCase());

            return (
              <div key={order.id} className="card">
                <div className="flex flex-wrap justify-between items-start gap-3 mb-4 border-b border-zinc-200 pb-4">
                  <div>
                    <Link to={`/orders/${order.id}`} className="font-semibold hover:underline underline-offset-4">Đơn #{order.id}</Link>
                    <p className="text-xs text-zinc-500">{new Date(order.createdAt).toLocaleString('vi-VN')}</p>
                  </div>
                  <div className={`flex items-center gap-1.5 px-2.5 py-1 rounded-md ${statusInfo.badge}`}>
                    <StatusIcon className="w-4 h-4" />
                    <span className="text-sm font-semibold">{statusInfo.label}</span>
                  </div>
                </div>
                {(order.cancelReason || order.returnRequest || order.paymentStatus?.startsWith('REFUND')) && (
                  <div className="mb-4 text-sm bg-amber-50 text-amber-900 rounded-lg p-3 space-y-1">
                    {order.cancelReason && <p>Lý do hủy: {order.cancelReason}</p>}
                    {order.returnRequest && <p>{RETURN_LABELS[order.returnRequest.status]}{order.returnRequest.adminNote ? `: ${order.returnRequest.adminNote}` : ''}</p>}
                    {order.paymentStatus?.startsWith('REFUND') && (
                      <p className="font-semibold">{PAYMENT_LABELS[order.paymentStatus]}: {(order.refundAmount || 0).toLocaleString('vi-VN')} ₫</p>
                    )}
                  </div>
                )}
                <div className="divide-y divide-zinc-100 mb-2">
                  {orderItems.map((detail, idx) => (
                    <div key={idx} className="flex justify-between items-start gap-4 py-3 first:pt-0">
                      <div className="flex items-start gap-3 min-w-0">
                        <img src={detail.product?.imageUrl} alt="" className="w-16 h-16 object-cover rounded-lg bg-zinc-100 flex-shrink-0" />
                        <div>
                          <p className="text-sm font-medium">{detail.product?.name}</p>
                          <p className="mt-0.5 text-sm text-zinc-500">{[detail.color, detail.size].filter(Boolean).join(', ')} x{detail.quantity}</p>
                        </div>
                      </div>
                      <div className="flex flex-col items-end flex-shrink-0 text-sm">
                        <span className="font-semibold">{(detail.price * detail.quantity).toLocaleString('vi-VN')} ₫</span>
                        {canReview && (
                          <button onClick={() => openReviewModal(order, detail, myReviews[detail.id])} className="text-sm font-medium underline underline-offset-4 mt-1.5">
                            {myReviews[detail.id] ? 'Xem đánh giá' : 'Đánh giá'}
                          </button>
                        )}
                      </div>
                    </div>
                  ))}
                </div>
                <div className="flex flex-wrap justify-between items-center gap-4 border-t border-zinc-200 pt-4">
                  <div className="flex flex-wrap gap-2">
                    <Link to={`/orders/${order.id}`} className="btn-outline !px-3.5 !py-2">Xem chi tiết</Link>
                    {canCancel && (
                      <button onClick={() => handleCancelOrder(order.id)} disabled={cancelingId === order.id} className="btn-outline !px-3.5 !py-2 !text-red-700">Hủy đơn</button>
                    )}
                    {order.status === 'DELIVERED' && !order.returnRequest && (
                      <button onClick={() => setReturningOrder(order)} className="btn-outline !px-3.5 !py-2">Trả hàng / Hoàn tiền</button>
                    )}
                    {order.status === 'PENDING' && order.paymentMethod === 'VNPAY' && (
                      <button 
                        onClick={async () => {
                          try {
                            const payData = await orderService.createVnpayPayment(order.id);
                            window.location.href = payData.paymentUrl;
                          } catch (err) {
                            toast.error(errorMessage(err, 'Không thể tạo liên kết thanh toán. Thử lại sau!'));
                          }
                        }}
                        className="btn-accent !px-3.5 !py-2"
                      >
                        Thanh toán ngay
                      </button>
                    )}
                  </div>
                  <div className="ml-auto text-right">
                    <span className="text-sm text-zinc-600 mr-2">Tổng</span>
                    <span className="text-lg font-semibold">{(order.total || 0).toLocaleString('vi-VN')} ₫</span>
                  </div>
                </div>
              </div>
            );
          })}
        </div>
      )}
      {returningOrder && (
        <ReturnRequestModal
          order={returningOrder}
          onClose={() => setReturningOrder(null)}
          onDone={() => { setReturningOrder(null); fetchOrders(); }}
        />
      )}
      {reviewModalOpen && (
        <div className="fixed inset-0 z-[100] flex items-center justify-center bg-black/60 backdrop-blur-sm p-4 overflow-y-auto">
          <div className="bg-white rounded-lg w-full max-w-lg shadow-lg overflow-hidden flex flex-col max-h-[90vh]">
             {/* Header */}
             <div className="flex justify-between items-center px-6 py-4 border-b border-zinc-200">
                 <h2 className="text-lg text-zinc-950">
                    {reviewData.id ? 'Xem / Sửa Đánh giá' : 'Đánh giá sản phẩm'}
                 </h2>
                 <button onClick={() => setReviewModalOpen(false)} aria-label="Đóng" className="text-zinc-500 hover:bg-zinc-200 p-2 rounded-full transition">
                     <X className="w-5 h-5" />
                 </button>
             </div>

             {/* Body */}
             <div className="p-6 overflow-y-auto flex-1">
                 {/* Product Info */}
                 <div className="flex items-center gap-4 mb-6 pb-6 border-b">
                    <img src={reviewingItem?.item?.product?.imageUrl} alt="" className="w-16 h-16 object-cover rounded-lg border border-zinc-100" />
                    <div>
                       <p className="font-semibold text-zinc-800 leading-tight">{reviewingItem?.item?.product?.name}</p>
                       <p className="text-xs text-zinc-500 mt-1">{reviewingItem?.variation}</p>
                    </div>
                 </div>

                 {/* Star Rating */}
                 <div className="flex flex-col items-center mb-6">
                    <p className="text-sm font-medium text-zinc-600 mb-3">Chất lượng sản phẩm</p>
                    <div className="flex gap-2 cursor-pointer">
                       {[1, 2, 3, 4, 5].map((star) => (
                          <Star
                            key={star}
                            onClick={() => setReviewData({...reviewData, rating: star})}
                            className={`w-9 h-9 ${star <= reviewData.rating ? 'fill-amber-500 text-amber-500' : 'text-zinc-300'}`}
                          />
                       ))}
                    </div>
                    <p className="text-sm mt-3 font-semibold text-zinc-900">
                       {reviewData.rating === 5 ? 'Tuyệt vời' : reviewData.rating === 4 ? 'Rất tốt' : reviewData.rating === 3 ? 'Bình thường' : reviewData.rating === 2 ? 'Kém' : 'Rất tệ'}
                    </p>
                 </div>

                 {/* Review Comment */}
                 <div className="mb-4">
                     <textarea
                        className="input resize-none"
                        rows="4"
                        placeholder="Chất liệu, độ vừa vặn, trải nghiệm khi tập (tối thiểu 10 ký tự)"
                        value={reviewData.comment}
                        onChange={e => setReviewData({...reviewData, comment: e.target.value})}
                     />
                 </div>

                 {/* Images Upload */}
                 <div>
                    <p className="text-sm font-medium text-zinc-700 mb-3">Hình ảnh thực tế (Tùy chọn)</p>
                    <div className="flex gap-3 flex-wrap">
                       {/* Display current images */}
                       {(()=>{
                          let imgs = [];
                          try { if (reviewData.images) imgs = JSON.parse(reviewData.images); } catch { imgs = reviewData.images ? [reviewData.images] : []; }
                          return imgs.map((img, idx) => {
                             const imgSrc = img.startsWith('http') ? img : `${import.meta.env.VITE_API_BASE_URL.replace('/api', '')}${img.startsWith('/') ? img : '/' + img}`;
                             return (
                                 <div key={idx} className="relative w-20 h-20 rounded-lg border flex-shrink-0 group">
                                    <img src={imgSrc} className="w-full h-full object-cover rounded-lg" />
                                    <button className="absolute -top-2 -right-2 bg-red-500 text-white rounded-full p-1 opacity-0 group-hover:opacity-100 transition shadow"
                                        onClick={() => {
                                            const newImgs = imgs.filter((_, i) => i !== idx);
                                            setReviewData({...reviewData, images: JSON.stringify(newImgs)});
                                        }}>
                                       <X className="w-3 h-3" />
                                    </button>
                                 </div>
                             );
                          });
                       })()}

                       {/* Upload button */}
                       {((() => {
                          let imgs = [];
                          try { if (reviewData.images) imgs = JSON.parse(reviewData.images); } catch { imgs = reviewData.images ? [reviewData.images] : []; }
                          return imgs.length < 5;
                       })()) && (
                          <label className={`w-20 h-20 border-2 border-dashed rounded-lg flex flex-col items-center justify-center cursor-pointer transition ${uploadingImage ? 'border-zinc-400 bg-zinc-50' : 'border-zinc-300 hover:border-brand-500 hover:bg-zinc-50'}`}>
                             {uploadingImage ? (
                                <div className="animate-spin rounded-full h-5 w-5 border-b-2 border-brand-600"></div>
                             ) : (
                                <>
                                  <Upload className="w-5 h-5 text-zinc-400 mb-1" />
                                  <span className="text-[10px] text-zinc-500 font-medium">Thêm ảnh</span>
                                </>
                             )}
                             <input type="file" multiple accept="image/*" className="hidden" disabled={uploadingImage} onChange={handleImageUpload} />
                          </label>
                       )}
                    </div>
                 </div>
             </div>

             {/* Footer Actions */}
             <div className="flex justify-end gap-3 px-6 py-4 border-t border-zinc-200">
                <button onClick={() => setReviewModalOpen(false)} className="btn-outline">Trở lại</button>
                <button onClick={handleReviewSubmit} disabled={submittingReview || uploadingImage} className="btn-primary">
                    {submittingReview ? 'Đang gửi...' : 'Gửi đánh giá'}
                </button>
             </div>
          </div>
        </div>
      )}
    </div>
  );
};

export default Orders;
