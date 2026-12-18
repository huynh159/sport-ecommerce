import { useEffect, useState } from 'react';
import { useSearchParams, useNavigate, Link } from 'react-router-dom';
import { CheckCircle, XCircle } from 'lucide-react';
import Logo from '../components/Logo';

const PaymentCallback = () => {
  const [searchParams] = useSearchParams();
  const navigate = useNavigate();
  const [loading, setLoading] = useState(true);
  const [status, setStatus] = useState('pending'); // 'success', 'failed'

  useEffect(() => {
    const processPayment = async () => {
      try {
        const statusParam = searchParams.get('status');
        if (statusParam) {
          setStatus({ SUCCESS: 'success', REFUND: 'refund' }[statusParam.toUpperCase()] || 'failed');
          return;
        }

        // Fallback: nếu VNPay return thẳng về Frontend (dev flow)
        const responseCode = searchParams.get('vnp_ResponseCode');

        // Note: Ở hệ thống thật, Backend sẽ tự đón API này.
        // Nếu làm ở Frontend, ta có thể tự đọc ResponseCode. '00' là thành công.
        if (responseCode === '00') {
          setStatus('success');
        } else {
          setStatus('failed');
        }
      } catch (err) {
        console.error(err);
        setStatus('failed');
      } finally {
        setLoading(false);
      }
    };

    processPayment();
  }, [searchParams]);

  if (loading) {
    return <div className="min-h-screen flex items-center justify-center">Đang xử lý kết quả thanh toán...</div>;
  }

  return (
    <div className="min-h-screen bg-zinc-50 flex flex-col items-center justify-center gap-8 p-4">
      <Logo />
      <div className="max-w-md w-full bg-white rounded-xl border border-zinc-200 p-6 sm:p-10 text-center">
        {status === 'success' ? (
          <>
            <CheckCircle className="w-14 h-14 text-green-600 mx-auto mb-5" strokeWidth={1.5} />
            <h1 className="text-2xl text-zinc-950 mb-2">Thanh toán thành công</h1>
            <p className="text-[15px] text-zinc-600 mb-8">Cảm ơn bạn đã mua sắm tại S-Mart. Đơn hàng của bạn đang được chuẩn bị.</p>
            <div className="flex flex-wrap gap-3 justify-center">
              <Link to="/orders" className="btn-primary">
                Xem đơn hàng
              </Link>
              <Link to="/" className="btn-outline">
                Về trang chủ
              </Link>
            </div>
          </>
        ) : status === 'refund' ? (
          <>
            <h1 className="text-2xl text-zinc-950 mb-2">Đơn hàng đã hủy trước đó</h1>
            <p className="text-[15px] text-zinc-600 mb-8">Cửa hàng đã nhận được tiền nhưng đơn đã quá hạn hoặc bị hủy. Bạn sẽ được hoàn tiền, theo dõi ở trang đơn mua.</p>
            <Link to="/orders" className="btn-primary">
              Xem đơn hàng
            </Link>
          </>
        ) : (
          <>
            <XCircle className="w-14 h-14 text-red-600 mx-auto mb-5" strokeWidth={1.5} />
            <h1 className="text-2xl text-zinc-950 mb-2">Thanh toán chưa hoàn tất</h1>
            <p className="text-[15px] text-zinc-600 mb-8">Giao dịch chưa hoàn tất. Đơn hàng vẫn được giữ trong 15 phút kể từ lúc đặt, bạn có thể bấm "Thanh toán ngay" ở trang đơn mua để thử lại.</p>
            <button
              onClick={() => navigate('/orders')}
              className="btn-primary"
            >
              Đến trang đơn mua
            </button>
          </>
        )}
      </div>
    </div>
  );
};

export default PaymentCallback;

