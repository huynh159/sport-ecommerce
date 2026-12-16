import { useState, useEffect, useCallback } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { Search, ChevronLeft, ChevronRight, Sparkles, CreditCard, RotateCcw, MessageCircle, WifiOff } from 'lucide-react';
import productService from '../services/product.service';
import FlashSaleSection from '../components/FlashSaleSection';
import ProductCard, { ProductGridSkeleton } from '../components/ProductCard';
import EmptyState from '../components/EmptyState';

const GRID = 'grid grid-cols-2 md:grid-cols-3 lg:grid-cols-4 gap-x-4 gap-y-8 sm:gap-x-6 sm:gap-y-10';

const SERVICES = [
  { icon: CreditCard, title: 'Thanh toán linh hoạt', text: 'VNPay hoặc tiền mặt khi nhận hàng' },
  { icon: RotateCcw, title: 'Trả hàng, hoàn tiền', text: 'Gửi yêu cầu ngay trong trang đơn mua' },
  { icon: MessageCircle, title: 'Chat với cửa hàng', text: 'Hỏi size, tồn kho trước khi đặt' },
];

const Home = () => {
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const urlSearch = searchParams.get('search') || '';
  const [products, setProducts] = useState([]);
  const [pinnedProducts, setPinnedProducts] = useState([]);
  const [categories, setCategories] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [search, setSearch] = useState(urlSearch);
  const [searchInput, setSearchInput] = useState(urlSearch);
  const [selectedCategory, setSelectedCategory] = useState(null);
  const [currentPage, setCurrentPage] = useState(0);
  const [totalPages, setTotalPages] = useState(1);
  const [totalElements, setTotalElements] = useState(0);
  const [aiMode, setAiMode] = useState(false);
  const [, setSearchMeta] = useState(null);
  const PAGE_SIZE = 12;

  useEffect(() => {
    productService.getCategories()
      .then(data => setCategories(Array.isArray(data) ? data : []))
      .catch(() => setCategories([]));
      
    productService.getPinnedProducts()
      .then(data => setPinnedProducts(Array.isArray(data) ? data : []))
      .catch(console.error);
  }, []);

  useEffect(() => {
    setSearch(urlSearch);
    setSearchInput(urlSearch);
    setCurrentPage(0);
  }, [urlSearch]);

  useEffect(() => {
    if (aiMode) return;
    const timer = setTimeout(() => {
      if (search !== searchInput) {
        setSearch(searchInput);
        setCurrentPage(0);
      }
    }, 500);
    return () => clearTimeout(timer);
  }, [searchInput, search, aiMode]);

  useEffect(() => {
    if (aiMode && search) return;
    const fetchProducts = async () => {
      try {
        setLoading(true);
        setError(null);
        setSearchMeta(null);
        const data = await productService.getProducts(currentPage, PAGE_SIZE, search, selectedCategory);
        setProducts(data.content || data);
        setTotalPages(data.totalPages || 1);
        setTotalElements(data.totalElements || 0);
      } catch (err) {
        setError('Lỗi khi tải dữ liệu sản phẩm!');
        console.error(err);
      } finally {
        setLoading(false);
      }
    };
    fetchProducts();
  }, [search, selectedCategory, currentPage, aiMode]);

  const handleAISearch = useCallback(async (queryText) => {
    if (!queryText || queryText.trim().length === 0) return;
    try {
      setLoading(true);
      setError(null);
      setSearchMeta(null);
      const data = await productService.searchByAI(queryText.trim());
      setProducts(data.content || []);
      setTotalPages(data.totalPages || 1);
      setTotalElements(data.totalElements || 0);
      setSearchMeta(data.searchMeta || null);
    } catch (err) {
      setError('AI Search thất bại. Vui lòng thử lại.');
      console.error('AI Search error:', err);
    } finally {
      setLoading(false);
    }
  }, []);

  const handleSearch = (e) => {
    e.preventDefault();
    const trimmed = searchInput.trim();
    if (aiMode && trimmed) {
      setSearch(trimmed);
      setCurrentPage(0);
      handleAISearch(trimmed);
    } else {
      setSearch(trimmed);
      setCurrentPage(0);
    }
  };

  const handleCategoryClick = (catId) => {
    setSelectedCategory(catId === selectedCategory ? null : catId);
    setCurrentPage(0);
    if (aiMode) {
      setAiMode(false);
      setSearchMeta(null);
    }
  };

  const browsing = Boolean(search || selectedCategory || aiMode);
  const activeCategory = categories.find(c => c.id === selectedCategory);
  const heading = activeCategory?.name || (search ? `Kết quả cho “${search}”` : 'Tất cả sản phẩm');

  const changePage = (page) => {
    setCurrentPage(page);
    document.getElementById('products')?.scrollIntoView();
  };

  const clearFilters = () => {
    setAiMode(false);
    setSelectedCategory(null);
    setSearchInput('');
    setSearch('');
    setCurrentPage(0);
    if (urlSearch) navigate('/');
  };

  const tabClass = (active) => `px-4 py-2 rounded-lg whitespace-nowrap text-sm font-medium border transition-colors ${
    active ? 'bg-zinc-950 border-zinc-950 text-white' : 'bg-white border-zinc-300 text-zinc-700 hover:border-zinc-950'
  }`;

  return (
    <div className="space-y-14 lg:space-y-20 pb-8">
      {!browsing && (
        <div>
          <section className="full-bleed relative -mt-8 lg:-mt-10 bg-zinc-950 overflow-hidden">
            <img
              src="https://images.unsplash.com/photo-1517836357463-d25dfeac3438?q=80&w=2070&auto=format&fit=crop"
              alt="Vận động viên nâng tạ trong phòng tập"
              fetchPriority="high"
              className="absolute inset-0 w-full h-full object-cover object-[70%_30%]"
            />
            <div className="absolute inset-0 bg-gradient-to-r from-zinc-950/95 via-zinc-950/65 to-zinc-950/10" />
            <div className="relative max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 min-h-[440px] lg:min-h-[540px] flex flex-col justify-end pb-12 pt-24 lg:pb-16">
              <h1 className="font-display text-6xl sm:text-7xl lg:text-8xl !leading-none text-white max-w-2xl">
                Đồ thể thao cho mọi buổi tập
              </h1>
              <p className="mt-7 text-base sm:text-lg text-zinc-200 max-w-md">
                Giày, quần áo và dụng cụ cho chạy bộ, gym, leo núi, đạp xe và nhiều môn khác.
              </p>
              <div className="mt-8 flex flex-wrap gap-3">
                <a href="#products" className="btn-accent !px-7 !py-3.5 !text-base">Xem sản phẩm</a>
                <Link to="/vouchers" className="btn-outline !px-7 !py-3.5 !text-base !bg-transparent !text-white !border-white/50 hover:!border-white">
                  Lấy voucher
                </Link>
              </div>
            </div>
          </section>

          <div className="full-bleed border-b border-zinc-200">
            <ul className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-6 grid sm:grid-cols-3 gap-5">
              {SERVICES.map(service => (
                <li key={service.title} className="flex items-start gap-3">
                  <service.icon className="w-6 h-6 text-track-600 flex-shrink-0" strokeWidth={1.75} />
                  <div className="text-sm">
                    <p className="font-semibold text-zinc-900">{service.title}</p>
                    <p className="text-zinc-500">{service.text}</p>
                  </div>
                </li>
              ))}
            </ul>
          </div>
        </div>
      )}

      {!browsing && <FlashSaleSection />}

      {!browsing && pinnedProducts.length > 0 && (
        <section>
          <h2 className="section-title mb-6">Sản phẩm nổi bật</h2>
          <div className={GRID}>
            {pinnedProducts.map(product => <ProductCard key={product.id} product={product} />)}
          </div>
        </section>
      )}

      <section id="products">
        <div className="flex flex-col md:flex-row md:items-end justify-between gap-4 mb-5">
          <div>
            <h2 className="section-title">{heading}</h2>
            {!loading && totalElements > 0 && <p className="mt-2 text-sm text-zinc-500">{totalElements} sản phẩm</p>}
          </div>

          <form onSubmit={handleSearch} className="flex gap-2 w-full md:max-w-md">
            <div className="relative flex-1 min-w-0">
              <span className="absolute inset-y-0 left-3.5 flex items-center pointer-events-none text-zinc-500">
                {aiMode ? <Sparkles className="w-4 h-4" /> : <Search className="w-4 h-4" />}
              </span>
              <input
                type="text"
                value={searchInput}
                onChange={e => setSearchInput(e.target.value)}
                aria-label="Lọc sản phẩm"
                placeholder={aiMode ? 'Mô tả món đồ bạn cần' : 'Lọc theo tên'}
                className="input !pl-10"
              />
            </div>
            <button
              type="button"
              onClick={() => setAiMode(!aiMode)}
              aria-pressed={aiMode}
              className={`${aiMode ? 'btn-primary' : 'btn-outline'} !px-3.5`}
            >
              Tìm bằng AI
            </button>
            {aiMode && <button type="submit" className="btn-accent !px-4">Tìm</button>}
          </form>
        </div>

        <div className="flex gap-2 overflow-x-auto no-scrollbar -mx-4 px-4 sm:mx-0 sm:px-0 pb-1 mb-8">
          <button onClick={() => { setSelectedCategory(null); setCurrentPage(0); }} className={tabClass(!selectedCategory)}>Tất cả</button>
          {categories.map(cat => (
            <button key={cat.id} onClick={() => handleCategoryClick(cat.id)} className={tabClass(selectedCategory === cat.id)}>
              {cat.name}
            </button>
          ))}
        </div>

        {error && !loading ? (
          <EmptyState icon={WifiOff} title={error}>Kiểm tra kết nối mạng rồi tải lại trang.</EmptyState>
        ) : !loading && products.length === 0 ? (
          <EmptyState
            icon={Search}
            title="Không tìm thấy sản phẩm phù hợp"
            action={<button onClick={clearFilters} className="btn-primary">Xem tất cả sản phẩm</button>}
          >
            Thử từ khóa ngắn hơn hoặc chọn danh mục khác.
          </EmptyState>
        ) : (
          <div className={GRID}>
            {loading ? <ProductGridSkeleton /> : products.map(product => <ProductCard key={product.id} product={product} />)}
          </div>
        )}

        {!loading && totalPages > 1 && (
          <nav aria-label="Phân trang" className="mt-12 flex items-center justify-center gap-3">
            <button onClick={() => changePage(Math.max(0, currentPage - 1))} disabled={currentPage === 0} className="btn-outline !px-3">
              <ChevronLeft className="w-4 h-4" /> Trước
            </button>
            <span className="text-sm text-zinc-600 tabular-nums">Trang {currentPage + 1} / {totalPages}</span>
            <button onClick={() => changePage(Math.min(totalPages - 1, currentPage + 1))} disabled={currentPage >= totalPages - 1} className="btn-outline !px-3">
              Sau <ChevronRight className="w-4 h-4" />
            </button>
          </nav>
        )}
      </section>
    </div>
  );
};

export default Home;
