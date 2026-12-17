import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  ArrowLeftRight,
  BarChart3,
  BookCopy,
  Coins,
  Layers,
  MapPin,
  Plus,
  RotateCcw,
  UserPlus,
  Users,
} from 'lucide-react';
import { fetchAnalytics, normalizeApiError } from '@/api/client';
import { formatCurrencyPaise } from '@/lib/formatters';
import { AppShell } from '@/components/AppShell';
import { BorrowingTrendChart, CategoryDemandChart } from '@/components/AnalyticsCharts';
import { EmptyState, ErrorState } from '@/components/EmptyState';
import { PageHeader } from '@/components/PageHeader';
import { StatCard } from '@/components/StatCard';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Skeleton } from '@/components/ui/skeleton';

export default function LibrarianDashboardPage() {
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [reloadKey, setReloadKey] = useState(0);
  const [analytics, setAnalytics] = useState({
    activeTitles: 0,
    totalCopies: 0,
    availableCopies: 0,
    heldCopies: 0,
    borrowedCopies: 0,
    activeLoans: 0,
    dueSoonLoans: 0,
    activeStudents: 0,
    overdueLoans: 0,
    returnedLoans: 0,
    assessedFinePaise: 0,
    unsettledFinePaise: 0,
    settledFinePaise: 0,
    dailyBorrowing: [],
    categoryDemand: [],
    topBooks: [],
  });

  useEffect(() => {
    const controller = new AbortController();
    fetchAnalytics(controller.signal)
      .then((data) => {
        if (controller.signal.aborted) return;
        setError('');
        if (data) setAnalytics(data);
        setLoading(false);
      })
      .catch((err) => {
        const parsed = normalizeApiError(err, 'Could not load librarian overview.');
        if (!parsed.cancelled && !controller.signal.aborted) {
          setError(parsed.message);
          setLoading(false);
        }
      });
    return () => controller.abort();
  }, [reloadKey]);

  return (
    <AppShell>
      <div className="space-y-8">
        <PageHeader
          eyebrow="Overview"
          title="Librarian Operations Overview"
          description="Monitor active loans, physical copy distribution, overdue fines, and jump straight to daily desk tasks."
          actions={
            <>
              <Link to="/admin/loans?action=issue">
                <Button>
                  <ArrowLeftRight className="h-4 w-4" />
                  Issue a book
                </Button>
              </Link>
              <Link to="/admin/loans?tab=ACTIVE">
                <Button variant="outline">
                  <RotateCcw className="h-4 w-4" />
                  Record a return
                </Button>
              </Link>
              <Link to="/admin/students?action=create">
                <Button variant="outline">
                  <UserPlus className="h-4 w-4" />
                  Add student
                </Button>
              </Link>
              <Link to="/admin/books?action=create">
                <Button variant="outline">
                  <Plus className="h-4 w-4" />
                  Add book
                </Button>
              </Link>
            </>
          }
        />

        {/* Daily circulation workflow */}
        <div className="rounded-[10px] border border-[#E3E1D9] bg-white p-4 shadow-[0_1px_2px_rgba(32,38,34,0.04)]">
          <div className="flex flex-wrap items-center justify-between gap-3 text-xs">
            <div className="space-y-0.5">
              <p className="font-semibold text-[#202622]">Daily circulation desk workflow</p>
              <p className="text-[#5A625D]">
                Select student and book → Review availability &amp; limit → Issue book → Record
                return &amp; settle offline fines if overdue
              </p>
            </div>
            <Link
              to="/admin/books"
              className="inline-flex items-center gap-1.5 font-medium text-[#263F35] hover:underline"
            >
              <MapPin className="h-3.5 w-3.5 text-[#B68D57]" />
              Edit shelf locations
            </Link>
          </div>
        </div>

        {error ? (
          <ErrorState
            message={error}
            onRetry={() => {
              setError('');
              setLoading(true);
              setReloadKey((k) => k + 1);
            }}
          />
        ) : (
          <>
            <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
              <StatCard
                label="Active Loans"
                value={loading ? '—' : analytics.activeLoans}
                caption={`${analytics.overdueLoans} overdue · ${analytics.dueSoonLoans} due soon`}
                icon={ArrowLeftRight}
              />
              <StatCard
                label="Physical Copies"
                value={loading ? '—' : `${analytics.availableCopies} / ${analytics.totalCopies}`}
                caption={`${analytics.borrowedCopies} on loan · ${analytics.heldCopies ?? 0} held for collection`}
                icon={Layers}
              />
              <StatCard
                label="Unsettled Fines"
                value={loading ? '—' : formatCurrencyPaise(analytics.unsettledFinePaise)}
                caption={`${formatCurrencyPaise(analytics.assessedFinePaise)} assessed on returns`}
                icon={Coins}
              />
              <StatCard
                label="Active Collection"
                value={loading ? '—' : `${analytics.activeTitles} titles`}
                caption={`${analytics.activeStudents} active students`}
                icon={BookCopy}
              />
            </div>

            <div className="grid gap-6 lg:grid-cols-2">
              <Card>
                <CardHeader>
                  <CardTitle>7-Day Borrowing Trend</CardTitle>
                  <CardDescription>
                    Daily loans issued over the past seven calendar days (oldest first).
                  </CardDescription>
                </CardHeader>
                <CardContent>
                  {loading ? (
                    <Skeleton className="h-64 w-full sm:h-72" />
                  ) : (
                    <BorrowingTrendChart data={analytics.dailyBorrowing} />
                  )}
                </CardContent>
              </Card>

              <Card>
                <CardHeader>
                  <CardTitle>Category Demand</CardTitle>
                  <CardDescription>
                    Historical borrowing volume across library subject sections.
                  </CardDescription>
                </CardHeader>
                <CardContent>
                  {loading ? (
                    <Skeleton className="h-64 w-full sm:h-72" />
                  ) : (
                    <CategoryDemandChart data={analytics.categoryDemand} />
                  )}
                </CardContent>
              </Card>
            </div>

            <div className="grid gap-6 lg:grid-cols-3">
              <Card className="lg:col-span-2">
                <CardHeader className="flex flex-row items-center justify-between gap-2">
                  <div>
                    <CardTitle>Most Borrowed Titles</CardTitle>
                    <CardDescription>
                      Top five titles across all recorded borrowing history.
                    </CardDescription>
                  </div>
                  <Link
                    to="/admin/analytics"
                    className="text-xs font-medium text-[#263F35] hover:underline"
                  >
                    Open Analytics
                  </Link>
                </CardHeader>
                <CardContent>
                  {loading ? (
                    <div className="space-y-2.5">
                      <Skeleton className="h-11 w-full" />
                      <Skeleton className="h-11 w-full" />
                      <Skeleton className="h-11 w-full" />
                    </div>
                  ) : analytics.topBooks.length === 0 ? (
                    <EmptyState
                      title="No borrowing history yet"
                      description="Top borrowed titles will appear here once loans are recorded."
                    />
                  ) : (
                    <div className="divide-y divide-[#E3E1D9] rounded-lg border border-[#E3E1D9]">
                      {analytics.topBooks.map((item, idx) => (
                        <div
                          key={item.bookId}
                          className="flex flex-wrap items-center justify-between gap-3 px-4 py-3 text-xs"
                        >
                          <div className="flex min-w-0 items-center gap-3">
                            <span className="font-mono text-[11px] font-semibold text-[#B68D57] tabular-nums">
                              #{idx + 1}
                            </span>
                            <div className="min-w-0">
                              <div className="flex flex-wrap items-center gap-2">
                                <Link
                                  to={`/app/books/${item.bookId}`}
                                  className="truncate font-medium text-[#202622] hover:text-[#263F35] hover:underline"
                                >
                                  {item.title}
                                </Link>
                                {item.archived && <Badge variant="neutral">Archived</Badge>}
                              </div>
                              <p className="truncate text-[11px] text-[#5A625D]">
                                {item.author} · {item.category}
                              </p>
                            </div>
                          </div>
                          <span className="font-mono text-xs font-semibold text-[#263F35] tabular-nums">
                            {item.count} {item.count === 1 ? 'loan' : 'loans'}
                          </span>
                        </div>
                      ))}
                    </div>
                  )}
                </CardContent>
              </Card>

              <div className="space-y-4">
                <Card>
                  <CardHeader>
                    <CardTitle>Librarian Shortcuts</CardTitle>
                    <CardDescription>Direct entry points for daily tasks</CardDescription>
                  </CardHeader>
                  <CardContent className="space-y-2.5 text-xs text-[#5A625D]">
                    <Link
                      to="/admin/students?action=create"
                      className="block rounded-lg border border-[#E3E1D9] bg-[#F7F6F2] p-3 transition-colors hover:border-[#263F35]"
                    >
                      <div className="flex items-center justify-between">
                        <p className="font-semibold text-[#202622]">Add student account</p>
                        <UserPlus className="h-3.5 w-3.5 text-[#263F35]" />
                      </div>
                      <p className="mt-0.5">
                        Create student credentials with email sign-in and student code.
                      </p>
                    </Link>
                    <Link
                      to="/admin/books"
                      className="block rounded-lg border border-[#E3E1D9] bg-[#F7F6F2] p-3 transition-colors hover:border-[#263F35]"
                    >
                      <div className="flex items-center justify-between">
                        <p className="font-semibold text-[#202622]">Books &amp; shelf locations</p>
                        <MapPin className="h-3.5 w-3.5 text-[#B68D57]" />
                      </div>
                      <p className="mt-0.5">
                        Add books, edit Floor/Rack/Shelf locations, adjust stock, or archive.
                      </p>
                    </Link>
                    <Link
                      to="/admin/loans?action=issue"
                      className="block rounded-lg border border-[#E3E1D9] bg-[#F7F6F2] p-3 transition-colors hover:border-[#263F35]"
                    >
                      <div className="flex items-center justify-between">
                        <p className="font-semibold text-[#202622]">Issue &amp; return desk</p>
                        <ArrowLeftRight className="h-3.5 w-3.5 text-[#263F35]" />
                      </div>
                      <p className="mt-0.5">
                        Issue volumes, record returns, renew eligible loans, and settle fines.
                      </p>
                    </Link>
                    <Link
                      to="/admin/reservations"
                      className="block rounded-lg border border-[#E3E1D9] bg-[#F7F6F2] p-3 transition-colors hover:border-[#263F35]"
                    >
                      <div className="flex items-center justify-between">
                        <p className="font-semibold text-[#202622]">Reservations &amp; holds</p>
                        <Users className="h-3.5 w-3.5 text-[#5A625D]" />
                      </div>
                      <p className="mt-0.5">
                        Monitor FIFO waiting queues and issue ready holds held at the desk.
                      </p>
                    </Link>
                    <Link
                      to="/admin/analytics"
                      className="block rounded-lg border border-[#E3E1D9] bg-[#F7F6F2] p-3 transition-colors hover:border-[#263F35]"
                    >
                      <div className="flex items-center justify-between">
                        <p className="font-semibold text-[#202622]">Collection analytics</p>
                        <BarChart3 className="h-3.5 w-3.5 text-[#263F35]" />
                      </div>
                      <p className="mt-0.5">
                        Inspect detailed 7-day trends, subject demand, and assessed fines.
                      </p>
                    </Link>
                  </CardContent>
                </Card>
              </div>
            </div>
          </>
        )}
      </div>
    </AppShell>
  );
}
