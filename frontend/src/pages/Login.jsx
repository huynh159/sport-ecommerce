import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { toast } from 'react-toastify';
import authService from '../services/auth.service';
import { KeyRound, Mail, ShieldCheck, ShoppingBag } from 'lucide-react';
import { GoogleLogin } from '@react-oauth/google';
import { useAuth } from '../context/AuthContext';

// Tai khoan dung thu cho nha tuyen dung. Backend tu tao (DemoAccountSeeder) khi bat SEED_DEMO_DATA.
const DEMO_PASSWORD = 'Demo@123';
const DEMO_ACCOUNTS = [
  { label: 'Khách mua hàng', email: 'khachhang@example.com', icon: ShoppingBag },
  { label: 'Quản trị viên', email: 'admin@example.com', icon: ShieldCheck },
];

function Login() {
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [isLoading, setIsLoading] = useState(false);
  const navigate = useNavigate(); // Hook chuyển trang (Routing parameter)
  const { login } = useAuth(); // Dùng hàm login từ Context để cập nhật trạng thái toàn cục

  const loginWith = async (loginEmail, loginPassword) => {
    setIsLoading(true);

    try {
      const response = await authService.login(loginEmail, loginPassword);
      login(response.token, response.role); // Lưu token + role vào Context
      toast.success(response.message || "Đăng nhập thành công!");
      // Phân quyền: Admin → /admin, User → /
      if (['ADMIN', 'STAFF'].includes(response.role)) {
        navigate('/admin');
      } else {
        navigate('/');
      }
    } catch (error) {
      const errorMsg = error.response?.data?.error || "Lỗi đăng nhập. Vui lòng thử lại!";
      toast.error(errorMsg);
    } finally {
      setIsLoading(false);
    }
  };

  const handleLogin = (e) => {
    e.preventDefault();
    loginWith(email, password);
  };

  const handleDemoLogin = (account) => {
    setEmail(account.email);
    setPassword(DEMO_PASSWORD);
    loginWith(account.email, DEMO_PASSWORD);
  };

  const handleGoogleSuccess = async (credentialResponse) => {
    setIsLoading(true);
    try {
      const response = await authService.googleLogin(credentialResponse.credential);
      login(response.token, response.role);
      toast.success(response.message || "Đăng nhập Google thành công!");
      if (['ADMIN', 'STAFF'].includes(response.role)) {
        navigate('/admin');
      } else {
        navigate('/');
      }
    } catch (error) {
      const errorMsg = error.response?.data?.error || "Lỗi đăng nhập qua Google!";
      toast.error(errorMsg);
    } finally {
      setIsLoading(false);
    }
  };

  return (
    <div>
      <h1 className="page-title">Đăng nhập</h1>
      <p className="mt-3 mb-8 text-sm text-zinc-600">Xem đơn mua, voucher và chat với cửa hàng.</p>

      <div className="mb-8 rounded-lg border border-zinc-200 bg-zinc-50 p-4">
        <p className="text-sm font-semibold text-zinc-950">Tài khoản dùng thử</p>
        <p className="mt-1 text-xs text-zinc-600">
          Bấm để đăng nhập ngay. Mật khẩu chung: <code className="font-mono text-zinc-950">{DEMO_PASSWORD}</code>
        </p>
        <div className="mt-3 grid gap-2 sm:grid-cols-2">
          {DEMO_ACCOUNTS.map((account) => (
            <button
              key={account.email}
              type="button"
              disabled={isLoading}
              onClick={() => handleDemoLogin(account)}
              className="flex items-center gap-3 rounded-md border border-zinc-200 bg-white px-3 py-2 text-left transition hover:border-zinc-950 disabled:opacity-50"
            >
              <account.icon className="h-5 w-5 shrink-0 text-zinc-500" />
              <span className="min-w-0">
                <span className="block text-sm font-medium text-zinc-950">{account.label}</span>
                <span className="block truncate text-xs text-zinc-500">{account.email}</span>
              </span>
            </button>
          ))}
        </div>
      </div>

      <form onSubmit={handleLogin} className="space-y-5">
        <div>
          <label className="label">Email</label>
          <div className="relative">
            <div className="absolute inset-y-0 left-0 pl-3 flex items-center pointer-events-none">
              <Mail className="h-5 w-5 text-zinc-400" />
            </div>
            <input
              type="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              className="input !pl-10"
              placeholder="nguyenvana@gmail.com"
              required
            />
          </div>
        </div>

        <div>
          <label className="label">Mật khẩu</label>
          <div className="relative">
            <div className="absolute inset-y-0 left-0 pl-3 flex items-center pointer-events-none">
              <KeyRound className="h-5 w-5 text-zinc-400" />
            </div>
            <input
              type="password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              className="input !pl-10"
              placeholder="••••••••"
              required
            />
          </div>
        </div>

        <button
          type="submit"
          disabled={isLoading}
          className="btn-primary w-full !py-3"
        >
          {isLoading ? "Đang xử lý..." : "Đăng nhập"}
        </button>
      </form>

      <div className="mt-8 text-center text-sm text-zinc-600">
        Bạn chưa có tài khoản?{' '}
        <Link to="/register" className="font-semibold text-zinc-950 underline underline-offset-4">
          Đăng ký ngay
        </Link>
      </div>

      <div className="mt-8 flex items-center gap-4 text-xs text-zinc-500 before:flex-1 before:h-px before:bg-zinc-200 after:flex-1 after:h-px after:bg-zinc-200">
        Hoặc
      </div>
      <div className="mt-4 flex justify-center">
        <GoogleLogin
          onSuccess={handleGoogleSuccess}
          onError={() => {
            toast.error("Đăng nhập Google thất bại!");
          }}
          useOneTap
        />
      </div>
    </div>
  );
}

export default Login;
