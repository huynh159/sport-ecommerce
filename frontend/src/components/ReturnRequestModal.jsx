import { useState } from 'react';
import { toast } from 'react-toastify';
import orderService from '../services/order.service';
import productService from '../services/product.service';
import { errorMessage, money } from '../utils/order';

const REASONS = ['Sản phẩm lỗi, hư hỏng', 'Giao sai sản phẩm hoặc phân loại', 'Không đúng mô tả', 'Không vừa kích thước', 'Lý do khác'];

const ReturnRequestModal = ({ order, onClose, onDone }) => {
  const [reason, setReason] = useState(REASONS[0]);
  const [detail, setDetail] = useState('');
  const [images, setImages] = useState([]);
  const [busy, setBusy] = useState(false);

  const handleUpload = async (e) => {
    const files = Array.from(e.target.files);
    if (files.length === 0) return;
    setBusy(true);
    try {
      const uploaded = await Promise.all(files.map(file => productService.uploadImage(file)));
      setImages(prev => [...prev, ...uploaded.map(r => r.url)].slice(0, 5));
    } catch (err) {
      toast.error(errorMessage(err, 'Lỗi khi tải ảnh lên'));
    } finally {
      setBusy(false);
    }
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (reason === 'Lý do khác' && !detail.trim()) {
      toast.warning('Vui lòng mô tả lý do trả hàng');
      return;
    }
    setBusy(true);
    try {
      await orderService.requestReturn(order.id, {
        reason: detail.trim() ? `${reason}: ${detail.trim()}` : reason,
        images: images.length > 0 ? JSON.stringify(images) : null,
      });
      toast.success('Đã gửi yêu cầu trả hàng, vui lòng chờ cửa hàng duyệt');
      onDone();
    } catch (err) {
      toast.error(errorMessage(err, 'Không gửi được yêu cầu trả hàng'));
      setBusy(false);
    }
  };

  return (
    <div className="fixed inset-0 z-[100] flex items-center justify-center bg-black/60 p-4">
      <form onSubmit={handleSubmit} className="bg-white rounded-xl shadow-lg w-full max-w-lg p-6 space-y-4 max-h-[90vh] overflow-y-auto">
        <h2 className="text-lg text-zinc-950">Trả hàng đơn #{order.id}</h2>
        <p className="text-sm text-zinc-500">Trả toàn bộ đơn hàng, số tiền hoàn dự kiến {money(order.total)}.</p>
        <select value={reason} onChange={e => setReason(e.target.value)} className="input">
          {REASONS.map(r => <option key={r}>{r}</option>)}
        </select>
        <textarea
          value={detail}
          onChange={e => setDetail(e.target.value)}
          maxLength={800}
          rows="3"
          placeholder="Mô tả chi tiết, số tài khoản nhận tiền hoàn (nếu trả tiền mặt)..."
          className="input"
        />
        <div className="flex flex-wrap gap-2 items-center">
          {images.map(url => <img key={url} src={url} alt="Minh chứng" className="w-16 h-16 object-cover rounded border" />)}
          {images.length < 5 && <input type="file" multiple accept="image/*" disabled={busy} onChange={handleUpload} className="text-sm" />}
        </div>
        <div className="flex justify-end gap-3">
          <button type="button" onClick={onClose} className="btn-outline">Đóng</button>
          <button type="submit" disabled={busy} className="btn-primary">{busy ? 'Đang xử lý...' : 'Gửi yêu cầu'}</button>
        </div>
      </form>
    </div>
  );
};

export default ReturnRequestModal;
