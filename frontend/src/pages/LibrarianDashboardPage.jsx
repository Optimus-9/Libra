import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  ArrowLeftRight,
  BarChart3,
  BookCopy,
  Coins,
  Layers,
  Plus,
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
        const parsed = normalizeApiError(err, 'Could not load librarian dashboard.');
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
          eyebrow="Librarian Operations"
          title="Circulation, Inventory &amp; Analytics Overview"
          description="Real-time metrics across active loans, overdue returns, copy stock, 7-day borrowing activity, and category demand."
          actions={
            <>
              <Link to="/admin/loans">
                <Button>
                  <ArrowLeftRight className="h-4 w-4" />
                  Circulation Desk
                </Button>
              </Link>
              <Link to="/admin/analytics">
                <Button variant="outline">
                  <BarChart3 className="h-4 w-4" />
                  Detailed Analytics
                </Button>
              </Link>
              <Link to="/admin/books">
                <Button variant="outline">
                  <Plus className="h-4 w-4" />
                  Manage Books
                </Button>
              </Link>
            </>
          }
        />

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
                caption={`${analytics.borrowedCopies} currently checked out`}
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
                value={loading ? '—' : analytics.activeTitles}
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
                    Full report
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
                    <CardTitle>Quick Controls</CardTitle>
                    <CardDescription>Daily circulation and inventory workflows</CardDescription>
                  </CardHeader>
                  <CardContent className="space-y-2.5 text-xs text-[#5A625D]">
                    <Link
                      to="/admin/loans"
                      className="block rounded-lg border border-[#E3E1D9] bg-[#F7F6F2] p-3 transition-colors hover:border-[#263F35]"
                    >
                      <p className="font-semibold text-[#202622]">Issue, Return &amp; Fines</p>
                      <p className="mt-0.5">
                        Issue volumes to eligible students, process returns, and settle overdue fines.
                      </p>
                    </Link>
                    <Link
                      to="/admin/reservations"
                      className="block rounded-lg border border-[#E3E1D9] bg-[#F7F6F2] p-3 transition-colors hover:border-[#263F35]"
                    >
                      <p className="font-semibold text-[#202622]">Reservations &amp; Holds</p>
                      <p className="mt-0.5">
                        Review FIFO waiting queues and issue READY copies held at the desk.
                      </p>
                    </Link>
                    <Link
                      to="/admin/books"
                      className="block rounded-lg border border-[#E3E1D9] bg-[#F7F6F2] p-3 transition-colors hover:border-[#263F35]"
                    >
                      <p className="font-semibold text-[#202622]">Catalogue &amp; Stock Control</p>
                      <p className="mt-0.5">
                        Add books, edit metadata, adjust copy totals, and archive retired titles.
                      </p>
                    </Link>
                    <Link
                      to="/admin/students"
                      className="block rounded-lg border border-[#E3E1D9] bg-[#F7F6F2] p-3 transition-colors hover:border-[#263F35]"
                    >
                      <div className="flex items-center justify-between">
                        <p className="font-semibold text-[#202622]">Student Accounts</p>
                        <Users className="h-3.5 w-3.5 text-[#5A625D]" />
                      </div>
                      <p className="mt-0.5">
                        Search members, provision new students, and update department preferences.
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
