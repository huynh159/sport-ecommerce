import { useState, useEffect, useRef } from 'react';
import { Bell } from 'lucide-react';
import { useNavigate } from 'react-router-dom';
import api from '../services/api';
import { connectSocket } from '../utils/socket';
import { jwtDecode } from 'jwt-decode';
import { toast } from 'react-toastify';
import { playNotificationSound } from '../utils/sound';

const NotificationDropdown = ({ token }) => {
  const [notifications, setNotifications] = useState([]);
  const [isOpen, setIsOpen] = useState(false);
  const dropdownRef = useRef(null);
  const navigate = useNavigate();

  const fetchNotifications = async () => {
    try {
      const res = await api.get('/notifications');
      setNotifications(res.data);
    } catch (e) {
      console.error('Cannot fetch notifications', e);
    }
  };

  useEffect(() => {
    if (token) {
      queueMicrotask(fetchNotifications);

      const socket = connectSocket();
      try {
        const decoded = jwtDecode(token);
        const uid = decoded.userId || decoded.id || decoded.sub;
        if (uid) {
          socket.on('connect', () => socket.emit('register', uid));
          socket.on('receiveNotification', (newNotif) => {
             const notifObj = typeof newNotif === 'string' ? { id: Date.now(), content: newNotif, isRead: false, createdAt: new Date() } : newNotif;

             // toast.info removed per user request to hide blue toasts on screen
             playNotificationSound();
             setNotifications((prev) => [notifObj, ...prev]);
          });

          socket.on('forceLogout', (msg) => {
            toast.error(msg?.message || 'Tài khoản của bạn đã bị khóa bởi Admin!');
            localStorage.removeItem('token');
            localStorage.removeItem('role');
            window.location.href = '/login';
          });
        }
      } catch (e) {}

      return () => { socket.disconnect(); };
    }
  }, [token, navigate]);

  useEffect(() => {
    // click outside to close
    const handleClickOutside = (e) => {
      if (dropdownRef.current && !dropdownRef.current.contains(e.target)) {
        setIsOpen(false);
      }
    };
    document.addEventListener("mousedown", handleClickOutside);
    return () => document.removeEventListener("mousedown", handleClickOutside);
  }, []);

  const handleNotificationClick = async (notif) => {
    setIsOpen(false);
    if (!notif.isRead) {
      try {
        await api.put(`/notifications/${notif.id}/read`);
        setNotifications((prev) =>
          prev.map((n) => n.id === notif.id ? { ...n, isRead: true } : n)
        );
      } catch (e) {}
    }

    // redirect
    if (notif.link) {
      navigate(notif.link);
    }
  };

  const unreadCount = notifications.filter(n => !n.isRead).length;

  // Decide where to go for "View all" based on user role inside token
  let isAdmin = false;
  try {
    if (token) {
      const decoded = jwtDecode(token);
      isAdmin = decoded.role === 'ADMIN';
    }
  } catch (e) {}

  return (
    <div className="relative" ref={dropdownRef}>
      <button
        onClick={() => {
           setIsOpen(!isOpen);
           if (!isOpen) fetchNotifications(); // refresh when open
        }}
        aria-label="Thông báo"
        className="relative w-10 h-10 flex items-center justify-center rounded-lg text-zinc-700 hover:bg-zinc-100"
      >
        <Bell className="h-5 w-5" />
        {unreadCount > 0 && (
          <span className="absolute top-0.5 right-0 min-w-[18px] h-[18px] px-1 bg-track-600 text-white text-[11px] rounded-full flex items-center justify-center font-semibold">
            {unreadCount > 9 ? '9+' : unreadCount}
          </span>
        )}
      </button>

      {isOpen && (
        <div className="absolute -right-12 sm:right-0 mt-2 w-80 max-w-[calc(100vw-2rem)] bg-white shadow-lg border border-zinc-200 rounded-xl overflow-hidden z-50">
          <div className="px-4 py-3 border-b border-zinc-200 text-sm font-semibold text-zinc-900">
             Thông báo
          </div>
          <div className="max-h-80 overflow-y-auto">
            {notifications.length === 0 ? (
               <div className="p-4 text-center text-zinc-500 text-sm">Chưa có thông báo nào</div>
            ) : (
               <ul className="divide-y divide-zinc-100">
                 {notifications.map((notif) => (
                   <li
                     key={notif.id}
                     onClick={() => handleNotificationClick(notif)}
                     className={`px-4 py-3 text-sm cursor-pointer hover:bg-zinc-50 transition-colors ${notif.isRead ? 'text-zinc-500' : 'text-zinc-900 font-medium bg-track-50'}`}
                   >
                     <p>{notif.content}</p>
                     <p className="text-xs text-zinc-400 mt-1">{new Date(notif.createdAt).toLocaleString('vi-VN')}</p>
                   </li>
                 ))}
               </ul>
            )}
          </div>
          {isAdmin && (
            <div
              className="p-3 border-t bg-zinc-50 text-center text-sm text-brand-600 font-semibold cursor-pointer hover:bg-brand-100 transition"
              onClick={() => { setIsOpen(false); navigate('/admin/notifications'); }}
            >
              Xem tất cả thông báo
            </div>
          )}
        </div>
      )}
    </div>
  );
};

export default NotificationDropdown;
