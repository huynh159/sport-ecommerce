import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import flashSaleService from '../services/flashSale.service';
import Countdown from './Countdown';
import { money } from '../utils/order';

const FlashSaleSection = () => {
  const [sales, setSales] = useState([]);

  const load = useCallback(() => {
    flashSaleService.getCurrent().then(setSales).catch(() => setSales([]));
  }, []);

  useEffect(() => { load(); }, [load]);

  // Đợt đang chạy, nếu không có thì đợt sắp tới gần nhất
  const sale = sales.find(s => s.state === 'RUNNING') || sales[0];
  if (!sale || sale.items.length === 0) return null;
  const running = sale.state === 'RUNNING';

  return (
    <section className="rounded-xl bg-zinc-950 text-white p-5 sm:p-8">
      <div className="flex flex-wrap items-end justify-between gap-4 mb-6">
        <h2 className="font-display text-3xl sm:text-4xl leading-none">{sale.name}</h2>
        <div className="flex items-center gap-3 text-sm text-zinc-300">
          {running ? 'Kết thúc sau' : 'Bắt đầu sau'}
          <Countdown to={running ? sale.endAt : sale.startAt} onEnd={load} />
        </div>
      </div>
      <div className="flex gap-4 overflow-x-auto pb-2 snap-x">
        {sale.items.map(item => {
          const percent = Math.round((1 - item.salePrice / item.product.price) * 100);
          const soldOut = running && item.remaining === 0;
          return (
            <Link key={item.id} to={`/product/${item.productId}`}
              className={`group w-44 sm:w-52 flex-shrink-0 snap-start ${soldOut ? 'opacity-50' : ''}`}>
              <div className="relative aspect-square rounded-xl overflow-hidden bg-zinc-800">
                <img src={item.product.imageUrl} alt={item.product.name} loading="lazy" className="w-full h-full object-cover transition-transform duration-500 group-hover:scale-[1.04]" />
                <span className="absolute top-3 left-3 bg-track-600 text-xs font-semibold leading-none px-2 py-1 rounded-md">-{percent}%</span>
              </div>
              <p className="mt-3 text-sm font-medium line-clamp-1">{item.product.name}</p>
              <p className="mt-1 flex flex-wrap items-baseline gap-x-2">
                <span className="font-semibold text-track-400">{money(item.salePrice)}</span>
                <span className="text-xs text-zinc-400 line-through">{money(item.product.price)}</span>
              </p>
              <div className="mt-2.5 h-1 rounded-full bg-zinc-800 overflow-hidden">
                <div className="h-full bg-track-600" style={{ width: `${(item.sold / item.quantity) * 100}%` }} />
              </div>
              <p className="mt-1.5 text-xs text-zinc-400">
                {soldOut ? 'Hết suất' : running ? `Đã bán ${item.sold}/${item.quantity}` : `${item.quantity} suất`}
              </p>
            </Link>
          );
        })}
      </div>
    </section>
  );
};

export default FlashSaleSection;
