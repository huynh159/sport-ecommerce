import { Link } from 'react-router-dom';

// Chữ S-MART nghiêng kèm ba vạch làn chạy
const Logo = ({ to = '/', light = false, className = '' }) => (
  <Link to={to} aria-label="S-Mart, về trang chủ" className={`inline-flex items-center gap-2 flex-shrink-0 ${className}`}>
    <svg viewBox="0 0 28 24" className="h-6 w-7 text-track-600" fill="currentColor" aria-hidden="true">
      <path d="M8 2h20l-1.6 4.5H6.4zM5 9.75h18.6L22 14.25H3.4zM2 17.5h16.4L16.8 22H.4z" />
    </svg>
    <span className={`font-display text-[28px] font-bold italic leading-none tracking-tight ${light ? 'text-white' : 'text-zinc-950'}`}>
      S-MART
    </span>
  </Link>
);

export default Logo;
