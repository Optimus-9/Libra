import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  AlertTriangle,
  ArrowRight,
  BookCheck,
  ClipboardList,
  Clock,
  Coins,
} from 'lucide-react';
import {
  fetchBookCategories,
  fetchBooks,
  fetchMyLoans,
  fetchStudentDashboard,
  normalizeApiError,
} from '@/api/client';
import { formatCurrencyPaise } from '@/lib/formatters';
import { useAuth } from '@/hooks/useAuth';
import { AppShell } from '@/components/AppShell';
import { BookCard } from '@/components/BookCard';
import { ErrorState } from '@/components/EmptyState';
import { PageHeader } from '@/components/PageHeader';
import { StatCard } from '@/components/StatCard';
import { FineStatusBadge, LoanStatusBadge } from '@/components/StatusBadge';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Skeleton } from '@/components/ui/skeleton';

export default function StudentDashboardPage() {
  const { user } = useAuth();
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [recentBooks, setRecentBooks] = useState([]);
  const [categories, setCategories] = useState([]);
  const [activeLoans, setActiveLoans] = useState([]);
  const [summary, setSummary] = useState({
    activeLoanCount: 0,
    overdueCount: 0,
    dueSoonCount: 0,
    completedLoanCount: 0,
    currentFinePaise: 0,
    unsettledFinePaise: 0,
    maxActiveLoans: 3,
  });
  const [reloadKey, setReloadKey] = useState(0);

  useEffect(() => {
    const controller = new AbortController();
    Promise.all([
      fetchBooks({ page: 0, size: 6, sort: 'newest', availableOnly: true }, controller.signal),
      fetchBookCategories(controller.signal),
      fetchStudentDashboard(controller.signal),
      fetchMyLoans({ status: 'ACTIVE' }, controller.signal),
    ])
      .then(([booksPage, categoryList, dash, myActiveLoans]) => {
        if (controller.signal.aborted) return;
        setError('');
        setRecentBooks(booksPage.items || []);
        setCategories(categoryList || []);
        if (dash) setSummary(dash);
        setActiveLoans(myActiveLoans || []);
        setLoading(false);
      })
      .catch((err) => {
        const parsed = normalizeApiError(err, 'Could not load student workspace.');
        if (!parsed.cancelled && !controller.signal.aborted) {
          setError(parsed.message);
          setLoading(false);
        }
      });
    return () => controller.abort();
  }, [reloadKey]);

  function handleRetry() {
    setError('');
    setLoading(true);
    setReloadKey((k) => k + 1);
  }

  const totalPendingFine = (summary.currentFinePaise || 0) + (summary.unsettledFinePaise || 0);

  return (
    <AppShell>
      <div className="space-y-8">
        <PageHeader
          eyebrow="Student Workspace"
          title={`Welcome, ${user?.name || 'Reader'}`}
          description="Monitor your active loans, upcoming due dates, and explore books currently available across the stacks."
          actions={
            <>
              <Link to="/app/my-loans">
                <Button variant="outline">
                  <ClipboardList className="h-4 w-4" />
                  My Loans
                </Button>
              </Link>
              <Link to="/app/books">
                <Button>
                  Browse Catalogue
                  <ArrowRight className="h-4 w-4" />
                </Button>
              </Link>
            </>
          }
        />

        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
          <StatCard
            label="Active Loans"
            value={loading ? '—' : `${summary.activeLoanCount} / ${summary.maxActiveLoans}`}
            caption={`${summary.completedLoanCount} completed returns`}
            icon={BookCheck}
          />
          <StatCard
            label="Due Soon"
            value={loading ? '—' : summary.dueSoonCount}
            caption="Due within the next 2 days"
            icon={Clock}
          />
          <StatCard
            label="Overdue"
            value={loading ? '—' : summary.overdueCount}
            caption={summary.overdueCount > 0 ? 'Return promptly at desk' : 'All active items on track'}
            icon={AlertTriangle}
          />
          <StatCard
            label="Pending Fines"
            value={loading ? '—' : formatCurrencyPaise(totalPendingFine)}
            caption={
              totalPendingFine > 0
                ? 'Accrued + unsettled fines'
                : 'No outstanding library fines'
            }
            icon={Coins}
          />
        </div>

        {/* Active Borrowings & Browse by Subject */}
        <div className="grid gap-4 lg:grid-cols-3">
          <div className="rounded-[10px] border border-[#E3E1D9] bg-white p-5 lg:col-span-2">
            <div className="flex items-center justify-between gap-2">
              <div>
                <h2 className="text-sm font-semibold text-[#202622]">Current Checkouts</h2>
                <p className="mt-0.5 text-xs text-[#5A625D]">
                  Live return deadlines and fine accrual across your borrowed volumes.
                </p>
              </div>
              <Link to="/app/my-loans" className="text-xs font-medium text-[#263F35] hover:underline">
                Full history
              </Link>
            </div>

            {loading ? (
              <div className="mt-4 space-y-2">
                <Skeleton className="h-12 w-full" />
                <Skeleton className="h-12 w-full" />
              </div>
            ) : activeLoans.length === 0 ? (
              <p className="mt-4 rounded-lg border border-dashed border-[#E3E1D9] bg-[#F7F6F2] p-4 text-xs text-[#5A625D]">
                You currently have no active loans. Visit the catalogue to find titles on shelf.
              </p>
            ) : (
              <div className="mt-4 divide-y divide-[#E3E1D9] rounded-lg border border-[#E3E1D9]">
                {activeLoans.map((loan) => (
                  <div
                    key={loan.id}
                    className="flex flex-wrap items-center justify-between gap-3 px-4 py-3 text-xs"
                  >
                    <div className="min-w-0">
                      <Link
                        to={`/app/books/${loan.bookId}`}
                        className="font-medium text-[#202622] hover:text-[#263F35] hover:underline"
                      >
                        {loan.bookTitle}
                      </Link>
                      <p className="mt-0.5 font-mono text-[11px] text-[#5A625D]">
                        Issued {loan.issueDate} · Due {loan.dueDate}
                      </p>
                    </div>
                    <div className="flex items-center gap-2">
                      <LoanStatusBadge loan={loan} />
                      <FineStatusBadge loan={loan} />
                    </div>
                  </div>
                ))}
              </div>
            )}
          </div>

          <div className="rounded-[10px] border border-[#E3E1D9] bg-white p-5">
            <h2 className="text-sm font-semibold text-[#202622]">Browse by Subject</h2>
            <p className="mt-1 text-xs text-[#5A625D]">
              Select a discipline to filter the catalogue immediately.
            </p>
            <div className="mt-4 flex flex-wrap gap-2">
              {loading ? (
                <>
                  <Skeleton className="h-7 w-24" />
                  <Skeleton className="h-7 w-28" />
                </>
              ) : (
                categories.map((cat) => {
                  const preferred = user?.preferredCategories?.includes(cat);
                  return (
                    <Link key={cat} to={`/app/books?category=${encodeURIComponent(cat)}`}>
                      <Badge
                        variant={preferred ? 'primary' : 'neutral'}
                        className="cursor-pointer px-3 py-1 hover:border-[#263F35]"
                      >
                        {cat}
                        {preferred ? ' · Preferred' : ''}
                      </Badge>
                    </Link>
                  );
                })
              )}
            </div>
            {user?.studentCode && (
              <p className="mt-4 border-t border-[#E3E1D9] pt-3 font-mono text-[11px] text-[#5A625D]">
                {user.studentCode} · {user.department || 'Academic Member'}
              </p>
            )}
          </div>
        </div>

        {/* Available Titles Showcase */}
        <section>
          <div className="mb-4 flex items-center justify-between">
            <div>
              <h2 className="text-base font-semibold text-[#202622]">Ready to Locate &amp; Read</h2>
              <p className="text-xs text-[#5A625D]">
                Books currently available across the library floors.
              </p>
            </div>
            <Link to="/app/books" className="text-xs font-medium text-[#263F35] hover:underline">
              View all titles
            </Link>
          </div>

          {error ? (
            <ErrorState message={error} onRetry={handleRetry} />
          ) : loading ? (
            <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
              {[1, 2, 3].map((n) => (
                <div key={n} className="rounded-[10px] border border-[#E3E1D9] bg-white p-4">
                  <Skeleton className="mx-auto aspect-[2/3] w-36" />
                  <Skeleton className="mt-4 h-4 w-3/4" />
                  <Skeleton className="mt-2 h-3 w-1/2" />
                </div>
              ))}
            </div>
          ) : (
            <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
              {recentBooks.map(({ book }) => (
                <BookCard key={book.id} book={book} />
              ))}
            </div>
          )}
        </section>
      </div>
    </AppShell>
  );
}
