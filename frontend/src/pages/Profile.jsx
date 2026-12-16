import { useEffect, useState } from 'react';
import { useAuth } from '../context/AuthContext';
import { useNavigate } from 'react-router-dom';
import { Calendar, Lock, Mail, Shield } from 'lucide-react';
import { toast } from 'react-toastify';
import authService from '../services/auth.service';

const Profile = () => {
  const { token, logout } = useAuth();
  const navigate = useNavigate();
  const [userInfo, setUserInfo] = useState(null);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [passwordForm, setPasswordForm] = useState({
    currentPassword: '',
    newPassword: '',
    confirmPassword: '',
  });

  useEffect(() => {
    const loadProfile = async () => {
      if (!token) {
        navigate('/login');
        return;
      }

      try {
        const profile = await authService.getMe();
        setUserInfo(profile);
      } catch (error) {
        toast.error(error.response?.data?.error || 'Không thể tải thông tin tài khoản');
      } finally {
        setLoading(false);
      }
    };

    loadProfile();
  }, [token, navigate]);

  const handlePasswordChange = (event) => {
    const { name, value } = event.target;
    setPasswordForm((prev) => ({ ...prev, [name]: value }));
  };

  const handleChangePassword = async (event) => {
    event.preventDefault();

    if (passwordForm.newPassword.length < 6) {
      toast.warning('Mật khẩu mới phải có ít nhất 6 ký tự');
      return;
    }

    if (passwordForm.newPassword !== passwordForm.confirmPassword) {
      toast.warning('Mật khẩu xác nhận không khớp');
      return;
    }

    setSaving(true);
    try {
      const response = await authService.changePassword(
        passwordForm.currentPassword,
        passwordForm.newPassword
      );
      toast.success(response.message || 'Đổi mật khẩu thành công');
      setPasswordForm({ currentPassword: '', newPassword: '', confirmPassword: '' });
    } catch (error) {
      toast.error(error.response?.data?.error || 'Đổi mật khẩu thất bại');
    } finally {
      setSaving(false);
    }
  };

  const handleLogout = () => {
    logout();
  };

  if (loading) {
    return <div className="p-10 text-center text-zinc-500">Đang tải thông tin...</div>;
  }

  if (!userInfo) return null;

  return (
    <div className="max-w-5xl mx-auto">
      <h1 className="page-title mb-8">Tài khoản</h1>
      <div className="grid grid-cols-1 lg:grid-cols-[minmax(0,1fr)_420px] gap-6 items-start">
        <section className="card">
          <h2 className="text-lg mb-2">Thông tin</h2>

            <div className="divide-y divide-zinc-200">
              <div className="flex items-center gap-4 py-4">
                <Mail className="w-5 h-5 text-zinc-500 flex-shrink-0" />
                <div>
                  <p className="text-xs text-zinc-500">Email</p>
                  <p className="font-medium">{userInfo.email || '-'}</p>
                </div>
              </div>

              <div className="flex items-center gap-4 py-4">
                <Shield className="w-5 h-5 text-zinc-500 flex-shrink-0" />
                <div>
                  <p className="text-xs text-zinc-500">Vai trò</p>
                  <p className="font-medium">{userInfo.role || 'CUSTOMER'}</p>
                </div>
              </div>

              <div className="flex items-center gap-4 py-4">
                <Lock className="w-5 h-5 text-zinc-500 flex-shrink-0" />
                <div>
                  <p className="text-xs text-zinc-500">Trạng thái</p>
                  <p className="font-medium">{userInfo.status || 'ACTIVE'}</p>
                </div>
              </div>

              {userInfo.createdAt && (
                <div className="flex items-center gap-4 py-4">
                  <Calendar className="w-5 h-5 text-zinc-500 flex-shrink-0" />
                  <div>
                    <p className="text-xs text-zinc-500">Ngày tạo tài khoản</p>
                    <p className="font-medium">
                      {new Date(userInfo.createdAt).toLocaleString('vi-VN')}
                    </p>
                  </div>
                </div>
              )}
            </div>

            <button
              onClick={handleLogout}
              className="btn-outline mt-4"
            >
              Đăng xuất
            </button>
        </section>

        <section className="card">
          <h2 className="text-lg mb-5">Đổi mật khẩu</h2>

          <form onSubmit={handleChangePassword} className="space-y-4">
            <div>
              <label className="label">Mật khẩu hiện tại</label>
              <input
                type="password"
                name="currentPassword"
                value={passwordForm.currentPassword}
                onChange={handlePasswordChange}
                className="input"
                required
              />
            </div>

            <div>
              <label className="label">Mật khẩu mới</label>
              <input
                type="password"
                name="newPassword"
                value={passwordForm.newPassword}
                onChange={handlePasswordChange}
                className="input"
                minLength={6}
                required
              />
            </div>

            <div>
              <label className="label">Nhập lại mật khẩu mới</label>
              <input
                type="password"
                name="confirmPassword"
                value={passwordForm.confirmPassword}
                onChange={handlePasswordChange}
                className="input"
                minLength={6}
                required
              />
            </div>

            <button
              type="submit"
              disabled={saving}
              className="btn-primary w-full"
            >
              {saving ? 'Đang cập nhật...' : 'Lưu mật khẩu mới'}
            </button>
          </form>
        </section>
      </div>
    </div>
  );
};

export default Profile;
