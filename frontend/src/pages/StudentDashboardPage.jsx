import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { ArrowRight, BookOpen, FolderKanban, GraduationCap, Info } from 'lucide-react';
import { fetchBookCategories, fetchBooks, normalizeApiError } from '@/api/client';
import { useAuth } from '@/hooks/useAuth';
import { AppShell } from '@/components/AppShell';
import { BookCard } from '@/components/BookCard';
import { ErrorState } from '@/components/EmptyState';
import { PageHeader } from '@/components/PageHeader';
import { StatCard } from '@/components/StatCard';
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Skeleton } from '@/components/ui/skeleton';

export default function StudentDashboardPage() {
  const { user } = useAuth();
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [recentBooks, setRecentBooks] = useState([]);
  const [totalActiveBooks, setTotalActiveBooks] = useState(0);
  const [categories, setCategories] = useState([]);
  const [reloadKey, setReloadKey] = useState(0);

  useEffect(() => {
    const controller = new AbortController();
    Promise.all([
      fetchBooks({ page: 0, size: 6, sort: 'newest', availableOnly: true }, controller.signal),
      fetchBookCategories(controller.signal),
    ])
      .then(([booksPage, categoryList]) => {
        if (controller.signal.aborted) return;
        setError('');
        setRecentBooks(booksPage.items || []);
        setTotalActiveBooks(booksPage.totalItems ?? 0);
        setCategories(categoryList || []);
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

  return (
    <AppShell>
      <div className="space-y-8">
        <PageHeader
          eyebrow="Student Workspace"
          title={`Welcome, ${user?.name || 'Reader'}`}
          description="Explore the live library catalogue, inspect shelf coordinates, and jump straight into your preferred academic subjects."
          actions={
            <Link to="/app/books">
              <Button>
                Browse full catalogue
                <ArrowRight className="h-4 w-4" />
              </Button>
            </Link>
          }
        />

        {/* Profile & Honest Phase 1 Metrics */}
        <div className="grid gap-4 sm:grid-cols-3">
          <StatCard
            label="Available Titles"
            value={loading ? '—' : totalActiveBooks}
            caption="Live titles with copies on shelf"
            icon={BookOpen}
          />
          <StatCard
            label="Disciplines"
            value={loading ? '—' : categories.length}
            caption="Active subject categories"
            icon={FolderKanban}
          />
          <StatCard
            label="Member Profile"
            value={user?.studentCode || 'Student'}
            caption={user?.department || 'Academic Member'}
            icon={GraduationCap}
          />
        </div>

        {/* Preferred categories & Phase 1 notice */}
        <div className="grid gap-4 lg:grid-cols-3">
          <div className="rounded-[10px] border border-[#E3E1D9] bg-white p-5 lg:col-span-2">
            <h2 className="text-sm font-semibold text-[#202622]">Browse by Subject</h2>
            <p className="mt-1 text-xs text-[#5A625D]">
              Select any discipline to filter the catalogue immediately.
            </p>
            <div className="mt-4 flex flex-wrap gap-2">
              {loading ? (
                <>
                  <Skeleton className="h-7 w-24" />
                  <Skeleton className="h-7 w-28" />
                  <Skeleton className="h-7 w-20" />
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
          </div>

          <Alert variant="neutral" className="flex flex-col justify-between">
            <div className="flex items-start gap-2.5">
              <Info className="mt-0.5 h-4 w-4 shrink-0 text-[#B68D57]" />
              <div>
                <AlertTitle>Reading Room Guide</AlertTitle>
                <AlertDescription className="text-[#5A625D]">
                  Open any title in the catalogue to inspect real-time copy counts alongside its
                  floor, rack, and shelf coordinates.
                </AlertDescription>
              </div>
            </div>
          </Alert>
        </div>

        {/* Available Titles Showcase */}
        <section>
          <div className="mb-4 flex items-center justify-between">
            <div>
              <h2 className="text-base font-semibold text-[#202622]">Ready to Locate &amp; Read</h2>
              <p className="text-xs text-[#5A625D]">
                Live books currently available across the library floors.
              </p>
            </div>
            <Link
              to="/app/books"
              className="text-xs font-medium text-[#263F35] hover:underline"
            >
              View all titles
            </Link>
          </div>

          {error ? (
            <ErrorState message={error} onRetry={handleRetry} />
          ) : loading ? (
            <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
              {[1, 2, 3].map((n) => (
                <div
                  key={n}
                  className="space-y-3 rounded-[10px] border border-[#E3E1D9] bg-white p-4"
                >
                  <Skeleton className="mx-auto h-48 w-32" />
                  <Skeleton className="h-4 w-3/4" />
                  <Skeleton className="h-3 w-1/2" />
                </div>
              ))}
            </div>
          ) : (
            <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
              {recentBooks.map((item) => (
                <BookCard
                  key={item.book.id}
                  book={item.book}
                  matchType={item.matchType}
                />
              ))}
            </div>
          )}
        </section>
      </div>
    </AppShell>
  );
}
