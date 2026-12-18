import { useState, useEffect } from 'react';
import { toast } from 'react-toastify';
import { 
  ShoppingBag, Plus, Pencil, Trash2, X, Check, 
  Upload, ImageIcon, Sparkles, Brain, Loader2,
  Search, Filter, ExternalLink, ChevronRight,
  MoreVertical, AlertCircle, Settings, Pin
} from 'lucide-react';
import productService from '../../services/product.service';
import { motion, AnimatePresence } from 'framer-motion';

const AdminProducts = () => {
  const [products, setProducts] = useState([]);
  const [categories, setCategories] = useState([]);
  const [loading, setLoading] = useState(true);
  const [showModal, setShowModal] = useState(false);
  const [editProduct, setEditProduct] = useState(null);

  // Category Management State
  const [showCategoryModal, setShowCategoryModal] = useState(false);
  const [categoryForm, setCategoryForm] = useState({ id: null, name: '', description: '' });
  const [editingCategory, setEditingCategory] = useState(false);
  const [categoryLoading, setCategoryLoading] = useState(false);

  const initialForm = {
      name: '', price: '', salePrice: '', sku: '',
      description: '', stock: '', imageUrl: '', imageUrls: [],
      categoryId: '', status: 'ACTIVE', brand: '', variations: '[]'
  };
  const [form, setForm] = useState(initialForm);
  const [saving, setSaving] = useState(false);
  const [bulkColors, setBulkColors] = useState('');
  const [bulkSizes, setBulkSizes] = useState('');
  const [uploadingImage, setUploadingImage] = useState(false);
  const [uploadingImages, setUploadingImages] = useState(false);
  const [search, setSearch] = useState('');
  const [embedStatus, setEmbedStatus] = useState(null);
  const [embedding, setEmbedding] = useState(false);

  const loadCategories = async () => {
    try {
      const data = await productService.getCategories();
      setCategories(Array.isArray(data) ? data : []);
    } catch (err) {
      console.error(err);
    }
  };

  const fetchData = async () => {
    try {
      setLoading(true);
      const [pData, cData] = await Promise.all([
        productService.getProducts(0, 500, '', null, true),
        productService.getCategories()
      ]);
      setProducts(pData.content || pData);
      setCategories(Array.isArray(cData) ? cData : []);
    } catch (error) {
      toast.error('Lỗi khi tải dữ liệu');
      console.error(error);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => { fetchData(); }, []);
  useEffect(() => {
    productService.getEmbedStatus().then(data => setEmbedStatus(data)).catch(() => {});
  }, []);

  // Tự động cập nhật tổng kho khi biến thể thay đổi
  useEffect(() => {
    try {
      const vars = JSON.parse(form.variations || '[]');
      if (vars.length > 0) {
        const total = vars.reduce((sum, v) => sum + (parseInt(v.stock) || 0), 0);
        if (total !== parseInt(form.stock)) {
          setForm(f => ({ ...f, stock: total }));
        }
      }
    } catch (e) {}
  }, [form.variations]);

  const handleGenerateEmbeddings = async () => {
    if (!window.confirm('Tạo vector AI cho tất cả sản phẩm?')) return;
    setEmbedding(true);
    try {
      const result = await productService.generateAllEmbeddings();
      toast.success(result.message);
      const newStatus = await productService.getEmbedStatus();
      setEmbedStatus(newStatus);
    } catch (err) {
      toast.error('Lỗi khi tạo vector AI');
    } finally {
      setEmbedding(false);
    }
  };

  const openAdd = () => {
    setEditProduct(null);
    setForm({ ...initialForm, categoryId: categories.length > 0 ? categories[0].id : '', variations: '[]' });
    setBulkColors('');
    setBulkSizes('');
    setShowModal(true);
  };

  const openEdit = (p) => {
    setEditProduct(p);
    setBulkColors('');
    setBulkSizes('');
    setForm({
        name: p.name,
        price: p.price,
        salePrice: p.salePrice || '',
        sku: p.sku || '',
        description: p.description || '',
        stock: p.stock,
        imageUrl: p.imageUrl || '',
        imageUrls: p.imageUrls || [],
        categoryId: p.category?.id || '',
        status: p.status || 'ACTIVE',
        brand: p.brand || '',
        variations: p.variations || '[]',
    });
    setShowModal(true);
  };

  const handleImageUpload = async (e) => {
      const file = e.target.files[0];
      if (!file) return;
      setUploadingImage(true);
      try {
          const res = await productService.uploadImage(file);
          setForm(f => ({ ...f, imageUrl: res.url }));
          toast.success("Tải ảnh chính thành công");
      } catch (err) {
          toast.error("Lỗi khi tải ảnh lên");
      } finally {
          setUploadingImage(false);
      }
  };

  const handleMultipleImagesUpload = async (e) => {
    const files = Array.from(e.target.files);
    if (files.length === 0) return;
    setUploadingImages(true);
    try {
        const uploadPromises = files.map(file => productService.uploadImage(file));
        const results = await Promise.all(uploadPromises);
        const newUrls = results.map(r => r.url);
        setForm(f => ({ ...f, imageUrls: [...(f.imageUrls || []), ...newUrls] }));
        toast.success(`Đã tải lên ${newUrls.length} ảnh phụ`);
    } catch (err) {
        toast.error("Lỗi khi tải một hoặc nhiều ảnh");
    } finally {
        setUploadingImages(false);
    }
  };

  const handleSave = async (e) => {
    e.preventDefault();
    if (!form.name || !form.price || !form.categoryId) {
      toast.warning('Vui lòng điền đủ thông tin!');
      return;
    }
    setSaving(true);
    try {
      let parsedVariations = [];
      try { parsedVariations = JSON.parse(form.variations || '[]'); } catch(e) {}

      let totalStock = parseInt(form.stock) || 0;
      if (parsedVariations.length > 0) {
        totalStock = parsedVariations.reduce((sum, v) => sum + (parseInt(v.stock) || 0), 0);
      }

      const payload = {
          ...form,
          price: parseFloat(form.price),
          salePrice: form.salePrice ? parseFloat(form.salePrice) : null,
          stock: totalStock,
          categoryId: parseInt(form.categoryId)
      };
      if (editProduct) {
        const oldVariations = editProduct.variations || '[]';
        if (totalStock === editProduct.stock && form.variations === oldVariations) {
          // Không sửa kho thì không gửi, tránh ghi đè số lượng khách vừa mua
          delete payload.stock;
          delete payload.variations;
        } else {
          payload.expectedStock = editProduct.stock;
          payload.expectedVariations = oldVariations;
        }
        await productService.updateProduct(editProduct.id, payload);
        toast.success('Cập nhật thành công!');
      } else {
        await productService.createProduct(payload);
        toast.success('Thêm thành công!');
      }
      setShowModal(false);
      fetchData();
    } catch (err) {
      toast.error(err.response?.data?.message || 'Có lỗi xảy ra!');
    } finally {
      setSaving(false);
    }
  };

  const handleDelete = async (id) => {
    if (!window.confirm('Chắc chắn xóa sản phẩm này?')) return;
    try {
      await productService.deleteProduct(id);
      toast.success('Xóa thành công');
      fetchData();
    } catch (err) {
      toast.error('Lỗi khi xóa sản phẩm');
    }
  };

  const handleTogglePin = async (id) => {
    try {
      await productService.togglePinProduct(id);
      toast.success('Cập nhật trạng thái ghim thành công');
      fetchData();
    } catch (err) {
      toast.error('Lỗi khi ghim sản phẩm');
    }
  };

  // Category Management Logic
  const handleOpenCategoryModal = () => {
    setCategoryForm({ id: null, name: '', description: '' });
    setEditingCategory(false);
    setShowCategoryModal(true);
  };

  const handleSaveCategory = async () => {
    if (!categoryForm.name.trim()) {
      toast.error('Vui lòng nhập tên danh mục');
      return;
    }
    setCategoryLoading(true);
    try {
      if (editingCategory && categoryForm.id) {
        await productService.updateCategory(categoryForm.id, { name: categoryForm.name, description: categoryForm.description });
        toast.success('Cập nhật danh mục thành công');
      } else {
        await productService.createCategory({ name: categoryForm.name, description: categoryForm.description });
        toast.success('Thêm danh mục mới thành công');
      }
      setCategoryForm({ id: null, name: '', description: '' });
      setEditingCategory(false);
      await loadCategories();
    } catch (err) {
      toast.error(err?.response?.data?.error || 'Lỗi khi lưu danh mục');
    } finally {
      setCategoryLoading(false);
    }
  };

  const handleEditCategoryClick = (cat) => {
    setCategoryForm({ id: cat.id, name: cat.name, description: cat.description || '' });
    setEditingCategory(true);
  };

  const handleDeleteCategory = async (id) => {
    if (!window.confirm('Bạn có chắc muốn xóa danh mục này?')) return;
    setCategoryLoading(true);
    try {
      await productService.deleteCategory(id);
      toast.success('Đã xóa danh mục');
      await loadCategories();
    } catch (err) {
      toast.error(err?.response?.data?.error || 'Lỗi khi xóa danh mục');
    } finally {
      setCategoryLoading(false);
    }
  };

  const filteredProducts = products.filter(p =>
    p.name?.toLowerCase().includes(search.toLowerCase()) || 
    p.sku?.toLowerCase().includes(search.toLowerCase())
  );

  return (
    <div className="space-y-8 pb-10">
      {/* Header Section */}
      <div className="flex flex-col md:flex-row md:items-center justify-between gap-6">
        <div>
          <h1 className="font-display text-3xl sm:text-4xl leading-none text-zinc-950">Sản phẩm</h1>
          <p className="text-zinc-500 font-medium mt-1">Quản lý kho, giá và danh mục.</p>
        </div>
        <button onClick={openAdd} className="btn-primary">
          <Plus className="w-5 h-5" /> Thêm sản phẩm
        </button>
      </div>

      {/* AI & Search Bar Group */}
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        {/* Search Input */}
        <div className="lg:col-span-2 relative self-center">
          <Search className="absolute left-3.5 top-1/2 -translate-y-1/2 w-5 h-5 text-zinc-400" />
          <input
            type="text"
            placeholder="Tìm theo tên, mã SKU hoặc thương hiệu..."
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            className="input !pl-11 !py-3"
          />
        </div>

        {/* AI Vector Search Panel */}
        <div className="bg-white border border-zinc-200 rounded-xl px-4 py-3 flex items-center justify-between group">
          <div className="flex items-center gap-4">
            <Brain className="w-6 h-6 text-zinc-500" />
            <div>
              <h3 className="text-sm font-bold flex items-center gap-1.5">
                Dữ liệu tìm kiếm AI
              </h3>
              <p className="text-xs text-zinc-500">
                {embedStatus ? `Đã đồng bộ ${embedStatus.percentage}%` : 'Đang kiểm tra...'}
              </p>
            </div>
          </div>
          <button 
            onClick={handleGenerateEmbeddings} 
            disabled={embedding}
            title="Đồng bộ lại" aria-label="Đồng bộ lại dữ liệu tìm kiếm AI"
            className="btn-outline !px-2.5"
          >
            {embedding ? <Loader2 className="w-5 h-5 animate-spin" /> : <TrendingUp className="w-5 h-5" />}
          </button>
        </div>
      </div>

      {/* Products Table - Re-designed */}
      <div className="bg-white rounded-2xl shadow-sm border border-zinc-100 overflow-hidden">
        <div className="overflow-x-auto custom-scrollbar">
          <table className="w-full">
            <thead>
              <tr className="bg-zinc-50/50 border-b border-zinc-100">
                <th className="px-4 lg:px-6 py-4 text-left text-xs font-semibold text-zinc-600 whitespace-nowrap">Sản phẩm</th>
                <th className="px-4 lg:px-6 py-4 text-left text-xs font-semibold text-zinc-600 whitespace-nowrap">Danh mục</th>
                <th className="px-4 lg:px-6 py-4 text-right text-xs font-semibold text-zinc-600 whitespace-nowrap">Tồn kho</th>
                <th className="px-4 lg:px-6 py-4 text-right text-xs font-semibold text-zinc-600 whitespace-nowrap">Trạng thái</th>
                <th className="px-4 lg:px-6 py-4 text-center text-xs font-semibold text-zinc-600 whitespace-nowrap">Thao tác</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-zinc-50">
              <AnimatePresence>
                {loading ? (
                  <tr><td colSpan={5} className="py-20 text-center"><Loader2 className="w-8 h-8 animate-spin mx-auto text-brand-500" /></td></tr>
                ) : filteredProducts.length === 0 ? (
                  <tr><td colSpan={5} className="py-20 text-center text-zinc-400 font-bold italic">Chưa có sản phẩm nào được tìm thấy...</td></tr>
                ) : filteredProducts.map((p, i) => (
                  <motion.tr 
                    initial={{ opacity: 0, y: 10 }}
                    animate={{ opacity: 1, y: 0 }}
                    transition={{ delay: i * 0.02 }}
                    key={p.id} 
                    className="group hover:bg-zinc-50/80 transition-colors"
                  >
                    <td className="px-4 lg:px-6 py-4">
                      <div className="flex items-center gap-5">
                        <div className="w-16 h-16 rounded-2xl overflow-hidden bg-zinc-100 border border-zinc-200 flex-shrink-0 group-hover:scale-105 transition-transform duration-300">
                          {p.imageUrl ? (
                            <img src={p.imageUrl} alt={p.name} className="w-full h-full object-cover" />
                          ) : (
                            <ImageIcon className="w-6 h-6 text-zinc-300 mx-auto mt-5" />
                          )}
                        </div>
                        <div className="min-w-[180px]">
                          <h4 className="font-bold text-zinc-800 line-clamp-1">{p.name}</h4>
                          <div className="flex items-center gap-2 mt-1">
                            <span className="text-xs font-bold text-brand-600 bg-brand-50 px-2 py-0.5 rounded whitespace-nowrap">{p.sku || 'Chưa có SKU'}</span>
                            <span className="text-xs font-semibold text-zinc-900 whitespace-nowrap">{p.price?.toLocaleString('vi-VN')} ₫</span>
                          </div>
                        </div>
                      </div>
                    </td>
                    <td className="px-4 lg:px-6 py-4">
                      <div className="flex flex-col gap-1">
                        <span className="text-sm font-bold text-zinc-700">{p.category?.name || 'Chưa phân loại'}</span>
                        <span className="text-[11px] font-bold text-zinc-400">{p.brand || 'Không có hãng'}</span>
                      </div>
                    </td>
                    <td className="px-4 lg:px-6 py-4 text-right">
                      <div className="flex flex-col items-end gap-1.5">
                        <span className={`text-sm font-bold ${
                          p.stock > 10 ? 'text-emerald-600' : p.stock > 0 ? 'text-amber-600' : 'text-rose-600'
                        }`}>
                          {p.stock}
                        </span>
                        <div className="w-20 h-1.5 bg-zinc-100 rounded-full overflow-hidden">
                          <div 
                            className={`h-full rounded-full ${p.stock > 10 ? 'bg-emerald-500' : p.stock > 0 ? 'bg-amber-500' : 'bg-rose-500'}`} 
                            style={{ width: `${Math.min(p.stock, 100)}%` }}
                          />
                        </div>
                      </div>
                    </td>
                    <td className="px-4 lg:px-6 py-4 text-right">
                      <span className={`inline-flex items-center gap-1.5 px-2.5 py-1 rounded-md whitespace-nowrap text-xs font-bold ${
                        p.status === 'ACTIVE' ? 'bg-emerald-50 text-emerald-700 border border-emerald-100' : 'bg-zinc-100 text-zinc-500'
                      }`}>
                        <div className={`w-1.5 h-1.5 rounded-full ${p.status === 'ACTIVE' ? 'bg-emerald-500' : 'bg-zinc-400'}`} />
                        {p.status === 'ACTIVE' ? 'Đang bán' : 'Đang ẩn'}
                      </span>
                    </td>
                    <td className="px-4 lg:px-6 py-4">
                      <div className="flex items-center justify-center gap-2">
                        <button 
                          onClick={() => handleTogglePin(p.id)} 
                          title={p.isPinned ? "Bỏ ghim" : "Ghim lên trang chủ"}
                          className={`p-2.5 bg-white border border-zinc-100 rounded-xl shadow-sm transition-all ${
                            p.isPinned ? 'text-amber-500 hover:bg-amber-500 hover:text-white' : 'text-zinc-400 hover:text-amber-500 hover:bg-amber-50'
                          }`}
                        >
                          <Pin className="w-4 h-4" />
                        </button>
                        <button onClick={() => openEdit(p)} title="Sửa" aria-label={`Sửa ${p.name}`} className="p-2.5 bg-white border border-zinc-100 text-brand-600 hover:bg-brand-600 hover:text-white rounded-xl shadow-sm transition-all">
                          <Pencil className="w-4 h-4" />
                        </button>
                        <button onClick={() => handleDelete(p.id)} title="Xóa" aria-label={`Xóa ${p.name}`} className="p-2.5 bg-white border border-zinc-100 text-rose-500 hover:bg-rose-500 hover:text-white rounded-xl shadow-sm transition-all">
                          <Trash2 className="w-4 h-4" />
                        </button>
                      </div>
                    </td>
                  </motion.tr>
                ))}
              </AnimatePresence>
            </tbody>
          </table>
        </div>
      </div>

      {/* Modern Modal - Re-designed */}
      <AnimatePresence>
        {showModal && (
          <div className="fixed inset-0 z-[60] flex items-center justify-center p-4">
            <motion.div 
              initial={{ opacity: 0 }}
              animate={{ opacity: 1 }}
              exit={{ opacity: 0 }}
              onClick={() => setShowModal(false)}
              className="absolute inset-0 bg-zinc-900/60 backdrop-blur-sm" 
            />
            
            <motion.div 
              initial={{ opacity: 0, scale: 0.95, y: 20 }}
              animate={{ opacity: 1, scale: 1, y: 0 }}
              exit={{ opacity: 0, scale: 0.95, y: 20 }}
              className="relative bg-white w-full max-w-5xl rounded-2xl shadow-lg flex flex-col max-h-[90vh] overflow-hidden"
            >
              <div className="p-5 sm:px-8 border-b border-zinc-100 flex items-center justify-between">
                <div className="flex items-center gap-4">
                  <div className="w-12 h-12 bg-brand-50 rounded-2xl flex items-center justify-center">
                    <Plus className="w-6 h-6 text-brand-600" />
                  </div>
                  <div>
                    <h2 className="text-2xl font-display font-bold text-zinc-800 tracking-tight">
                      {editProduct ? 'Sửa sản phẩm' : 'Thêm sản phẩm'}
                    </h2>
                    <p className="text-sm text-zinc-400 font-medium">Thông tin, giá, kho và phân loại</p>
                  </div>
                </div>
                <button onClick={() => setShowModal(false)} className="p-3 hover:bg-zinc-100 rounded-full transition-colors">
                  <X className="w-6 h-6 text-zinc-400" />
                </button>
              </div>

              <form onSubmit={handleSave} className="flex-1 overflow-y-auto custom-scrollbar p-5 sm:p-8 space-y-10">
                
                {/* Section: Basic Information */}
                <div className="grid lg:grid-cols-12 gap-12">
                  <div className="lg:col-span-4 space-y-6">
                    <h3 className="text-base font-semibold text-zinc-900 mb-4">Hình ảnh</h3>
                    
                    {/* Main Image */}
                    <div className="space-y-2">
                      <label className="text-xs font-bold text-zinc-500 px-1">Ảnh chính</label>
                      <div className="aspect-square rounded-2xl bg-zinc-100 border-2 border-dashed border-zinc-200 flex flex-col items-center justify-center relative overflow-hidden group">
                        {form.imageUrl ? (
                          <img src={form.imageUrl} className="w-full h-full object-cover" />
                        ) : (
                          <ImageIcon className="w-12 h-12 text-zinc-300" />
                        )}
                        <label className="absolute inset-0 flex items-center justify-center bg-zinc-900/60 opacity-0 group-hover:opacity-100 transition-opacity cursor-pointer">
                          <Upload className="w-8 h-8 text-white mb-2" />
                          <input type="file" className="hidden" onChange={handleImageUpload} />
                        </label>
                        {uploadingImage && <div className="absolute inset-0 bg-white/80 flex items-center justify-center"><Loader2 className="w-8 h-8 animate-spin text-brand-500" /></div>}
                      </div>
                    </div>

                    {/* Secondary Images (imageUrls) */}
                    <div className="space-y-4 pt-4">
                      <div className="flex items-center justify-between">
                        <label className="text-xs font-bold text-zinc-500 px-1">Ảnh phụ (Gallery)</label>
                        <label className="cursor-pointer text-brand-600 hover:text-brand-800 flex items-center gap-1">
                          <Plus className="w-4 h-4" />
                          <span className="text-xs font-bold">Thêm ảnh</span>
                          <input type="file" multiple className="hidden" onChange={handleMultipleImagesUpload} />
                        </label>
                      </div>

                      <div className="grid grid-cols-3 gap-2">
                        {form.imageUrls?.map((url, idx) => (
                          <div key={idx} className="aspect-square rounded-xl bg-zinc-100 relative group overflow-hidden border border-zinc-200">
                            <img src={url} className="w-full h-full object-cover" />
                            <button 
                              type="button"
                              onClick={() => setForm(f => ({ ...f, imageUrls: f.imageUrls.filter((_, i) => i !== idx) }))}
                              className="absolute top-1 right-1 p-1 bg-rose-500 text-white rounded-full opacity-0 group-hover:opacity-100 transition-opacity"
                            >
                              <X className="w-3 h-3" />
                            </button>
                          </div>
                        ))}
                        {uploadingImages && (
                          <div className="aspect-square rounded-xl bg-zinc-50 border border-dashed border-zinc-200 flex items-center justify-center">
                            <Loader2 className="w-5 h-5 animate-spin text-brand-500" />
                          </div>
                        )}
                      </div>
                    </div>
                  </div>

                  <div className="lg:col-span-8 space-y-8">
                    <h3 className="text-base font-semibold text-zinc-900 mb-4">Thông tin chính</h3>
                    <div className="grid grid-cols-2 gap-6">
                      <div className="col-span-2">
                        <label className="text-xs font-semibold text-zinc-600 mb-2 block">Tên sản phẩm</label>
                        <input 
                          type="text" value={form.name} onChange={e => setForm(f => ({ ...f, name: e.target.value }))}
                          className="w-full bg-zinc-50 border-none rounded-xl p-4 font-bold text-zinc-800 outline-none focus:ring-2 focus:ring-brand-500/20"
                        />
                      </div>
                      <div>
                        <label className="text-xs font-semibold text-zinc-600 mb-2 block">Mã SKU</label>
                        <input 
                          type="text" value={form.sku} onChange={e => setForm(f => ({ ...f, sku: e.target.value }))}
                          className="w-full bg-zinc-50 border-none rounded-xl p-4 font-bold text-zinc-800 outline-none focus:ring-2 focus:ring-brand-500/20"
                        />
                      </div>
                      <div>
                        <div className="flex items-center justify-between mb-2">
                          <label className="text-xs font-bold text-zinc-400 block">Danh mục</label>
                          <button 
                            type="button" 
                            onClick={handleOpenCategoryModal}
                            className="text-xs text-brand-500 hover:text-brand-700 font-bold flex items-center gap-1"
                          >
                            <Settings className="w-3 h-3" /> Quản lý danh mục
                          </button>
                        </div>
                        <select 
                          value={form.categoryId} onChange={e => setForm(f => ({ ...f, categoryId: e.target.value }))}
                          className="w-full bg-zinc-50 border-none rounded-xl p-4 font-bold text-zinc-800 outline-none focus:ring-2 focus:ring-brand-500/20"
                        >
                          <option value="">Chọn danh mục</option>
                          {categories.map(c => <option key={c.id} value={c.id}>{c.name}</option>)}
                        </select>
                      </div>
                    </div>
                  </div>
                </div>

                {/* Section: Pricing & Stock */}
                <div className="space-y-6">
                  <h3 className="text-base font-semibold text-zinc-900 mb-4">Giá và tồn kho</h3>
                  <div className="grid md:grid-cols-3 gap-8 p-8 bg-zinc-50 rounded-2xl border border-zinc-100">
                    <div>
                      <label className="text-xs font-semibold text-zinc-600 mb-2 block text-brand-600">Giá gốc (₫)</label>
                      <input 
                        type="number" value={form.price} onChange={e => setForm(f => ({ ...f, price: e.target.value }))}
                        className="w-full bg-white border-none rounded-2xl p-4 font-bold text-2xl text-zinc-800 shadow-inner"
                      />
                    </div>
                    <div>
                      <label className="text-xs font-semibold text-zinc-600 mb-2 block text-rose-500">Giá khuyến mãi (₫)</label>
                      <input 
                        type="number" value={form.salePrice} onChange={e => setForm(f => ({ ...f, salePrice: e.target.value }))}
                        className="w-full bg-white border-none rounded-2xl p-4 font-bold text-2xl text-rose-600 shadow-inner"
                      />
                    </div>
                    <div>
                      <label className="text-xs font-semibold text-zinc-600 mb-2 block">Tồn kho</label>
                      <input 
                        type="number" value={form.stock} disabled
                        className="w-full bg-zinc-200/50 border-none rounded-2xl p-4 font-bold text-2xl text-zinc-500 shadow-inner"
                      />
                    </div>
                  </div>
                </div>

                {/* Section: Description */}
                <div className="space-y-4">
                  <h3 className="text-base font-semibold text-zinc-900 mb-4">Mô tả</h3>
                  <textarea 
                    value={form.description} onChange={e => setForm(f => ({ ...f, description: e.target.value }))}
                    className="w-full bg-zinc-50 border-none rounded-2xl p-6 font-medium text-zinc-700 outline-none focus:ring-2 focus:ring-brand-500/20"
                    rows={4}
                    placeholder="Chất liệu, công dụng, hướng dẫn chọn size..."
                  />
                </div>

                {/* Section: Variations (RESTORED LOGIC) */}
                <div className="p-8 bg-brand-50/50 rounded-2xl border border-brand-100 space-y-8">
                  <div>
                    <h3 className="text-lg font-bold text-brand-900 mb-2">Quản lý biến thể</h3>
                    <p className="text-sm text-brand-600/70 mb-6">Thiết lập các tùy chọn về màu sắc và kích thước cho sản phẩm này.</p>
                    
                    <div className="grid md:grid-cols-2 gap-6 mb-6">
                      <div className="space-y-2">
                        <label className="text-xs font-bold text-zinc-500 px-1">Màu sắc (cách nhau bằng dấu phẩy)</label>
                        <input 
                          type="text" value={bulkColors} onChange={e => setBulkColors(e.target.value)}
                          placeholder="VD: Đỏ, Xanh, Đen"
                          className="w-full bg-white border border-brand-100 rounded-xl p-3 shadow-sm outline-none focus:ring-2 focus:ring-brand-500/20"
                        />
                      </div>
                      <div className="space-y-2">
                        <label className="text-xs font-bold text-zinc-500 px-1">Kích thước (cách nhau bằng dấu phẩy)</label>
                        <input 
                          type="text" value={bulkSizes} onChange={e => setBulkSizes(e.target.value)}
                          placeholder="VD: S, M, L, XL hoặc 39, 40, 41"
                          className="w-full bg-white border border-brand-100 rounded-xl p-3 shadow-sm outline-none focus:ring-2 focus:ring-brand-500/20"
                        />
                      </div>
                    </div>

                    <button 
                      type="button"
                      onClick={() => {
                        const colors = bulkColors.split(',').map(s => s.trim()).filter(Boolean);
                        const sizes = bulkSizes.split(',').map(s => s.trim()).filter(Boolean);
                        if (colors.length === 0 || sizes.length === 0) {
                          toast.warning("Vui lòng nhập cả Màu sắc và Kích thước!");
                          return;
                        }
                        const current = JSON.parse(form.variations || '[]');
                        const newVars = [];
                        colors.forEach(c => {
                          sizes.forEach(s => {
                            if (!current.find(v => v.color === c && v.size === s)) {
                              newVars.push({ color: c, size: s, price: form.price, stock: 0 });
                            }
                          });
                        });
                        setForm(f => ({ ...f, variations: JSON.stringify([...current, ...newVars]) }));
                        toast.success(`Đã tạo thêm ${newVars.length} biến thể`);
                      }}
                      className="px-6 py-2.5 bg-brand-600 text-white rounded-xl font-bold text-sm shadow-lg hover:bg-brand-700 transition-all flex items-center gap-2"
                    >
                      <Plus className="w-4 h-4" /> Tạo biến thể tự động
                    </button>
                  </div>

                  {/* Variations Table */}
                  <div className="bg-white rounded-2xl border border-brand-100 overflow-hidden shadow-sm">
                    <table className="w-full text-sm">
                      <thead className="bg-zinc-50 text-zinc-500 font-bold">
                        <tr>
                          <th className="px-4 py-3 text-left">Màu sắc</th>
                          <th className="px-4 py-3 text-left">Kích thước</th>
                          <th className="px-4 py-3 text-left">Giá (₫)</th>
                          <th className="px-4 py-3 text-left">Kho</th>
                          <th className="px-4 py-3 text-center">Xóa</th>
                        </tr>
                      </thead>
                      <tbody className="divide-y divide-zinc-100">
                        {(() => {
                          const vars = JSON.parse(form.variations || '[]');
                          if (vars.length === 0) return <tr><td colSpan={5} className="p-8 text-center text-zinc-400 italic">Chưa có biến thể nào được tạo...</td></tr>;
                          
                          return vars.map((v, idx) => (
                            <tr key={idx} className="hover:bg-zinc-50/50 transition-colors">
                              <td className="px-4 py-3 font-bold text-zinc-700">{v.color}</td>
                              <td className="px-4 py-3 font-bold text-zinc-700">{v.size}</td>
                              <td className="px-4 py-3">
                                <input 
                                  type="number" value={v.price} 
                                  onChange={e => {
                                    const newVars = [...vars];
                                    newVars[idx].price = e.target.value;
                                    setForm(f => ({ ...f, variations: JSON.stringify(newVars) }));
                                  }}
                                  className="w-24 bg-zinc-50 border-none rounded-lg p-1.5 font-bold text-brand-600 focus:ring-1 focus:ring-brand-500/20"
                                />
                              </td>
                              <td className="px-4 py-3">
                                <input 
                                  type="number" value={v.stock} 
                                  onChange={e => {
                                    const newVars = [...vars];
                                    newVars[idx].stock = e.target.value;
                                    setForm(f => ({ ...f, variations: JSON.stringify(newVars) }));
                                  }}
                                  className="w-20 bg-zinc-50 border-none rounded-lg p-1.5 font-bold text-emerald-600 focus:ring-1 focus:ring-brand-500/20"
                                />
                              </td>
                              <td className="px-4 py-3 text-center">
                                <button 
                                  type="button"
                                  onClick={() => {
                                    const newVars = vars.filter((_, i) => i !== idx);
                                    setForm(f => ({ ...f, variations: JSON.stringify(newVars) }));
                                  }}
                                  className="p-1.5 text-rose-400 hover:text-rose-600 hover:bg-rose-50 rounded-lg transition-all"
                                >
                                  <Trash2 className="w-4 h-4" />
                                </button>
                              </td>
                            </tr>
                          ));
                        })()}
                      </tbody>
                    </table>
                  </div>
                </div>

              </form>

              <div className="p-8 bg-zinc-50 border-t border-zinc-100 flex gap-4">
                <button onClick={() => setShowModal(false)} className="px-8 py-4 rounded-2xl font-bold text-zinc-500 hover:bg-zinc-200 transition-all">
                  Hủy
                </button>
                <button 
                  onClick={handleSave} 
                  disabled={saving}
                  className="flex-1 btn-primary !py-4 shadow-lg"
                >
                  {saving ? <Loader2 className="w-5 h-5 animate-spin" /> : <Check className="w-5 h-5" />}
                  {editProduct ? 'Lưu thay đổi' : 'Đăng sản phẩm'}
                </button>
              </div>
            </motion.div>
          </div>
        )}
      </AnimatePresence>

      {/* Modal Quản lý danh mục (Nested Modal) */}
      <AnimatePresence>
        {showCategoryModal && (
          <div className="fixed inset-0 z-[70] flex items-center justify-center p-4">
            <motion.div 
              initial={{ opacity: 0 }} animate={{ opacity: 1 }} exit={{ opacity: 0 }}
              onClick={() => setShowCategoryModal(false)}
              className="absolute inset-0 bg-zinc-900/60 backdrop-blur-sm" 
            />
            <motion.div 
              initial={{ opacity: 0, scale: 0.95 }} animate={{ opacity: 1, scale: 1 }} exit={{ opacity: 0, scale: 0.95 }}
              className="relative bg-white w-full max-w-2xl rounded-3xl shadow-lg overflow-hidden flex flex-col max-h-[85vh]"
            >
              <div className="p-6 border-b border-zinc-100 flex items-center justify-between bg-zinc-50/50">
                <h2 className="text-xl font-bold text-zinc-800">Quản lý danh mục</h2>
                <button onClick={() => setShowCategoryModal(false)} className="w-8 h-8 flex items-center justify-center rounded-full bg-zinc-100 text-zinc-500 hover:bg-zinc-200">
                  <X className="w-5 h-5" />
                </button>
              </div>

              <div className="flex-1 overflow-auto p-6 flex flex-col md:flex-row gap-8">
                {/* Form thêm/sửa danh mục */}
                <div className="md:w-1/2 space-y-4">
                  <h3 className="font-bold text-zinc-700">{editingCategory ? 'Sửa Danh Mục' : 'Thêm Danh Mục Mới'}</h3>
                  <input 
                    type="text" placeholder="Tên danh mục..."
                    value={categoryForm.name} onChange={e => setCategoryForm({...categoryForm, name: e.target.value})}
                    className="w-full bg-zinc-50 border border-zinc-200 rounded-xl p-3 font-medium text-zinc-800 outline-none focus:border-brand-500"
                  />
                  <textarea 
                    placeholder="Mô tả (tùy chọn)" rows="3"
                    value={categoryForm.description} onChange={e => setCategoryForm({...categoryForm, description: e.target.value})}
                    className="w-full bg-zinc-50 border border-zinc-200 rounded-xl p-3 font-medium text-zinc-800 outline-none focus:border-brand-500 resize-none"
                  />
                  <div className="flex gap-2">
                    <button 
                      onClick={handleSaveCategory} disabled={categoryLoading}
                      className="flex-1 bg-brand-600 text-white font-bold py-2 rounded-xl hover:bg-brand-700 disabled:opacity-50"
                    >
                      {categoryLoading ? 'Đang lưu...' : (editingCategory ? 'Cập nhật' : 'Thêm mới')}
                    </button>
                    {editingCategory && (
                      <button 
                        onClick={() => { setEditingCategory(false); setCategoryForm({ id: null, name: '', description: '' }); }}
                        className="px-4 bg-zinc-200 text-zinc-700 font-bold rounded-xl hover:bg-zinc-300"
                      >
                        Hủy
                      </button>
                    )}
                  </div>
                </div>

                {/* Danh sách danh mục */}
                <div className="md:w-1/2 border-t md:border-t-0 md:border-l border-zinc-100 md:pl-8 pt-6 md:pt-0">
                  <h3 className="font-bold text-zinc-700 mb-4">Danh sách hiện tại</h3>
                  <div className="space-y-2 max-h-64 overflow-y-auto pr-2 custom-scrollbar">
                    {categories.map(cat => (
                      <div key={cat.id} className="flex items-center justify-between p-3 rounded-xl border border-zinc-100 hover:border-brand-200 bg-white group transition-colors">
                        <span className="font-medium text-zinc-700">{cat.name}</span>
                        <div className="flex items-center gap-1">
                          <button onClick={() => handleEditCategoryClick(cat)} className="p-1.5 text-brand-500 hover:bg-brand-50 rounded-lg">
                            <Pencil className="w-4 h-4" />
                          </button>
                          <button onClick={() => handleDeleteCategory(cat.id)} className="p-1.5 text-red-500 hover:bg-red-50 rounded-lg">
                            <Trash2 className="w-4 h-4" />
                          </button>
                        </div>
                      </div>
                    ))}
                    {categories.length === 0 && <p className="text-sm text-zinc-400 italic">Chưa có danh mục nào.</p>}
                  </div>
                </div>
              </div>
            </motion.div>
          </div>
        )}
      </AnimatePresence>
    </div>
  );
};

// Internal icon for better viz
const TrendingUp = ({ className }) => (
    <svg xmlns="http://www.w3.org/2000/svg" className={className} fill="none" viewBox="0 0 24 24" stroke="currentColor">
        <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M13 7h8m0 0v8m0-8l-8 8-4-4-6 6" />
    </svg>
);

export default AdminProducts;
