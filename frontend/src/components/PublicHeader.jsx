import { Link } from 'react-router-dom';
import { BookOpen, ArrowRight } from 'lucide-react';
import { useAuth } from '@/hooks/useAuth';
import { ThemeToggle } from '@/components/ThemeToggle';
import { Button } from '@/components/ui/button';

function PublicHeader() {
  const { user, isLibrarian } = useAuth();
  const workspacePath = isLibrarian ? '/admin/dashboard' : '/app/dashboard';

  return (
    <header className="border-b border-[#E3E1D9] bg-[#F7F6F2]">
      <div className="mx-auto flex h-16 max-w-6xl items-center justify-between px-4 sm:px-6">
        <Link
          to="/"
          className="flex items-center gap-2.5 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#263F35]"
        >
          <div className="flex h-8 w-8 items-center justify-center rounded-lg bg-[#263F35] text-white">
            <BookOpen className="h-4 w-4" strokeWidth={1.75} />
          </div>
          <span className="font-editorial text-xl font-semibold tracking-tight text-[#202622]">
            Libra
          </span>
        </Link>

        <nav aria-label="Public navigation" className="flex items-center gap-2 sm:gap-5">
          <Link
            to="/about"
            className="whitespace-nowrap rounded-md px-1.5 py-1 text-xs font-medium text-[#5A625D] transition-colors hover:text-[#202622] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#263F35] sm:text-sm"
          >
            <span className="sm:hidden">Guide</span>
            <span className="hidden sm:inline">How Libra works</span>
          </Link>
          <ThemeToggle />
          {user ? (
            <Link to={workspacePath}>
              <Button size="sm">
                Open Workspace
                <ArrowRight className="h-3.5 w-3.5" />
              </Button>
            </Link>
          ) : (
            <Link to="/login">
              <Button size="sm">
                Sign in
                <ArrowRight className="h-3.5 w-3.5" />
              </Button>
            </Link>
          )}
        </nav>
      </div>
    </header>
  );
}

export { PublicHeader };
