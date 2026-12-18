import { useState, useEffect } from 'react';
import { connectSocket } from '../utils/socket';
import { jwtDecode } from 'jwt-decode';
import chatService from '../services/chat.service';

export const useUnreadChat = (token) => {
  const [unreadCount, setUnreadCount] = useState(0);

  useEffect(() => {
    if (!token) return;

    const checkUnread = async () => {
      try {
        const data = await chatService.getUnreadCount();
        setUnreadCount(data.unreadCount || 0);
      } catch (e) {
        console.error('Lỗi lấy số tin nhắn chưa đọc', e);
      }
    };
    checkUnread();

    const handleLocalRead = () => checkUnread();
    window.addEventListener('chatRead', handleLocalRead);

    const socket = connectSocket();
    try {
        const decoded = jwtDecode(token);
        const uid = decoded.userId || decoded.id || decoded.sub;
        if (uid) {
            socket.on('connect', () => socket.emit('register', uid));
            // Hộp thư dùng chung: người khác trong cửa hàng đọc hoặc khách thu hồi thì số chưa đọc cũng đổi
            ['receiveMessage', 'seenEvent', 'messageRecalled'].forEach(event => socket.on(event, checkUnread));
        }
    } catch (e) {}

    return () => { 
        socket.disconnect(); 
        window.removeEventListener('chatRead', handleLocalRead);
    };
  }, [token]);

  return unreadCount;
};
