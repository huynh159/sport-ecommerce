import { useState, useEffect, useRef } from 'react';
import { useAuth } from '../context/AuthContext';
import { Navigate, useNavigate, useLocation } from 'react-router-dom';
import { toast } from 'react-toastify';
import { MessageCircle, Send, RefreshCw, Check, CheckCheck, MoreVertical } from 'lucide-react';
import chatService from '../services/chat.service';
import { jwtDecode } from 'jwt-decode';
import { connectSocket } from '../utils/socket';
import { addMessage, applySeen } from '../utils/chat';

const CustomerChat = () => {
  const { token } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [messages, setMessages] = useState([]);
  const [content, setContent] = useState('');
  const [sending, setSending] = useState(false);
  const [myUserId, setMyUserId] = useState(null);
  const chatContainerRef = useRef(null);
  const socketRef = useRef(null);
  const [adminId, setAdminId] = useState(null);
  const [activeDropdown, setActiveDropdown] = useState(null);

  // Initialize content from product context
  useEffect(() => {
    if (location.state?.productId && location.state?.productName) {
      setTimeout(() => {
        setContent(`Xin chào Shop, tôi muốn hỏi về sản phẩm: [${location.state.productName}](${location.state.productLink})`);
      }, 500); 
    }
  }, [location.state]);

  // Fetch Admin ID
  useEffect(() => {
    chatService.getAdminId()
      .then(data => {
        const id = data?.adminId || data;
        setAdminId(Number(id));
        console.log('[Chat] Admin ID:', id);
      })
      .catch(console.error);
  }, []);

  // Get userId from JWT
  useEffect(() => {
    if (!token) { navigate('/login'); return; }
    try {
      const decoded = jwtDecode(token);
      const uid = decoded.userId || decoded.id || decoded.sub;
      setMyUserId(uid);
    } catch (e) {
      console.error('Cannot decode token', e);
    }
  }, [token, navigate]);

  const loadHistory = async () => {
    if (!adminId) return;
    try {
      const data = await chatService.getChatHistory(adminId);
      setMessages(data || []);
      await chatService.markAsSeen(adminId);
    } catch (err) {
      console.error('Lỗi tải lịch sử chat', err);
    }
  };

  useEffect(() => {
    if (adminId) {
      loadHistory();
    }
  }, [adminId]);

  useEffect(() => {
    if (!myUserId) return;

    const socket = connectSocket();
    socketRef.current = socket;

    socket.on('connect', () => {
      console.log('Socket.io connected');
      socket.emit('register', myUserId);
    });

    socket.on('receiveMessage', (newMsg) => {
      setMessages(prev => addMessage(prev, newMsg));

      const senderId = newMsg.sender?.id || newMsg.senderId;
      if (String(senderId) !== String(myUserId) && adminId) {
          chatService.markAsSeen(adminId).catch(console.error);
      }
    });

    socket.on('seenEvent', (seen) => {
      setMessages(prev => applySeen(prev, seen));
    });

    socket.on('messageRecalled', (updatedMsg) => {
      setMessages(prev => prev.map(m => m.id === updatedMsg.id ? updatedMsg : m));
    });

    return () => {
      socket.disconnect();
    };
  }, [myUserId, adminId]);

  const handleRecall = async (msgId) => {
    try {
      const updatedMsg = await chatService.recallMessage(msgId);
      setMessages(prev => prev.map(m => m.id === msgId ? updatedMsg.data || updatedMsg : m));
      setActiveDropdown(null);
    } catch (err) {
      toast.error('Không thể thu hồi tin nhắn');
    }
  };

  useEffect(() => {
    if (chatContainerRef.current) {
      chatContainerRef.current.scrollTo({
        top: chatContainerRef.current.scrollHeight,
        behavior: 'smooth'
      });
    }
  }, [messages]);

  const handleSend = async (e) => {
    e.preventDefault();
    if (!content.trim() || !adminId) return;
    setSending(true);
    try {
      const msg = await chatService.sendMessage(adminId, content.trim());
      setMessages(prev => addMessage(prev, msg));
      setContent('');
    } catch (err) {
      toast.error('Gửi tin nhắn thất bại!');
    } finally {
      setSending(false);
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
    <div className="max-w-3xl mx-auto">
      <div className="bg-white rounded-xl border border-zinc-200 overflow-hidden flex flex-col" style={{ height: '72vh' }}>
        <div className="flex items-center justify-between px-4 sm:px-5 py-3.5 border-b border-zinc-200">
          <div className="flex items-center gap-3">
            <div className="w-10 h-10 bg-zinc-950 text-white rounded-full flex items-center justify-center">
              <MessageCircle className="w-5 h-5" />
            </div>
            <div>
              <h1 className="text-[15px]">Chat với cửa hàng</h1>
              <p className="text-xs text-zinc-500">Hỏi về sản phẩm, size hoặc đơn hàng</p>
            </div>
          </div>
          <button onClick={() => { if (adminId) loadHistory(); }} aria-label="Tải lại tin nhắn" className="p-2.5 text-zinc-600 hover:bg-zinc-100 rounded-lg">
            <RefreshCw className="w-4 h-4" />
          </button>
        </div>

        <div ref={chatContainerRef} className="flex-1 overflow-y-auto p-4 space-y-2 bg-zinc-50">
          {messages.length === 0 && (
            <div className="flex flex-col items-center justify-center h-full text-zinc-400">
              <MessageCircle className="w-12 h-12 mb-3 opacity-40" />
              <p className="text-sm text-zinc-600">Nhắn câu hỏi đầu tiên cho cửa hàng</p>
            </div>
          )}
          {messages.map((msg, i) => {
            const senderId = msg.sender?.id || msg.senderId;
            const isMe = String(senderId) === String(myUserId);
            return (
              <div key={i} className={`flex ${isMe ? 'justify-end' : 'justify-start'} group mb-2`}>
                {isMe && msg.status !== 'RECALLED' && (
                  <div className="md:opacity-0 group-hover:opacity-100 focus-within:opacity-100 transition-opacity flex items-center justify-center pr-2 relative">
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
                <div className={`max-w-xs md:max-w-sm px-3.5 py-2.5 rounded-xl text-[15px] ${msg.status === 'RECALLED' ? 'bg-transparent border border-zinc-200 text-zinc-400 italic rounded-md' : isMe ? 'bg-brand-600 text-white rounded-br-md' : 'bg-white text-zinc-800 border border-zinc-100 rounded-bl-md'}`}>
                  <p className="break-words leading-relaxed">{renderMessageContent(msg.content, msg.status === 'RECALLED' ? false : isMe)}</p>
                  <div className={`flex items-center justify-end gap-1 mt-1 text-[11px] ${msg.status === 'RECALLED' ? 'text-zinc-400' : isMe ? 'text-zinc-300' : 'text-zinc-400'}`}>
                     <span>{formatTime(msg.createdAt)}</span>
                     {isMe && msg.status !== 'RECALLED' && (msg.status === 'SEEN' ? <CheckCheck className="w-3 h-3 text-green-300" /> : <Check className="w-3 h-3" />)}
                  </div>
                </div>
              </div>
            );
          })}

        </div>

        <div className="p-4 border-t border-zinc-100 bg-white">
          <form onSubmit={handleSend} className="flex gap-3">
            <input type="text" value={content} onChange={e => setContent(e.target.value)} aria-label="Tin nhắn" placeholder="Nhập tin nhắn" className="input flex-1 min-w-0" disabled={sending} />
            <button type="submit" disabled={sending || !content.trim()} aria-label="Gửi" className="btn-primary !px-3.5">
              <Send className="w-4 h-4" />
            </button>
          </form>
        </div>
      </div>
    </div>
  );
};

// Admin và nhân viên trả lời khách ở hộp thư chung
const Chat = () => {
  const { isStaff } = useAuth();
  return isStaff ? <Navigate to="/admin/chat" replace /> : <CustomerChat />;
};

export default Chat;
