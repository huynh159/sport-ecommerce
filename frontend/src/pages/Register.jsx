import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { toast } from 'react-toastify';
import authService from '../services/auth.service';
import { KeyRound, Mail } from 'lucide-react';

function Register() {
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [isLoading, setIsLoading] = useState(false);
  const navigate = useNavigate();

  const handleRegister = async (e) => {
    e.preventDefault();

    // Validation cơ bản (Basic validation)
    if (password !== confirmPassword) {
      toast.error("Mật khẩu xác nhận không khớp!");
      return;
    }

    setIsLoading(true);

    try {
      const response = await authService.register(email, password);
      toast.success(response.message || "Đăng ký thành công! Vui lòng kiểm tra email.");

      // Chuyển hướng kèm theo dữ liệu (State passing)
      navigate('/verify-otp', { state: { email } });
    } catch (error) {
      const errorMsg = error.response?.data?.message || "Lỗi đăng ký. Vui lòng thử lại!";
      toast.error(errorMsg);
    } finally {
      setIsLoading(false);
    }
  };

  return (
    <div>
      <h1 className="page-title">Tạo tài khoản</h1>
      <p className="mt-3 mb-8 text-sm text-zinc-600">Chúng tôi sẽ gửi mã xác thực về email của bạn.</p>

      <form onSubmit={handleRegister} className="space-y-5">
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
              minLength={6}
            />
          </div>
        </div>

        <div>
          <label className="label">Xác nhận mật khẩu</label>
          <div className="relative">
            <div className="absolute inset-y-0 left-0 pl-3 flex items-center pointer-events-none">
              <KeyRound className="h-5 w-5 text-zinc-400" />
            </div>
            <input
              type="password"
              value={confirmPassword}
              onChange={(e) => setConfirmPassword(e.target.value)}
              className="input !pl-10"
              placeholder="••••••••"
              required
              minLength={6}
            />
          </div>
        </div>

        <button
          type="submit"
          disabled={isLoading}
          className="btn-primary w-full !py-3"
        >
          {isLoading ? "Đang xử lý..." : "Đăng ký"}
        </button>
      </form>

      <div className="mt-8 text-center text-sm text-zinc-600">
        Bạn đã có tài khoản?{' '}
        <Link to="/login" className="font-semibold text-zinc-950 underline underline-offset-4">
          Đăng nhập ngay
        </Link>
      </div>
    </div>
  );
}

export default Register;

