import { useCallback, useEffect, useState } from 'react';
import { toast } from 'react-toastify';
import { Pencil, Plus, Trash2, X, Zap } from 'lucide-react';
import flashSaleService from '../../services/flashSale.service';
import productService from '../../services/product.service';
import { errorMessage, money } from '../../utils/order';
import { fromInput, toInput } from '../../utils/datetime';

const STATES = {
  RUNNING: { label: 'Đang diễn ra', badge: 'bg-green-100 text-green-700' },
  UPCOMING: { label: 'Sắp diễn ra', badge: 'bg-brand-100 text-brand-700' },
  ENDED: { label: 'Đã kết thúc', badge: 'bg-zinc-100 text-zinc-600' },
  DISABLED: { label: 'Đã tắt', badge: 'bg-red-100 text-red-600' },
};
const EMPTY = { name: '', startAt: '', endAt: '', isActive: true, items: [] };
const INPUT = 'w-full px-3 py-2 border rounded-lg focus:ring-2 focus:ring-brand-500 outline-none';

const AdminFlashSales = () => {
  const [sales, setSales] = useState([]);
  const [products, setProducts] = useState([]);
  const [loading, setLoading] = useState(true);
  const [form, setForm] = useState(null); // null = đang đóng
  const [saving, setSaving] = useState(false);

  const load = useCallback(async () => {
    try {
      setSales(await flashSaleService.getAll());
    } catch (err) {
      toast.error(errorMessage(err, 'Lỗi tải danh sách flash sale'));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    load();
    productService.getProducts(0, 500, '', null, true)
      .then(data => setProducts((data.content || []).filter(p => p.status === 'ACTIVE')))
      .catch(() => toast.error('Lỗi tải danh sách sản phẩm'));
  }, [load]);

  const openEdit = (sale) => setForm({
    id: sale.id, name: sale.name, startAt: toInput(sale.startAt), endAt: toInput(sale.endAt), isActive: sale.isActive,
    items: sale.items.map(i => ({
      productId: i.productId, name: i.product.name, price: i.product.price, stock: i.product.stock, sold: i.sold,
      salePrice: i.salePrice, quantity: i.quantity, perUserLimit: i.perUserLimit || '',
    })),
  });

  const addProduct = (id) => {
    const p = products.find(x => x.id === Number(id));
    if (!p || form.items.some(i => i.productId === p.id)) return;
    setForm(f => ({
      ...f,
      items: [...f.items, {
        productId: p.id, name: p.name, price: p.salePrice || p.price, stock: p.stock, sold: 0,
        salePrice: '', quantity: Math.min(10, p.stock), perUserLimit: 1,
      }],
    }));
  };

  const setItem = (productId, field, value) => setForm(f => ({
    ...f, items: f.items.map(i => (i.productId === productId ? { ...i, [field]: value } : i)),
  }));

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (form.items.length === 0) {
      toast.warning('Hãy thêm ít nhất một sản phẩm');
      return;
    }
    const payload = {
      name: form.name, startAt: fromInput(form.startAt), endAt: fromInput(form.endAt), isActive: form.isActive,
      items: form.items.map(i => ({
        productId: i.productId, salePrice: Number(i.salePrice), quantity: Number(i.quantity),
        perUserLimit: Number(i.perUserLimit) || null,
      })),
    };
    setSaving(true);
    try {
      if (form.id) await flashSaleService.update(form.id, payload);
      else await flashSaleService.create(payload);
      toast.success('Đã lưu flash sale');
      setForm(null);
      load();
    } catch (err) {
      toast.error(errorMessage(err, 'Không lưu được flash sale'));
    } finally {
      setSaving(false);
    }
  };

  const toggle = async (sale) => {
    try {
      await flashSaleService.update(sale.id, { isActive: !sale.isActive });
      load();
    } catch (err) {
      toast.error(errorMessage(err, 'Không cập nhật được'));
    }
  };

  const remove = async (sale) => {
    if (!window.confirm(`Xóa flash sale "${sale.name}"?`)) return;
    try {
      await flashSaleService.remove(sale.id);
      toast.success('Đã xóa');
      load();
    } catch (err) {
      toast.error(errorMessage(err, 'Không xóa được'));
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap justify-between items-center gap-3">
        <h1 className="font-display text-3xl sm:text-4xl leading-none text-zinc-950">Flash sale</h1>
        <button onClick={() => setForm(EMPTY)} className="btn-primary">
          <Plus className="w-5 h-5" /> Tạo đợt mới
        </button>
      </div>

      {loading ? <p className="text-center text-zinc-500 py-10">Đang tải...</p>
        : sales.length === 0 ? <p className="text-center text-zinc-500 py-10 bg-white rounded-2xl">Chưa có đợt flash sale nào</p>
        : sales.map(sale => (
          <div key={sale.id} className="bg-white p-6 rounded-2xl shadow-sm">
            <div className="flex flex-wrap justify-between items-start gap-4 mb-4">
              <div>
                <h2 className="font-bold text-lg text-zinc-800">
                  {sale.name} <span className={`ml-2 text-xs px-2 py-1 rounded-full ${STATES[sale.state].badge}`}>{STATES[sale.state].label}</span>
                </h2>
                <p className="text-sm text-zinc-500">{new Date(sale.startAt).toLocaleString('vi-VN')} đến {new Date(sale.endAt).toLocaleString('vi-VN')}</p>
              </div>
              <div className="flex items-center gap-2">
                <button onClick={() => toggle(sale)} className="text-sm px-3 py-1.5 border rounded-lg hover:bg-zinc-50">{sale.isActive ? 'Tắt' : 'Bật'}</button>
                <button onClick={() => openEdit(sale)} title="Sửa" className="p-2 text-brand-600 hover:bg-brand-50 rounded-lg"><Pencil className="w-4 h-4" /></button>
                <button onClick={() => remove(sale)} title="Xóa" className="p-2 text-red-500 hover:bg-red-50 rounded-lg"><Trash2 className="w-4 h-4" /></button>
              </div>
            </div>
            <table className="w-full text-sm text-left">
              <thead className="text-zinc-500"><tr><th className="py-2">Sản phẩm</th><th>Giá gốc</th><th>Giá flash</th><th>Đã bán / Số suất</th><th>Tối đa mỗi khách</th></tr></thead>
              <tbody>
                {sale.items.map(i => (
                  <tr key={i.id} className="border-t">
                    <td className="py-2 font-medium text-zinc-800">{i.product.name}</td>
                    <td className="text-zinc-500">{money(i.product.price)}</td>
                    <td className="font-semibold text-red-600">{money(i.salePrice)}</td>
                    <td>{i.sold} / {i.quantity}</td>
                    <td>{i.perUserLimit || 'Không giới hạn'}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ))}

      {form && (
        <div className="fixed inset-0 bg-black/50 flex items-center justify-center z-50 p-4">
          <form onSubmit={handleSubmit} className="bg-white rounded-2xl w-full max-w-4xl max-h-[90vh] overflow-y-auto p-6 space-y-4">
            <h2 className="text-xl font-bold">{form.id ? 'Sửa flash sale' : 'Tạo flash sale'}</h2>
            <div className="grid md:grid-cols-3 gap-4">
              <label className="text-sm">Tên đợt *<input required maxLength={255} value={form.name} onChange={e => setForm({ ...form, name: e.target.value })} className={INPUT} placeholder="VD: Săn sale 12h" /></label>
              <label className="text-sm">Bắt đầu *<input type="datetime-local" required value={form.startAt} onChange={e => setForm({ ...form, startAt: e.target.value })} className={INPUT} /></label>
              <label className="text-sm">Kết thúc *<input type="datetime-local" required value={form.endAt} onChange={e => setForm({ ...form, endAt: e.target.value })} className={INPUT} /></label>
            </div>
            <label className="flex items-center gap-2 text-sm"><input type="checkbox" checked={form.isActive} onChange={e => setForm({ ...form, isActive: e.target.checked })} /> Kích hoạt</label>

            <select value="" onChange={e => addProduct(e.target.value)} className={INPUT}>
              <option value="">+ Thêm sản phẩm vào đợt sale...</option>
              {products.filter(p => !form.items.some(i => i.productId === p.id)).map(p => (
                <option key={p.id} value={p.id}>{p.name}, {money(p.salePrice || p.price)}, kho {p.stock}</option>
              ))}
            </select>

            {form.items.map(i => (
              <div key={i.productId} className="grid grid-cols-2 md:grid-cols-[2fr_1fr_1fr_1fr_auto] gap-3 items-end border rounded-lg p-3">
                <div className="text-sm">
                  <p className="font-semibold text-zinc-800">{i.name}</p>
                  <p className="text-zinc-500">Giá {money(i.price)}, kho {i.stock}{i.sold > 0 ? `, đã bán ${i.sold} suất` : ''}</p>
                </div>
                <label className="text-xs text-zinc-600">Giá flash (đ)<input type="number" min="1" required value={i.salePrice} onChange={e => setItem(i.productId, 'salePrice', e.target.value)} className={INPUT} /></label>
                <label className="text-xs text-zinc-600">Số suất<input type="number" min={Math.max(1, i.sold)} required value={i.quantity} onChange={e => setItem(i.productId, 'quantity', e.target.value)} className={INPUT} /></label>
                <label className="text-xs text-zinc-600">Tối đa/khách<input type="number" min="1" value={i.perUserLimit} onChange={e => setItem(i.productId, 'perUserLimit', e.target.value)} className={INPUT} placeholder="Không giới hạn" /></label>
                <button type="button" disabled={i.sold > 0} title="Bỏ sản phẩm" onClick={() => setForm(f => ({ ...f, items: f.items.filter(x => x.productId !== i.productId) }))} className="p-2 text-red-500 disabled:text-zinc-300"><X className="w-5 h-5" /></button>
              </div>
            ))}

            <div className="flex justify-end gap-3 pt-4 border-t">
              <button type="button" onClick={() => setForm(null)} className="px-5 py-2 bg-zinc-100 rounded-xl">Hủy bỏ</button>
              <button type="submit" disabled={saving} className="px-5 py-2 bg-brand-600 text-white rounded-xl disabled:opacity-60">{saving ? 'Đang lưu...' : 'Lưu'}</button>
            </div>
          </form>
        </div>
      )}
    </div>
  );
};

export default AdminFlashSales;
