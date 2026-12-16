import { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { LayoutGrid, List, MapPin, Search, X } from 'lucide-react';
import { fetchBookCategories, fetchBooks, normalizeApiError } from '@/api/client';
import { AppShell } from '@/components/AppShell';
import { BookCard } from '@/components/BookCard';
import { BookCover } from '@/components/BookCover';
import { EmptyState, ErrorState } from '@/components/EmptyState';
import { PageHeader } from '@/components/PageHeader';
import { Pagination } from '@/components/Pagination';
import { AvailabilityBadge, MatchBadge } from '@/components/StatusBadge';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Select } from '@/components/ui/select';
import { Skeleton } from '@/components/ui/skeleton';
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from '@/components/ui/table';

const PAGE_SIZE = 12;

export default function BooksPage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const initialCategory = searchParams.get('category') || '';

  const [queryInput, setQueryInput] = useState('');
  const [debouncedQuery, setDebouncedQuery] = useState('');
  const [category, setCategory] = useState(initialCategory);
  const [availableOnly, setAvailableOnly] = useState(false);
  const [sort, setSort] = useState('title');
  const [page, setPage] = useState(0);
  const [viewMode, setViewMode] = useState('grid');

  const [categories, setCategories] = useState([]);
  const [pageData, setPageData] = useState({
    items: [],
    page: 0,
    size: PAGE_SIZE,
    totalItems: 0,
    totalPages: 0,
  });
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [reloadKey, setReloadKey] = useState(0);

  useEffect(() => {
    const timer = window.setTimeout(() => {
      if (queryInput === debouncedQuery) {
        setLoading(false);
      } else {
        setDebouncedQuery(queryInput);
        setPage(0);
      }
    }, 300);
    return () => window.clearTimeout(timer);
  }, [queryInput, debouncedQuery]);

  useEffect(() => {
    const controller = new AbortController();
    fetchBookCategories(controller.signal)
      .then((cats) => {
        if (!controller.signal.aborted) {
          setCategories(cats || []);
        }
      })
      .catch(() => {});
    return () => controller.abort();
  }, []);

  useEffect(() => {
    const controller = new AbortController();
    fetchBooks(
      {
        q: debouncedQuery,
        category,
        availableOnly,
        sort,
        page,
        size: PAGE_SIZE,
      },
      controller.signal
    )
      .then((data) => {
        if (!controller.signal.aborted) {
          setError('');
          setPageData(data);
          setLoading(false);
        }
      })
      .catch((err) => {
        const parsed = normalizeApiError(err, 'Unable to load catalogue.');
        if (!parsed.cancelled && !controller.signal.aborted) {
          setError(parsed.message);
          setLoading(false);
        }
      });
    return () => controller.abort();
  }, [debouncedQuery, category, availableOnly, sort, page, reloadKey]);

  function handleCategoryChange(nextCategory) {
    setLoading(true);
    setCategory(nextCategory);
    setPage(0);
    if (nextCategory) {
      setSearchParams({ category: nextCategory });
    } else {
      setSearchParams({});
    }
  }

  function handleClearFilters() {
    setLoading(true);
    setQueryInput('');
    setDebouncedQuery('');
    setCategory('');
    setAvailableOnly(false);
    setSort('title');
    setPage(0);
    setSearchParams({});
  }

  const hasFilters = Boolean(debouncedQuery || category || availableOnly);
  const hasFuzzyMatches =
    Boolean(debouncedQuery) &&
    pageData.items.some((item) => item.matchType === 'FUZZY');
  const hasDirectMatches =
    Boolean(debouncedQuery) &&
    pageData.items.some((item) => item.matchType === 'EXACT' || item.matchType === 'PARTIAL');

  return (
    <AppShell>
      <div className="space-y-6">
        <PageHeader
          eyebrow="Library Catalogue"
          title="Browse &amp; Locate Books"
          description="Search across titles, authors, ISBNs, and tags—including close spelling matches. Open any volume to inspect its shelf coordinates."
        />

        {/* Filter & Search Bar */}
        <div className="rounded-[10px] border border-[#E3E1D9] bg-white p-4 shadow-[0_1px_2px_rgba(32,38,34,0.04)]">
          <div className="grid gap-3 md:grid-cols-12 md:items-center">
            <div className="relative md:col-span-5">
              <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-[#5A625D]" />
              <Input
                type="search"
                aria-label="Search books"
                placeholder="Search title, author, ISBN, or tag..."
                value={queryInput}
                onChange={(e) => {
                  const nextValue = e.target.value;
                  setLoading(true);
                  if (nextValue.trim() && !queryInput.trim() && sort === 'title') {
                    setSort('relevance');
                  } else if (!nextValue.trim() && queryInput.trim() && sort === 'relevance') {
                    setSort('title');
                  }
                  setQueryInput(nextValue);
                }}
                className="pl-9 pr-8"
              />
              {queryInput && (
                <button
                  type="button"
                  aria-label="Clear search query"
                  onClick={() => {
                    const willRefetch =
                      debouncedQuery !== '' || sort === 'relevance' || page !== 0;
                    setLoading(willRefetch);
                    setQueryInput('');
                    setDebouncedQuery('');
                    if (sort === 'relevance') setSort('title');
                    setPage(0);
                  }}
                  className="absolute right-2.5 top-1/2 -translate-y-1/2 rounded p-0.5 text-[#5A625D] hover:text-[#202622]"
                >
                  <X className="h-3.5 w-3.5" />
                </button>
              )}
            </div>

            <div className="md:col-span-3">
              <Select
                aria-label="Filter by category"
                value={category}
                onChange={(e) => handleCategoryChange(e.target.value)}
              >
                <option value="">All categories</option>
                {categories.map((cat) => (
                  <option key={cat} value={cat}>
                    {cat}
                  </option>
                ))}
              </Select>
            </div>

            <div className="md:col-span-2">
              <Select
                aria-label="Sort order"
                value={sort}
                onChange={(e) => {
                  setLoading(true);
                  setSort(e.target.value);
                  setPage(0);
                }}
              >
                <option value="title">Title (A–Z)</option>
                <option value="newest">Newest added</option>
                <option value="relevance">Relevance</option>
              </Select>
            </div>

            <div className="flex items-center justify-between gap-2 md:col-span-2 md:justify-end">
              <label className="flex cursor-pointer items-center gap-2 text-xs font-medium text-[#202622]">
                <input
                  type="checkbox"
                  checked={availableOnly}
                  onChange={(e) => {
                    setLoading(true);
                    setAvailableOnly(e.target.checked);
                    setPage(0);
                  }}
                  className="h-4 w-4 rounded border-[#CFCBC0] accent-[#263F35]"
                />
                Available
              </label>

              <div className="flex rounded-lg border border-[#E3E1D9] bg-[#F7F6F2] p-0.5">
                <button
                  type="button"
                  onClick={() => setViewMode('grid')}
                  aria-label="Grid view"
                  className={`rounded-md p-1.5 ${
                    viewMode === 'grid'
                      ? 'bg-white text-[#263F35] shadow-xs'
                      : 'text-[#5A625D] hover:text-[#202622]'
                  }`}
                >
                  <LayoutGrid className="h-3.5 w-3.5" />
                </button>
                <button
                  type="button"
                  onClick={() => setViewMode('table')}
                  aria-label="Table view"
                  className={`rounded-md p-1.5 ${
                    viewMode === 'table'
                      ? 'bg-white text-[#263F35] shadow-xs'
                      : 'text-[#5A625D] hover:text-[#202622]'
                  }`}
                >
                  <List className="h-3.5 w-3.5" />
                </button>
              </div>
            </div>
          </div>

          {hasFilters && (
            <div className="mt-3 flex flex-wrap items-center justify-between gap-2 border-t border-[#E3E1D9] pt-3 text-xs text-[#5A625D]">
              <div className="flex flex-wrap items-center gap-2">
                <span className="tabular-nums">
                  Showing {pageData.totalItems} matching title
                  {pageData.totalItems === 1 ? '' : 's'}
                </span>
                {hasFuzzyMatches && (
                  <span className="rounded-md border border-[#B68D57]/35 bg-[#F4EDE2] px-2 py-0.5 text-[11px] font-medium text-[#7A592B]">
                    {hasDirectMatches
                      ? 'Includes similar spelling matches'
                      : 'Showing similar matches'}
                  </span>
                )}
              </div>
              <Button variant="ghost" size="sm" onClick={handleClearFilters}>
                Clear filters
              </Button>
            </div>
          )}
        </div>

        {/* Results */}
        {error ? (
          <ErrorState
            message={error}
            onRetry={() => {
              setError('');
              setLoading(true);
              setReloadKey((k) => k + 1);
            }}
          />
        ) : loading ? (
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
            {[1, 2, 3, 4, 5, 6, 7, 8].map((n) => (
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
        ) : pageData.items.length === 0 ? (
          <EmptyState
            title="No matching books found"
            description={
              hasFilters
                ? 'Try adjusting your search query, category filter, or availability toggle.'
                : 'No books are currently listed in the catalogue.'
            }
            actionLabel={hasFilters ? 'Clear all filters' : undefined}
            onAction={hasFilters ? handleClearFilters : undefined}
          />
        ) : (
          <>
            {viewMode === 'grid' ? (
              <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4">
                {pageData.items.map((item) => (
                  <BookCard
                    key={item.book.id}
                    book={item.book}
                    matchType={item.matchType}
                  />
                ))}
              </div>
            ) : (
              <Table>
                <TableHeader>
                  <TableRow>
                    <TableHead>Title</TableHead>
                    <TableHead>Category</TableHead>
                    <TableHead>Shelf Locator</TableHead>
                    <TableHead>Availability</TableHead>
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {pageData.items.map(({ book, matchType }) => (
                    <TableRow key={book.id}>
                      <TableCell>
                        <Link
                          to={`/app/books/${book.id}`}
                          className="flex items-center gap-3 hover:text-[#263F35]"
                        >
                          <BookCover
                            title={book.title}
                            author={book.author}
                            category={book.category}
                            coverUrl={book.coverUrl}
                            size="sm"
                          />
                          <div>
                            <div className="flex flex-wrap items-center gap-2">
                              <span className="font-medium text-[#202622]">{book.title}</span>
                              <MatchBadge matchType={matchType} />
                            </div>
                            <p className="text-xs text-[#5A625D]">{book.author}</p>
                          </div>
                        </Link>
                      </TableCell>
                      <TableCell className="text-xs text-[#5A625D]">{book.category}</TableCell>
                      <TableCell className="font-mono text-xs text-[#5A625D]">
                        <span className="inline-flex items-center gap-1">
                          <MapPin className="h-3.5 w-3.5 text-[#B68D57]" />
                          Floor {book.floor} · {book.rack} · {book.shelf}
                        </span>
                      </TableCell>
                      <TableCell>
                        <AvailabilityBadge
                          availableCopies={book.availableCopies}
                          totalCopies={book.totalCopies}
                          archived={book.archived}
                        />
                      </TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            )}

            <Pagination
              page={pageData.page}
              size={pageData.size}
              totalItems={pageData.totalItems}
              totalPages={pageData.totalPages}
              onPageChange={(nextPage) => {
                setLoading(true);
                setPage(nextPage);
              }}
            />
          </>
        )}
      </div>
    </AppShell>
  );
}
