import { Outlet } from 'react-router-dom';
import Logo from '../components/Logo';

function AuthLayout() {
  return (
    <div className="min-h-screen grid lg:grid-cols-2 bg-white">
      <div className="relative hidden lg:block bg-zinc-950 overflow-hidden">
        <img
          src="https://images.unsplash.com/photo-1517836357463-d25dfeac3438?q=80&w=1400&auto=format&fit=crop"
          alt=""
          className="absolute inset-0 w-full h-full object-cover opacity-70"
        />
        <div className="absolute inset-0 bg-gradient-to-t from-zinc-950/90 via-zinc-950/20 to-zinc-950/50" />
        <div className="relative h-full flex flex-col items-start justify-between p-12">
          <Logo light />
          <p className="font-display text-5xl xl:text-6xl font-bold leading-none text-white max-w-md text-balance">
            Đồ thể thao cho mọi buổi tập
          </p>
        </div>
      </div>

      <div className="flex flex-col items-start px-5 py-8 sm:px-10">
        <Logo className="lg:!hidden" />
        <div className="flex-1 w-full flex items-center justify-center py-8">
          <div className="w-full max-w-sm">
            <Outlet />
          </div>
        </div>
      </div>
    </div>
  );
}

export default AuthLayout;
