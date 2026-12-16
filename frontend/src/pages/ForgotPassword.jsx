import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { toast } from 'react-toastify';
import authService from '../services/auth.service';
import { Mail } from 'lucide-react';

function ForgotPassword() {
  const [email, setEmail] = useState('');
  const [isLoading, setIsLoading] = useState(false);
  const navigate = useNavigate();

  const handleForgot = async (e) => {
    e.preventDefault();
    setIsLoading(true);

    try {
      const response = await authService.forgotPassword(email);
      toast.success(response.message || "OTP đã được gửi đến email của bạn!");

      // Thành công thì chuyển hướng sang màn hình nhập OTP đổi mật khẩu mới
      navigate('/reset-password', { state: { email } });
    } catch (error) {
      const errorMsg = error.response?.data?.message || "Không tìm thấy tài khoản email này!";
      toast.error(errorMsg);
    } finally {
      setIsLoading(false);
    }
  };

  return (
    <div>
      <h1 className="page-title">Quên mật khẩu</h1>
      <p className="mt-3 mb-8 text-sm text-zinc-600">Nhập email đã đăng ký, chúng tôi sẽ gửi mã khôi phục cho bạn.</p>

      <form onSubmit={handleForgot} className="space-y-6">
        <div>
          <label className="label">Email đã đăng ký</label>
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

        <button
          type="submit"
          disabled={isLoading}
          className="btn-primary w-full !py-3"
        >
          {isLoading ? "Đang gửi email..." : "Gửi mã khôi phục"}
        </button>
      </form>

      <div className="mt-8 text-center text-sm text-zinc-600">
        <Link to="/login" className="font-semibold text-zinc-950 underline underline-offset-4">
          &larr; Quay lại trang Đăng nhập
        </Link>
      </div>
    </div>
  );
}

export default ForgotPassword;

