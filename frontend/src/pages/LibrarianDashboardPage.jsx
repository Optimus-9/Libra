import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Archive, BookCopy, Layers, Plus, Users } from 'lucide-react';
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
import { fetchBooks, fetchStudents, normalizeApiError } from '@/api/client';
import { AppShell } from '@/components/AppShell';
import { ErrorState } from '@/components/EmptyState';
import { PageHeader } from '@/components/PageHeader';
import { StatCard } from '@/components/StatCard';
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Skeleton } from '@/components/ui/skeleton';

export default function LibrarianDashboardPage() {
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [reloadKey, setReloadKey] = useState(0);
  const [metrics, setMetrics] = useState({
    activeTitles: 0,
    totalCopies: 0,
    availableCopies: 0,
    archivedTitles: 0,
    studentCount: 0,
    categoryBreakdown: [],
  });

  useEffect(() => {
    const controller = new AbortController();
    Promise.all([
      fetchBooks({ page: 0, size: 50, sort: 'title', includeArchived: true }, controller.signal),
      fetchStudents({ page: 0, size: 50 }, controller.signal),
    ])
      .then(([booksPage, studentsPage]) => {
        if (controller.signal.aborted) return;

        const books = (booksPage.items || []).map((item) => item.book);
        let activeTitles = 0;
        let archivedTitles = 0;
        let totalCopies = 0;
        let availableCopies = 0;
        const byCategory = new Map();

        for (const b of books) {
          if (b.archived) {
            archivedTitles += 1;
            continue;
          }
          activeTitles += 1;
          totalCopies += b.totalCopies;
          availableCopies += b.availableCopies;
          const entry = byCategory.get(b.category) || {
            category: b.category,
            titles: 0,
            copies: 0,
          };
          entry.titles += 1;
          entry.copies += b.totalCopies;
          byCategory.set(b.category, entry);
        }

        const categoryBreakdown = Array.from(byCategory.values()).sort(
          (a, b) => b.copies - a.copies || a.category.localeCompare(b.category)
        );

        setError('');
        setMetrics({
          activeTitles,
          totalCopies,
          availableCopies,
          archivedTitles,
          studentCount: studentsPage.totalItems ?? 0,
          categoryBreakdown,
        });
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
          title="Library Inventory &amp; Member Overview"
          description="Live metrics across active titles, physical copy stock, and registered student members."
          actions={
            <>
              <Link to="/admin/books">
                <Button>
                  <Plus className="h-4 w-4" />
                  Manage Books
                </Button>
              </Link>
              <Link to="/admin/students">
                <Button variant="outline">
                  <Users className="h-4 w-4" />
                  Manage Students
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
                label="Active Titles"
                value={loading ? '—' : metrics.activeTitles}
                caption={`${metrics.categoryBreakdown.length} active categories`}
                icon={BookCopy}
              />
              <StatCard
                label="Physical Copies"
                value={loading ? '—' : metrics.totalCopies}
                caption={`${metrics.availableCopies} currently free on shelf`}
                icon={Layers}
              />
              <StatCard
                label="Registered Students"
                value={loading ? '—' : metrics.studentCount}
                caption="Managed student accounts"
                icon={Users}
              />
              <StatCard
                label="Archived Editions"
                value={loading ? '—' : metrics.archivedTitles}
                caption="Preserved historical titles"
                icon={Archive}
              />
            </div>

            <div className="grid gap-6 lg:grid-cols-3">
              <Card className="lg:col-span-2">
                <CardHeader>
                  <CardTitle>Collection Distribution by Category</CardTitle>
                  <CardDescription>
                    Live comparison of active titles and physical copies across library sections.
                  </CardDescription>
                </CardHeader>
                <CardContent>
                  {loading ? (
                    <Skeleton className="h-72 w-full" />
                  ) : (
                    <div className="h-72 w-full">
                      <ResponsiveContainer width="100%" height="100%">
                        <BarChart
                          data={metrics.categoryBreakdown}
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
                    <CardDescription>Cataloguing and member workflows</CardDescription>
                  </CardHeader>
                  <CardContent className="space-y-2.5 text-xs text-[#5A625D]">
                    <Link
                      to="/admin/books"
                      className="block rounded-lg border border-[#E3E1D9] bg-[#F7F6F2] p-3 transition-colors hover:border-[#263F35]"
                    >
                      <p className="font-semibold text-[#202622]">Catalogue &amp; Stock Control</p>
                      <p className="mt-0.5">
                        Create books, edit metadata, adjust copy totals, and soft-archive titles.
                      </p>
                    </Link>
                    <Link
                      to="/admin/students"
                      className="block rounded-lg border border-[#E3E1D9] bg-[#F7F6F2] p-3 transition-colors hover:border-[#263F35]"
                    >
                      <p className="font-semibold text-[#202622]">Student Accounts</p>
                      <p className="mt-0.5">
                        Search members, provision new students, and update department/preferences.
                      </p>
                    </Link>
                  </CardContent>
                </Card>

                <Alert variant="neutral">
                  <AlertTitle>Stack Inventory Note</AlertTitle>
                  <AlertDescription className="text-[#5A625D]">
                    Use Manage Books to add volumes, update shelf coordinates, adjust stock totals,
                    or archive retired editions.
                  </AlertDescription>
                </Alert>
              </div>
            </div>
          </>
        )}
      </div>
    </AppShell>
  );
}
