import { useState, useEffect } from 'react';
import { couponService } from '../../services/coupon.service';
import { toast } from 'react-toastify';
import { describeCoupon, errorMessage, money } from '../../utils/order';
import { fromInput, toInput } from '../../utils/datetime';
import { Search, Plus, Trash2, Pencil, CheckCircle, XCircle } from 'lucide-react';

const EMPTY = {
  code: '', name: '', type: 'PERCENT', discountPercent: 10, discountAmount: '', maxDiscount: '', minOrderAmount: '',
  startAt: '', expiryDate: '', quantity: 100, perUserLimit: 1, isActive: true,
};

const AdminCoupons = () => {
  const [coupons, setCoupons] = useState([]);
  const [loading, setLoading] = useState(true);
  const [search, setSearch] = useState('');

  const [showModal, setShowModal] = useState(false);

  const [editing, setEditing] = useState(null);
  const [formData, setFormData] = useState(EMPTY);
  const set = (field) => (e) => setFormData(prev => ({ ...prev, [field]: e.target.value }));

  useEffect(() => {
    fetchCoupons();
  }, []);

  const fetchCoupons = async () => {
    try {
      setLoading(true);
      const { data } = await couponService.getAllCoupons();
      setCoupons(data);
    } catch (err) {
      toast.error('Lỗi khi tải danh sách mã giảm giá!');
    } finally {
      setLoading(false);
    }
  };

  const handleOpenModal = (coupon = null) => {
    setEditing(coupon);
    setFormData(coupon ? {
      code: coupon.code,
      name: coupon.name || '',
      type: coupon.type,
      discountPercent: coupon.discountPercent || '',
      discountAmount: coupon.discountAmount || '',
      maxDiscount: coupon.maxDiscount || '',
      minOrderAmount: coupon.minOrderAmount || '',
      startAt: toInput(coupon.startAt),
      expiryDate: coupon.expiryDate ? coupon.expiryDate.split('T')[0] : '',
      quantity: coupon.quantity,
      perUserLimit: coupon.perUserLimit || '',
      isActive: coupon.isActive,
    } : EMPTY);
    setShowModal(true);
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    const payload = {
      ...formData,
      discountPercent: formData.type === 'PERCENT' ? Number(formData.discountPercent) : 0,
      discountAmount: formData.type === 'FIXED' ? Number(formData.discountAmount) : null,
      maxDiscount: formData.type === 'FIXED' ? null : Number(formData.maxDiscount) || null,
      minOrderAmount: Number(formData.minOrderAmount) || 0,
      startAt: fromInput(formData.startAt),
      quantity: Number(formData.quantity),
      perUserLimit: Number(formData.perUserLimit) || null,
    };
    // Không đổi số lượng thì không gửi, tránh ghi đè số lượt khách vừa dùng
    if (editing && payload.quantity === editing.quantity) delete payload.quantity;
    try {
      if (editing) {
        await couponService.updateCoupon(editing.id, payload);
        toast.success('Cập nhật mã giảm giá thành công!');
      } else {
        await couponService.createCoupon(payload);
        toast.success('Thêm mã giảm giá mới thành công!');
      }
      setShowModal(false);
      fetchCoupons();
    } catch (err) {
      toast.error(errorMessage(err, 'Có lỗi xảy ra, vui lòng thử lại.'));
    }
  };

  const handleDelete = async (id, code) => {
    if (!window.confirm(`Xác nhận xóa mã "${code}"?`)) return;
    try {
      await couponService.deleteCoupon(id);
      toast.success('Đã xóa mã giảm giá!');
      setCoupons(prev => prev.filter(c => c.id !== id));
    } catch (err) {
      toast.error('Lỗi khi xóa mã!');
    }
  };

  const filteredCoupons = coupons.filter(c =>
    c.code?.toLowerCase().includes(search.toLowerCase())
  );

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap justify-between items-center gap-3">
        <h1 className="font-display text-3xl sm:text-4xl leading-none text-zinc-950">Mã giảm giá</h1>
        <button
          onClick={() => handleOpenModal()}
          className="btn-primary"
        >
          <Plus className="w-5 h-5" />
          Thêm mã mới
        </button>
      </div>

      <div className="bg-white p-6 rounded-2xl shadow-sm space-y-4 shadow-sm border border-zinc-100">
        <div className="relative">
          <Search className="absolute left-3 top-3 text-zinc-400 w-5 h-5" />
          <input
            type="text"
            placeholder="Tìm kiếm theo mã (code)..."
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            className="w-full pl-10 pr-4 py-2 border rounded-xl focus:ring-2 focus:ring-brand-500 focus:outline-none"
          />
        </div>

        {loading ? (
          <div className="text-center py-10 text-zinc-500">Đang tải dữ liệu...</div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left border-collapse">
              <thead>
                <tr className="bg-zinc-50 text-zinc-700 text-xs">
                  <th className="p-4 font-semibold rounded-tl-xl border-b">ID</th>
                  <th className="p-4 font-semibold border-b">Mã</th>
                  <th className="p-4 font-semibold border-b">Ưu đãi</th>
                  <th className="p-4 font-semibold border-b">Ngày hết hạn</th>
                  <th className="p-4 font-semibold border-b text-center">Số lượng</th>
                  <th className="p-4 font-semibold border-b">Trạng thái</th>
                  <th className="p-4 font-semibold border-b text-center rounded-tr-xl">Thao tác</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-zinc-100">
                {filteredCoupons.map((c) => (
                  <tr key={c.id} className="hover:bg-zinc-50 transition">
                    <td className="p-4 text-zinc-500 font-medium">#{c.id}</td>
                    <td className="p-4">
                      <span className="bg-brand-50 text-brand-700 px-3 py-1 rounded-lg font-bold">
                        {c.code}
                      </span>
                    </td>
                    <td className="p-4 font-medium text-red-500">
                      {describeCoupon(c)}
                      <p className="text-xs text-zinc-500 font-normal">
                        {c.minOrderAmount > 0 ? `Đơn từ ${money(c.minOrderAmount)}` : 'Mọi đơn hàng'}
                        {c.perUserLimit ? `, ${c.perUserLimit} lượt/khách` : ', không giới hạn/khách'}
                      </p>
                    </td>
                    <td className="p-4 text-zinc-600">
                      {c.startAt && <p className="text-xs">Từ {new Date(c.startAt).toLocaleString('vi-VN')}</p>}
                      {c.expiryDate ? new Date(c.expiryDate).toLocaleDateString('vi-VN') : 'Không giới hạn'}
                    </td>
                    <td className="p-4 text-center font-semibold text-zinc-700">
                      {c.quantity}
                    </td>
                    <td className="p-4">
                      {c.isActive ? (
                        <span className="flex items-center gap-1 text-green-600 font-medium text-sm bg-green-50 px-3 py-1 rounded-full w-max">
                          <CheckCircle className="w-4 h-4" /> Hoạt động
                        </span>
                      ) : (
                        <span className="flex items-center gap-1 text-red-600 font-medium text-sm bg-red-50 px-3 py-1 rounded-full w-max">
                          <XCircle className="w-4 h-4" /> Khóa
                        </span>
                      )}
                    </td>
                    <td className="p-4">
                      <div className="flex justify-center gap-2">
                        <button
                          onClick={() => handleOpenModal(c)}
                          className="p-2 text-brand-600 hover:bg-brand-50 rounded-lg transition"
                          title="Sửa"
                        >
                          <Pencil className="w-4 h-4" />
                        </button>
                        <button
                          onClick={() => handleDelete(c.id, c.code)}
                          className="p-2 text-red-500 hover:bg-red-50 rounded-lg transition"
                          title="Xóa"
                        >
                          <Trash2 className="w-4 h-4" />
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>

            {filteredCoupons.length === 0 && (
              <div className="text-center py-10 text-zinc-500">Không tìm thấy mã nào.</div>
            )}
          </div>
        )}
      </div>

      {showModal && (
        <div className="fixed inset-0 bg-black/50 flex place-items-center justify-center z-50 p-4 backdrop-blur-sm">
          <div className="bg-white rounded-2xl w-full max-w-lg max-h-[90vh] overflow-y-auto shadow-lg">
            <div className="bg-zinc-800 p-4 border-b">
              <h2 className="text-xl font-bold text-white">
                {editing ? 'Cập nhật mã giảm giá' : 'Thêm mã mới'}
              </h2>
            </div>

            <form onSubmit={handleSubmit} className="p-6 space-y-4">
              <div>
                <label className="label">Mã (CODE) *</label>
                <input
                  type="text"
                  required
                  value={formData.code}
                  onChange={(e) => setFormData({...formData, code: e.target.value.toUpperCase()})}
                  className="w-full px-4 py-2 border rounded-xl focus:ring-2 focus:ring-brand-500"
                  placeholder="VD: SUMMER2024"
                />
              </div>

              <div>
                <label className="label">Tên hiển thị</label>
                <input type="text" value={formData.name} onChange={set('name')} className="w-full px-4 py-2 border rounded-xl focus:ring-2 focus:ring-brand-500" placeholder="VD: Siêu sale 12.12" />
              </div>

              <div>
                <label className="label">Loại ưu đãi *</label>
                <select value={formData.type} onChange={set('type')} className="w-full px-4 py-2 border rounded-xl focus:ring-2 focus:ring-brand-500">
                  <option value="PERCENT">Giảm theo phần trăm</option>
                  <option value="FIXED">Giảm số tiền cố định</option>
                  <option value="FREE_SHIPPING">Miễn phí vận chuyển</option>
                </select>
              </div>

              <div className="grid grid-cols-2 gap-4">
                {formData.type === 'PERCENT' && (
                  <div>
                    <label className="label">Phần trăm giảm (%) *</label>
                    <input type="number" min="1" max="100" required value={formData.discountPercent} onChange={set('discountPercent')} className="w-full px-4 py-2 border rounded-xl focus:ring-2 focus:ring-brand-500" />
                  </div>
                )}
                {formData.type === 'FIXED' && (
                  <div>
                    <label className="label">Số tiền giảm (đ) *</label>
                    <input type="number" min="1" required value={formData.discountAmount} onChange={set('discountAmount')} className="w-full px-4 py-2 border rounded-xl focus:ring-2 focus:ring-brand-500" />
                  </div>
                )}
                {formData.type !== 'FIXED' && (
                  <div>
                    <label className="label">Giảm tối đa (đ)</label>
                    <input type="number" min="1" value={formData.maxDiscount} onChange={set('maxDiscount')} className="w-full px-4 py-2 border rounded-xl focus:ring-2 focus:ring-brand-500" placeholder="Không giới hạn" />
                  </div>
                )}
                <div>
                  <label className="label">Đơn tối thiểu (đ)</label>
                  <input type="number" min="0" value={formData.minOrderAmount} onChange={set('minOrderAmount')} className="w-full px-4 py-2 border rounded-xl focus:ring-2 focus:ring-brand-500" placeholder="0" />
                </div>
                <div>
                  <label className="label">Bắt đầu từ</label>
                  <input type="datetime-local" value={formData.startAt} onChange={set('startAt')} className="w-full px-4 py-2 border rounded-xl focus:ring-2 focus:ring-brand-500" />
                </div>
                <div>
                  <label className="label">Dùng đến hết ngày *</label>
                  <input type="date" required value={formData.expiryDate} onChange={set('expiryDate')} className="w-full px-4 py-2 border rounded-xl focus:ring-2 focus:ring-brand-500" />
                </div>
                <div>
                  <label className="label">Số lượt còn lại *</label>
                  <input type="number" min="0" required value={formData.quantity} onChange={set('quantity')} className="w-full px-4 py-2 border rounded-xl focus:ring-2 focus:ring-brand-500" />
                </div>
                <div>
                  <label className="label">Số lượt mỗi khách</label>
                  <input type="number" min="1" value={formData.perUserLimit} onChange={set('perUserLimit')} className="w-full px-4 py-2 border rounded-xl focus:ring-2 focus:ring-brand-500" placeholder="Không giới hạn" />
                </div>
              </div>

              <div className="flex items-center gap-2 pt-2">
                <input
                  type="checkbox"
                  id="isActive"
                  checked={formData.isActive}
                  onChange={(e) => setFormData({...formData, isActive: e.target.checked})}
                  className="w-4 h-4 text-brand-600 rounded"
                />
                <label htmlFor="isActive" className="text-sm font-medium text-zinc-700">
                  Cho phép hoạt động (Kích hoạt)
                </label>
              </div>

              <div className="flex justify-end gap-3 pt-6 border-t mt-6">
                <button
                  type="button"
                  onClick={() => setShowModal(false)}
                  className="px-5 py-2 text-zinc-600 bg-zinc-100 hover:bg-zinc-200 rounded-xl transition font-medium"
                >
                  Hủy bỏ
                </button>
                <button
                  type="submit"
                  className="px-5 py-2 bg-brand-600 hover:bg-brand-700 text-white rounded-xl transition font-medium"
                >
                  {editing ? 'Lưu thay đổi' : 'Tạo mới'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
};

export default AdminCoupons;

