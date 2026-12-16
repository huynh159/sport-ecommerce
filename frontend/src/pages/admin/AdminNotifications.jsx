import { useState, useEffect } from 'react';
import { Bell, Check, Trash2, Clock } from 'lucide-react';
import { toast } from 'react-toastify';
import adminService from '../../services/admin.service';

const AdminNotifications = () => {
  const [notifications, setNotifications] = useState([]);
  const [loading, setLoading] = useState(true);

  const fetchNotifications = async () => {
    try {
      setLoading(true);
      const data = await adminService.getNotifications();
      setNotifications(data || []);
    } catch (error) {
      toast.error('Lỗi khi tải thông báo');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchNotifications();
  }, []);

  const handleMarkAsRead = async (id) => {
    try {
      await adminService.markNotificationRead(id);
      setNotifications(prev => prev.map(n => n.id === id ? { ...n, isRead: true } : n));
    } catch (error) {
      toast.error('Lỗi khi cập nhật trạng thái');
    }
  };

  const handleMarkAllAsRead = async () => {
    try {
      const unreadIds = notifications.filter(n => !n.isRead).map(n => n.id);
      await Promise.all(unreadIds.map(id => adminService.markNotificationRead(id)));
      setNotifications(prev => prev.map(n => ({ ...n, isRead: true })));
      toast.success('Đã đánh dấu tất cả là đã đọc');
    } catch (error) {
      toast.error('Lỗi khi đánh dấu tất cả');
    }
  };

  const handleDelete = async (id) => {
    try {
      await adminService.deleteNotification(id);
      setNotifications(prev => prev.filter(n => n.id !== id));
      toast.success('Đã xóa thông báo');
    } catch {
      toast.error('Không xóa được thông báo');
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <div className="flex items-center gap-3">
          <Bell className="w-7 h-7 text-brand-600" />
          <h1 className="font-display text-3xl sm:text-4xl leading-none text-zinc-950">Thông báo</h1>
        </div>
        <button
          onClick={handleMarkAllAsRead}
          className="flex items-center gap-2 bg-brand-50 hover:bg-brand-100 text-brand-600 px-4 py-2.5 rounded-lg font-semibold transition"
        >
          <Check className="w-4 h-4" /> Đánh dấu tất cả đã đọc
        </button>
      </div>

      <div className="bg-white rounded-xl shadow-sm border border-zinc-100 overflow-hidden">
        {loading ? (
          <div className="p-8 text-center text-zinc-500">Đang tải thông báo...</div>
        ) : notifications.length === 0 ? (
          <div className="p-12 text-center flex flex-col items-center">
            <Bell className="w-12 h-12 text-zinc-300 mb-3" />
            <p className="text-zinc-500">Hiện chưa có thông báo nào.</p>
          </div>
        ) : (
          <ul className="divide-y divide-zinc-50">
            {notifications.map((notif) => (
              <li
                key={notif.id}
                className={`p-5 transition hover:bg-zinc-50 flex items-start gap-4 ${!notif.isRead ? 'bg-brand-50/30' : ''}`}
              >
                <div className={`p-2 rounded-full flex-shrink-0 ${!notif.isRead ? 'bg-brand-100 text-brand-600' : 'bg-zinc-100 text-zinc-400'}`}>
                  <Bell className="w-5 h-5" />
                </div>
                <div className="flex-1">
                  <div className="flex justify-between items-start mb-1">
                    <p className={`text-base ${!notif.isRead ? 'font-bold text-zinc-900' : 'font-medium text-zinc-700'}`}>
                      {notif.content}
                    </p>
                    <div className="flex gap-2 ml-4">
                      {!notif.isRead && (
                        <button
                          onClick={() => handleMarkAsRead(notif.id)}
                          className="p-1.5 text-brand-600 hover:bg-brand-100 rounded-md transition"
                          title="Đánh dấu đã đọc"
                        >
                          <Check className="w-4 h-4" />
                        </button>
                      )}
                      <button
                        onClick={() => handleDelete(notif.id)}
                        className="p-1.5 text-red-500 hover:bg-red-50 rounded-md transition"
                        title="Xóa"
                      >
                        <Trash2 className="w-4 h-4" />
                      </button>
                    </div>
                  </div>
                  <div className="flex items-center gap-1.5 text-xs text-zinc-500 mt-2">
                    <Clock className="w-3 h-3" />
                    <span>{new Date(notif.createdAt).toLocaleString('vi-VN')}</span>
                  </div>
                </div>
              </li>
            ))}
          </ul>
        )}
      </div>
    </div>
  );
};

export default AdminNotifications;
