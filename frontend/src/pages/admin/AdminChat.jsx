import { useState, useEffect, useRef, useCallback } from 'react';
import { toast } from 'react-toastify';
import { ArrowLeft, MessageCircle, Send, RefreshCw, User as UserIcon, Check, CheckCheck, MoreVertical } from 'lucide-react';
import { useAuth } from '../../context/AuthContext';
import { jwtDecode } from 'jwt-decode';
import chatService from '../../services/chat.service';
import { connectSocket } from '../../utils/socket';
import { addMessage, applySeen } from '../../utils/chat';
import { playNotificationSound } from '../../utils/sound';

const isFromCustomer = (msg) => Number(msg.senderId) === Number(msg.customerId);
const isUnread = (msg) => isFromCustomer(msg) && msg.status === 'SENT';

// Hộp thư chung: admin và nhân viên cùng thấy mọi hội thoại với khách
const AdminChat = () => {
  const { token } = useAuth();
  const [conversations, setConversations] = useState([]);
  const [selectedUser, setSelectedUser] = useState(null);
  const [messages, setMessages] = useState([]);
  const [content, setContent] = useState('');
  const [sending, setSending] = useState(false);
  const socketRef = useRef(null);
  const chatContainerRef = useRef(null);
  const selectedUserRef = useRef(null);
  const [activeDropdown, setActiveDropdown] = useState(null);

  // Lấy adminId từ JWT – stable value, không thay đổi
  const myAdminId = useRef(null);
  if (!myAdminId.current && token) {
    try {
      const d = jwtDecode(token);
      myAdminId.current = Number(d.userId || d.id || d.sub || 1);
    } catch (_) {}
  }

  const fetchConversations = useCallback(async () => {
    try {
      const data = await chatService.getConversations();
      setConversations(Array.isArray(data) ? data : []);
    } catch (err) {
      console.error('Failed to load conversations', err);
    }
  }, []);

  // Khởi tạo socket một lần duy nhất
  useEffect(() => {
    fetchConversations();

    const socket = connectSocket();
    socketRef.current = socket;

    socket.on('connect', () => {
      console.log('[AdminChat] Socket connected:', socket.id, 'adminId:', myAdminId.current);
      if (myAdminId.current) {
        socket.emit('register', myAdminId.current);
      }
    });

    socket.on('receiveMessage', (newMsg) => {
      const currentUser = selectedUserRef.current;
      const fromCustomer = isFromCustomer(newMsg);
      const isSelected = currentUser && Number(newMsg.customerId) === Number(currentUser.user.id);

      if (fromCustomer) {
        playNotificationSound();
      }

      if (isSelected) {
        setMessages(prev => addMessage(prev, newMsg));
        // Đánh dấu đã đọc nếu khách vừa gửi
        if (fromCustomer) {
          chatService.markAsSeen(newMsg.customerId).catch(console.error);
        }
      } else if (fromCustomer) {
        toast.info(`💬 Tin nhắn mới từ: ${newMsg.sender?.email || 'Khách hàng'}`);
      }

      fetchConversations();
    });

    socket.on('seenEvent', (seen) => {
      if (Number(seen.customerId) === Number(selectedUserRef.current?.user.id)) {
        setMessages(prev => applySeen(prev, seen));
      }
      fetchConversations();
    });

    socket.on('messageRecalled', (updatedMsg) => {
      setMessages(prev => prev.map(m => m.id === updatedMsg.id ? updatedMsg : m));
      fetchConversations();
    });

    socket.on('disconnect', () => console.log('[AdminChat] Socket disconnected'));

    return () => { socket.disconnect(); };
  }, []); // chỉ chạy 1 lần

  // Load lịch sử khi chọn user
  useEffect(() => {
    selectedUserRef.current = selectedUser;
    if (!selectedUser) return;
    let active = true;

    const loadHistory = async () => {
      try {
        const data = await chatService.getChatHistory(selectedUser.user.id);
        if (!active) return; // đã chuyển sang khách khác
        setMessages(Array.isArray(data) ? data : []);
        await chatService.markAsSeen(selectedUser.user.id);
      } catch (err) {
        console.error('Lỗi tải lịch sử chat', err);
        toast.error('Không thể tải lịch sử chat');
      }
    };
    loadHistory();
    return () => { active = false; };
  }, [selectedUser]);

  useEffect(() => {
    if (chatContainerRef.current) {
      chatContainerRef.current.scrollTo({
        top: chatContainerRef.current.scrollHeight,
        behavior: 'smooth'
      });
    }
  }, [messages]);

  const handleSelectUser = (conv) => {
    if (conv.user.id === selectedUser?.user.id) return;
    setMessages([]);
    setSelectedUser(conv);
    // Optimistically mark as seen so the bold/badge disappears immediately
    if (isUnread(conv.lastMessage)) {
      setConversations(prev => prev.map(c =>
        c.user.id === conv.user.id
          ? { ...c, lastMessage: { ...c.lastMessage, status: 'SEEN' } }
          : c
      ));
    }
  };

  const handleSend = async (e) => {
    e.preventDefault();
    if (!content.trim() || !selectedUser) return;
    setSending(true);
    try {
      const msg = await chatService.sendMessage(selectedUser.user.id, content.trim());
      if (msg.customerId === selectedUserRef.current?.user.id) {
        setMessages(prev => addMessage(prev, msg));
      }
      setContent('');
      fetchConversations();
    } catch (err) {
      console.error(err);
      toast.error('Gửi tin nhắn thất bại!');
    } finally {
      setSending(false);
    }
  };

  const handleRecall = async (msgId) => {
    try {
      const updatedMsg = await chatService.recallMessage(msgId);
      setMessages(prev => prev.map(m => m.id === msgId ? updatedMsg.data || updatedMsg : m));
      setActiveDropdown(null);
      fetchConversations();
    } catch (err) {
      toast.error('Không thể thu hồi tin nhắn');
    }
  };

  const formatTime = (ts) => {
    if (!ts) return '';
    return new Date(ts).toLocaleTimeString('vi-VN', { hour: '2-digit', minute: '2-digit' });
  };

  const renderMessageContent = (text, isMe) => {
    if (!text) return null;
    const linkRegex = /\[([^\]]+)\]\((https?:\/\/[^\s]+)\)/g;
    if (!linkRegex.test(text)) return text;

    const parts = [];
    let lastIndex = 0;
    linkRegex.lastIndex = 0;
    let match;

    while ((match = linkRegex.exec(text)) !== null) {
      if (match.index > lastIndex) parts.push(text.substring(lastIndex, match.index));
      parts.push(
        <a key={match.index} href={match[2]} target="_blank" rel="noopener noreferrer" className={`underline font-semibold ${isMe ? 'text-white' : 'text-brand-600'}`}>
          {match[1]}
        </a>
      );
      lastIndex = linkRegex.lastIndex;
    }
    if (lastIndex < text.length) parts.push(text.substring(lastIndex));
    return parts;
  };

  return (
    <div className="flex h-[calc(100dvh-6rem)] sm:h-[calc(100dvh-8rem)] gap-4">
      {/* Danh sách hội thoại */}
      <div className={`w-full lg:w-80 xl:w-96 flex-shrink-0 bg-white rounded-xl border border-zinc-200 flex-col overflow-hidden ${selectedUser ? 'hidden lg:flex' : 'flex'}`}>
        <div className="p-4 border-b border-zinc-200 flex items-center justify-between">
          <div className="flex items-center gap-2">
            <MessageCircle className="w-5 h-5 text-brand-600" />
            <h2 className="font-bold text-base">Hội thoại ({conversations.length})</h2>
          </div>
          <button onClick={fetchConversations} className="p-2 hover:bg-zinc-200 rounded-full transition" title="Tải lại">
            <RefreshCw className="w-4 h-4 text-zinc-500" />
          </button>
        </div>
        <div className="flex-1 overflow-y-auto divide-y">
          {conversations.length === 0 ? (
            <div className="p-8 text-center text-zinc-400 text-sm italic">Chưa có cuộc trò chuyện nào</div>
          ) : (
            conversations.map(conv => {
              const UnreadBadge = isUnread(conv.lastMessage);
              return (
              <button
                key={conv.user.id}
                onClick={() => handleSelectUser(conv)}
                className={`w-full text-left p-4 flex items-center gap-3 transition-colors ${
                  selectedUser?.user.id === conv.user.id
                    ? 'bg-zinc-100'
                    : UnreadBadge
                      ? 'bg-white hover:bg-zinc-50'
                      : 'bg-white hover:bg-zinc-50'
                }`}
              >
                <div className={`relative w-12 h-12 rounded-full flex items-center justify-center text-white flex-shrink-0 shadow-sm ${
                  selectedUser?.user.id === conv.user.id ? 'bg-brand-600' : 'bg-zinc-400'
                }`}>
                  <UserIcon className="w-6 h-6" />
                  {UnreadBadge && (
                    <span className="absolute -top-1 -right-1 w-4 h-4 bg-track-600 border-2 border-white rounded-full"></span>
                  )}
                </div>
                <div className="flex-1 min-w-0">
                  <div className="flex justify-between items-baseline mb-1">
                    <p className={`truncate text-sm ${UnreadBadge ? 'font-bold text-zinc-900' : 'font-medium text-zinc-700'}`}>{conv.user.email}</p>
                    <p className={`text-xs ml-2 flex-shrink-0 ${UnreadBadge ? 'font-semibold text-brand-600' : 'text-zinc-400'}`}>{formatTime(conv.lastMessage.createdAt)}</p>
                  </div>
                  <p className={`text-sm truncate ${UnreadBadge ? 'font-bold text-zinc-900' : 'text-zinc-500'}`}>{conv.lastMessage.content}</p>
                </div>
              </button>
            )})
          )}
        </div>
      </div>

      {/* Khung chat */}
      <div className={`flex-1 min-w-0 bg-white rounded-xl border border-zinc-200 flex-col overflow-hidden ${selectedUser ? 'flex' : 'hidden lg:flex'}`}>
        {selectedUser ? (
          <>
            <div className="flex items-center gap-3 px-4 py-3 border-b border-zinc-200">
              <button onClick={() => setSelectedUser(null)} aria-label="Về danh sách hội thoại" className="lg:hidden -ml-1 p-2 rounded-lg hover:bg-zinc-100">
                <ArrowLeft className="w-5 h-5" />
              </button>
              <div className="w-10 h-10 bg-zinc-950 text-white rounded-full flex-shrink-0 flex items-center justify-center">
                <UserIcon className="w-5 h-5" />
              </div>
              <div>
                <p className="font-bold">{selectedUser.user.email}</p>
                <p className="text-xs text-zinc-500">ID: {selectedUser.user.id}</p>
              </div>
            </div>

            <div ref={chatContainerRef} className="flex-1 overflow-y-auto p-4 space-y-3 bg-zinc-50/30">
              {messages.length === 0 && (
                <div className="flex items-center justify-center h-full text-zinc-400 text-sm">Chưa có tin nhắn</div>
              )}
              {messages.map((msg, i) => {
                const isMine = Number(msg.senderId) === myAdminId.current;
                const isMe = !isFromCustomer(msg); // tin của cửa hàng nằm bên phải, ai trả lời cũng vậy
                return (
                  <div key={i} className={`flex ${isMe ? 'justify-end' : 'justify-start'} animate-in fade-in slide-in-from-bottom-2 duration-300 group mb-2`}>
                    {isMine && msg.status !== 'RECALLED' && (
                      <div className="lg:opacity-0 group-hover:opacity-100 focus-within:opacity-100 transition-opacity flex items-center justify-center pr-2 relative">
                        <button onClick={() => setActiveDropdown(activeDropdown === msg.id ? null : msg.id)} className="p-1.5 text-zinc-400 hover:text-zinc-600 rounded-full hover:bg-zinc-200 transition">
                          <MoreVertical className="w-4 h-4" />
                        </button>
                        {activeDropdown === msg.id && (
                          <div className="absolute right-0 top-10 bg-white border border-zinc-100 shadow-lg rounded-lg py-1 z-50 min-w-[120px]">
                            <button onClick={() => handleRecall(msg.id)} className="w-full text-left px-4 py-2 text-sm text-red-600 hover:bg-red-50 transition">
                              Thu hồi
                            </button>
                          </div>
                        )}
                      </div>
                    )}
                    <div className={`max-w-[75%] px-4 py-2.5 rounded-2xl text-sm shadow-sm relative ${
                      msg.status === 'RECALLED' ? 'bg-transparent border border-zinc-200 text-zinc-400 italic rounded-md' : isMe ? 'bg-brand-600 text-white rounded-br-sm' : 'bg-white text-zinc-800 border border-zinc-100 rounded-bl-sm'
                    }`}>
                      {isMe && (
                        <p className="text-xs font-semibold opacity-80 mb-0.5" title={msg.sender?.email}>
                          {isMine ? 'Bạn' : msg.sender?.email?.split('@')[0]}
                        </p>
                      )}
                      <p className="break-words leading-relaxed">{renderMessageContent(msg.content, msg.status === 'RECALLED' ? false : isMe)}</p>
                      <div className={`flex items-center gap-1 mt-1.5 text-xs opacity-70 ${msg.status === 'RECALLED' ? 'justify-end text-zinc-400' : isMe ? 'justify-end text-brand-100' : 'justify-start text-zinc-500'}`}>
                        <span>{formatTime(msg.createdAt)}</span>
                        {isMe && msg.status !== 'RECALLED' && (msg.status === 'SEEN'
                          ? <CheckCheck className="w-3.5 h-3.5 text-brand-200" />
                          : <Check className="w-3.5 h-3.5" />
                        )}
                      </div>
                    </div>
                  </div>
                );
              })}

            </div>

            <div className="p-4 bg-white border-t border-zinc-100">
              <form onSubmit={handleSend} className="flex gap-3">
                <input
                  type="text"
                  value={content}
                  onChange={e => setContent(e.target.value)}
                  placeholder="Nhập nội dung phản hồi..."
                  className="flex-1 px-5 py-3 bg-zinc-50 border border-zinc-200 rounded-full outline-none text-sm transition-all focus:bg-white focus:ring-2 focus:ring-brand-400 focus:border-transparent shadow-inner"
                  disabled={sending}
                  autoFocus
                />
                <button
                  type="submit"
                  disabled={sending || !content.trim()}
                  className="px-6 py-3 bg-brand-600 text-white rounded-full hover:bg-brand-700 hover:shadow-md disabled:opacity-50 disabled:hover:shadow-none transition-all font-semibold flex items-center gap-2"
                >
                  <Send className="w-4 h-4" /> Gửi
                </button>
              </form>
            </div>
          </>
        ) : (
          <div className="flex flex-col items-center justify-center h-full text-zinc-400 gap-4">
            <MessageCircle className="w-14 h-14 text-brand-200" />
            <div className="text-center">
              <p className="text-lg font-semibold text-zinc-500">Chọn một hội thoại</p>
              <p className="text-sm">để bắt đầu trả lời khách hàng</p>
            </div>
          </div>
        )}
      </div>
    </div>
  );
};

export default AdminChat;

