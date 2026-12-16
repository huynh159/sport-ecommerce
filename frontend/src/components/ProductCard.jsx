import { useState } from 'react';
import { Link } from 'react-router-dom';
import { ImageOff } from 'lucide-react';
import { money } from '../utils/order';

const Tag = ({ className, children }) => (
  <span className={`px-2 py-1 rounded-md text-xs font-semibold leading-none ${className}`}>{children}</span>
);

const ProductCard = ({ product }) => {
  const [broken, setBroken] = useState(false);
  const flash = product.flashSale?.remaining > 0 ? product.flashSale : null;
  const regular = product.price || 0;
  const price = Math.min(product.salePrice || regular, flash?.price || Infinity);
  const percent = price < regular ? Math.round((1 - price / regular) * 100) : 0;
  const soldOut = product.stock === 0;
  const meta = [product.brand, product.category?.name].filter(Boolean).join(' · ');

  return (
    <Link to={`/product/${product.id}`} className="group flex flex-col h-full">
      <div className="relative aspect-[4/5] overflow-hidden rounded-xl bg-zinc-100">
        {product.imageUrl && !broken ? (
          <img
            src={product.imageUrl}
            alt={product.name}
            loading="lazy"
            onError={() => setBroken(true)}
            className={`w-full h-full object-cover transition-transform duration-500 group-hover:scale-[1.04] ${soldOut ? 'opacity-50' : ''}`}
          />
        ) : (
          <div className="w-full h-full flex items-center justify-center text-zinc-300">
            <ImageOff className="w-10 h-10" />
          </div>
        )}
        <div className="absolute top-3 left-3 right-3 flex flex-wrap gap-1.5">
          {soldOut && <Tag className="bg-white text-zinc-900">Hết hàng</Tag>}
          {percent > 0 && <Tag className="bg-track-600 text-white">-{percent}%</Tag>}
          {flash && <Tag className="bg-zinc-950 text-white">Flash sale</Tag>}
          {!flash && product.isPinned && <Tag className="bg-white text-zinc-900">Nổi bật</Tag>}
          {product.similarity > 0 && <Tag className="bg-white text-zinc-900">Phù hợp {Math.round(product.similarity * 100)}%</Tag>}
        </div>
      </div>

      <div className="pt-3 flex flex-col flex-1">
        {meta && <p className="text-xs text-zinc-500 truncate">{meta}</p>}
        <h3 className="mt-1 text-sm sm:text-[15px] !font-medium leading-snug text-zinc-900 line-clamp-2 group-hover:underline underline-offset-4">
          {product.name}
        </h3>
        <p className="mt-1.5 flex flex-wrap items-baseline gap-x-2">
          <span className={`font-semibold ${percent > 0 ? 'text-track-600' : 'text-zinc-950'}`}>{money(price)}</span>
          {percent > 0 && <span className="text-sm text-zinc-500 line-through">{money(regular)}</span>}
        </p>
        {product.totalSold > 0 && <p className="mt-1 text-xs text-zinc-500">Đã bán {product.totalSold}</p>}
      </div>
    </Link>
  );
};

export const ProductGridSkeleton = ({ count = 8 }) => (
  Array.from({ length: count }).map((_, i) => (
    <div key={i}>
      <div className="aspect-[4/5] skeleton" />
      <div className="mt-3 h-4 w-3/4 skeleton" />
      <div className="mt-2 h-4 w-1/3 skeleton" />
    </div>
  ))
);

export default ProductCard;
