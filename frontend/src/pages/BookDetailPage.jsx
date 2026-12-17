import { useEffect, useState } from 'react';
import { Link, useLocation, useParams } from 'react-router-dom';
import {
  ArrowLeft,
  BookCopy,
  BookmarkCheck,
  Clock,
  Compass,
  Hash,
  Info,
  Layers,
  MapPin,
  Tag,
  Trash2,
} from 'lucide-react';
import {
  cancelReservation,
  createReservation,
  fetchBookById,
  fetchMyLoans,
  fetchMyReservations,
  normalizeApiError,
} from '@/api/client';
import { formatTimestamp } from '@/lib/formatters';
import { useAuth } from '@/hooks/useAuth';
import { useToast } from '@/hooks/useToast';
import { AppShell } from '@/components/AppShell';
import { BookCover } from '@/components/BookCover';
import { ErrorState } from '@/components/EmptyState';
import { AvailabilityBadge, ReservationStatusBadge } from '@/components/StatusBadge';
import { Alert, AlertDescription } from '@/components/ui/alert';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Skeleton } from '@/components/ui/skeleton';

export default function BookDetailPage() {
  const { id } = useParams();
  const location = useLocation();
  const { isLibrarian, isStudent } = useAuth();
  const { showToast } = useToast();
  const [book, setBook] = useState(null);
  const [activeLoan, setActiveLoan] = useState(null);
  const [activeReservation, setActiveReservation] = useState(null);
  const [actionLoading, setActionLoading] = useState(false);
  const [actionError, setActionError] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [reloadKey, setReloadKey] = useState(0);

  const backToCatalogue = `/app/books${location.state?.backSearch || ''}`;

  useEffect(() => {
    const controller = new AbortController();
    const calls = [fetchBookById(id, controller.signal)];
    if (isStudent) {
      calls.push(fetchMyLoans({ status: 'ACTIVE' }, controller.signal));
      calls.push(fetchMyReservations(controller.signal));
    }

    Promise.all(calls)
      .then(([bookData, myLoans, myReservations]) => {
        if (!controller.signal.aborted) {
          setError('');
          setBook(bookData);
          if (isStudent) {
            const loanMatch = (myLoans || []).find((l) => l.bookId === id) || null;
            const resMatch =
              (myReservations || []).find(
                (r) => r.bookId === id && (r.status === 'READY' || r.status === 'WAITING')
              ) || null;
            setActiveLoan(loanMatch);
            setActiveReservation(resMatch);
          } else {
            setActiveLoan(null);
            setActiveReservation(null);
          }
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
  }, [id, isStudent, reloadKey]);

  async function handleReserveBook() {
    if (!book) return;
    setActionLoading(true);
    setActionError('');
    try {
      const created = await createReservation(book.id);
      setActiveReservation(created);
      showToast({
        title: 'Reservation placed',
        description: `Joined the waiting queue for "${book.title}" at position #${created.waitingPosition}.`,
      });
      setReloadKey((k) => k + 1);
    } catch (err) {
      setActionError(normalizeApiError(err, 'Could not reserve this book.').message);
    } finally {
      setActionLoading(false);
    }
  }

  async function handleCancelReservation() {
    if (!activeReservation) return;
    setActionLoading(true);
    setActionError('');
    try {
      await cancelReservation(activeReservation.id);
      setActiveReservation(null);
      showToast({
        title: 'Reservation cancelled',
        description: `Released your queue slot for "${book?.title}".`,
        variant: 'info',
      });
      setReloadKey((k) => k + 1);
    } catch (err) {
      setActionError(normalizeApiError(err, 'Could not cancel reservation.').message);
    } finally {
      setActionLoading(false);
    }
  }

  const hasLocation = Boolean(book?.floor?.trim() && book?.rack?.trim() && book?.shelf?.trim());
  const allocatedCopies = book ? Math.max(0, (book.totalCopies || 0) - (book.availableCopies || 0)) : 0;

  return (
    <AppShell>
      <div className="mx-auto max-w-5xl space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <nav aria-label="Breadcrumb" className="flex items-center gap-2 text-xs text-[#5A625D]">
            <Link
              to={backToCatalogue}
              className="inline-flex items-center gap-1.5 font-medium text-[#263F35] hover:underline"
            >
              <ArrowLeft className="h-3.5 w-3.5" />
              Back to books
            </Link>
            {book && (
              <>
                <span aria-hidden="true">/</span>
                <span className="truncate font-medium text-[#202622]">{book.title}</span>
              </>
            )}
          </nav>

          {isLibrarian && book && (
            <div className="flex flex-wrap items-center gap-2">
              {!book.archived && (
                <Link to={`/admin/books?editLocation=${encodeURIComponent(book.id)}`}>
                  <Button variant="outline" size="sm">
                    <MapPin className="h-3.5 w-3.5" />
                    Edit shelf location
                  </Button>
                </Link>
              )}
              <Link to="/admin/books">
                <Button variant="outline" size="sm">
                  <BookCopy className="h-3.5 w-3.5" />
                  Books &amp; locations
                </Button>
              </Link>
            </div>
          )}
        </div>

        {error ? (
          <ErrorState
            title="Book unavailable"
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

              {/* Metadata & Availability */}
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
                    Copy Availability
                  </div>
                  <p className="mt-1 text-sm font-medium text-[#202622] tabular-nums">
                    {book.archived
                      ? `Archived title (${book.totalCopies} historical copies)`
                      : book.availableCopies > 0
                        ? `${book.availableCopies} ${book.availableCopies === 1 ? 'copy' : 'copies'} available out of ${book.totalCopies}`
                        : `No copies available — join queue (${allocatedCopies} of ${book.totalCopies} issued or held)`}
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
                    <CardTitle>Find this book</CardTitle>
                  </div>
                  <CardDescription>
                    Recorded physical shelf coordinates inside the library stacks.
                  </CardDescription>
                </CardHeader>
                <CardContent>
                  {hasLocation ? (
                    <div className="grid grid-cols-3 gap-3">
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
                    </div>
                  ) : (
                    <p className="rounded-lg border border-[#E3E1D9] bg-white p-3 text-xs text-[#5A625D]">
                      Shelf location details are not recorded for this title yet. Ask at the library
                      desk for assistance finding the copy.
                    </p>
                  )}
                </CardContent>
              </Card>

              {isStudent && !book.archived && (
                <Card>
                  <CardHeader className="pb-3">
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <div className="flex items-center gap-2">
                        <BookmarkCheck className="h-4 w-4 text-[#B68D57]" />
                        <CardTitle>Borrowing &amp; Reservation</CardTitle>
                      </div>
                      {activeReservation && (
                        <ReservationStatusBadge
                          status={activeReservation.status}
                          waitingPosition={activeReservation.waitingPosition}
                        />
                      )}
                    </div>
                  </CardHeader>
                  <CardContent className="space-y-3 text-xs text-[#5A625D]">
                    {actionError && (
                      <Alert variant="destructive">
                        <AlertDescription>{actionError}</AlertDescription>
                      </Alert>
                    )}

                    {activeReservation ? (
                      <div className="flex flex-wrap items-center justify-between gap-3 rounded-lg border border-[#E3E1D9] bg-[#F7F6F2] p-3">
                        <div className="space-y-1">
                          {activeReservation.status === 'READY' ? (
                            <>
                              <p className="font-medium text-[#202622]">
                                Ready to collect — a copy is held for you at the library desk.
                              </p>
                              <p className="font-mono text-[11px]">
                                Collect before: {formatTimestamp(activeReservation.readyUntil)}
                              </p>
                            </>
                          ) : (
                            <>
                              <p className="font-medium text-[#202622]">
                                Waiting — queue position #{activeReservation.waitingPosition} (no copy allocated yet).
                              </p>
                              <p>
                                When a copy returns and reaches your turn, you will receive a
                                ready-to-collect alert with a 48-hour pickup window.
                              </p>
                            </>
                          )}
                        </div>
                        <Button
                          variant="outline"
                          size="sm"
                          onClick={handleCancelReservation}
                          disabled={actionLoading}
                        >
                          <Trash2 className="h-3.5 w-3.5 text-[#B42318]" />
                          {actionLoading ? 'Cancelling...' : 'Cancel reservation'}
                        </Button>
                      </div>
                    ) : activeLoan ? (
                      <div className="flex flex-wrap items-center justify-between gap-3 rounded-lg border border-[#E3E1D9] bg-[#F7F6F2] p-3">
                        <p className="text-[#202622]">
                          You currently have this book on loan (Due{' '}
                          <span className="font-mono">{activeLoan.dueDate}</span>).
                        </p>
                        <Link to="/app/my-loans">
                          <Button variant="outline" size="sm">
                            Open My loans
                          </Button>
                        </Link>
                      </div>
                    ) : book.availableCopies === 0 ? (
                      <div className="space-y-3">
                        <div className="flex flex-wrap items-center justify-between gap-3">
                          <div className="flex items-start gap-2">
                            <Clock className="mt-0.5 h-4 w-4 shrink-0 text-[#B68D57]" />
                            <span>
                              No copies are free right now. Join the FIFO waiting queue to receive a
                              48-hour ready-to-collect hold once a copy returns.
                            </span>
                          </div>
                          <Button onClick={handleReserveBook} disabled={actionLoading}>
                            <BookmarkCheck className="h-4 w-4" />
                            {actionLoading ? 'Joining queue...' : 'Join reservation queue'}
                          </Button>
                        </div>
                      </div>
                    ) : (
                      <div className="flex items-start gap-2.5 rounded-lg border border-[#E3E1D9] bg-[#F7F6F2] p-3">
                        <Info className="mt-0.5 h-4 w-4 shrink-0 text-[#263F35]" />
                        <p className="leading-relaxed text-[#202622]">
                          <strong>How to borrow:</strong>{' '}
                          <span className="text-[#5A625D]">
                            {book.availableCopies} {book.availableCopies === 1 ? 'copy is' : 'copies are'}{' '}
                            free on the shelf. Find the volume using the coordinates above and
                            present it with your student ID at the library desk—a librarian records
                            checkout (14-day loan, up to 3 active loans).
                          </span>
                        </p>
                      </div>
                    )}
                  </CardContent>
                </Card>
              )}
            </div>
          </div>
        ) : null}
      </div>
    </AppShell>
  );
}
