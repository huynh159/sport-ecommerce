// Tin vừa gửi đến từ cả API lẫn socket nên chỉ thêm khi chưa có
export const addMessage = (messages, message) =>
  messages.some(m => m.id === message.id) ? messages : [...messages, message];

// Một bên đã đọc thì tin của bên kia chuyển sang đã xem
export const applySeen = (messages, { customerId, readerId }) => {
  const readByCustomer = Number(readerId) === Number(customerId);
  return messages.map(m => {
    const fromCustomer = Number(m.senderId) === Number(customerId);
    return m.status === 'SENT' && fromCustomer !== readByCustomer ? { ...m, status: 'SEEN' } : m;
  });
};
