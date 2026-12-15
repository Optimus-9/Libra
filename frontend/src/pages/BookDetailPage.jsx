import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { ArrowLeft, BookCopy, Compass, Hash, Layers, Tag } from 'lucide-react';
import { fetchBookById, normalizeApiError } from '@/api/client';
import { useAuth } from '@/hooks/useAuth';
import { AppShell } from '@/components/AppShell';
import { BookCover } from '@/components/BookCover';
import { ErrorState } from '@/components/EmptyState';
import { AvailabilityBadge } from '@/components/StatusBadge';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Skeleton } from '@/components/ui/skeleton';

export default function BookDetailPage() {
  const { id } = useParams();
  const { isLibrarian } = useAuth();
  const [book, setBook] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [reloadKey, setReloadKey] = useState(0);

  useEffect(() => {
    const controller = new AbortController();
    fetchBookById(id, controller.signal)
      .then((data) => {
        if (!controller.signal.aborted) {
          setError('');
          setBook(data);
          setLoading(false);
        }
      })
      .catch((err) => {
        const parsed = normalizeApiError(err, 'Could not load book details.');
        if (!parsed.cancelled && !controller.signal.aborted) {
          setError(parsed.message);
          setLoading(false);
        }
      });
    return () => controller.abort();
  }, [id, reloadKey]);

  return (
    <AppShell>
      <div className="mx-auto max-w-5xl space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <Link
            to="/app/books"
            className="inline-flex items-center gap-1.5 text-xs font-medium text-[#5A625D] hover:text-[#202622]"
          >
            <ArrowLeft className="h-3.5 w-3.5" />
            Back to catalogue
          </Link>
          {isLibrarian && book && (
            <Link to="/admin/books">
              <Button variant="outline" size="sm">
                <BookCopy className="h-3.5 w-3.5" />
                Manage in Inventory
              </Button>
            </Link>
          )}
        </div>

        {error ? (
          <ErrorState
            title="Volume unavailable"
            message={error}
            onRetry={() => {
              setError('');
              setLoading(true);
              setReloadKey((k) => k + 1);
            }}
          />
        ) : loading ? (
          <div className="grid gap-8 md:grid-cols-12">
            <Skeleton className="h-72 w-48 md:col-span-4" />
            <div className="space-y-4 md:col-span-8">
              <Skeleton className="h-8 w-2/3" />
              <Skeleton className="h-4 w-1/3" />
              <Skeleton className="h-24 w-full" />
            </div>
          </div>
        ) : book ? (
          <div className="grid gap-8 md:grid-cols-12">
            <div className="flex flex-col items-center md:col-span-4 md:items-start">
              <BookCover
                title={book.title}
                author={book.author}
                category={book.category}
                coverUrl={book.coverUrl}
                size="lg"
              />
            </div>

            <div className="space-y-6 md:col-span-8">
              <div>
                <div className="flex flex-wrap items-center gap-2">
                  <Badge variant="accent">{book.category}</Badge>
                  <AvailabilityBadge
                    availableCopies={book.availableCopies}
                    totalCopies={book.totalCopies}
                    archived={book.archived}
                  />
                </div>
                <h1 className="font-editorial mt-3 text-3xl font-semibold tracking-tight text-[#202622]">
                  {book.title}
                </h1>
                <p className="mt-1 text-base text-[#5A625D]">by {book.author}</p>
              </div>

              <p className="text-sm leading-relaxed text-[#202622]">{book.description}</p>

              {/* Metadata & Tags */}
              <div className="grid gap-3 sm:grid-cols-2">
                <div className="rounded-lg border border-[#E3E1D9] bg-white px-4 py-3">
                  <div className="flex items-center gap-1.5 text-[11px] font-semibold uppercase tracking-[0.05em] text-[#5A625D]">
                    <Hash className="h-3.5 w-3.5 text-[#B68D57]" />
                    ISBN Identifier
                  </div>
                  <p className="mt-1 font-mono text-sm text-[#202622]">
                    {book.isbn || 'Unassigned (Local Edition)'}
                  </p>
                </div>

                <div className="rounded-lg border border-[#E3E1D9] bg-white px-4 py-3">
                  <div className="flex items-center gap-1.5 text-[11px] font-semibold uppercase tracking-[0.05em] text-[#5A625D]">
                    <Layers className="h-3.5 w-3.5 text-[#263F35]" />
                    Copy Inventory
                  </div>
                  <p className="mt-1 text-sm font-medium text-[#202622] tabular-nums">
                    {book.availableCopies} free / {book.totalCopies} total copies
                  </p>
                </div>
              </div>

              {book.tags?.length > 0 && (
                <div className="space-y-2">
                  <div className="flex items-center gap-1.5 text-xs font-medium text-[#5A625D]">
                    <Tag className="h-3.5 w-3.5" />
                    Subject Tags
                  </div>
                  <div className="flex flex-wrap gap-1.5">
                    {book.tags.map((tag) => (
                      <Badge key={tag} variant="neutral">
                        {tag}
                      </Badge>
                    ))}
                  </div>
                </div>
              )}

              {/* Physical Book Locator */}
              <Card className="border-[#263F35]/20 bg-[#F0EFE9]/50">
                <CardHeader className="pb-3">
                  <div className="flex items-center gap-2">
                    <Compass className="h-4 w-4 text-[#263F35]" />
                    <CardTitle>Physical Shelf Locator</CardTitle>
                  </div>
                  <CardDescription>
                    Use these coordinates to find the volume inside the library stacks.
                  </CardDescription>
                </CardHeader>
                <CardContent className="grid grid-cols-3 gap-3">
                  <div className="rounded-lg border border-[#E3E1D9] bg-white p-3 text-center">
                    <p className="text-[10px] font-semibold uppercase tracking-[0.06em] text-[#5A625D]">
                      Floor
                    </p>
                    <p className="mt-1 font-mono text-lg font-semibold text-[#263F35]">
                      {book.floor}
                    </p>
                  </div>
                  <div className="rounded-lg border border-[#E3E1D9] bg-white p-3 text-center">
                    <p className="text-[10px] font-semibold uppercase tracking-[0.06em] text-[#5A625D]">
                      Rack
                    </p>
                    <p className="mt-1 font-mono text-lg font-semibold text-[#263F35]">
                      {book.rack}
                    </p>
                  </div>
                  <div className="rounded-lg border border-[#E3E1D9] bg-white p-3 text-center">
                    <p className="text-[10px] font-semibold uppercase tracking-[0.06em] text-[#5A625D]">
                      Shelf
                    </p>
                    <p className="mt-1 font-mono text-lg font-semibold text-[#263F35]">
                      {book.shelf}
                    </p>
                  </div>
                </CardContent>
              </Card>
            </div>
          </div>
        ) : null}
      </div>
    </AppShell>
  );
}
