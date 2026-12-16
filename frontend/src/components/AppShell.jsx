import { useEffect, useState } from 'react';
import { Link, NavLink, useNavigate } from 'react-router-dom';
import {
  ArrowLeftRight,
  BarChart3,
  Bell,
  BookCopy,
  BookmarkCheck,
  BookOpen,
  ClipboardList,
  Info,
  LayoutDashboard,
  Library,
  LogOut,
  Menu,
  TrendingUp,
  Users,
  X,
} from 'lucide-react';
import { fetchMyNotifications } from '@/api/client';
import { useAuth } from '@/hooks/useAuth';
import { useToast } from '@/hooks/useToast';
import { ThemeToggle } from '@/components/ThemeToggle';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { cn } from '@/lib/utils';

function AppShell({ children }) {
  const { user, isLibrarian, isStudent, logout } = useAuth();
  const { showToast } = useToast();
  const navigate = useNavigate();
  const [mobileOpen, setMobileOpen] = useState(false);
  const [signingOut, setSigningOut] = useState(false);
  const [alertCount, setAlertCount] = useState(0);

  useEffect(() => {
    if (!isStudent) return undefined;
    const controller = new AbortController();
    fetchMyNotifications(controller.signal)
      .then((list) => {
        if (!controller.signal.aborted) {
          setAlertCount((list || []).length);
        }
      })
      .catch(() => {});
    return () => controller.abort();
  }, [isStudent]);

  const navItems = isLibrarian
    ? [
        { to: '/admin/dashboard', label: 'Dashboard', icon: LayoutDashboard },
        { to: '/admin/analytics', label: 'Analytics', icon: BarChart3 },
        { to: '/admin/loans', label: 'Circulation', icon: ArrowLeftRight },
        { to: '/admin/reservations', label: 'Reservations', icon: BookmarkCheck },
        { to: '/admin/books', label: 'Manage Books', icon: BookCopy },
        { to: '/admin/students', label: 'Student Directory', icon: Users },
        { to: '/app/books', label: 'Browse Catalogue', icon: Library },
        { to: '/about', label: 'About Libra', icon: Info },
      ]
    : [
        { to: '/app/dashboard', label: 'Dashboard', icon: LayoutDashboard },
        { to: '/app/my-loans', label: 'My Loans', icon: ClipboardList },
        { to: '/app/my-reservations', label: 'Reservations', icon: BookmarkCheck },
        {
          to: '/app/notifications',
          label: 'Notifications',
          icon: Bell,
          badgeCount: alertCount,
        },
        { to: '/app/insights', label: 'Reading Insights', icon: TrendingUp },
        { to: '/app/books', label: 'Catalogue', icon: Library },
        { to: '/about', label: 'About Libra', icon: Info },
      ];

  useEffect(() => {
    if (!mobileOpen) return undefined;
    function onKeyDown(e) {
      if (e.key === 'Escape') {
        setMobileOpen(false);
      }
    }
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [mobileOpen]);

  async function handleLogout() {
    setSigningOut(true);
    try {
      await logout();
      showToast({
        title: 'Signed out',
        description: 'Your session has been closed securely.',
        variant: 'info',
      });
      navigate('/login', { replace: true });
    } catch {
      showToast({
        title: 'Sign-out notice',
        description: 'Local session cleared.',
        variant: 'info',
      });
      navigate('/login', { replace: true });
    } finally {
      setSigningOut(false);
    }
  }

  const sidebarContent = (
    <div className="flex h-full flex-col">
      <div className="flex h-14 items-center justify-between border-b border-[#E3E1D9] px-4">
        <Link
          to={isLibrarian ? '/admin/dashboard' : '/app/dashboard'}
          className="flex items-center gap-2.5 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#263F35]"
          onClick={() => setMobileOpen(false)}
        >
          <div className="flex h-8 w-8 items-center justify-center rounded-lg bg-[#263F35] text-white">
            <BookOpen className="h-4 w-4" strokeWidth={1.75} />
          </div>
          <span className="font-editorial text-lg font-semibold tracking-tight text-[#202622]">
            Libra
          </span>
        </Link>
        <button
          type="button"
          onClick={() => setMobileOpen(false)}
          aria-label="Close navigation menu"
          className="rounded-md p-1 text-[#5A625D] hover:bg-[#E3E1D9]/60 md:hidden"
        >
          <X className="h-4 w-4" />
        </button>
      </div>

      <nav aria-label="Workspace navigation" className="flex-1 space-y-1 p-3">
        <p className="px-2.5 pb-1.5 pt-2 text-[10px] font-semibold uppercase tracking-[0.08em] text-[#7E8580]">
          {isLibrarian ? 'Librarian Desk' : 'Reader Workspace'}
        </p>
        {navItems.map((item) => {
          const Icon = item.icon;
          return (
            <NavLink
              key={item.to}
              to={item.to}
              onClick={() => setMobileOpen(false)}
              className={({ isActive }) =>
                cn(
                  'flex items-center gap-2.5 rounded-lg px-2.5 py-2 text-[13px] font-medium transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#263F35]',
                  isActive
                    ? 'bg-[#263F35] text-white'
                    : 'text-[#202622] hover:bg-[#E3E1D9]/60'
                )
              }
            >
              <Icon className="h-4 w-4 shrink-0" strokeWidth={1.75} />
              <span className="flex-1">{item.label}</span>
              {item.badgeCount > 0 && (
                <span className="rounded bg-[#B68D57] px-1.5 py-0.5 font-mono text-[10px] font-semibold text-white tabular-nums">
                  {item.badgeCount}
                </span>
              )}
            </NavLink>
          );
        })}
      </nav>

      <div className="border-t border-[#E3E1D9] p-3">
        <div className="rounded-lg border border-[#E3E1D9] bg-white p-3">
          <p className="truncate text-xs font-semibold text-[#202622]">{user?.name}</p>
          <p className="mt-0.5 truncate text-[11px] text-[#5A625D]">{user?.email}</p>
          <div className="mt-2 flex items-center justify-between gap-2">
            <Badge variant={isLibrarian ? 'accent' : 'primary'}>
              {isLibrarian ? 'Librarian' : 'Student'}
            </Badge>
            {user?.studentCode && (
              <span className="font-mono text-[10px] text-[#5A625D]">{user.studentCode}</span>
            )}
          </div>
        </div>
      </div>
    </div>
  );

  return (
    <div className="flex min-h-screen bg-[#F7F6F2] text-[#202622]">
      {/* Desktop sidebar */}
      <aside className="hidden w-60 shrink-0 border-r border-[#E3E1D9] bg-[#F0EFE9] md:block">
        <div className="sticky top-0 h-screen overflow-y-auto">{sidebarContent}</div>
      </aside>

      {/* Mobile drawer */}
      {mobileOpen && (
        <div
          className="fixed inset-0 z-40 flex md:hidden"
          role="dialog"
          aria-modal="true"
          aria-label="Mobile navigation"
        >
          <div
            className="fixed inset-0 bg-[#202622]/40"
            onClick={() => setMobileOpen(false)}
          />
          <aside className="relative z-10 w-64 border-r border-[#E3E1D9] bg-[#F0EFE9]">
            {sidebarContent}
          </aside>
        </div>
      )}

      {/* Main content area */}
      <div className="flex min-w-0 flex-1 flex-col">
        <header className="sticky top-0 z-30 flex h-14 items-center justify-between border-b border-[#E3E1D9] bg-[#F7F6F2] px-4 sm:px-6">
          <div className="flex items-center gap-3">
            <button
              type="button"
              onClick={() => setMobileOpen(true)}
              aria-label="Open navigation menu"
              aria-expanded={mobileOpen}
              className="rounded-md border border-[#E3E1D9] bg-white p-1.5 text-[#202622] hover:bg-[#F0EFE9] md:hidden"
            >
              <Menu className="h-4 w-4" />
            </button>
            <span className="text-xs font-medium text-[#5A625D]">
              Libra Digital Library
            </span>
          </div>

          <div className="flex items-center gap-2 sm:gap-3">
            <span className="hidden text-xs text-[#5A625D] sm:inline">
              Signed in as <strong className="font-medium text-[#202622]">{user?.name}</strong>
            </span>
            <ThemeToggle />
            <Button
              variant="outline"
              size="sm"
              onClick={handleLogout}
              disabled={signingOut}
            >
              <LogOut className="h-3.5 w-3.5" />
              {signingOut ? 'Signing out' : 'Sign out'}
            </Button>
          </div>
        </header>

        <main className="mx-auto w-full max-w-7xl flex-1 px-4 py-6 sm:px-6 sm:py-8">
          {children}
        </main>
      </div>
    </div>
  );
}

export { AppShell };
