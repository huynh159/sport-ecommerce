import { useState, useEffect, useMemo, useRef } from 'react';
import { useNavigate, useLocation } from 'react-router-dom';
import { toast } from 'react-toastify';
import { Banknote, Tag, CreditCard, Truck } from 'lucide-react';
import orderService from '../services/order.service';
import cartService from '../services/cart.service';
import { useCart } from '../context/CartContext';
import { useAuth } from '../context/AuthContext';
import { describeCoupon, errorMessage, money } from '../utils/order';

const Checkout = () => {
  const [address, setAddress] = useState('');
  const [phone, setPhone] = useState('');
  const [note, setNote] = useState('');
  const [paymentMethod, setPaymentMethod] = useState('VNPAY');
  const [couponCode, setCouponCode] = useState('');
  const [codes, setCodes] = useState({ discount: '', shipping: '' });
  const [vouchers, setVouchers] = useState([]);
  const [quote, setQuote] = useState(null); // kết quả tính tiền từ server
  const [quoteError, setQuoteError] = useState(null);
  const [refresh, setRefresh] = useState(0);
  const attempt = useRef({});
  const [applyingCoupon, setApplyingCoupon] = useState(false);
  const [loading, setLoading] = useState(false);
  const [cartItems, setCartItems] = useState([]);
  const [directItemsToBuy, setDirectItemsToBuy] = useState([]); // handle Buy Now
  const [cartLoading, setCartLoading] = useState(true);
  const { fetchCartCount } = useCart();
  const { token } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();

  const [provinces, setProvinces] = useState([]);
  const [districts, setDistricts] = useState([]);
  const [wards, setWards] = useState([]);

  const [selectedProvince, setSelectedProvince] = useState('');
  const [selectedDistrict, setSelectedDistrict] = useState('');
  const [selectedWard, setSelectedWard] = useState('');
  const [street, setStreet] = useState('');

  const selectedItemIds = location.state?.selectedItems || [];
  const directItems = location.state?.directItems || [];

  useEffect(() => {
    // Load provinces with caching
    const loadProvinces = async () => {
      let data = [];
      const cachedData = localStorage.getItem('vnProvincesCache');
      if (cachedData) {
        data = JSON.parse(cachedData);
        setProvinces(data);
      } else {
        try {
          const res = await fetch('https://provinces.open-api.vn/api/?depth=3');
          data = await res.json();
          setProvinces(data);
          try { localStorage.setItem('vnProvincesCache', JSON.stringify(data)); } catch (e) {}
        } catch (err) {
          toast.error('Không thể tải dữ liệu địa chỉ');
          return;
        }
      }

      // Auto-fill address INSTANTLY if saved
      const savedInfo = localStorage.getItem('lastAddressInfo');
      if (savedInfo) {
        try {
          const parsed = JSON.parse(savedInfo);
          if (parsed.phone) setPhone(parsed.phone);
          if (parsed.street) setStreet(parsed.street);
          if (parsed.province) {
            setSelectedProvince(parsed.province);
            const prov = data.find(p => p.name === parsed.province);
            if (prov) {
              setDistricts(prov.districts);
              if (parsed.district) {
                setSelectedDistrict(parsed.district);
                const dist = prov.districts.find(d => d.name === parsed.district);
                if (dist) {
                  setWards(dist.wards);
                  if (parsed.ward) {
                    setSelectedWard(parsed.ward);
                  }
                }
              }
            }
          }
        } catch (e) {}
      }
    };
    loadProvinces();
  }, []);

  useEffect(() => {
    const fullAdr = [street, selectedWard, selectedDistrict, selectedProvince].filter(Boolean).join(', ');
    setAddress(fullAdr);
  }, [street, selectedWard, selectedDistrict, selectedProvince]);


  useEffect(() => {
    if (!token) { navigate('/login'); return; }

    // Direct checkout logic
    if (directItems.length > 0) {
        setDirectItemsToBuy(directItems);
        setCartItems([]);
        setCartLoading(false);
        return;
    }

    if (selectedItemIds.length === 0) {
      toast.warning('Không có sản phẩm để thanh toán!');
      navigate('/cart');
      return;
    }

    // Normal Cart checkout logic
    const loadCart = async () => {
      try {
        const data = await cartService.getCart();
        const selected = data.filter(item => selectedItemIds.includes(item.id));
        setCartItems(selected || []);
      } catch (err) {
        console.error(err);
      } finally {
        setCartLoading(false);
      }
    };
    loadCart();
  }, [token, navigate, location.state]);

  const hasItems = directItemsToBuy.length > 0 || cartItems.length > 0;
  const addressReady = Boolean(selectedProvince && selectedDistrict && selectedWard);

  // Phần nội dung chung của xem trước và đặt hàng, để hai bên luôn tính giống nhau
  const orderBody = useMemo(() => ({
    ...(directItemsToBuy.length > 0
      ? { items: directItemsToBuy.map(({ productId, quantity, color, size }) => ({ productId, quantity, color, size })) }
      : { cartItemIds: cartItems.map(item => item.id) }),
    ...(addressReady ? { province: selectedProvince, district: selectedDistrict, ward: selectedWard } : {}),
    couponCode: codes.discount || undefined,
    shippingCouponCode: codes.shipping || undefined,
  }), [directItemsToBuy, cartItems, addressReady, selectedProvince, selectedDistrict, selectedWard, codes]);

  useEffect(() => {
    if (!hasItems) return;
    let ignore = false;
    const timer = setTimeout(async () => {
      try {
        const data = await orderService.quote(orderBody);
        if (ignore) return;
        setQuote(data);
        setQuoteError(null);
        const invalid = data.coupons.filter(c => !c.valid);
        if (invalid.length > 0) {
          invalid.forEach(c => toast.error(c.message));
          const bad = invalid.map(c => c.code);
          setCodes(prev => ({
            discount: bad.includes(prev.discount) ? '' : prev.discount,
            shipping: bad.includes(prev.shipping) ? '' : prev.shipping,
          }));
        }
      } catch (err) {
        if (ignore) return;
        setQuote(null);
        setQuoteError(errorMessage(err, 'Không tính được giá đơn hàng, vui lòng thử lại'));
      }
    }, 300);
    return () => { ignore = true; clearTimeout(timer); };
  }, [orderBody, hasItems, refresh]);

  const subtotal = quote?.subtotal;
  const quotedFee = quote?.shippingFee;
  useEffect(() => {
    if (subtotal === undefined) return;
    orderService.getAvailableCoupons(subtotal, quotedFee ?? undefined).then(setVouchers).catch(() => setVouchers([]));
  }, [subtotal, quotedFee]);

  const selectCode = (code, type) =>
    setCodes(prev => (type === 'FREE_SHIPPING' ? { ...prev, shipping: code } : { ...prev, discount: code }));

  const handleApplyCoupon = async () => {
    if (!couponCode.trim()) { toast.warning('Vui lòng nhập mã giảm giá!'); return; }
    setApplyingCoupon(true);
    try {
      const coupon = await orderService.applyCoupon(couponCode.trim());
      selectCode(coupon.code, coupon.type);
      setCouponCode('');
    } catch (err) {
      toast.error(errorMessage(err, 'Mã giảm giá không hợp lệ hoặc đã hết hạn!'));
    } finally {
      setApplyingCoupon(false);
    }
  };

  const handleCheckout = async (e) => {
    if (e) e.preventDefault();

    if (!phone || !street || !addressReady) {
      toast.error('Vui lòng điền đầy đủ số điện thoại và địa chỉ giao hàng!');
      return;
    }
    if (!quote || quote.shippingFee === null) {
      toast.warning(quoteError || 'Đang tính giá đơn hàng, vui lòng đợi một chút');
      return;
    }

    const payload = { ...orderBody, address, phone, note, paymentMethod, expectedTotal: quote.total };
    // Cùng nội dung thì dùng lại khóa cũ: bấm hai lần hoặc gửi lại khi rớt mạng không tạo hai đơn
    const content = JSON.stringify(payload);
    if (attempt.current.content !== content) {
      attempt.current = { content, key: `${Date.now()}-${Math.random().toString(36).slice(2)}` };
    }

    let order;
    try {
      setLoading(true);
      // Lưu lại thông tin địa chỉ để gợi ý cho lần sau
      localStorage.setItem('lastAddressInfo', JSON.stringify({
        phone, province: selectedProvince, district: selectedDistrict, ward: selectedWard, street
      }));
      order = await orderService.createOrder({ ...payload, idempotencyKey: attempt.current.key });
      fetchCartCount();

      // Voucher giảm hết tiền thì đơn đã được tính là thanh toán xong, không cần qua VNPay
      if (paymentMethod === 'VNPAY' && order.paymentStatus !== 'PAID') {
        // Step 2: Lấy URL VNPay
        const payData = await orderService.createVnpayPayment(order.id);
        window.location.href = payData.paymentUrl;
      } else {
        toast.success('Đặt hàng thành công! Đơn hàng của bạn đang được xử lý.');
        navigate('/orders');
      }
    } catch (err) {
      console.error(err);
      if (order) {
        toast.error('Đã tạo đơn nhưng chưa mở được trang thanh toán. Bấm "Thanh toán ngay" trong vòng 15 phút.');
        navigate('/orders');
        return;
      }
      toast.error(errorMessage(err, 'Có lỗi xảy ra khi tạo đơn hàng!'));
      setRefresh(n => n + 1); // giá, tồn kho hoặc voucher có thể vừa thay đổi
    } finally {
      setLoading(false);
    }
  };

  return (
    <div>
      <h1 className="page-title mb-8">Thanh toán</h1>

      <div className="grid grid-cols-1 lg:grid-cols-[1fr_400px] gap-6 lg:gap-10 items-start">
        {/* Form giao hàng - cột trái */}
        <form onSubmit={handleCheckout} id="checkout-form" className="min-w-0 space-y-5">
          {/* Thông tin giao hàng */}
          <div className="card">
            <h2 className="text-lg mb-4 flex items-center gap-2.5">
              <Truck className="w-5 h-5 text-zinc-500" /> Thông tin giao hàng
            </h2>
            <div className="space-y-4">
              <div>
                <label className="label">Số điện thoại *</label>
                <input
                  type="tel"
                  value={phone}
                  onChange={e => setPhone(e.target.value)}
                  className="input"
                  placeholder="VD: 0987654321"
                  required
                />
              </div>

              <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
                  <div>
                    <label className="label">Tỉnh/Thành phố *</label>
                    <select
                      value={selectedProvince}
                      onChange={e => {
                        const val = e.target.value;
                        setSelectedProvince(val);
                        const prov = provinces.find(p => p.name === val);
                        if (prov) {
                          setDistricts(prov.districts);
                        } else {
                          setDistricts([]);
                        }
                        setWards([]);
                        setSelectedDistrict('');
                        setSelectedWard('');
                      }}
                      className="input"
                      required
                    >
                      <option value="">-- Chọn --</option>
                      {provinces.map(p => <option key={p.code} value={p.name}>{p.name}</option>)}
                    </select>
                  </div>
                  <div>
                    <label className="label">Quận/Huyện *</label>
                    <select
                      value={selectedDistrict}
                      onChange={e => {
                        const val = e.target.value;
                        setSelectedDistrict(val);
                        const dist = districts.find(d => d.name === val);
                        if (dist) setWards(dist.wards);
                        else setWards([]);
                        setSelectedWard('');
                      }}
                      className="input"
                      required
                      disabled={!selectedProvince}
                    >
                      <option value="">-- Chọn --</option>
                      {districts.map(d => <option key={d.code} value={d.name}>{d.name}</option>)}
                    </select>
                  </div>
                  <div>
                    <label className="label">Phường/Xã *</label>
                    <select
                      value={selectedWard}
                      onChange={e => setSelectedWard(e.target.value)}
                      className="input"
                      required
                      disabled={!selectedDistrict}
                    >
                      <option value="">-- Chọn --</option>
                      {wards.map(w => <option key={w.code} value={w.name}>{w.name}</option>)}
                    </select>
                  </div>
                </div>

                <div>
                  <label className="label">Số nhà, tên đường *</label>
                  <input
                    type="text"
                    value={street}
                    onChange={e => setStreet(e.target.value)}
                    className="input"
                    placeholder="VD: Số 1 ngõ 2, đường ABC..."
                    required
                  />
                </div>

                <div>
                  <label className="label">Ghi chú cho shipper (Tùy chọn)</label>
                  <input
                    type="text"
                    value={note}
                    onChange={e => setNote(e.target.value)}
                    className="input"
                    placeholder="VD: Gọi trước khi giao, giao buổi chiều..."
                  />
                </div>
              </div>
          </div>

          {/* Phương thức thanh toán */}
          <div className="card">
            <h2 className="text-lg mb-4 flex items-center gap-2.5">
              <CreditCard className="w-5 h-5 text-zinc-500" /> Phương thức thanh toán
            </h2>
            <div className="space-y-3">
              {[
                { value: 'VNPAY', label: 'Thanh toán VNPAY', desc: 'Chuyển sang cổng VNPay để trả bằng thẻ hoặc QR', icon: CreditCard },
                { value: 'COD', label: 'Thanh toán khi nhận hàng (COD)', desc: 'Trả tiền mặt khi nhận hàng', icon: Banknote },
              ].map(opt => (
                <label
                  key={opt.value}
                  className={`flex items-center gap-4 p-4 border rounded-xl cursor-pointer transition-colors ${
                    paymentMethod === opt.value ? 'border-zinc-950 ring-1 ring-zinc-950' : 'border-zinc-300 hover:border-zinc-500'
                  }`}
                >
                  <input
                    type="radio"
                    name="payment"
                    value={opt.value}
                    checked={paymentMethod === opt.value}
                    onChange={() => setPaymentMethod(opt.value)}
                    className="w-4 h-4 accent-brand-600"
                  />
                  <opt.icon className="w-6 h-6 text-zinc-600 flex-shrink-0" strokeWidth={1.75} />
                  <div>
                    <p className="font-semibold text-zinc-800">{opt.label}</p>
                    <p className="text-sm text-zinc-500">{opt.desc}</p>
                  </div>
                </label>
              ))}
            </div>
          </div>

          {/* Mã giảm giá */}
          <div className="card">
            <h2 className="text-lg mb-4 flex items-center gap-2.5">
              <Tag className="w-5 h-5 text-zinc-500" /> Mã giảm giá
            </h2>
            <div className="flex gap-3">
              <input
                type="text"
                value={couponCode}
                onChange={e => setCouponCode(e.target.value.toUpperCase())}
                onKeyDown={e => { if (e.key === 'Enter') { e.preventDefault(); handleApplyCoupon(); } }}
                className="input flex-1 min-w-0"
                placeholder="Nhập mã giảm giá hoặc mã freeship"
              />
              <button
                type="button"
                onClick={handleApplyCoupon}
                disabled={applyingCoupon}
                className="btn-primary"
              >
                {applyingCoupon ? '...' : 'Áp dụng'}
              </button>
            </div>
            <p className="text-xs text-zinc-500 mt-2">Mỗi đơn dùng được một mã giảm giá và một mã miễn phí vận chuyển.</p>
            {vouchers.length > 0 && (
              <div className="mt-4 space-y-2 max-h-72 overflow-y-auto p-0.5">
                {vouchers.map(v => {
                  const slot = v.type === 'FREE_SHIPPING' ? 'shipping' : 'discount';
                  const selected = codes[slot] === v.code;
                  return (
                    <div key={v.id} className={`flex items-center justify-between gap-3 p-3 border rounded-xl ${selected ? 'border-zinc-950 ring-1 ring-zinc-950' : 'border-zinc-200'} ${v.usable ? '' : 'opacity-60'}`}>
                      <div className="text-sm">
                        <p className="font-semibold text-zinc-800">
                          {v.code}: {describeCoupon(v)}
                        </p>
                        <p className="text-xs text-zinc-500">
                          {v.usable ? (v.discount > 0 ? `Tiết kiệm ${money(v.discount)}` : 'Chọn địa chỉ để tính giảm phí ship') : v.reason}
                        </p>
                      </div>
                      <button
                        type="button"
                        disabled={!v.usable && !selected}
                        onClick={() => selectCode(selected ? '' : v.code, v.type)}
                        className="text-sm font-semibold underline underline-offset-4 disabled:no-underline disabled:text-zinc-400 whitespace-nowrap"
                      >
                        {selected ? 'Bỏ chọn' : 'Chọn'}
                      </button>
                    </div>
                  );
                })}
              </div>
            )}
          </div>

          <button
            type="submit"
            disabled={loading || !hasItems || !quote}
            className="btn-accent w-full !py-3.5 !text-base"
          >
            {loading ? 'Đang xử lý...' : paymentMethod === 'VNPAY' ? 'Đặt hàng và thanh toán VNPay' : 'Đặt hàng'}
          </button>
        </form>

        {/* Order Summary - cột phải */}
        <div className="min-w-0 lg:sticky lg:top-24">
          <div className="bg-zinc-50 rounded-xl p-5 sm:p-6">
            <h2 className="text-lg mb-5">Tóm tắt đơn hàng</h2>

            {quoteError && <p className="text-red-600 text-sm bg-red-50 rounded-lg p-3 mb-4">{quoteError}</p>}
            {!quote ? (
              !quoteError && <p className="text-zinc-400 py-4 text-center">{cartLoading || hasItems ? 'Đang tính giá...' : 'Không có sản phẩm'}</p>
            ) : (
              <>
                <div className="space-y-3 mb-4">
                  {quote.items.map((item, idx) => (
                    <div key={idx} className="flex gap-3 pb-4 border-b border-zinc-200 last:border-0 last:pb-0">
                      <img src={item.imageUrl} alt={item.name} className="w-16 h-16 object-cover rounded-lg bg-zinc-200" />
                      <div className="flex-1">
                        <h4 className="font-semibold text-sm text-zinc-800 line-clamp-2">{item.name}</h4>
                        <p className="text-xs text-zinc-500 mt-1">{[item.color, item.size].filter(Boolean).join(', ')}</p>
                        {item.isFlashSale && <span className="inline-block text-xs font-semibold bg-zinc-950 text-white px-1.5 py-0.5 rounded-md">Flash sale</span>}
                        {item.note && <p className="text-xs text-orange-600">{item.note}</p>}
                        <div className="flex justify-between items-end mt-1">
                          <span className="text-sm font-bold text-zinc-800">
                            {money(item.price)}
                            {item.regularPrice > item.price && <span className="ml-1 text-xs font-normal text-zinc-400 line-through">{money(item.regularPrice)}</span>}
                          </span>
                          <span className="text-xs font-semibold text-zinc-600">x{item.quantity}</span>
                        </div>
                      </div>
                    </div>
                  ))}
                </div>

                <div className="border-t border-zinc-200 pt-4 space-y-3 text-sm text-zinc-600">
                  <div className="flex justify-between">
                    <span>Tạm tính</span>
                    <span className="font-semibold text-zinc-800">{money(quote.subtotal)}</span>
                  </div>
                  {quote.discount > 0 && (
                    <div className="flex justify-between text-green-700">
                      <span>Mã giảm giá ({codes.discount})</span>
                      <span>-{money(quote.discount)}</span>
                    </div>
                  )}
                  <div className="flex justify-between">
                    <span>Phí vận chuyển</span>
                    <span className="font-semibold text-zinc-800">{quote.shippingFee === null ? 'Chọn địa chỉ' : money(quote.shippingFee)}</span>
                  </div>
                  {quote.shippingDiscount > 0 && (
                    <div className="flex justify-between text-green-700">
                      <span>Giảm phí ship ({codes.shipping})</span>
                      <span>-{money(quote.shippingDiscount)}</span>
                    </div>
                  )}
                  <div className="flex justify-between font-bold items-baseline text-base border-t border-zinc-200 pt-4 text-zinc-950">
                    <span>Tổng cộng</span>
                    <span className="text-xl">{money(quote.total)}</span>
                  </div>
                </div>
              </>
            )}
          </div>
        </div>
      </div>
    </div>
  );
};

export default Checkout;
