import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { BookmarkCheck, Clock, Library, Trash2 } from 'lucide-react';
import {
  cancelReservation,
  fetchMyReservations,
  normalizeApiError,
} from '@/api/client';
import { formatTimestamp } from '@/lib/formatters';
import { useToast } from '@/hooks/useToast';
import { AppShell } from '@/components/AppShell';
import { EmptyState, ErrorState } from '@/components/EmptyState';
import { PageHeader } from '@/components/PageHeader';
import { StatCard } from '@/components/StatCard';
import { ReservationStatusBadge } from '@/components/StatusBadge';
import { Alert, AlertDescription } from '@/components/ui/alert';
import { Button } from '@/components/ui/button';
import { Dialog } from '@/components/ui/dialog';
import { Skeleton } from '@/components/ui/skeleton';
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from '@/components/ui/table';
import { cn } from '@/lib/utils';

const TABS = [
  { key: 'ACTIVE', label: 'Active Queue & Holds' },
  { key: 'ALL', label: 'All History' },
];

export default function StudentReservationsPage() {
  const navigate = useNavigate();
  const { showToast } = useToast();
  const [tab, setTab] = useState('ACTIVE');
  const [reservations, setReservations] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [reloadKey, setReloadKey] = useState(0);

  const [cancelDialog, setCancelDialog] = useState({ open: false, item: null });
  const [cancelError, setCancelError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    const controller = new AbortController();
    fetchMyReservations(controller.signal)
      .then((list) => {
        if (controller.signal.aborted) return;
        setError('');
        setReservations(list || []);
        setLoading(false);
      })
      .catch((err) => {
        const parsed = normalizeApiError(err, 'Could not load your reservations.');
        if (!parsed.cancelled && !controller.signal.aborted) {
          setError(parsed.message);
          setLoading(false);
        }
      });
    return () => controller.abort();
  }, [reloadKey]);

  function refresh() {
    setError('');
    setLoading(true);
    setReloadKey((k) => k + 1);
  }

  async function handleConfirmCancel() {
    if (!cancelDialog.item) return;
    setSubmitting(true);
    setCancelError('');
    try {
      await cancelReservation(cancelDialog.item.id);
      showToast({
        title: 'Reservation cancelled',
        description: `Removed reservation for "${cancelDialog.item.bookTitle}".`,
        variant: 'info',
      });
      setCancelDialog({ open: false, item: null });
      refresh();
    } catch (err) {
      setCancelError(normalizeApiError(err, 'Unable to cancel reservation.').message);
    } finally {
      setSubmitting(false);
    }
  }

  const readyCount = reservations.filter((r) => r.status === 'READY').length;
  const waitingCount = reservations.filter((r) => r.status === 'WAITING').length;
  const completedCount = reservations.filter(
    (r) => r.status === 'FULFILLED' || r.status === 'CANCELLED' || r.status === 'EXPIRED'
  ).length;

  const visibleItems =
    tab === 'ACTIVE'
      ? reservations.filter((r) => r.status === 'READY' || r.status === 'WAITING')
      : reservations;

  return (
    <AppShell>
      <div className="space-y-6">
        <PageHeader
          eyebrow="My Reservations"
          title="My Reservations &amp; Queue Status"
          description="Monitor your waiting queue positions on out-of-stock books and collect ready holds at the library desk within the 48-hour window."
          actions={
            <Link to="/app/books">
              <Button variant="outline">
                <Library className="h-4 w-4" />
                Find books
              </Button>
            </Link>
          }
        />

        <div className="grid gap-3 rounded-[10px] border border-[#E3E1D9] bg-[#F0EFE9]/60 p-4 text-xs text-[#5A625D] sm:grid-cols-2 lg:grid-cols-4">
          <div>
            <p className="font-semibold text-[#202622]">Waiting</p>
            <p className="mt-0.5">In the queue; no copy allocated yet.</p>
          </div>
          <div>
            <p className="font-semibold text-[#265B43]">Ready to collect</p>
            <p className="mt-0.5">A returned copy is held at the desk (48h window).</p>
          </div>
          <div>
            <p className="font-semibold text-[#263F35]">Collected</p>
            <p className="mt-0.5">Reservation fulfilled and converted to an active loan.</p>
          </div>
          <div>
            <p className="font-semibold text-[#8E1C13]">Cancelled / Expired</p>
            <p className="mt-0.5">No active pickup hold remains for this request.</p>
          </div>
        </div>

        <div className="grid gap-4 sm:grid-cols-3">
          <StatCard
            label="Ready for Pickup"
            value={loading ? '—' : readyCount}
            caption="48-hour desk collection window"
            icon={BookmarkCheck}
          />
          <StatCard
            label="In Waiting Queue"
            value={loading ? '—' : waitingCount}
            caption="FIFO allocation upon copy return"
            icon={Clock}
          />
          <StatCard
            label="Past Reservations"
            value={loading ? '—' : completedCount}
            caption="Issued, cancelled, or expired holds"
            icon={Library}
          />
        </div>

        <div
          role="tablist"
          aria-label="Filter reservations"
          className="inline-flex rounded-lg border border-[#E3E1D9] bg-white p-1"
        >
          {TABS.map((t) => (
            <button
              key={t.key}
              type="button"
              role="tab"
              aria-selected={tab === t.key}
              onClick={() => setTab(t.key)}
              className={cn(
                'rounded-md px-3.5 py-1.5 text-xs font-medium transition-colors',
                tab === t.key
                  ? 'bg-[#263F35] text-white'
                  : 'text-[#5A625D] hover:text-[#202622]'
              )}
            >
              {t.label}
            </button>
          ))}
        </div>

        {error ? (
          <ErrorState message={error} onRetry={refresh} />
        ) : loading ? (
          <div className="space-y-3 rounded-[10px] border border-[#E3E1D9] bg-white p-4">
            {[1, 2, 3].map((n) => (
              <Skeleton key={n} className="h-12 w-full" />
            ))}
          </div>
        ) : visibleItems.length === 0 ? (
          <EmptyState
            title={tab === 'ACTIVE' ? 'No active reservations' : 'No reservation history yet'}
            description="When a book in the catalogue has zero free copies on shelf, open its page to join the waiting queue."
            actionLabel="Find books"
            onAction={() => navigate('/app/books')}
          />
        ) : (
          <Table>
            <TableHeader>
              <TableRow>
                <TableHead>Book Title</TableHead>
                <TableHead>Status &amp; Position</TableHead>
                <TableHead>Requested</TableHead>
                <TableHead>Pickup Window</TableHead>
                <TableHead className="text-right">Action</TableHead>
              </TableRow>
            </TableHeader>
            <TableBody>
              {visibleItems.map((item) => {
                const isActive = item.status === 'WAITING' || item.status === 'READY';
                return (
                  <TableRow key={item.id}>
                    <TableCell>
                      <Link
                        to={`/app/books/${item.bookId}`}
                        className="font-medium text-[#202622] hover:text-[#263F35] hover:underline"
                      >
                        {item.bookTitle}
                      </Link>
                      <p className="text-xs text-[#5A625D]">{item.bookAuthor}</p>
                    </TableCell>
                    <TableCell>
                      <ReservationStatusBadge
                        status={item.status}
                        waitingPosition={item.waitingPosition}
                      />
                    </TableCell>
                    <TableCell className="font-mono text-xs text-[#5A625D] tabular-nums">
                      {formatTimestamp(item.createdAt)}
                    </TableCell>
                    <TableCell className="font-mono text-xs text-[#202622] tabular-nums">
                      {item.status === 'READY'
                        ? `Collect by ${formatTimestamp(item.readyUntil)}`
                        : item.readyUntil
                          ? `Was ${formatTimestamp(item.readyUntil)}`
                          : 'Allocated on return'}
                    </TableCell>
                    <TableCell className="text-right">
                      {isActive ? (
                        <Button
                          variant="outline"
                          size="sm"
                          onClick={() => {
                            setCancelError('');
                            setCancelDialog({ open: true, item });
                          }}
                        >
                          <Trash2 className="h-3.5 w-3.5 text-[#B42318]" />
                          Cancel
                        </Button>
                      ) : (
                        <span className="text-xs text-[#7E8580]">Closed</span>
                      )}
                    </TableCell>
                  </TableRow>
                );
              })}
            </TableBody>
          </Table>
        )}

        <Dialog
          open={cancelDialog.open}
          onClose={() => !submitting && setCancelDialog({ open: false, item: null })}
          title="Cancel Reservation"
          description="Releasing an active hold or waiting entry cannot be undone."
        >
          {cancelError && (
            <Alert variant="destructive" className="mb-4">
              <AlertDescription>{cancelError}</AlertDescription>
            </Alert>
          )}
          {cancelDialog.item && (
            <div className="space-y-4">
              <p className="text-sm text-[#202622]">
                Cancel your{' '}
                <strong>
                  {cancelDialog.item.status === 'READY' ? 'ready pickup hold' : 'waiting queue entry'}
                </strong>{' '}
                for <strong>{cancelDialog.item.bookTitle}</strong>?
              </p>
              {cancelDialog.item.status === 'READY' && (
                <div className="rounded-lg border border-[#E3E1D9] bg-[#F7F6F2] p-3 text-xs text-[#5A625D]">
                  Because a copy is currently held for you, cancelling will immediately pass it to
                  the next waiting student or return it to available stock.
                </div>
              )}
              <div className="flex justify-end gap-2 border-t border-[#E3E1D9] pt-4">
                <Button
                  variant="outline"
                  onClick={() => setCancelDialog({ open: false, item: null })}
                  disabled={submitting}
                >
                  Keep Reservation
                </Button>
                <Button variant="destructive" onClick={handleConfirmCancel} disabled={submitting}>
                  {submitting ? 'Cancelling...' : 'Cancel reservation'}
                </Button>
              </div>
            </div>
          )}
        </Dialog>
      </div>
    </AppShell>
  );
}
