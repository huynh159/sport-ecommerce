import { useEffect, useRef, useState } from 'react';

const pad = (n) => String(n).padStart(2, '0');

// Đếm ngược tới một thời điểm, gọi onEnd đúng một lần khi hết giờ
const Countdown = ({ to, onEnd }) => {
  const target = new Date(to).getTime();
  const [now, setNow] = useState(() => Date.now());
  const onEndRef = useRef(onEnd);

  useEffect(() => { onEndRef.current = onEnd; }, [onEnd]);

  useEffect(() => {
    if (target <= Date.now()) return; // đã hết giờ từ trước (đồng hồ máy khách lệch) thì không gọi onEnd liên tục
    const timer = setInterval(() => {
      setNow(Date.now());
      if (Date.now() >= target) {
        clearInterval(timer);
        onEndRef.current?.();
      }
    }, 1000);
    return () => clearInterval(timer);
  }, [target]);

  const seconds = Math.max(0, Math.floor((target - now) / 1000));
  const days = Math.floor(seconds / 86400);
  return (
    <span className="font-semibold tabular-nums bg-white text-zinc-950 px-2.5 py-1 rounded-md text-sm">
      {days > 0 && `${days} ngày `}
      {pad(Math.floor((seconds % 86400) / 3600))}:{pad(Math.floor((seconds % 3600) / 60))}:{pad(seconds % 60)}
    </span>
  );
};

export default Countdown;
