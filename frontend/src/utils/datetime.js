// Đổi qua lại giữa ISO (UTC) và ô nhập datetime-local (giờ máy)
export const toInput = (iso) => {
  if (!iso) return '';
  const date = new Date(iso);
  return new Date(date.getTime() - date.getTimezoneOffset() * 60000).toISOString().slice(0, 16);
};

export const fromInput = (value) => (value ? new Date(value).toISOString() : null);
