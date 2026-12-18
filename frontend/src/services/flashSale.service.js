import api from './api';

const flashSaleService = {
  // Đợt đang chạy và sắp tới
  getCurrent: async () => (await api.get('/flash-sales')).data,

  getAll: async () => (await api.get('/admin/flash-sales')).data,
  create: async (data) => (await api.post('/admin/flash-sales', data)).data,
  update: async (id, data) => (await api.put(`/admin/flash-sales/${id}`, data)).data,
  remove: async (id) => (await api.delete(`/admin/flash-sales/${id}`)).data,
};

export default flashSaleService;
