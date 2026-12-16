import { useState, useEffect, useCallback } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { Trash2, Plus, Minus, ShoppingCart } from 'lucide-react';
import { toast } from 'react-toastify';
import cartService from '../services/cart.service';
import { useAuth } from '../context/AuthContext';
import { useCart } from '../context/CartContext';
import EmptyState from '../components/EmptyState';
import { errorMessage, money } from '../utils/order';

const Cart = () => {
  const [cartItems, setCartItems] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [selectedItemIds, setSelectedItemIds] = useState([]);
  const navigate = useNavigate();

  const { token } = useAuth();
  const { fetchCartCount } = useCart();

  const fetchCart = useCallback(async () => {
    if (!token) {
      toast.warning('Bạn cần đăng nhập để xem giỏ hàng!');
      navigate('/login');
      return;
    }

    try {
      setLoading(true);
      const data = await cartService.getCart();
      setCartItems(data);
    } catch (err) {
      setError('Lỗi tải giỏ hàng.');
      console.error(err);
    } finally {
      setLoading(false);
    }
  }, [token, navigate]);

  useEffect(() => {
    fetchCart();
  }, [fetchCart]);

  const handleUpdateQuantity = async (cartItemId, newQuantity) => {
    if (newQuantity < 1) return;
    try {
      await cartService.updateCartItem(cartItemId, newQuantity);
      setCartItems(await cartService.getCart()); // giá flash sale phụ thuộc số lượng nên lấy lại từ server
      fetchCartCount(); // Đồng bộ lại số lượng Header
    } catch (err) {
      toast.error(errorMessage(err, 'Lỗi khi cập nhật số lượng'));
      console.error(err);
    }
  };

  const handleRemoveItem = async (cartItemId) => {
    try {
      await cartService.removeCartItem(cartItemId);
      setCartItems((prevItems) => prevItems.filter(item => item.id !== cartItemId));
      setSelectedItemIds((prev) => prev.filter(id => id !== cartItemId));
      fetchCartCount(); // Đồng bộ lại số lượng Header
      toast.success('Đã xóa sản phẩm khỏi giỏ hàng');
    } catch (err) {
      toast.error('Lỗi khi xóa sản phẩm');
      console.error(err);
    }
  };

  const calculateTotal = () => {
    return cartItems
      .filter(item => selectedItemIds.includes(item.id))
      .reduce((total, item) => {
          // Server đã tính giá mới nhất (phân loại, khuyến mãi, flash sale)
          return total + (item.price || 0) * item.quantity;
      }, 0);
  };

  const handleSelectItem = (id) => {
    setSelectedItemIds(prev =>
      prev.includes(id) ? prev.filter(itemId => itemId !== id) : [...prev, id]
    );
  };

  const handeSelectAll = () => {
    if (selectedItemIds.length === cartItems.length) {
      setSelectedItemIds([]);
    } else {
      setSelectedItemIds(cartItems.map(item => item.id));
    }
  };

  const handleCheckout = () => {
    if (selectedItemIds.length === 0) {
      toast.warning('Vui lòng chọn ít nhất 1 sản phẩm để thanh toán!');
      return;
    }
    const unavailable = cartItems.find(item => selectedItemIds.includes(item.id) && !item.available);
    if (unavailable) {
      toast.warning(`${unavailable.product?.name} không đủ hàng, vui lòng giảm số lượng hoặc bỏ chọn`);
      return;
    }
    navigate('/checkout', { state: { selectedItems: selectedItemIds } });
  };

  if (loading) return (
    <div className="space-y-4">
      <div className="h-12 w-56 skeleton" />
      {[1, 2, 3].map(i => <div key={i} className="h-32 skeleton" />)}
    </div>
  );

  return (
    <div>
      <h1 className="page-title mb-8">Giỏ hàng</h1>

      {error && <p className="text-red-700 text-sm bg-red-50 rounded-lg p-3 mb-6">{error}</p>}

      {cartItems.length === 0 ? (
        <EmptyState icon={ShoppingCart} title="Giỏ hàng đang trống" action={<Link to="/" className="btn-primary">Xem sản phẩm</Link>}>
          Thêm sản phẩm bạn thích để đặt hàng cùng lúc.
        </EmptyState>
      ) : (
        <div className="grid grid-cols-1 lg:grid-cols-[1fr_360px] gap-8 lg:gap-12 items-start">
          {/* Cột Trái: Danh sách sản phẩm */}
          <div>
            <label className="flex items-center gap-3 pb-4 border-b border-zinc-200 text-sm font-medium">
              <input
                type="checkbox"
                checked={selectedItemIds.length === cartItems.length && cartItems.length > 0}
                onChange={handeSelectAll}
                className="w-5 h-5"
              />
              Chọn tất cả ({cartItems.length} sản phẩm)
            </label>

            <ul className="divide-y divide-zinc-200">
              {cartItems.map((item) => (
                <li key={item.id} className="flex items-start gap-3 sm:gap-5 py-5">
                  <input
                    type="checkbox"
                    checked={selectedItemIds.includes(item.id)}
                    onChange={() => handleSelectItem(item.id)}
                    aria-label={`Chọn ${item.product?.name}`}
                    className="w-5 h-5 mt-8 sm:mt-10 cursor-pointer flex-shrink-0"
                  />
                  <Link to={`/product/${item.productId || item.product?.id}`} className="w-20 h-20 sm:w-28 sm:h-28 bg-zinc-100 rounded-lg flex-shrink-0 overflow-hidden">
                    <img src={item.product?.imageUrl} alt={item.product?.name} className={`w-full h-full object-cover ${item.available ? '' : 'opacity-50'}`} />
                  </Link>

                  <div className="flex-1 min-w-0">
                    <div className="flex items-start justify-between gap-3">
                      <h2 className="text-[15px] !font-medium leading-snug line-clamp-2">{item.product?.name}</h2>
                      <button
                        onClick={() => handleRemoveItem(item.id)}
                        aria-label={`Xóa ${item.product?.name}`}
                        title="Xóa sản phẩm"
                        className="-mt-1.5 -mr-1.5 p-1.5 rounded-lg text-zinc-500 hover:text-red-600 hover:bg-red-50 flex-shrink-0"
                      >
                        <Trash2 className="w-5 h-5" />
                      </button>
                    </div>
                    {(item.color || item.size) && (
                      <p className="text-sm text-zinc-500 mt-1">{[item.color, item.size].filter(Boolean).join(', ')}</p>
                    )}
                    {item.isFlashSale && <span className="inline-block mt-1.5 text-xs font-semibold bg-zinc-950 text-white px-2 py-0.5 rounded-md">Flash sale</span>}
                    {item.note && <p className="text-xs text-amber-700 mt-1">{item.note}</p>}
                    {!item.available && (
                      <p className="text-xs text-red-600 font-semibold mt-1">
                        {item.availableStock > 0 ? `Chỉ còn ${item.availableStock} sản phẩm` : 'Hết hàng hoặc ngừng bán'}
                      </p>
                    )}

                    <div className="mt-3 flex flex-wrap items-center justify-between gap-3">
                      <div className="flex items-center border border-zinc-300 rounded-lg">
                        <button onClick={() => handleUpdateQuantity(item.id, item.quantity - 1)} disabled={item.quantity <= 1} aria-label="Giảm số lượng" className="w-9 h-9 flex items-center justify-center hover:bg-zinc-100 rounded-l-lg disabled:text-zinc-300">
                          <Minus className="w-4 h-4" />
                        </button>
                        <span className="w-9 text-center text-sm font-medium tabular-nums">{item.quantity}</span>
                        <button onClick={() => handleUpdateQuantity(item.id, item.quantity + 1)} aria-label="Tăng số lượng" className="w-9 h-9 flex items-center justify-center hover:bg-zinc-100 rounded-r-lg">
                          <Plus className="w-4 h-4" />
                        </button>
                      </div>
                      <p className="flex flex-wrap items-baseline gap-x-2">
                        {item.regularPrice > item.price && (
                          <span className="text-sm text-zinc-500 line-through">{money(item.regularPrice)}</span>
                        )}
                        <span className={`font-semibold ${item.regularPrice > item.price ? 'text-track-600' : ''}`}>{money(item.price)}</span>
                      </p>
                    </div>
                  </div>
                </li>
              ))}
            </ul>
          </div>

          {/* Cột Phải: Tổng thanh toán */}
          <aside className="bg-zinc-50 rounded-xl p-6 lg:sticky lg:top-24">
            <h2 className="text-lg mb-5">Tóm tắt đơn hàng</h2>
            <dl className="space-y-3 text-sm">
              <div className="flex justify-between gap-4">
                <dt className="text-zinc-600">Tạm tính ({selectedItemIds.length} sản phẩm)</dt>
                <dd className="font-medium">{money(calculateTotal())}</dd>
              </div>
              <div className="flex justify-between gap-4">
                <dt className="text-zinc-600">Phí giao hàng</dt>
                <dd className="text-zinc-600">Tính ở bước sau</dd>
              </div>
              <div className="flex justify-between gap-4 items-baseline pt-4 border-t border-zinc-200 font-semibold">
                <dt className="text-base">Tổng cộng</dt>
                <dd className="text-xl">{money(calculateTotal())}</dd>
              </div>
            </dl>
            <button onClick={handleCheckout} className="btn-accent w-full mt-6 !py-3.5 !text-base">
              Thanh toán
            </button>
            {selectedItemIds.length === 0 && <p className="mt-3 text-xs text-zinc-600 text-center">Chọn sản phẩm bạn muốn đặt</p>}
          </aside>
        </div>
      )}
    </div>
  );
};

export default Cart;
