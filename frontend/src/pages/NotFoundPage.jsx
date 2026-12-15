import { Link } from 'react-router-dom';
import { BookX } from 'lucide-react';
import { useAuth } from '@/hooks/useAuth';
import { Button } from '@/components/ui/button';

export default function NotFoundPage() {
  const { user, isLibrarian } = useAuth();
  const target = user ? (isLibrarian ? '/admin/dashboard' : '/app/dashboard') : '/';

  return (
    <div className="flex min-h-screen items-center justify-center bg-[#F7F6F2] px-4 text-[#202622]">
      <div className="max-w-md rounded-[10px] border border-[#E3E1D9] bg-white p-8 text-center shadow-[0_1px_2px_rgba(32,38,34,0.04)]">
        <div className="mx-auto flex h-11 w-11 items-center justify-center rounded-lg bg-[#F0EFE9] text-[#263F35]">
          <BookX className="h-5 w-5" />
        </div>
        <p className="mt-4 text-[11px] font-semibold uppercase tracking-[0.08em] text-[#B68D57]">
          404 · Page Not Found
        </p>
        <h1 className="font-editorial mt-1 text-2xl font-semibold text-[#202622]">
          Volume not on this shelf
        </h1>
        <p className="mt-2 text-sm text-[#5A625D]">
          The page you requested does not exist or has moved.
        </p>
        <div className="mt-6">
          <Link to={target}>
            <Button>{user ? 'Return to workspace' : 'Return home'}</Button>
          </Link>
        </div>
      </div>
    </div>
  );
}
