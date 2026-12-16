import { Mail, Phone, MapPin } from 'lucide-react';
import { Link } from 'react-router-dom';
import Logo from './Logo';

const GROUPS = [
  { title: 'Mua sắm', links: [['/', 'Tất cả sản phẩm'], ['/vouchers', 'Kho voucher'], ['/cart', 'Giỏ hàng']] },
  { title: 'Hỗ trợ', links: [['/orders', 'Theo dõi đơn hàng'], ['/orders', 'Trả hàng, hoàn tiền'], ['/chat', 'Chat với cửa hàng']] },
  { title: 'Tài khoản', links: [['/profile', 'Hồ sơ của tôi'], ['/login', 'Đăng nhập'], ['/register', 'Đăng ký']] },
];

const Footer = () => (
  <footer className="bg-zinc-950 text-zinc-400 mt-auto">
    <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 pt-14 pb-8">
      <div className="grid grid-cols-2 md:grid-cols-3 lg:grid-cols-[1.6fr_1fr_1fr_1fr] gap-x-8 gap-y-10">
        <div className="col-span-2 md:col-span-3 lg:col-span-1">
          <Logo light />
          <ul className="mt-5 space-y-3 text-sm">
            <li className="flex items-start gap-3"><MapPin className="w-4 h-4 mt-0.5 flex-shrink-0" /> Số 54, Nguyễn Lương Bằng, Đà Nẵng</li>
            <li className="flex items-start gap-3"><Phone className="w-4 h-4 mt-0.5 flex-shrink-0" /> +84 (0) 123 456 789</li>
            <li className="flex items-start gap-3">
              <Mail className="w-4 h-4 mt-0.5 flex-shrink-0" />
              <a href="mailto:support@s-mart.vn" className="hover:text-white">support@s-mart.vn</a>
            </li>
          </ul>
        </div>

        {GROUPS.map(group => (
          <div key={group.title}>
            <h2 className="text-sm font-semibold text-white mb-4">{group.title}</h2>
            <ul className="space-y-3 text-sm">
              {group.links.map(([to, label]) => (
                <li key={label}><Link to={to} className="hover:text-white transition-colors">{label}</Link></li>
              ))}
            </ul>
          </div>
        ))}
      </div>

      <div className="mt-12 pt-6 border-t border-zinc-800 flex flex-wrap justify-between gap-x-6 gap-y-2 text-xs">
        <p>&copy; {new Date().getFullYear()} S-Mart Sport Shop</p>
        <p>Thanh toán qua VNPay hoặc tiền mặt khi nhận hàng</p>
      </div>
    </div>
  </footer>
);

export default Footer;
