import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { ArrowLeftRight, BookmarkCheck, Clock, Search } from 'lucide-react';
import {
  fetchReservations,
  issueLoan,
  normalizeApiError,
} from '@/api/client';
import { formatTimestamp } from '@/lib/formatters';
import { useToast } from '@/hooks/useToast';
import { AppShell } from '@/components/AppShell';
import { EmptyState, ErrorState } from '@/components/EmptyState';
import { PageHeader } from '@/components/PageHeader';
import { Pagination } from '@/components/Pagination';
import { StatCard } from '@/components/StatCard';
import { ReservationStatusBadge } from '@/components/StatusBadge';
import { Alert, AlertDescription } from '@/components/ui/alert';
import { Button } from '@/components/ui/button';
import { Dialog } from '@/components/ui/dialog';
import { Input } from '@/components/ui/input';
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

const PAGE_SIZE = 12;

const STATUS_TABS = [
  { key: '', label: 'All' },
  { key: 'READY', label: 'Ready Holds' },
  { key: 'WAITING', label: 'Waiting Queue' },
  { key: 'FULFILLED', label: 'Issued' },
  { key: 'EXPIRED', label: 'Expired' },
  { key: 'CANCELLED', label: 'Cancelled' },
];

export default function AdminReservationsPage() {
  const { showToast } = useToast();
  const [statusFilter, setStatusFilter] = useState('');
  const [queryInput, setQueryInput] = useState('');
  const [debouncedQuery, setDebouncedQuery] = useState('');
  const [page, setPage] = useState(0);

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

  const [issueDialog, setIssueDialog] = useState({ open: false, item: null });
  const [issueError, setIssueError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    const t = window.setTimeout(() => {
      if (queryInput === debouncedQuery) {
        setLoading(false);
      } else {
        setDebouncedQuery(queryInput);
        setPage(0);
      }
    }, 300);
    return () => window.clearTimeout(t);
  }, [queryInput, debouncedQuery]);

  useEffect(() => {
    const controller = new AbortController();
    fetchReservations(
      {
        status: statusFilter || undefined,
        q: debouncedQuery,
        page,
        size: PAGE_SIZE,
      },
      controller.signal
    )
      .then((data) => {
        if (controller.signal.aborted) return;
        setError('');
        setPageData(data);
        setLoading(false);
      })
      .catch((err) => {
        const parsed = normalizeApiError(err, 'Could not load reservation queues.');
        if (!parsed.cancelled && !controller.signal.aborted) {
          setError(parsed.message);
          setLoading(false);
        }
      });
    return () => controller.abort();
  }, [statusFilter, debouncedQuery, page, reloadKey]);

  function refresh() {
    setError('');
    setLoading(true);
    setReloadKey((k) => k + 1);
  }

  async function handleConfirmIssueHold() {
    if (!issueDialog.item) return;
    setSubmitting(true);
    setIssueError('');
    try {
      const created = await issueLoan({
        studentId: issueDialog.item.studentId,
        bookId: issueDialog.item.bookId,
      });
      showToast({
        title: 'Held copy issued',
        description: `Issued "${created.bookTitle}" to ${created.studentName} (Due ${created.dueDate}).`,
      });
      setIssueDialog({ open: false, item: null });
      refresh();
    } catch (err) {
      setIssueError(normalizeApiError(err, 'Unable to issue held book copy.').message);
    } finally {
      setSubmitting(false);
    }
  }

  const readyOnPage = pageData.items.filter((i) => i.status === 'READY').length;
  const waitingOnPage = pageData.items.filter((i) => i.status === 'WAITING').length;

  return (
    <AppShell>
      <div className="space-y-6">
        <PageHeader
          eyebrow="Librarian Queue Desk"
          title="Reservations &amp; Pickup Holds"
          description="Monitor FIFO waiting queues across all titles, verify 48-hour READY pickup deadlines, and issue held copies strictly to the holding student."
          actions={
            <Link to="/admin/loans">
              <Button variant="outline">
                <ArrowLeftRight className="h-4 w-4" />
                Circulation Desk
              </Button>
            </Link>
          }
        />

        <div className="grid gap-4 sm:grid-cols-3">
          <StatCard
            label="Matching Records"
            value={loading ? '—' : pageData.totalItems}
            caption="Filtered reservation queue entries"
            icon={BookmarkCheck}
          />
          <StatCard
            label="Ready Holds (Page)"
            value={loading ? '—' : readyOnPage}
            caption="Copies awaiting student collection"
            icon={BookmarkCheck}
          />
          <StatCard
            label="Waiting (Page)"
            value={loading ? '—' : waitingOnPage}
            caption="Ordered oldest creation first"
            icon={Clock}
          />
        </div>

        <div className="flex flex-col gap-3 rounded-[10px] border border-[#E3E1D9] bg-white p-4 lg:flex-row lg:items-center lg:justify-between">
          <div
            role="tablist"
            aria-label="Filter reservation status"
            className="flex flex-wrap gap-1 rounded-lg border border-[#E3E1D9] bg-[#F7F6F2] p-1"
          >
            {STATUS_TABS.map((t) => (
              <button
                key={t.key || 'ALL'}
                type="button"
                role="tab"
                aria-selected={statusFilter === t.key}
                onClick={() => {
                  if (t.key !== statusFilter) {
                    setLoading(true);
                    setStatusFilter(t.key);
                    setPage(0);
                  }
                }}
                className={cn(
                  'rounded-md px-3 py-1.5 text-xs font-medium transition-colors',
                  statusFilter === t.key
                    ? 'bg-[#263F35] text-white'
                    : 'text-[#5A625D] hover:text-[#202622]'
                )}
              >
                {t.label}
              </button>
            ))}
          </div>

          <div className="relative w-full lg:max-w-xs">
            <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-[#5A625D]" />
            <Input
              type="search"
              aria-label="Search reservations"
              placeholder="Search student, code, or title..."
              value={queryInput}
              onChange={(e) => {
                setLoading(true);
                setQueryInput(e.target.value);
              }}
              className="pl-9"
            />
          </div>
        </div>

        {error ? (
          <ErrorState message={error} onRetry={refresh} />
        ) : loading ? (
          <div className="space-y-3 rounded-[10px] border border-[#E3E1D9] bg-white p-4">
            {[1, 2, 3, 4].map((n) => (
              <Skeleton key={n} className="h-12 w-full" />
            ))}
          </div>
        ) : pageData.items.length === 0 ? (
          <EmptyState
            title="No matching reservations"
            description="Reservation records appear automatically when students request checked-out titles."
          />
        ) : (
          <>
            <Table>
              <TableHeader>
                <TableRow>
                  <TableHead>Student</TableHead>
                  <TableHead>Book Title</TableHead>
                  <TableHead>Status</TableHead>
                  <TableHead>Requested</TableHead>
                  <TableHead>Hold Expires</TableHead>
                  <TableHead className="text-right">Action</TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                {pageData.items.map((item) => (
                  <TableRow key={item.id}>
                    <TableCell>
                      <p className="font-medium text-[#202622]">{item.studentName}</p>
                      <p className="font-mono text-[11px] text-[#5A625D]">
                        {item.studentCode || item.studentId}
                      </p>
                    </TableCell>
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
                      {item.readyUntil ? formatTimestamp(item.readyUntil) : '—'}
                    </TableCell>
                    <TableCell className="text-right">
                      {item.status === 'READY' ? (
                        <Button
                          size="sm"
                          onClick={() => {
                            setIssueError('');
                            setIssueDialog({ open: true, item });
                          }}
                        >
                          <ArrowLeftRight className="h-3.5 w-3.5" />
                          Issue Hold
                        </Button>
                      ) : (
                        <span className="text-xs text-[#7E8580]">—</span>
                      )}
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

        <Dialog
          open={issueDialog.open}
          onClose={() => !submitting && setIssueDialog({ open: false, item: null })}
          title="Issue Reserved Copy"
          description="Consumes this student's READY hold atomically inside the shared circulation transaction."
        >
          {issueError && (
            <Alert variant="destructive" className="mb-4">
              <AlertDescription>{issueError}</AlertDescription>
            </Alert>
          )}
          {issueDialog.item && (
            <div className="space-y-4">
              <div className="space-y-1.5 rounded-lg border border-[#E3E1D9] bg-[#F7F6F2] p-3 text-xs text-[#5A625D]">
                <p>
                  <strong className="text-[#202622]">Student:</strong>{' '}
                  {issueDialog.item.studentName} ({issueDialog.item.studentCode})
                </p>
                <p>
                  <strong className="text-[#202622]">Book:</strong> {issueDialog.item.bookTitle}
                </p>
                <p>
                  <strong className="text-[#202622]">Pickup Deadline:</strong>{' '}
                  <span className="font-mono">{formatTimestamp(issueDialog.item.readyUntil)}</span>
                </p>
              </div>
              <div className="flex justify-end gap-2 border-t border-[#E3E1D9] pt-4">
                <Button
                  variant="outline"
                  onClick={() => setIssueDialog({ open: false, item: null })}
                  disabled={submitting}
                >
                  Cancel
                </Button>
                <Button onClick={handleConfirmIssueHold} disabled={submitting}>
                  {submitting ? 'Issuing...' : 'Confirm Issue'}
                </Button>
              </div>
            </div>
          )}
        </Dialog>
      </div>
    </AppShell>
  );
}
