import { io } from 'socket.io-client';

// Cả trang dùng chung một kết nối: trình duyệt chỉ cho 6 kết nối mỗi máy chủ,
// mỗi component tự mở socket riêng thì các request API có thể bị kẹt lại chờ.
let shared = null; // { socket, token, users }

// Trả về đối tượng giống socket; disconnect() chỉ gỡ các handler của nơi gọi,
// kết nối thật đóng khi không còn ai dùng.
export const connectSocket = () => {
  const token = localStorage.getItem('token') || '';
  if (!shared || shared.token !== token) {
    shared = {
      token,
      users: 0,
      // Server nhận diện người dùng bằng token gửi lúc kết nối
      socket: io(import.meta.env.VITE_WS_URL || 'http://localhost:8080', {
        forceNew: true,
        auth: { token },
      }),
    };
  }
  const connection = shared;
  const { socket } = connection;
  const handlers = [];
  let active = true;
  connection.users += 1;

  return {
    get id() { return socket.id; },
    on(event, handler) {
      handlers.push([event, handler]);
      socket.on(event, handler);
      // Nơi gọi đến sau khi đã kết nối vẫn cần chạy handler 'connect'
      if (event === 'connect' && socket.connected) queueMicrotask(() => { if (active) handler(); });
    },
    emit(...args) {
      socket.emit(...args);
    },
    disconnect() {
      if (!active) return;
      active = false;
      handlers.forEach(([event, handler]) => socket.off(event, handler));
      connection.users -= 1;
      if (connection.users === 0) {
        socket.disconnect();
        if (shared === connection) shared = null;
      }
    },
  };
};
