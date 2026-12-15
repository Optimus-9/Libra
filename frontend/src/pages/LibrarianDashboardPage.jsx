import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { ArrowLeftRight, BookCopy, Coins, Layers, Plus, Users } from 'lucide-react';
import {
  Bar,
  BarChart,
  CartesianGrid,
  Legend,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import { fetchBooks, fetchCirculationSummary, normalizeApiError } from '@/api/client';
import { formatCurrencyPaise } from '@/lib/formatters';
import { AppShell } from '@/components/AppShell';
import { ErrorState } from '@/components/EmptyState';
import { PageHeader } from '@/components/PageHeader';
import { StatCard } from '@/components/StatCard';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Skeleton } from '@/components/ui/skeleton';

export default function LibrarianDashboardPage() {
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [reloadKey, setReloadKey] = useState(0);
  const [summary, setSummary] = useState({
    activeLoans: 0,
    overdueLoans: 0,
    dueSoonLoans: 0,
    returnedLoans: 0,
    assessedFinePaise: 0,
    unsettledFinePaise: 0,
    settledFinePaise: 0,
    activeTitles: 0,
    totalCopies: 0,
    availableCopies: 0,
    borrowedCopies: 0,
    activeStudents: 0,
  });
  const [categoryBreakdown, setCategoryBreakdown] = useState([]);

  useEffect(() => {
    const controller = new AbortController();
    Promise.all([
      fetchBooks({ page: 0, size: 50, sort: 'title', includeArchived: false }, controller.signal),
      fetchCirculationSummary(controller.signal),
    ])
      .then(([booksPage, circulation]) => {
        if (controller.signal.aborted) return;

        const books = (booksPage.items || []).map((item) => item.book);
        const byCategory = new Map();
        for (const b of books) {
          const entry = byCategory.get(b.category) || {
            category: b.category,
            titles: 0,
            copies: 0,
          };
          entry.titles += 1;
          entry.copies += b.totalCopies;
          byCategory.set(b.category, entry);
        }

        const sortedBreakdown = Array.from(byCategory.values()).sort(
          (a, b) => b.copies - a.copies || a.category.localeCompare(b.category)
        );

        setError('');
        if (circulation) setSummary(circulation);
        setCategoryBreakdown(sortedBreakdown);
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
          title="Circulation, Inventory &amp; Member Overview"
          description="Real-time metrics across active loans, overdue returns, copy stock, and registered students."
          actions={
            <>
              <Link to="/admin/loans">
                <Button>
                  <ArrowLeftRight className="h-4 w-4" />
                  Circulation Desk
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
                value={loading ? '—' : summary.activeLoans}
                caption={`${summary.overdueLoans} overdue · ${summary.dueSoonLoans} due soon`}
                icon={ArrowLeftRight}
              />
              <StatCard
                label="Physical Copies"
                value={loading ? '—' : `${summary.availableCopies} / ${summary.totalCopies}`}
                caption={`${summary.borrowedCopies} currently checked out`}
                icon={Layers}
              />
              <StatCard
                label="Unsettled Fines"
                value={loading ? '—' : formatCurrencyPaise(summary.unsettledFinePaise)}
                caption={`${formatCurrencyPaise(summary.assessedFinePaise)} assessed on returns`}
                icon={Coins}
              />
              <StatCard
                label="Active Collection"
                value={loading ? '—' : summary.activeTitles}
                caption={`${summary.activeStudents} active students`}
                icon={BookCopy}
              />
            </div>

            <div className="grid gap-6 lg:grid-cols-3">
              <Card className="lg:col-span-2">
                <CardHeader>
                  <CardTitle>Collection Distribution by Category</CardTitle>
                  <CardDescription>
                    Comparison of active titles and physical copies across library sections.
                  </CardDescription>
                </CardHeader>
                <CardContent>
                  {loading ? (
                    <Skeleton className="h-72 w-full" />
                  ) : (
                    <div className="h-72 w-full">
                      <ResponsiveContainer width="100%" height="100%">
                        <BarChart
                          data={categoryBreakdown}
                          margin={{ top: 8, right: 12, left: -12, bottom: 20 }}
                        >
                          <CartesianGrid strokeDasharray="3 3" stroke="#E3E1D9" vertical={false} />
                          <XAxis
                            dataKey="category"
                            height={46}
                            tick={{ fill: '#5A625D', fontSize: 11 }}
                            axisLine={{ stroke: '#E3E1D9' }}
                            tickLine={false}
                            interval={0}
                            angle={-15}
                            textAnchor="end"
                          />
                          <YAxis
                            tick={{ fill: '#5A625D', fontSize: 11 }}
                            axisLine={false}
                            tickLine={false}
                            allowDecimals={false}
                          />
                          <Tooltip
                            contentStyle={{
                              backgroundColor: '#FFFFFF',
                              borderColor: '#E3E1D9',
                              borderRadius: '8px',
                              fontSize: '12px',
                            }}
                          />
                          <Legend wrapperStyle={{ fontSize: '12px', paddingTop: '12px' }} />
                          <Bar
                            dataKey="copies"
                            name="Physical Copies"
                            fill="#263F35"
                            radius={[4, 4, 0, 0]}
                          />
                          <Bar
                            dataKey="titles"
                            name="Active Titles"
                            fill="#B68D57"
                            radius={[4, 4, 0, 0]}
                          />
                        </BarChart>
                      </ResponsiveContainer>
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
