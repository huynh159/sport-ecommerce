import api from './api';

const adminService = {
  getStats: async (year = null, range = 'year', startDate = null, endDate = null) => {
    const response = await api.get('/admin/stats', {
      params: { year, range, startDate, endDate }
    });
    return response.data;
  },

  getUsers: async () => {
    const response = await api.get('/admin/users');
    return response.data;
  },

  toggleLockUser: async (id) => {
    const response = await api.put(`/admin/users/${id}/toggle-lock`);
    return response.data;
  },

  // Notifications
  getNotifications: async () => {
    const response = await api.get('/notifications');
    return response.data;
  },

  markNotificationRead: async (id) => {
    const response = await api.put(`/notifications/${id}/read`);
    return response.data;
  },

  deleteNotification: async (id) => (await api.delete(`/notifications/${id}`)).data,

  // Admin Orders
  getAllOrders: async () => {
    const response = await api.get('/admin/orders');
    return response.data;
  },

  updateOrderStatus: async (id, status, reason) =>
    (await api.put(`/admin/orders/${id}/status`, { status, reason })).data,

  confirmRefund: async (id, note) => (await api.put(`/admin/orders/${id}/refund`, { note })).data,

  // action: approve, reject, receive
  handleReturn: async (returnId, action, data) =>
    (await api.put(`/admin/returns/${returnId}/${action}`, data)).data,

  // Coupons
  getCoupons: async () => {
    const response = await api.get('/admin/coupons');
    return response.data;
  },

  createCoupon: async (couponData) => {
    const response = await api.post('/admin/coupons', couponData);
    return response.data;
  },

  toggleCoupon: async (id) => {
    const response = await api.put(`/admin/coupons/${id}/toggle`);
    return response.data;
  },
};

export default adminService;
