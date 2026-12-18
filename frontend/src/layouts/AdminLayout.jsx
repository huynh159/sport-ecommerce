import { useState } from 'react';
import { Outlet, Link, NavLink, useNavigate, useLocation, Navigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import {
  LayoutDashboard, Users, ShoppingBag, LogOut,
  FileText, Ticket, MessageSquare, Menu, Store,
  UserCircle, Zap
} from 'lucide-react';
import { toast } from 'react-toastify';
import NotificationDropdown from '../components/NotificationDropdown';
import Logo from '../components/Logo';
import { useUnreadChat } from '../hooks/useUnreadChat';

const STAFF_PAGES = ['/admin/orders', '/admin/chat', '/admin/notifications', '/admin/profile'];

const AdminLayout = () => {
  const { logout, token, isAdmin, isStaff } = useAuth();
  const [menuOpen, setMenuOpen] = useState(false);
  const navigate = useNavigate();
  const pathname = useLocation().pathname.replace(/\/+$/, '');
  const unreadCount = useUnreadChat(token);

  if (!token) return <Navigate to="/login" replace />;
  if (!isStaff) {
    toast.error('Bạn không có quyền truy cập trang này!');
    return <Navigate to="/" replace />;
  }
  // Nhân viên chỉ xử lý đơn hàng và chat với khách
  if (!isAdmin && !STAFF_PAGES.includes(pathname)) return <Navigate to="/admin/orders" replace />;

  const handleLogout = () => {
    logout();
    toast.success('Đăng xuất thành công');
    navigate('/login');
  };

  const menuItems = [
    { to: '/admin', icon: LayoutDashboard, label: 'Tổng quan', end: true },
    { to: '/admin/orders', icon: FileText, label: 'Đơn hàng' },
    { to: '/admin/products', icon: ShoppingBag, label: 'Sản phẩm' },
    { to: '/admin/users', icon: Users, label: 'Khách hàng' },
    { to: '/admin/coupons', icon: Ticket, label: 'Mã giảm giá' },
    { to: '/admin/flash-sales', icon: Zap, label: 'Flash sale' },
    { to: '/admin/chat', icon: MessageSquare, label: 'Hỗ trợ khách' },
    { to: '/admin/profile', icon: UserCircle, label: 'Hồ sơ' },
  ].filter(item => isAdmin || STAFF_PAGES.includes(item.to));
  const current = menuItems.find(item => item.to === pathname);

  return (
    <div className="flex h-screen bg-zinc-50 overflow-hidden">
      {menuOpen && <div onClick={() => setMenuOpen(false)} className="fixed inset-0 bg-black/50 z-40 lg:hidden" />}

      <aside className={`fixed lg:static inset-y-0 left-0 z-50 w-64 flex-shrink-0 bg-zinc-950 text-white flex flex-col transition-transform lg:visible lg:translate-x-0 ${menuOpen ? 'translate-x-0' : '-translate-x-full invisible'}`}>
        <div className="h-16 flex items-center px-5 border-b border-zinc-800">
          <Logo light to="/admin" />
        </div>

        <nav className="flex-1 p-3 space-y-1 overflow-y-auto no-scrollbar">
          {menuItems.map((item) => (
            <NavLink
              key={item.to}
              end={item.end}
              to={item.to}
              onClick={() => setMenuOpen(false)}
              className={({ isActive }) => `flex items-center gap-3 px-3 py-2.5 rounded-lg text-sm font-medium transition-colors ${
                isActive ? 'bg-white text-zinc-950' : 'text-zinc-400 hover:bg-zinc-900 hover:text-white'
              }`}
            >
              <item.icon className="w-5 h-5" />
              {item.label}
              {item.to === '/admin/chat' && unreadCount > 0 && (
                <span className="ml-auto min-w-5 h-5 px-1.5 flex items-center justify-center bg-track-600 rounded-full text-xs font-semibold text-white">
                  {unreadCount > 99 ? '99+' : unreadCount}
                </span>
              )}
            </NavLink>
          ))}
        </nav>

        <div className="p-3 border-t border-zinc-800 space-y-1">
          <Link to="/" className="flex items-center gap-3 px-3 py-2.5 rounded-lg text-sm font-medium text-zinc-400 hover:bg-zinc-900 hover:text-white transition-colors">
            <Store className="w-5 h-5" /> Xem cửa hàng
          </Link>
          <button onClick={handleLogout} className="w-full flex items-center gap-3 px-3 py-2.5 rounded-lg text-sm font-medium text-zinc-400 hover:bg-zinc-900 hover:text-white transition-colors">
            <LogOut className="w-5 h-5" /> Đăng xuất
          </button>
        </div>
      </aside>

      <main className="flex-1 min-w-0 flex flex-col">
        <header className="h-16 flex-shrink-0 bg-white border-b border-zinc-200 flex items-center gap-3 px-4 lg:px-8 relative z-30">
          <button onClick={() => setMenuOpen(true)} aria-label="Mở menu" className="lg:hidden -ml-2 w-10 h-10 flex items-center justify-center rounded-lg hover:bg-zinc-100">
            <Menu className="w-6 h-6" />
          </button>
          <p className="text-sm font-semibold">{current?.label || 'Thông báo'}</p>
          <div className="ml-auto flex items-center gap-3">
            <NotificationDropdown token={token} />
            <span className="text-xs font-medium text-zinc-600 bg-zinc-100 px-2.5 py-1 rounded-md">{isAdmin ? 'Quản trị viên' : 'Nhân viên'}</span>
          </div>
        </header>

        <div className="flex-1 overflow-auto p-4 sm:p-6 lg:p-8">
          <Outlet />
        </div>
      </main>
    </div>
  );
};

export default AdminLayout;
