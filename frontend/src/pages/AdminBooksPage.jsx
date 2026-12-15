import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Archive, Edit3, Layers, Plus, Search } from 'lucide-react';
import {
  adjustBookStock,
  archiveBook,
  createBook,
  fetchBookCategories,
  fetchBooks,
  normalizeApiError,
  updateBookMetadata,
} from '@/api/client';
import { useToast } from '@/hooks/useToast';
import { AppShell } from '@/components/AppShell';
import { BookCover } from '@/components/BookCover';
import { EmptyState, ErrorState } from '@/components/EmptyState';
import { PageHeader } from '@/components/PageHeader';
import { Pagination } from '@/components/Pagination';
import { AvailabilityBadge } from '@/components/StatusBadge';
import { Alert, AlertDescription } from '@/components/ui/alert';
import { Button } from '@/components/ui/button';
import { Dialog } from '@/components/ui/dialog';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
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
import { Textarea } from '@/components/ui/textarea';

const PAGE_SIZE = 12;

const EMPTY_FORM = {
  title: '',
  author: '',
  isbn: '',
  category: '',
  tagsText: '',
  description: '',
  coverUrl: '',
  floor: '',
  rack: '',
  shelf: '',
  totalCopies: '3',
};

function bookToForm(book) {
  return {
    title: book.title || '',
    author: book.author || '',
    isbn: book.isbn || '',
    category: book.category || '',
    tagsText: (book.tags || []).join(', '),
    description: book.description || '',
    coverUrl: book.coverUrl || '',
    floor: book.floor || '',
    rack: book.rack || '',
    shelf: book.shelf || '',
    totalCopies: String(book.totalCopies ?? 0),
  };
}

export default function AdminBooksPage() {
  const { showToast } = useToast();

  const [queryInput, setQueryInput] = useState('');
  const [debouncedQuery, setDebouncedQuery] = useState('');
  const [category, setCategory] = useState('');
  const [includeArchived, setIncludeArchived] = useState(false);
  const [page, setPage] = useState(0);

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

  // Modal states
  const [formDialog, setFormDialog] = useState({ open: false, mode: 'create', book: null });
  const [formValues, setFormValues] = useState(EMPTY_FORM);
  const [formError, setFormError] = useState('');
  const [fieldErrors, setFieldErrors] = useState({});
  const [submitting, setSubmitting] = useState(false);

  const [stockDialog, setStockDialog] = useState({ open: false, book: null });
  const [stockTotal, setStockTotal] = useState('0');
  const [stockError, setStockError] = useState('');

  const [archiveDialog, setArchiveDialog] = useState({ open: false, book: null });
  const [archiveError, setArchiveError] = useState('');

  useEffect(() => {
    const t = window.setTimeout(() => {
      setDebouncedQuery(queryInput);
      setPage(0);
    }, 300);
    return () => window.clearTimeout(t);
  }, [queryInput]);

  useEffect(() => {
    const controller = new AbortController();
    fetchBookCategories(controller.signal)
      .then((list) => {
        if (!controller.signal.aborted) {
          setCategories(list || []);
        }
      })
      .catch(() => {});
    return () => controller.abort();
  }, [reloadKey]);

  useEffect(() => {
    const controller = new AbortController();
    fetchBooks(
      {
        q: debouncedQuery,
        category,
        includeArchived,
        page,
        size: PAGE_SIZE,
        sort: 'title',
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
        const parsed = normalizeApiError(err, 'Unable to load inventory.');
        if (!parsed.cancelled && !controller.signal.aborted) {
          setError(parsed.message);
          setLoading(false);
        }
      });
    return () => controller.abort();
  }, [debouncedQuery, category, includeArchived, page, reloadKey]);

  function refreshList() {
    setError('');
    setLoading(true);
    setReloadKey((k) => k + 1);
  }

  function openCreateDialog() {
    setFormValues(EMPTY_FORM);
    setFormError('');
    setFieldErrors({});
    setFormDialog({ open: true, mode: 'create', book: null });
  }

  function openEditDialog(book) {
    setFormValues(bookToForm(book));
    setFormError('');
    setFieldErrors({});
    setFormDialog({ open: true, mode: 'edit', book });
  }

  async function handleSaveBook(e) {
    e.preventDefault();
    setFormError('');
    setFieldErrors({});

    const tags = formValues.tagsText
      .split(',')
      .map((t) => t.trim())
      .filter(Boolean);

    const basePayload = {
      title: formValues.title.trim(),
      author: formValues.author.trim(),
      isbn: formValues.isbn.trim() || null,
      category: formValues.category.trim(),
      tags,
      description: formValues.description.trim(),
      coverUrl: formValues.coverUrl.trim() || null,
      floor: formValues.floor.trim(),
      rack: formValues.rack.trim(),
      shelf: formValues.shelf.trim(),
    };

    setSubmitting(true);
    try {
      if (formDialog.mode === 'create') {
        const parsedCopies = Number.parseInt(formValues.totalCopies, 10);
        await createBook({ ...basePayload, totalCopies: Number.isNaN(parsedCopies) ? -1 : parsedCopies });
        showToast({
          title: 'Book added',
          description: `"${basePayload.title}" has been added to the catalogue.`,
        });
      } else {
        await updateBookMetadata(formDialog.book.id, basePayload);
        showToast({
          title: 'Metadata updated',
          description: `Updated details for "${basePayload.title}".`,
        });
      }
      setFormDialog({ open: false, mode: 'create', book: null });
      refreshList();
    } catch (err) {
      const parsed = normalizeApiError(err, 'Could not save book.');
      setFormError(parsed.message);
      setFieldErrors(parsed.fieldErrors || {});
    } finally {
      setSubmitting(false);
    }
  }

  async function handleAdjustStock(e) {
    e.preventDefault();
    setStockError('');
    const parsedCopies = Number.parseInt(stockTotal, 10);
    if (Number.isNaN(parsedCopies)) {
      setStockError('Enter a valid non-negative integer copy count.');
      return;
    }
    setSubmitting(true);
    try {
      const updated = await adjustBookStock(stockDialog.book.id, parsedCopies);
      showToast({
        title: 'Stock updated',
        description: `"${updated.title}" now has ${updated.totalCopies} total copies (${updated.availableCopies} available).`,
      });
      setStockDialog({ open: false, book: null });
      refreshList();
    } catch (err) {
      setStockError(normalizeApiError(err, 'Stock adjustment failed.').message);
    } finally {
      setSubmitting(false);
    }
  }

  async function handleArchiveBook() {
    setArchiveError('');
    setSubmitting(true);
    try {
      await archiveBook(archiveDialog.book.id);
      showToast({
        title: 'Book archived',
        description: `"${archiveDialog.book.title}" has been soft-archived.`,
      });
      setArchiveDialog({ open: false, book: null });
      refreshList();
    } catch (err) {
      setArchiveError(normalizeApiError(err, 'Could not archive book.').message);
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <AppShell>
      <div className="space-y-6">
        <PageHeader
          eyebrow="Librarian Inventory"
          title="Manage Catalogue &amp; Stock"
          description="Add books, edit metadata, adjust copy quantities safely, and soft-archive retired editions."
          actions={
            <Button onClick={openCreateDialog}>
              <Plus className="h-4 w-4" />
              Add Book
            </Button>
          }
        />

        {/* Controls */}
        <div className="grid gap-3 rounded-[10px] border border-[#E3E1D9] bg-white p-4 md:grid-cols-12 md:items-center">
          <div className="relative md:col-span-6">
            <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-[#5A625D]" />
            <Input
              type="search"
              aria-label="Search inventory"
              placeholder="Search title, author, ISBN, or tag..."
              value={queryInput}
              onChange={(e) => {
                setLoading(true);
                setQueryInput(e.target.value);
              }}
              className="pl-9"
            />
          </div>
          <div className="md:col-span-3">
            <Select
              aria-label="Filter category"
              value={category}
              onChange={(e) => {
                setLoading(true);
                setCategory(e.target.value);
                setPage(0);
              }}
            >
              <option value="">All categories</option>
              {categories.map((cat) => (
                <option key={cat} value={cat}>
                  {cat}
                </option>
              ))}
            </Select>
          </div>
          <div className="md:col-span-3 md:flex md:justify-end">
            <label className="flex cursor-pointer items-center gap-2 text-xs font-medium text-[#202622]">
              <input
                type="checkbox"
                checked={includeArchived}
                onChange={(e) => {
                  setLoading(true);
                  setIncludeArchived(e.target.checked);
                  setPage(0);
                }}
                className="h-4 w-4 rounded border-[#CFCBC0] accent-[#263F35]"
              />
              Include archived titles
            </label>
          </div>
        </div>

        {/* Table / States */}
        {error ? (
          <ErrorState
            message={error}
            onRetry={refreshList}
          />
        ) : loading ? (
          <div className="space-y-3 rounded-[10px] border border-[#E3E1D9] bg-white p-4">
            {[1, 2, 3, 4, 5].map((n) => (
              <Skeleton key={n} className="h-12 w-full" />
            ))}
          </div>
        ) : pageData.items.length === 0 ? (
          <EmptyState
            title="No books match this filter"
            description="Try clearing the search query or add a new book to the catalogue."
            actionLabel="Add Book"
            onAction={openCreateDialog}
          />
        ) : (
          <>
            <Table>
              <TableHeader>
                <TableRow>
                  <TableHead>Book</TableHead>
                  <TableHead>Category</TableHead>
                  <TableHead>Location</TableHead>
                  <TableHead>Inventory</TableHead>
                  <TableHead className="text-right">Actions</TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                {pageData.items.map(({ book }) => (
                  <TableRow key={book.id}>
                    <TableCell>
                      <div className="flex items-center gap-3">
                        <BookCover
                          title={book.title}
                          author={book.author}
                          category={book.category}
                          coverUrl={book.coverUrl}
                          size="sm"
                        />
                        <div>
                          <Link
                            to={`/app/books/${book.id}`}
                            className="font-medium text-[#202622] hover:text-[#263F35] hover:underline"
                          >
                            {book.title}
                          </Link>
                          <p className="text-xs text-[#5A625D]">
                            {book.author}
                            {book.isbn ? ` · ISBN ${book.isbn}` : ''}
                          </p>
                        </div>
                      </div>
                    </TableCell>
                    <TableCell className="text-xs text-[#5A625D]">{book.category}</TableCell>
                    <TableCell className="font-mono text-xs text-[#5A625D]">
                      F{book.floor} · {book.rack} · {book.shelf}
                    </TableCell>
                    <TableCell>
                      <AvailabilityBadge
                        availableCopies={book.availableCopies}
                        totalCopies={book.totalCopies}
                        archived={book.archived}
                      />
                    </TableCell>
                    <TableCell className="text-right">
                      <div className="inline-flex flex-wrap justify-end gap-1.5">
                        <Button
                          variant="outline"
                          size="sm"
                          disabled={book.archived}
                          onClick={() => openEditDialog(book)}
                        >
                          <Edit3 className="h-3.5 w-3.5" />
                          Edit
                        </Button>
                        <Button
                          variant="outline"
                          size="sm"
                          disabled={book.archived}
                          onClick={() => {
                            setStockTotal(String(book.totalCopies));
                            setStockError('');
                            setStockDialog({ open: true, book });
                          }}
                        >
                          <Layers className="h-3.5 w-3.5" />
                          Stock
                        </Button>
                        <Button
                          variant="ghost"
                          size="sm"
                          disabled={book.archived}
                          onClick={() => {
                            setArchiveError('');
                            setArchiveDialog({ open: true, book });
                          }}
                        >
                          <Archive className="h-3.5 w-3.5 text-[#B42318]" />
                          Archive
                        </Button>
                      </div>
                    </TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>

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

        {/* Create / Edit Book Dialog */}
        <Dialog
          open={formDialog.open}
          onClose={() => !submitting && setFormDialog({ open: false, mode: 'create', book: null })}
          title={formDialog.mode === 'create' ? 'Add New Book' : 'Edit Book Metadata'}
          description={
            formDialog.mode === 'create'
              ? 'Create a catalogue volume with physical shelf coordinates and initial copy stock.'
              : 'Update descriptive metadata and shelf coordinates. Copy counts are adjusted separately via Stock.'
          }
          maxWidth="max-w-2xl"
        >
          {formError && (
            <Alert variant="destructive" className="mb-4">
              <AlertDescription>{formError}</AlertDescription>
            </Alert>
          )}
          <form onSubmit={handleSaveBook} className="space-y-4">
            <div className="grid gap-4 sm:grid-cols-2">
              <div className="space-y-1.5">
                <Label htmlFor="book-title">Title *</Label>
                <Input
                  id="book-title"
                  value={formValues.title}
                  onChange={(e) => setFormValues((v) => ({ ...v, title: e.target.value }))}
                  required
                />
                {fieldErrors.title && (
                  <p className="text-xs text-[#B42318]">{fieldErrors.title}</p>
                )}
              </div>
              <div className="space-y-1.5">
                <Label htmlFor="book-author">Author *</Label>
                <Input
                  id="book-author"
                  value={formValues.author}
                  onChange={(e) => setFormValues((v) => ({ ...v, author: e.target.value }))}
                  required
                />
                {fieldErrors.author && (
                  <p className="text-xs text-[#B42318]">{fieldErrors.author}</p>
                )}
              </div>
            </div>

            <div className="grid gap-4 sm:grid-cols-2">
              <div className="space-y-1.5">
                <Label htmlFor="book-category">Category *</Label>
                <Input
                  id="book-category"
                  placeholder="e.g. Programming"
                  value={formValues.category}
                  onChange={(e) => setFormValues((v) => ({ ...v, category: e.target.value }))}
                  required
                />
              </div>
              <div className="space-y-1.5">
                <Label htmlFor="book-isbn">ISBN (10 or 13 digits, optional)</Label>
                <Input
                  id="book-isbn"
                  placeholder="e.g. 9780134685991"
                  value={formValues.isbn}
                  onChange={(e) => setFormValues((v) => ({ ...v, isbn: e.target.value }))}
                />
              </div>
            </div>

            <div className="grid gap-4 sm:grid-cols-2">
              <div className="space-y-1.5">
                <Label htmlFor="book-tags">Tags (comma-separated, max 10)</Label>
                <Input
                  id="book-tags"
                  placeholder="java, oop, systems"
                  value={formValues.tagsText}
                  onChange={(e) => setFormValues((v) => ({ ...v, tagsText: e.target.value }))}
                />
              </div>
              <div className="space-y-1.5">
                <Label htmlFor="book-cover">Cover URL (HTTPS optional)</Label>
                <Input
                  id="book-cover"
                  type="url"
                  placeholder="https://..."
                  value={formValues.coverUrl}
                  onChange={(e) => setFormValues((v) => ({ ...v, coverUrl: e.target.value }))}
                />
              </div>
            </div>

            <div className="grid gap-4 sm:grid-cols-4">
              <div className="space-y-1.5">
                <Label htmlFor="book-floor">Floor *</Label>
                <Input
                  id="book-floor"
                  placeholder="1"
                  value={formValues.floor}
                  onChange={(e) => setFormValues((v) => ({ ...v, floor: e.target.value }))}
                  required
                />
              </div>
              <div className="space-y-1.5">
                <Label htmlFor="book-rack">Rack *</Label>
                <Input
                  id="book-rack"
                  placeholder="PR-01"
                  value={formValues.rack}
                  onChange={(e) => setFormValues((v) => ({ ...v, rack: e.target.value }))}
                  required
                />
              </div>
              <div className="space-y-1.5">
                <Label htmlFor="book-shelf">Shelf *</Label>
                <Input
                  id="book-shelf"
                  placeholder="A"
                  value={formValues.shelf}
                  onChange={(e) => setFormValues((v) => ({ ...v, shelf: e.target.value }))}
                  required
                />
              </div>
              {formDialog.mode === 'create' && (
                <div className="space-y-1.5">
                  <Label htmlFor="book-copies">Total Copies *</Label>
                  <Input
                    id="book-copies"
                    type="number"
                    min="0"
                    max="1000"
                    value={formValues.totalCopies}
                    onChange={(e) =>
                      setFormValues((v) => ({ ...v, totalCopies: e.target.value }))
                    }
                    required
                  />
                </div>
              )}
            </div>

            <div className="space-y-1.5">
              <Label htmlFor="book-desc">Description *</Label>
              <Textarea
                id="book-desc"
                value={formValues.description}
                onChange={(e) => setFormValues((v) => ({ ...v, description: e.target.value }))}
                required
              />
            </div>

            <div className="flex justify-end gap-2 border-t border-[#E3E1D9] pt-4">
              <Button
                variant="outline"
                onClick={() => setFormDialog({ open: false, mode: 'create', book: null })}
                disabled={submitting}
              >
                Cancel
              </Button>
              <Button type="submit" disabled={submitting}>
                {submitting
                  ? 'Saving...'
                  : formDialog.mode === 'create'
                    ? 'Create Book'
                    : 'Save Changes'}
              </Button>
            </div>
          </form>
        </Dialog>

        {/* Adjust Stock Dialog */}
        <Dialog
          open={stockDialog.open}
          onClose={() => !submitting && setStockDialog({ open: false, book: null })}
          title="Adjust Copy Stock"
          description={stockDialog.book ? `Updating stock for "${stockDialog.book.title}".` : ''}
        >
          {stockError && (
            <Alert variant="destructive" className="mb-4">
              <AlertDescription>{stockError}</AlertDescription>
            </Alert>
          )}
          {stockDialog.book && (
            <form onSubmit={handleAdjustStock} className="space-y-4">
              <div className="rounded-lg border border-[#E3E1D9] bg-[#F7F6F2] p-3 text-xs text-[#5A625D] tabular-nums">
                Current total: <strong className="text-[#202622]">{stockDialog.book.totalCopies}</strong> ·
                Allocated:{' '}
                <strong className="text-[#202622]">
                  {stockDialog.book.totalCopies - stockDialog.book.availableCopies}
                </strong>{' '}
                · Available: <strong className="text-[#202622]">{stockDialog.book.availableCopies}</strong>
              </div>
              <div className="space-y-1.5">
                <Label htmlFor="adjust-total-copies">New Total Copies (0–1000)</Label>
                <Input
                  id="adjust-total-copies"
                  type="number"
                  min="0"
                  max="1000"
                  value={stockTotal}
                  onChange={(e) => setStockTotal(e.target.value)}
                  required
                />
              </div>
              <div className="flex justify-end gap-2 border-t border-[#E3E1D9] pt-4">
                <Button
                  variant="outline"
                  onClick={() => setStockDialog({ open: false, book: null })}
                  disabled={submitting}
                >
                  Cancel
                </Button>
                <Button type="submit" disabled={submitting}>
                  {submitting ? 'Updating...' : 'Update Stock'}
                </Button>
              </div>
            </form>
          )}
        </Dialog>

        {/* Archive Confirmation Dialog */}
        <Dialog
          open={archiveDialog.open}
          onClose={() => !submitting && setArchiveDialog({ open: false, book: null })}
          title="Archive Book"
          description="Soft archiving hides this title from student catalogue searches while preserving historical references."
        >
          {archiveError && (
            <Alert variant="destructive" className="mb-4">
              <AlertDescription>{archiveError}</AlertDescription>
            </Alert>
          )}
          {archiveDialog.book && (
            <div className="space-y-4">
              <p className="text-sm text-[#202622]">
                Are you sure you want to archive{' '}
                <strong>{archiveDialog.book.title}</strong>?
              </p>
              <div className="flex justify-end gap-2 border-t border-[#E3E1D9] pt-4">
                <Button
                  variant="outline"
                  onClick={() => setArchiveDialog({ open: false, book: null })}
                  disabled={submitting}
                >
                  Cancel
                </Button>
                <Button
                  variant="destructive"
                  onClick={handleArchiveBook}
                  disabled={submitting}
                >
                  {submitting ? 'Archiving...' : 'Confirm Archive'}
                </Button>
              </div>
            </div>
          )}
        </Dialog>
      </div>
    </AppShell>
  );
}
