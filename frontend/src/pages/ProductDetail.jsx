import { useState, useEffect } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import { toast } from 'react-toastify';
import { ShoppingCart, ArrowLeft, MessageCircle, Star, CheckCheck, ThumbsUp, Minus, Plus, PackageX } from 'lucide-react';
import { Helmet } from 'react-helmet-async';
import productService from '../services/product.service';
import cartService from '../services/cart.service';
import { useAuth } from '../context/AuthContext';
import { useCart } from '../context/CartContext';
import Countdown from '../components/Countdown';
import ProductCard from '../components/ProductCard';
import EmptyState from '../components/EmptyState';
import { errorMessage, money, parseImages } from '../utils/order';

const ProductDetail = () => {
  const { id } = useParams();
  const navigate = useNavigate();
  const [product, setProduct] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [quantity, setQuantity] = useState(1);
  const [addingToCart, setAddingToCart] = useState(false);
  const [activeImage, setActiveImage] = useState('');

  const [parsedVariations, setParsedVariations] = useState([]);
  const [selectedColor, setSelectedColor] = useState('');
  const [selectedSize, setSelectedSize] = useState('');

  const [averageRating, setAverageRating] = useState(0);
  const [totalSold, setTotalSold] = useState(0);
  const [reviews, setReviews] = useState([]);
  const [reviewFilter, setReviewFilter] = useState('ALL');

  const { token } = useAuth();
  const { fetchCartCount } = useCart();

  const [similarProducts, setSimilarProducts] = useState([]);

  useEffect(() => {
    window.scrollTo(0, 0); // Cuộn lên đầu trang khi đổi sản phẩm
    const fetchData = async () => {
      try {
        setLoading(true);
        const [detail, stats, reviewList, similar] = await Promise.all([
          productService.getProductDetail(id),
          productService.getProductReviewStats(id),
          productService.getProductReviews(id),
          productService.getSimilarProducts(id).catch(() => []) 
        ]);
        setProduct(detail);
        setAverageRating(stats?.averageRating || 0);
        setTotalSold(stats?.totalSold || detail?.totalSold || 0);
        setReviews(reviewList || []);
        setSimilarProducts(similar || []);
        setActiveImage(detail.imageUrl || '');

        let vars = [];
        try {
            vars = JSON.parse(detail.variations || '[]');
        } catch(e) {}
        setParsedVariations(vars);

        if (vars.length > 0) {
            setSelectedColor(vars[0].color);
            setSelectedSize(vars[0].size);
        }
      } catch (err) {
        setError('Không thể tải thông tin sản phẩm.');
        console.error(err);
      } finally {
        setLoading(false);
      }
    };
    fetchData();
  }, [id]);

  const handleAddToCart = async () => {
    if (!token) {
      toast.warning('Vui lòng đăng nhập!');
      navigate('/login');
      return null;
    }

    if (parsedVariations.length > 0 && (!selectedColor || !selectedSize)) {
        toast.warning('Vui lòng chọn Màu sắc và Kích thước!');
        document.getElementById('variation-panel')?.scrollIntoView({ behavior: 'smooth', block: 'center' });
        document.getElementById('variation-panel')?.classList.add('ring-2', 'ring-red-500', 'ring-offset-4', 'rounded-lg');
        setTimeout(() => document.getElementById('variation-panel')?.classList.remove('ring-2', 'ring-red-500', 'ring-offset-4', 'rounded-lg'), 1500);
        return null;
    }

    try {
      setAddingToCart(true);
      const payload = {
          productId: product.id,
          quantity,
          color: selectedColor,
          size: selectedSize,
          price: currentSalePrice || currentPrice
      };
      const addedItem = await cartService.addToCart(payload);
      toast.success('Đã thêm sản phẩm vào giỏ hàng!');
      fetchCartCount();
      return addedItem;
    } catch (err) {
      toast.error(errorMessage(err, 'Có lỗi xảy ra khi thêm vào giỏ hàng.'));
      console.error(err);
      return null;
    } finally {
      setAddingToCart(false);
    }
  };

  const handleLikeReview = async (reviewId) => {
    if (!token) {
      toast.warning('Vui lòng đăng nhập để thích đánh giá!');
      return;
    }
    try {
      const { default: api } = await import('../services/api');
      const res = await api.put(`/reviews/${reviewId}/like`);
      setReviews(prev => prev.map(r => r.id === reviewId ? { ...r, likes: res.data.likes } : r));
    } catch (err) {
      console.error(err);
      toast.error('Có lỗi xảy ra khi thích đánh giá');
    }
  };

  const handleBuyNow = async () => {
    if (!token) {
      toast.warning('Vui lòng đăng nhập!');
      navigate('/login');
      return;
    }

    if (parsedVariations.length > 0 && (!selectedColor || !selectedSize)) {
        toast.warning('Vui lòng chọn Màu sắc và Kích thước!');
        document.getElementById('variation-panel')?.scrollIntoView({ behavior: 'smooth', block: 'center' });
        document.getElementById('variation-panel')?.classList.add('ring-2', 'ring-red-500', 'ring-offset-4', 'rounded-lg');
        setTimeout(() => document.getElementById('variation-panel')?.classList.remove('ring-2', 'ring-red-500', 'ring-offset-4', 'rounded-lg'), 1500);
        return;
    }

    // Direct object to bypass cart
    const directItem = {
      productId: product.id,
      product: product, // for UI inside checkout
      quantity: quantity,
      color: selectedColor,
      size: selectedSize,
      price: currentSalePrice || currentPrice
    };

    navigate('/checkout', { state: { directItems: [directItem] } });
  };

  const handleChat = () => {
    if (!token) {
      toast.warning('Vui lòng đăng nhập!');
      navigate('/login');
      return;
    }
    navigate('/chat', { state: { productId: product.id, productName: product.name, productLink: window.location.href } });
  };

  // Determine current stock based on selection
  let currentStock = product?.stock || 0;
  let currentPrice = product?.price || 0;
  let currentSalePrice = product?.salePrice || null;

  if (parsedVariations.length > 0) {
      if (selectedColor && selectedSize) {
          const selectedVar = parsedVariations.find(v => v.color === selectedColor && v.size === selectedSize);
          currentStock = selectedVar ? (parseInt(selectedVar.stock) || 0) : 0;
          if (selectedVar && selectedVar.price) {
              const varPrice = parseInt(selectedVar.price);
              if (varPrice !== product?.price) {
                  currentPrice = varPrice;
                  currentSalePrice = null; // Variation overrides only if price is different
              }
          }
      } else {
          // If variations exist but not fully selected, allow clicking the button to trigger warning
          currentStock = product?.stock || 999;
      }
  }

  // Flash sale áp cho mọi phân loại nếu rẻ hơn giá đang bán (cùng quy tắc với server)
  const flashSale = product?.flashSale;
  const flashActive = flashSale && flashSale.remaining > 0 && flashSale.price <= (currentSalePrice || currentPrice);
  if (flashActive) currentSalePrice = flashSale.price;

  const increaseQty = () => setQuantity(prev => (prev < currentStock ? prev + 1 : prev));
  const decreaseQty = () => setQuantity(prev => (prev > 1 ? prev - 1 : 1));

  // Extract unique colors and sizes
  const availableColors = [...new Set(parsedVariations.map(v => v.color))].filter(Boolean);
  const availableSizes = [...new Set(parsedVariations.map(v => v.size))].filter(Boolean);

  const renderStars = (value, size = 'w-4 h-4') => {
    const rounded = Math.round(value);
    return (
      <div className="flex text-amber-500" role="img" aria-label={`${rounded} trên 5 sao`}>
        {[...Array(5)].map((_, i) => (
          <Star key={i} className={`${size} ${i < rounded ? 'fill-current' : 'text-zinc-300'}`} />
        ))}
      </div>
    );
  };

  const maskEmail = (email = '') => {
    const [name] = email.split('@');
    if (name.length <= 2) return email;
    return name.slice(0, 2) + '***@' + '***';
  };

  if (loading) return (
    <div className="grid md:grid-cols-2 gap-8 lg:gap-14">
      <div className="aspect-square skeleton" />
      <div className="space-y-4">
        <div className="h-10 w-3/4 skeleton" />
        <div className="h-5 w-1/2 skeleton" />
        <div className="h-9 w-1/3 skeleton" />
        <div className="h-32 skeleton" />
      </div>
    </div>
  );
  if (error) return (
    <EmptyState icon={PackageX} title={error} action={<button onClick={() => navigate('/')} className="btn-primary">Xem sản phẩm khác</button>} />
  );
  if (!product) return null;

  const images = [...new Set([product.imageUrl, ...(product.imageUrls || [])])].filter(Boolean);
  const percent = currentSalePrice ? Math.round((1 - currentSalePrice / currentPrice) * 100) : 0;
  const outOfStock = currentStock === 0;
  const filteredReviews = reviews.filter(r => reviewFilter === 'ALL' || r.rating === reviewFilter);
  const optionClass = (active) => `min-w-12 px-4 py-2.5 rounded-lg border text-sm font-medium transition-colors ${
    active ? 'border-zinc-950 bg-zinc-950 text-white' : 'border-zinc-300 bg-white text-zinc-800 hover:border-zinc-950'
  }`;

  return (
    <div>
      <Helmet>
        <title>{product.name} | S-Mart</title>
        <meta name="description" content={product.description || `Mua ${product.name} tại S-Mart.`} />
        <meta property="og:title" content={product.name} />
        <meta property="og:description" content={product.description || `Mua ${product.name} tại S-Mart.`} />
        <meta property="og:image" content={product.imageUrl} />
        <meta name="twitter:card" content="summary_large_image" />
      </Helmet>

      <button onClick={() => navigate(-1)} className="inline-flex items-center gap-1.5 text-sm text-zinc-600 hover:text-zinc-950 mb-5">
        <ArrowLeft className="w-4 h-4" /> Quay lại
      </button>

      <div className="grid md:grid-cols-2 gap-8 lg:gap-14 items-start">
        {/* Ảnh sản phẩm */}
        <div className="md:sticky md:top-24 min-w-0">
          <div className="aspect-square rounded-xl overflow-hidden bg-zinc-100 flex items-center justify-center">
            {activeImage
              ? <img src={activeImage} alt={product.name} className="w-full h-full object-contain" />
              : <span className="text-sm text-zinc-500">Chưa có hình ảnh</span>}
          </div>

          {images.length > 1 && (
            <div className="mt-3 flex gap-3 overflow-x-auto p-0.5">
              {images.map((img, idx) => (
                <button
                  key={img}
                  type="button"
                  onClick={() => setActiveImage(img)}
                  aria-label={`Xem ảnh ${idx + 1}`}
                  className={`w-20 h-20 flex-shrink-0 rounded-lg overflow-hidden bg-zinc-100 border-2 transition-colors ${activeImage === img ? 'border-zinc-950' : 'border-transparent hover:border-zinc-300'}`}
                >
                  <img src={img} alt="" className="w-full h-full object-cover" />
                </button>
              ))}
            </div>
          )}
        </div>

        {/* Thông tin & mua hàng */}
        <div className="min-w-0">
          {(product.brand || product.category?.name) && (
            <p className="text-sm text-zinc-500 mb-2">{[product.brand, product.category?.name].filter(Boolean).join(' · ')}</p>
          )}
          <h1 className="font-display text-4xl sm:text-5xl !leading-none text-zinc-950">{product.name}</h1>

          <div className="mt-4 flex items-center flex-wrap gap-x-4 gap-y-2 text-sm text-zinc-600">
            {reviews.length > 0 ? (
              <a href="#reviews" className="flex items-center gap-2 hover:text-zinc-950">
                {renderStars(averageRating)}
                <span className="font-medium text-zinc-900">{averageRating.toFixed(1)}</span>
                ({reviews.length} đánh giá)
              </a>
            ) : <span>Chưa có đánh giá</span>}
            <span>Đã bán {totalSold}</span>
          </div>

          <div className="mt-6 flex flex-wrap items-baseline gap-x-3 gap-y-1">
            <span className={`text-3xl font-bold ${currentSalePrice ? 'text-track-600' : 'text-zinc-950'}`}>{money(currentSalePrice || currentPrice)}</span>
            {currentSalePrice > 0 && (
              <>
                <span className="text-lg text-zinc-500 line-through">{money(currentPrice)}</span>
                {percent > 0 && <span className="text-sm font-semibold text-track-600">-{percent}%</span>}
              </>
            )}
          </div>

          {flashActive && (
            <div className="mt-4 bg-zinc-950 text-white rounded-xl px-4 py-3 flex flex-wrap items-center justify-between gap-x-6 gap-y-2 text-sm">
              <div>
                <p className="font-semibold">Flash sale</p>
                <p className="text-zinc-300">Còn {flashSale.remaining}/{flashSale.quantity} suất{flashSale.perUserLimit ? `, tối đa ${flashSale.perUserLimit} mỗi khách` : ''}</p>
              </div>
              <span className="flex items-center gap-2">Kết thúc sau <Countdown to={flashSale.endAt} onEnd={() => window.location.reload()} /></span>
            </div>
          )}

          {/* Chọn Màu Sắc & Kích Thước */}
          {parsedVariations.length > 0 && (
            <div id="variation-panel" className="mt-8 space-y-6">
              {availableColors.length > 0 && (
                <div>
                  <h2 className="text-sm text-zinc-600 !font-normal mb-2.5">Màu sắc: <span className="font-semibold text-zinc-950">{selectedColor}</span></h2>
                  <div className="flex flex-wrap gap-2">
                    {availableColors.map(color => (
                      <button
                        key={color}
                        onClick={() => {
                            setSelectedColor(color);
                            setQuantity(1);
                            // Auto select first available size for this color if current size is not available
                            const sizesForColor = parsedVariations.filter(v => v.color === color).map(v => v.size);
                            if (!sizesForColor.includes(selectedSize) && sizesForColor.length > 0) {
                                setSelectedSize(sizesForColor[0]);
                            }
                        }}
                        aria-pressed={selectedColor === color}
                        className={optionClass(selectedColor === color)}
                      >
                        {color}
                      </button>
                    ))}
                  </div>
                </div>
              )}

              {availableSizes.length > 0 && (
                <div>
                  <h2 className="text-sm text-zinc-600 !font-normal mb-2.5">Kích thước: <span className="font-semibold text-zinc-950">{selectedSize}</span></h2>
                  <div className="flex flex-wrap gap-2">
                    {availableSizes.map(size => {
                      const isAvailableForColor = parsedVariations.some(v => v.color === selectedColor && v.size === size && parseInt(v.stock) > 0);
                      return (
                        <button
                          key={size}
                          onClick={() => {
                              setSelectedSize(size);
                              setQuantity(1);
                          }}
                          disabled={!isAvailableForColor}
                          aria-pressed={selectedSize === size}
                          className={isAvailableForColor
                            ? optionClass(selectedSize === size)
                            : 'min-w-12 px-4 py-2.5 rounded-lg border border-zinc-200 bg-zinc-50 text-sm font-medium text-zinc-400 line-through cursor-not-allowed'}
                        >
                          {size}
                        </button>
                      );
                    })}
                  </div>
                </div>
              )}
            </div>
          )}

          <div className="mt-8 flex items-center gap-4">
            <div className="flex items-center border border-zinc-300 rounded-lg">
              <button onClick={decreaseQty} disabled={quantity <= 1} aria-label="Giảm số lượng" className="w-11 h-11 flex items-center justify-center hover:bg-zinc-100 rounded-l-lg disabled:text-zinc-300">
                <Minus className="w-4 h-4" />
              </button>
              <span className="w-10 text-center font-medium tabular-nums">{quantity}</span>
              <button onClick={increaseQty} disabled={quantity >= currentStock} aria-label="Tăng số lượng" className="w-11 h-11 flex items-center justify-center hover:bg-zinc-100 rounded-r-lg disabled:text-zinc-300">
                <Plus className="w-4 h-4" />
              </button>
            </div>
            <span className="text-sm text-zinc-600">{outOfStock ? 'Hết hàng' : `Còn ${currentStock} sản phẩm`}</span>
          </div>

          <div className="mt-6 grid sm:grid-cols-2 gap-3">
            <button onClick={handleBuyNow} disabled={addingToCart || outOfStock} className="btn-accent !py-3.5 !text-base sm:order-2">
              Mua ngay
            </button>
            <button onClick={handleAddToCart} disabled={addingToCart || outOfStock} className="btn-primary !py-3.5 !text-base sm:order-1">
              <ShoppingCart className="w-5 h-5" />
              {addingToCart ? 'Đang thêm...' : outOfStock ? 'Hết hàng' : 'Thêm vào giỏ'}
            </button>
            <button onClick={handleChat} className="btn-outline !py-3 sm:col-span-2 sm:order-3">
              <MessageCircle className="w-5 h-5" /> Hỏi cửa hàng về sản phẩm này
            </button>
          </div>

          <div className="mt-10 pt-8 border-t border-zinc-200">
            <h2 className="text-base mb-2">Mô tả sản phẩm</h2>
            <p className="text-[15px] text-zinc-700 leading-relaxed whitespace-pre-wrap">
              {product.description || 'Chưa có thông tin mô tả chi tiết cho sản phẩm này.'}
            </p>
          </div>
        </div>
      </div>

      {/* Đánh giá */}
      <section id="reviews" className="mt-16 pt-10 border-t border-zinc-200">
        <h2 className="section-title mb-6">Đánh giá</h2>

        {reviews.length === 0 ? (
          <p className="text-sm text-zinc-600">Chưa có đánh giá nào. Bạn có thể đánh giá sau khi nhận hàng, trong trang đơn mua.</p>
        ) : (
          <div className="grid lg:grid-cols-[240px_1fr] gap-8 lg:gap-14">
            <div>
              <p className="text-5xl font-bold">{averageRating.toFixed(1)}<span className="text-lg font-normal text-zinc-500"> / 5</span></p>
              <div className="mt-2">{renderStars(averageRating, 'w-5 h-5')}</div>
              <p className="mt-2 text-sm text-zinc-600">{reviews.length} đánh giá</p>
              <div className="mt-5 space-y-1">
                {['ALL', 5, 4, 3, 2, 1].map(value => {
                  const count = value === 'ALL' ? reviews.length : reviews.filter(r => r.rating === value).length;
                  return (
                    <button
                      key={value}
                      onClick={() => setReviewFilter(value)}
                      aria-pressed={reviewFilter === value}
                      className={`w-full flex items-center gap-3 px-2.5 py-1.5 -mx-2.5 rounded-lg text-sm transition-colors ${reviewFilter === value ? 'bg-zinc-100 font-semibold' : 'text-zinc-600 hover:bg-zinc-50'}`}
                    >
                      <span className="w-12 text-left">{value === 'ALL' ? 'Tất cả' : `${value} sao`}</span>
                      <span className="flex-1 h-1.5 rounded-full bg-zinc-200 overflow-hidden">
                        <span className="block h-full bg-amber-500" style={{ width: `${(count / reviews.length) * 100}%` }} />
                      </span>
                      <span className="w-6 text-right tabular-nums">{count}</span>
                    </button>
                  );
                })}
              </div>
            </div>

            <div className="divide-y divide-zinc-200">
              {filteredReviews.length === 0 && <p className="text-sm text-zinc-600">Không có đánh giá {reviewFilter} sao.</p>}
              {filteredReviews.map(review => (
                <article key={review.id} className="py-6 first:pt-0">
                  <div className="flex items-center gap-3">
                    <img
                      src={review.user?.avatarUrl || 'https://ui-avatars.com/api/?name=' + (review.user?.email || 'User') + '&background=e4e4e7&color=18181b'}
                      alt=""
                      className="w-10 h-10 rounded-full object-cover bg-zinc-100"
                    />
                    <div className="min-w-0">
                      <p className="text-sm font-semibold">{maskEmail(review.user?.email || 'Khách hàng')}</p>
                      <div className="flex flex-wrap items-center gap-x-2 text-xs text-zinc-500">
                        {renderStars(review.rating, 'w-3.5 h-3.5')}
                        {review.createdAt ? new Date(review.createdAt).toLocaleDateString('vi-VN') : ''}
                      </div>
                    </div>
                  </div>
                  <p className="mt-3 flex flex-wrap items-center gap-x-3 gap-y-1 text-xs text-zinc-600">
                    <span className="inline-flex items-center gap-1 text-green-700"><CheckCheck className="w-3.5 h-3.5" /> Đã mua hàng</span>
                    {review.variation}
                  </p>
                  <p className="mt-2 text-[15px] text-zinc-800 whitespace-pre-line leading-relaxed">{review.comment}</p>

                  {review.images && (
                    <div className="mt-3 flex flex-wrap gap-2">
                      {parseImages(review.images).map((img, idx) => (
                        <img key={idx} src={img} alt={`Ảnh khách chụp ${idx + 1}`} className="w-24 h-24 object-cover rounded-lg bg-zinc-100" onError={(e) => { e.target.style.display = 'none'; }} />
                      ))}
                    </div>
                  )}

                  <button onClick={() => handleLikeReview(review.id)} className="mt-3 inline-flex items-center gap-1.5 text-sm text-zinc-600 hover:text-zinc-950">
                    <ThumbsUp className="w-4 h-4" /> Hữu ích {review.likes > 0 ? `(${review.likes})` : ''}
                  </button>
                </article>
              ))}
            </div>
          </div>
        )}
      </section>

      {similarProducts.length > 0 && (
        <section className="mt-16 pt-10 border-t border-zinc-200">
          <h2 className="section-title mb-6">Sản phẩm tương tự</h2>
          <div className="grid grid-cols-2 md:grid-cols-3 lg:grid-cols-4 gap-x-4 gap-y-8 sm:gap-x-6">
            {similarProducts.map(sp => <ProductCard key={sp.id} product={{ ...sp, similarity: null }} />)}
          </div>
        </section>
      )}
    </div>
  );
};

export default ProductDetail;
