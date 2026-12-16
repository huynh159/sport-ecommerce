import { useState, useEffect } from 'react';
import { Link } from 'react-router-dom';
import { Ticket, Copy, CheckCircle2 } from 'lucide-react';
import { toast } from 'react-toastify';
import api from '../services/api';
import EmptyState from '../components/EmptyState';
import { describeCoupon, money } from '../utils/order';

const Vouchers = () => {
  const [coupons, setCoupons] = useState([]);
  const [loading, setLoading] = useState(true);
  const [copiedCode, setCopiedCode] = useState(null);

  useEffect(() => {
    fetchCoupons();
  }, []);

  const fetchCoupons = async () => {
    try {
      const response = await api.get('/coupons/public');
      setCoupons(response.data);
    } catch (error) {
      console.error('Error fetching public coupons:', error);
      toast.error('Lỗi khi tải dữ liệu mã giảm giá');
    } finally {
      setLoading(false);
    }
  };

  const handleCopy = (code) => {
    navigator.clipboard.writeText(code);
    setCopiedCode(code);
    toast.success('Đã sao chép mã giảm giá!');
    setTimeout(() => setCopiedCode(null), 3000);
  };

  const calculateDaysLeft = (expiryDate) => {
    const diff = new Date(expiryDate).getTime() - new Date().getTime();
    const days = Math.ceil(diff / (1000 * 3600 * 24));
    return days > 0 ? days : 0;
  };

  return (
    <div>
      <h1 className="page-title">Kho voucher</h1>
      <p className="mt-3 mb-8 text-zinc-600 max-w-xl">
        Sao chép mã rồi nhập ở bước thanh toán. Mỗi đơn dùng được một mã giảm giá và một mã miễn phí vận chuyển.
      </p>

      {loading ? (
        <div className="grid md:grid-cols-2 xl:grid-cols-3 gap-5">
          {[1, 2, 3].map(i => <div key={i} className="h-40 skeleton" />)}
        </div>
      ) : coupons.length === 0 ? (
        <EmptyState icon={Ticket} title="Hiện chưa có mã giảm giá" action={<Link to="/" className="btn-primary">Xem sản phẩm</Link>}>
          Mã mới sẽ hiện ở đây khi cửa hàng mở ưu đãi.
        </EmptyState>
      ) : (
        <div className="grid md:grid-cols-2 xl:grid-cols-3 gap-5">
          {coupons.map((coupon) => {
            const daysLeft = calculateDaysLeft(coupon.expiresAt);
            const isLowStock = coupon.quantity <= 10;
            const copied = copiedCode === coupon.code;
            const [big, small] = {
              FIXED: [`${Math.round((coupon.discountAmount || 0) / 1000)}K`, 'giảm tiền'],
              FREE_SHIPPING: ['Ship', 'giảm phí'],
            }[coupon.type] || [`${coupon.discountPercent}%`, 'giảm giá'];

            return (
              <article key={coupon.id} className="relative flex rounded-xl border border-zinc-200 bg-white overflow-hidden">
                <div className={`w-28 flex-shrink-0 flex flex-col items-center justify-center text-white text-center px-2 ${coupon.type === 'FREE_SHIPPING' ? 'bg-zinc-950' : 'bg-track-600'}`}>
                  <span className="font-display text-4xl font-bold leading-none">{big}</span>
                  <span className="mt-1 text-xs">{small}</span>
                </div>
                {/* Vết khuyết trên mép xé */}
                <span className="absolute left-28 -top-2 -translate-x-1/2 w-4 h-4 rounded-full bg-white border border-zinc-200" />
                <span className="absolute left-28 -bottom-2 -translate-x-1/2 w-4 h-4 rounded-full bg-white border border-zinc-200" />

                <div className="flex-1 min-w-0 p-4 pl-5 flex flex-col">
                  <h2 className="text-[15px] leading-snug">{coupon.name || describeCoupon(coupon)}</h2>
                  <p className="mt-1 text-sm text-zinc-600">
                    {coupon.name ? `${describeCoupon(coupon)}. ` : ''}
                    {coupon.minOrderAmount > 0 ? `Đơn từ ${money(coupon.minOrderAmount)}` : 'Áp dụng mọi đơn hàng'}
                    {coupon.perUserLimit ? `, mỗi khách ${coupon.perUserLimit} lượt` : ''}
                  </p>
                  <p className="mt-1 text-xs text-zinc-500">
                    <span className={isLowStock ? 'text-track-600 font-semibold' : ''}>Còn {coupon.quantity} lượt</span>
                    {', '}{daysLeft > 1 ? `hết hạn sau ${daysLeft} ngày` : 'hết hạn hôm nay'}
                  </p>
                  <div className="mt-auto pt-4 flex items-center justify-between gap-2">
                    <code className="font-sans text-sm font-semibold truncate">{coupon.code}</code>
                    <button onClick={() => handleCopy(coupon.code)} className="btn-outline !px-3 !py-1.5 flex-shrink-0">
                      {copied ? <CheckCircle2 className="w-4 h-4 text-green-600" /> : <Copy className="w-4 h-4" />}
                      {copied ? 'Đã chép' : 'Sao chép'}
                    </button>
                  </div>
                </div>
              </article>
            );
          })}
        </div>
      )}
    </div>
  );
};

export default Vouchers;
