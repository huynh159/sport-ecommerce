import { useState, useEffect, useRef } from 'react';
import { Link, NavLink, useNavigate } from 'react-router-dom';
import {
  ShoppingCart, User, Search, LogOut, Package,
  MessageCircle, LayoutDashboard, Store, Sparkles, X,
  Menu, Ticket
} from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { useCart } from '../context/CartContext';
import { jwtDecode } from 'jwt-decode';
import NotificationDropdown from './NotificationDropdown';
import Logo from './Logo';
import { money } from '../utils/order';
import productService from '../services/product.service';
import { motion, AnimatePresence } from 'framer-motion';
import { useUnreadChat } from '../hooks/useUnreadChat';

const Header = () => {
  const { token, logout } = useAuth();
  const { cartCount } = useCart();
  const unreadCount = useUnreadChat(token);
  const [searchInput, setSearchInput] = useState('');
  const [aiMode, setAiMode] = useState(false);
  const [suggestions, setSuggestions] = useState([]);
  const [showSuggestions, setShowSuggestions] = useState(false);
  const [suggestLoading, setSuggestLoading] = useState(false);
  const [scrolled, setScrolled] = useState(false);
  const [menuOpen, setMenuOpen] = useState(false);
  const suggestRef = useRef(null);
  const debounceRef = useRef(null);
  const navigate = useNavigate();

  let userRole = null;
  if (token) {
    try {
      const decoded = jwtDecode(token);
      userRole = decoded.role;
    } catch { /* ignore */ }
  }

  useEffect(() => {
    const handleScroll = () => setScrolled(window.scrollY > 20);
    window.addEventListener('scroll', handleScroll);
    return () => window.removeEventListener('scroll', handleScroll);
  }, []);

  useEffect(() => {
    const handleClick = (e) => {
      if (suggestRef.current && !suggestRef.current.contains(e.target)) {
        setShowSuggestions(false);
      }
    };
    document.addEventListener('mousedown', handleClick);
    return () => document.removeEventListener('mousedown', handleClick);
  }, []);

  useEffect(() => {
    if (debounceRef.current) clearTimeout(debounceRef.current);
    
    if (!searchInput.trim() || searchInput.trim().length < 2) {
      setSuggestions([]);
      setShowSuggestions(false);
      return;
    }

    debounceRef.current = setTimeout(async () => {
      try {
        setSuggestLoading(true);
        let data;
        if (aiMode) {
          data = await productService.searchByAI(searchInput.trim(), 5);
        } else {
          data = await productService.getProducts(0, 5, searchInput.trim());
        }
        const items = data.content || [];
        setSuggestions(items);
        setShowSuggestions(items.length > 0);
      } catch {
        setSuggestions([]);
      } finally {
        setSuggestLoading(false);
      }
    }, aiMode ? 600 : 300);

    return () => {
      if (debounceRef.current) clearTimeout(debounceRef.current);
    };
  }, [searchInput, aiMode]);

  const handleSearch = (e) => {
    e.preventDefault();
    if (searchInput.trim()) {
      setShowSuggestions(false);
      navigate(`/?search=${encodeURIComponent(searchInput.trim())}`);
    }
  };

  const navLinks = [
    { to: '/', label: 'Sản phẩm', icon: Store, end: true },
    { to: '/vouchers', label: 'Voucher', icon: Ticket },
    { to: '/orders', label: 'Đơn mua', icon: Package },
    { to: '/chat', label: 'Hỗ trợ', icon: MessageCircle },
  ];
  const canManage = ['ADMIN', 'STAFF'].includes(userRole);
  const closeMenu = () => setMenuOpen(false);

  const unreadBadge = unreadCount > 0 && (
    <span className="min-w-[18px] h-[18px] px-1 inline-flex items-center justify-center bg-track-600 rounded-full text-white text-[11px] font-semibold">
      {unreadCount > 99 ? '99+' : unreadCount}
    </span>
  );

  return (
    <header className={`sticky top-0 z-50 bg-white border-b border-zinc-200 transition-shadow ${scrolled ? 'shadow-sm' : ''}`}>
      <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
        <div className="flex flex-wrap md:flex-nowrap items-center gap-x-3 lg:gap-x-8 gap-y-3 py-3">
          <button
            type="button"
            onClick={() => setMenuOpen(open => !open)}
            aria-label={menuOpen ? 'Đóng menu' : 'Mở menu'}
            aria-expanded={menuOpen}
            className="lg:hidden -ml-2 w-10 h-10 flex items-center justify-center rounded-lg hover:bg-zinc-100"
          >
            {menuOpen ? <X className="w-6 h-6" /> : <Menu className="w-6 h-6" />}
          </button>

          <Logo />

          <nav className="hidden lg:flex items-center gap-6">
            {navLinks.map((link) => (
              <NavLink
                key={link.to}
                to={link.to}
                end={link.end}
                className={({ isActive }) => `flex items-center gap-1.5 py-2 text-sm font-medium whitespace-nowrap border-b-2 transition-colors ${
                  isActive ? 'border-track-600 text-zinc-950' : 'border-transparent text-zinc-600 hover:text-zinc-950'
                }`}
              >
                {link.label}
                {link.to === '/chat' && unreadBadge}
              </NavLink>
            ))}
          </nav>

          {/* Ô tìm kiếm: hàng riêng trên di động */}
          <div ref={suggestRef} className="order-last md:order-none w-full md:w-auto md:flex-1 md:max-w-md md:ml-auto relative">
            <form onSubmit={handleSearch} role="search" className="relative">
              <span className="absolute inset-y-0 left-3.5 flex items-center pointer-events-none text-zinc-500">
                {aiMode ? <Sparkles className="h-4 w-4" /> : <Search className="h-4 w-4" />}
              </span>
              <input
                type="text"
                value={searchInput}
                onChange={e => setSearchInput(e.target.value)}
                onFocus={() => suggestions.length > 0 && setShowSuggestions(true)}
                aria-label="Tìm sản phẩm"
                placeholder={aiMode ? 'Ví dụ: giày chạy bộ dưới 2 triệu' : 'Tìm giày, áo, dụng cụ...'}
                className="input !pl-10 !pr-14 !bg-zinc-50 focus:!bg-white"
              />
              <button
                type="button"
                onClick={() => setAiMode(!aiMode)}
                aria-pressed={aiMode}
                title="Gợi ý bằng AI"
                className={`absolute right-1.5 top-1/2 -translate-y-1/2 px-2.5 py-1.5 rounded-md text-xs font-semibold transition-colors ${
                  aiMode ? 'bg-zinc-950 text-white' : 'text-zinc-600 hover:bg-zinc-200'
                }`}
              >
                AI
              </button>
            </form>

            <AnimatePresence>
              {showSuggestions && (
                <motion.div
                  initial={{ opacity: 0, y: 4 }}
                  animate={{ opacity: 1, y: 0 }}
                  exit={{ opacity: 0, y: 4 }}
                  transition={{ duration: 0.15 }}
                  className="absolute top-full left-0 right-0 mt-2 bg-white rounded-xl shadow-lg border border-zinc-200 overflow-hidden z-50"
                >
                  <p className="px-4 pt-3 pb-1 text-xs text-zinc-500">
                    {suggestLoading ? 'Đang tìm...' : aiMode ? 'AI gợi ý' : 'Sản phẩm gợi ý'}
                  </p>
                  <div className="max-h-[400px] overflow-y-auto pb-2">
                    {suggestions.map(p => (
                      <Link
                        key={p.id}
                        to={`/product/${p.id}`}
                        onClick={() => { setShowSuggestions(false); setSearchInput(''); }}
                        className="flex items-center gap-3 px-4 py-2 hover:bg-zinc-50"
                      >
                        <img src={p.imageUrl} alt="" className="w-12 h-12 rounded-lg object-cover bg-zinc-100 flex-shrink-0" />
                        <div className="flex-1 min-w-0">
                          <p className="text-sm font-medium text-zinc-900 truncate">{p.name}</p>
                          <p className="text-sm text-zinc-600">{money(p.salePrice || p.price)}</p>
                        </div>
                        {aiMode && p.similarity > 0 && (
                          <span className="text-xs text-zinc-500">{Math.round(p.similarity * 100)}%</span>
                        )}
                      </Link>
                    ))}
                  </div>
                </motion.div>
              )}
            </AnimatePresence>
          </div>

          <div className="flex items-center gap-0.5 sm:gap-1 ml-auto md:ml-0">
            {canManage && (
              <Link to="/admin" className="!hidden lg:!inline-flex btn-outline !px-3 !py-2 mr-1">
                <LayoutDashboard className="w-4 h-4" /> Quản trị
              </Link>
            )}
            {token && <NotificationDropdown token={token} />}

            <NavLink to="/cart" aria-label={`Giỏ hàng, ${cartCount} sản phẩm`} className="relative w-10 h-10 flex items-center justify-center rounded-lg text-zinc-700 hover:bg-zinc-100">
              <ShoppingCart className="h-5 w-5" />
              {cartCount > 0 && (
                <span className="absolute top-0.5 right-0 min-w-[18px] h-[18px] px-1 flex items-center justify-center bg-track-600 text-white text-[11px] font-semibold rounded-full">
                  {cartCount > 99 ? '99+' : cartCount}
                </span>
              )}
            </NavLink>

            {token ? (
              <>
                <Link to="/profile" aria-label="Tài khoản" className="w-10 h-10 flex items-center justify-center rounded-lg text-zinc-700 hover:bg-zinc-100">
                  <User className="h-5 w-5" />
                </Link>
                <button
                  onClick={logout}
                  aria-label="Đăng xuất"
                  title="Đăng xuất"
                  className="hidden lg:flex w-10 h-10 items-center justify-center rounded-lg text-zinc-700 hover:bg-zinc-100"
                >
                  <LogOut className="h-5 w-5" />
                </button>
              </>
            ) : (
              <Link to="/login" className="btn-primary !px-4 !py-2 ml-1">Đăng nhập</Link>
            )}
          </div>
        </div>
      </div>

      {menuOpen && (
        <nav className="lg:hidden border-t border-zinc-200 bg-white px-2 py-2">
          {navLinks.map((link) => (
            <NavLink
              key={link.to}
              to={link.to}
              end={link.end}
              onClick={closeMenu}
              className={({ isActive }) => `flex items-center gap-3 px-3 py-3 rounded-lg text-[15px] font-medium ${isActive ? 'bg-zinc-100 text-zinc-950' : 'text-zinc-700'}`}
            >
              <link.icon className="w-5 h-5" /> {link.label}
              {link.to === '/chat' && unreadBadge}
            </NavLink>
          ))}
          {canManage && (
            <Link to="/admin" onClick={closeMenu} className="flex items-center gap-3 px-3 py-3 rounded-lg text-[15px] font-medium text-zinc-700">
              <LayoutDashboard className="w-5 h-5" /> Quản trị
            </Link>
          )}
          {token && (
            <button onClick={() => { closeMenu(); logout(); }} className="w-full flex items-center gap-3 px-3 py-3 rounded-lg text-[15px] font-medium text-zinc-700">
              <LogOut className="w-5 h-5" /> Đăng xuất
            </button>
          )}
        </nav>
      )}
    </header>
  );
};

export default Header;
