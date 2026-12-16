import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { toast } from 'react-toastify';
import authService from '../services/auth.service';
import { KeyRound, Mail } from 'lucide-react';
import { GoogleLogin } from '@react-oauth/google';
import { useAuth } from '../context/AuthContext';

function Login() {
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [isLoading, setIsLoading] = useState(false);
  const navigate = useNavigate(); // Hook chuyển trang (Routing parameter)
  const { login } = useAuth(); // Dùng hàm login từ Context để cập nhật trạng thái toàn cục

  const handleLogin = async (e) => {
    e.preventDefault();
    setIsLoading(true);

    try {
      const response = await authService.login(email, password);
      login(response.token, response.role); // Lưu token + role vào Context
      toast.success(response.message || "Đăng nhập thành công!");
      // Phân quyền: Admin → /admin, User → /
      if (['ADMIN', 'STAFF'].includes(response.role)) {
        navigate('/admin');
      } else {
        navigate('/');
      }
    } catch (error) {
      const errorMsg = error.response?.data?.message || "Lỗi đăng nhập. Vui lòng thử lại!";
      toast.error(errorMsg);
    } finally {
      setIsLoading(false);
    }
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
      const errorMsg = error.response?.data?.message || "Lỗi đăng nhập qua Google!";
      toast.error(errorMsg);
    } finally {
      setIsLoading(false);
    }
  };

  return (
    <div>
      <h1 className="page-title">Đăng nhập</h1>
      <p className="mt-3 mb-8 text-sm text-zinc-600">Xem đơn mua, voucher và chat với cửa hàng.</p>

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
          <div className="flex justify-end mt-2">
            <Link to="/forgot-password" className="text-sm font-medium text-zinc-700 hover:text-zinc-950 underline underline-offset-4">
              Quên mật khẩu?
            </Link>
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
