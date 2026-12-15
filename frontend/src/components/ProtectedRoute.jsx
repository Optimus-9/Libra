import { Link, Navigate, useLocation } from 'react-router-dom';
import { ShieldAlert } from 'lucide-react';
import { useAuth } from '@/hooks/useAuth';
import { Button } from '@/components/ui/button';
import { Skeleton } from '@/components/ui/skeleton';

function ProtectedRoute({ allowedRoles, children }) {
  const { user, loading, isAuthenticated } = useAuth();
  const location = useLocation();

  if (loading) {
    return (
      <div className="flex min-h-screen items-center justify-center bg-[#F7F6F2] p-6">
        <div className="w-full max-w-sm space-y-3 rounded-[10px] border border-[#E3E1D9] bg-white p-6">
          <Skeleton className="h-5 w-36" />
          <Skeleton className="h-4 w-full" />
          <Skeleton className="h-4 w-2/3" />
        </div>
      </div>
    );
  }

  if (!isAuthenticated) {
    return <Navigate to="/login" replace state={{ from: location.pathname }} />;
  }

  if (allowedRoles && !allowedRoles.includes(user.role)) {
    const homePath = user.role === 'LIBRARIAN' ? '/admin/dashboard' : '/app/dashboard';
    return (
      <div className="flex min-h-screen items-center justify-center bg-[#F7F6F2] p-6">
        <div className="max-w-md rounded-[10px] border border-[#E3E1D9] bg-white p-8 text-center shadow-[0_1px_2px_rgba(32,38,34,0.04)]">
          <div className="mx-auto flex h-11 w-11 items-center justify-center rounded-lg bg-[#FBF3E8] text-[#9A5A13]">
            <ShieldAlert className="h-5 w-5" />
          </div>
          <h1 className="font-editorial mt-4 text-xl font-semibold text-[#202622]">
            Access restricted
          </h1>
          <p className="mt-2 text-sm leading-relaxed text-[#5A625D]">
            Your account role ({user.role.toLowerCase()}) does not have permission to view this
            section.
          </p>
          <div className="mt-6 flex justify-center gap-3">
            <Link to={homePath}>
              <Button>Return to workspace</Button>
            </Link>
          </div>
        </div>
      </div>
    );
  }

  return children;
}

export { ProtectedRoute };
