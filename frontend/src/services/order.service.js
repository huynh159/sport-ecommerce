import api from './api';

const orderService = {
  getMyOrders: async () => {
    const response = await api.get('/orders');
    return response.data;
  },

  createOrder: async (orderData) => {
    const response = await api.post('/orders', orderData);
    return response.data;
  },

  // Server tính giá, flash sale, voucher và phí ship; body giống hệt lúc đặt hàng
  quote: async (orderData) => {
    const response = await api.post('/orders/quote', orderData);
    return response.data;
  },

  getOrder: async (id) => {
    const response = await api.get(`/orders/${id}`);
    return response.data;
  },

  cancelOrder: async (id, reason) => {
    const response = await api.put(`/orders/${id}/cancel`, { reason });
    return response.data;
  },

  requestReturn: async (id, data) => {
    const response = await api.post(`/orders/${id}/return`, data);
    return response.data;
  },

  getAvailableCoupons: async (subtotal, shippingFee) => {
    const response = await api.get('/coupons/available', { params: { subtotal, shippingFee } });
    return response.data;
  },

  applyCoupon: async (code) => {
    const response = await api.get(`/coupons/apply/${encodeURIComponent(code)}`);
    return response.data;
  },

  createVnpayPayment: async (orderId) => {
    const response = await api.post(`/payment/vnpay/create-payment?orderId=${orderId}`);
    return response.data;
  },
};

export default orderService;
