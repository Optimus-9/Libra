import { useEffect, useState } from 'react';
import { Link, useLocation, useSearchParams } from 'react-router-dom';
import { LayoutGrid, List, MapPin, Search, X } from 'lucide-react';
import {
  fetchBookCategories,
  fetchBooks,
  fetchCatalogueSummary,
  normalizeApiError,
} from '@/api/client';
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
  const location = useLocation();

  const initialQ = searchParams.get('q') || '';
  const initialCategory = searchParams.get('category') || '';
  const initialAvailable = searchParams.get('available') === '1';
  const initialSort = searchParams.get('sort') || (initialQ ? 'relevance' : 'title');
  const parsedPage = Number.parseInt(searchParams.get('page') || '0', 10);
  const initialPage = Number.isInteger(parsedPage) && parsedPage >= 0 ? parsedPage : 0;

  const [queryInput, setQueryInput] = useState(initialQ);
  const [debouncedQuery, setDebouncedQuery] = useState(initialQ);
  const [category, setCategory] = useState(initialCategory);
  const [availableOnly, setAvailableOnly] = useState(initialAvailable);
  const [sort, setSort] = useState(initialSort);
  const [page, setPage] = useState(initialPage);
  const [viewMode, setViewMode] = useState('grid');

  const [categories, setCategories] = useState([]);
  const [summary, setSummary] = useState(null);
  const [summaryError, setSummaryError] = useState('');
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

  function syncUrlParams(next) {
    const params = {};
    if (next.q && next.q.trim()) params.q = next.q.trim();
    if (next.category) params.category = next.category;
    if (next.availableOnly) params.available = '1';
    if (next.sort && next.sort !== 'title') params.sort = next.sort;
    if (next.page > 0) params.page = String(next.page);
    setSearchParams(params, { replace: true });
  }

  useEffect(() => {
    const timer = window.setTimeout(() => {
      if (queryInput !== debouncedQuery) {
        setDebouncedQuery(queryInput);
        setPage(0);
        syncUrlParams({ q: queryInput, category, availableOnly, sort, page: 0 });
      }
    }, 300);
    return () => window.clearTimeout(timer);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [queryInput]);

  useEffect(() => {
    const controller = new AbortController();
    Promise.all([
      fetchBookCategories(controller.signal),
      fetchCatalogueSummary(controller.signal),
    ])
      .then(([cats, catSummary]) => {
        if (controller.signal.aborted) return;
        setCategories(cats || []);
        setSummary(catSummary || null);
        setSummaryError('');
      })
      .catch((err) => {
        const parsed = normalizeApiError(err, 'Catalogue overview is unavailable.');
        if (!parsed.cancelled && !controller.signal.aborted) {
          setSummary(null);
          setSummaryError(parsed.message);
        }
      });
    return () => controller.abort();
  }, [reloadKey]);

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
    syncUrlParams({ q: debouncedQuery, category: nextCategory, availableOnly, sort, page: 0 });
  }

  function handleClearFilters() {
    setLoading(true);
    setQueryInput('');
    setDebouncedQuery('');
    setCategory('');
    setAvailableOnly(false);
    setSort('title');
    setPage(0);
    setSearchParams({}, { replace: true });
  }

  const hasFilters = Boolean(debouncedQuery || category || availableOnly);
  const hasFuzzyMatches =
    Boolean(debouncedQuery) &&
    pageData.items.some((item) => item.matchType === 'FUZZY');
  const hasDirectMatches =
    Boolean(debouncedQuery) &&
    pageData.items.some((item) => item.matchType === 'EXACT' || item.matchType === 'PARTIAL');

  const showingStart = pageData.totalItems === 0 ? 0 : pageData.page * pageData.size + 1;
  const showingEnd = Math.min((pageData.page + 1) * pageData.size, pageData.totalItems);

  return (
    <AppShell>
      <div className="space-y-6">
        <PageHeader
          eyebrow="Find Books"
          title="Library Catalogue"
          description="Search titles, authors, ISBNs, or subject tags—including minor spelling typos. Open any book to check its shelf location or join the queue when out of stock."
        />

        {/* Catalogue-wide availability summary (authoritative server totals) */}
        {summaryError ? (
          <div
            role="status"
            className="rounded-[10px] border border-[#B42318]/25 bg-[#FDF0EF] px-4 py-3 text-xs text-[#8E1C13]"
          >
            Catalogue summary counts could not be loaded ({summaryError}).
          </div>
        ) : summary ? (
          <div className="grid gap-3 rounded-[10px] border border-[#E3E1D9] bg-[#F0EFE9]/60 p-4 sm:grid-cols-2 lg:grid-cols-5">
            <div>
              <p className="text-[11px] font-semibold uppercase tracking-[0.06em] text-[#5A625D]">
                Catalogue Titles
              </p>
              <p className="mt-0.5 text-lg font-semibold text-[#202622] tabular-nums">
                {summary.activeTitles}
              </p>
            </div>
            <div>
              <p className="text-[11px] font-semibold uppercase tracking-[0.06em] text-[#5A625D]">
                Total Copies
              </p>
              <p className="mt-0.5 text-lg font-semibold text-[#202622] tabular-nums">
                {summary.totalCopies}
              </p>
            </div>
            <div>
              <p className="text-[11px] font-semibold uppercase tracking-[0.06em] text-[#5A625D]">
                Available Copies
              </p>
              <p className="mt-0.5 text-lg font-semibold text-[#265B43] tabular-nums">
                {summary.availableCopies}
              </p>
            </div>
            <div>
              <p className="text-[11px] font-semibold uppercase tracking-[0.06em] text-[#5A625D]">
                On Loan
              </p>
              <p className="mt-0.5 text-lg font-semibold text-[#202622] tabular-nums">
                {summary.onLoanCopies}
              </p>
            </div>
            <div>
              <p className="text-[11px] font-semibold uppercase tracking-[0.06em] text-[#5A625D]">
                Held for Collection
              </p>
              <p className="mt-0.5 text-lg font-semibold text-[#B68D57] tabular-nums">
                {summary.heldForCollectionCopies}
              </p>
            </div>
          </div>
        ) : (
          <div className="grid gap-3 rounded-[10px] border border-[#E3E1D9] bg-white p-4 sm:grid-cols-5">
            {[1, 2, 3, 4, 5].map((n) => (
              <Skeleton key={n} className="h-10 w-full" />
            ))}
          </div>
        )}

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
                  let nextSort = sort;
                  if (nextValue.trim() && !queryInput.trim() && sort === 'title') {
                    nextSort = 'relevance';
                    setSort('relevance');
                  } else if (!nextValue.trim() && queryInput.trim() && sort === 'relevance') {
                    nextSort = 'title';
                    setSort('title');
                  }
                  setQueryInput(nextValue);
                  if (nextValue === debouncedQuery) {
                    syncUrlParams({
                      q: nextValue,
                      category,
                      availableOnly,
                      sort: nextSort,
                      page: 0,
                    });
                  }
                }}
                className="pl-9 pr-8"
              />
              {queryInput && (
                <button
                  type="button"
                  aria-label="Clear search query"
                  onClick={() => {
                    const nextSort = sort === 'relevance' ? 'title' : sort;
                    const willRefetch = debouncedQuery !== '' || sort === 'relevance' || page !== 0;
                    setLoading(willRefetch);
                    setQueryInput('');
                    setDebouncedQuery('');
                    setSort(nextSort);
                    setPage(0);
                    syncUrlParams({
                      q: '',
                      category,
                      availableOnly,
                      sort: nextSort,
                      page: 0,
                    });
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
                <option value="">All subjects</option>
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
                  const nextSort = e.target.value;
                  setLoading(true);
                  setSort(nextSort);
                  setPage(0);
                  syncUrlParams({
                    q: debouncedQuery,
                    category,
                    availableOnly,
                    sort: nextSort,
                    page: 0,
                  });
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
                    const checked = e.target.checked;
                    setLoading(true);
                    setAvailableOnly(checked);
                    setPage(0);
                    syncUrlParams({
                      q: debouncedQuery,
                      category,
                      availableOnly: checked,
                      sort,
                      page: 0,
                    });
                  }}
                  className="h-4 w-4 rounded border-[#CFCBC0] accent-[#263F35]"
                />
                Available only
              </label>

              <div className="flex rounded-lg border border-[#E3E1D9] bg-[#F7F6F2] p-0.5">
                <button
                  type="button"
                  onClick={() => setViewMode('grid')}
                  aria-label="Grid view"
                  aria-pressed={viewMode === 'grid'}
                  className={`rounded-md p-1.5 ${
                    viewMode === 'grid'
                      ? 'bg-[#263F35] text-white'
                      : 'text-[#5A625D] hover:text-[#202622]'
                  }`}
                >
                  <LayoutGrid className="h-3.5 w-3.5" />
                </button>
                <button
                  type="button"
                  onClick={() => setViewMode('table')}
                  aria-label="Table view"
                  aria-pressed={viewMode === 'table'}
                  className={`rounded-md p-1.5 ${
                    viewMode === 'table'
                      ? 'bg-[#263F35] text-white'
                      : 'text-[#5A625D] hover:text-[#202622]'
                  }`}
                >
                  <List className="h-3.5 w-3.5" />
                </button>
              </div>
            </div>
          </div>

          <div className="mt-3 flex flex-wrap items-center justify-between gap-2 border-t border-[#E3E1D9] pt-3 text-xs text-[#5A625D]">
            <div className="flex flex-wrap items-center gap-2">
              <span className="tabular-nums">
                {loading
                  ? 'Updating results...'
                  : hasFilters
                    ? `Showing ${showingStart}–${showingEnd} of ${pageData.totalItems} filtered title${pageData.totalItems === 1 ? '' : 's'}${summary ? ` (out of ${summary.activeTitles} in catalogue)` : ''}`
                    : `Showing ${showingStart}–${showingEnd} of ${pageData.totalItems} catalogue title${pageData.totalItems === 1 ? '' : 's'}`}
              </span>
              {hasFuzzyMatches && (
                <span className="rounded-md border border-[#B68D57]/35 bg-[#F4EDE2] px-2 py-0.5 text-[11px] font-medium text-[#7A592B]">
                  {hasDirectMatches
                    ? 'Includes similar spelling matches'
                    : 'Showing similar matches'}
                </span>
              )}
            </div>
            {hasFilters && (
              <Button variant="ghost" size="sm" onClick={handleClearFilters}>
                Clear filters
              </Button>
            )}
          </div>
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
                ? 'Try clearing or broadening your search term, subject filter, or availability filter.'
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
                    backSearch={location.search}
                  />
                ))}
              </div>
            ) : (
              <Table>
                <TableHeader>
                  <TableRow>
                    <TableHead>Title</TableHead>
                    <TableHead>Subject</TableHead>
                    <TableHead>Shelf Location</TableHead>
                    <TableHead>Availability</TableHead>
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {pageData.items.map(({ book, matchType }) => {
                    const hasLoc = Boolean(book.floor?.trim() && book.rack?.trim() && book.shelf?.trim());
                    return (
                      <TableRow key={book.id}>
                        <TableCell>
                          <Link
                            to={`/app/books/${book.id}`}
                            state={location.search ? { backSearch: location.search } : undefined}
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
                            {hasLoc
                              ? `Floor ${book.floor} · ${book.rack} · ${book.shelf}`
                              : 'Unassigned'}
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
                    );
                  })}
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
                syncUrlParams({
                  q: debouncedQuery,
                  category,
                  availableOnly,
                  sort,
                  page: nextPage,
                });
              }}
            />
          </>
        )}
      </div>
    </AppShell>
  );
}
