import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { AlertTriangle, ArrowLeftRight, BookCopy, Coins, Layers } from 'lucide-react';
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
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from '@/components/ui/table';

export default function AdminAnalyticsPage() {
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
        const parsed = normalizeApiError(err, 'Could not load library analytics.');
        if (!parsed.cancelled && !controller.signal.aborted) {
          setError(parsed.message);
          setLoading(false);
        }
      });
    return () => controller.abort();
  }, [reloadKey]);

  const weeklyCheckouts = analytics.dailyBorrowing.reduce((sum, pt) => sum + (pt.count || 0), 0);

  return (
    <AppShell>
      <div className="space-y-8">
        <PageHeader
          eyebrow="Analytics"
          title="Circulation Trends &amp; Collection Demand"
          description="Server-computed collection utilization, seven-day issue activity, category demand, and all-time popular titles."
          actions={
            <>
              <Link to="/admin/loans">
                <Button variant="outline">
                  <ArrowLeftRight className="h-4 w-4" />
                  Issue &amp; return
                </Button>
              </Link>
              <Link to="/admin/dashboard">
                <Button>Overview</Button>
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
                label="Active Titles"
                value={loading ? '—' : analytics.activeTitles}
                caption={`${analytics.activeStudents} active student accounts`}
                icon={BookCopy}
              />
              <StatCard
                label="Available / Total Copies"
                value={loading ? '—' : `${analytics.availableCopies} / ${analytics.totalCopies}`}
                caption={`${analytics.borrowedCopies} on loan · ${analytics.heldCopies ?? 0} held`}
                icon={Layers}
              />
              <StatCard
                label="Active &amp; Overdue"
                value={loading ? '—' : `${analytics.activeLoans} (${analytics.overdueLoans} late)`}
                caption={`${analytics.returnedLoans} total returned loans`}
                icon={AlertTriangle}
              />
              <StatCard
                label="Assessed Final Fines"
                value={loading ? '—' : formatCurrencyPaise(analytics.assessedFinePaise)}
                caption={`${formatCurrencyPaise(analytics.unsettledFinePaise)} unsettled (returned loans)`}
                icon={Coins}
              />
            </div>

            <div className="grid gap-6 lg:grid-cols-2">
              <Card>
                <CardHeader className="flex flex-row items-start justify-between gap-2">
                  <div>
                    <CardTitle>Last 7 Calendar Days</CardTitle>
                    <CardDescription>
                      Daily checkouts oldest-first in Asia/Kolkata calendar dates.
                    </CardDescription>
                  </div>
                  <Badge variant="primary" className="tabular-nums">
                    {weeklyCheckouts} this week
                  </Badge>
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
                  <CardTitle>Category Popularity</CardTitle>
                  <CardDescription>
                    Total loans by subject across active and historical circulation records.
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

            <Card>
              <CardHeader>
                <CardTitle>Top 5 Most Borrowed Titles</CardTitle>
                <CardDescription>
                  Ranked across all historical and active loans, including archived reference editions.
                </CardDescription>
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
                    title="No loan records found"
                    description="Top borrowed books will appear once borrowing transactions are recorded."
                  />
                ) : (
                  <Table>
                    <TableHeader>
                      <TableRow>
                        <TableHead className="w-16">Rank</TableHead>
                        <TableHead>Title</TableHead>
                        <TableHead>Author</TableHead>
                        <TableHead>Category</TableHead>
                        <TableHead className="text-right">Total Loans</TableHead>
                      </TableRow>
                    </TableHeader>
                    <TableBody>
                      {analytics.topBooks.map((item, idx) => (
                        <TableRow key={item.bookId}>
                          <TableCell className="font-mono text-xs font-semibold text-[#B68D57] tabular-nums">
                            #{idx + 1}
                          </TableCell>
                          <TableCell>
                            <div className="flex flex-wrap items-center gap-2">
                              <Link
                                to={`/app/books/${item.bookId}`}
                                className="font-medium text-[#202622] hover:text-[#263F35] hover:underline"
                              >
                                {item.title}
                              </Link>
                              {item.archived && <Badge variant="neutral">Archived</Badge>}
                            </div>
                          </TableCell>
                          <TableCell className="text-xs text-[#5A625D]">{item.author}</TableCell>
                          <TableCell>
                            <Badge variant="accent">{item.category}</Badge>
                          </TableCell>
                          <TableCell className="text-right font-mono font-semibold text-[#263F35] tabular-nums">
                            {item.count}
                          </TableCell>
                        </TableRow>
                      ))}
                    </TableBody>
                  </Table>
                )}
              </CardContent>
            </Card>
          </>
        )}
      </div>
    </AppShell>
  );
}
