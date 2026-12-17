import { useCallback, useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import {
  AlertTriangle,
  ArrowLeftRight,
  BookCheck,
  CalendarPlus,
  CheckCircle2,
  Coins,
  Plus,
  RotateCcw,
  Search,
} from 'lucide-react';
import {
  fetchBooks,
  fetchCirculationSummary,
  fetchLoans,
  fetchStudents,
  issueLoan,
  normalizeApiError,
  renewLoan,
  returnLoan,
  settleLoanFine,
} from '@/api/client';
import { formatCurrencyPaise, formatIsoDate } from '@/lib/formatters';
import { useToast } from '@/hooks/useToast';
import { AppShell } from '@/components/AppShell';
import { EmptyState, ErrorState } from '@/components/EmptyState';
import { PageHeader } from '@/components/PageHeader';
import { Pagination } from '@/components/Pagination';
import { StatCard } from '@/components/StatCard';
import { FineStatusBadge, LoanStatusBadge } from '@/components/StatusBadge';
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
import { cn } from '@/lib/utils';

const PAGE_SIZE = 12;

const FILTER_TABS = [
  { key: 'ALL', label: 'All Loans' },
  { key: 'ACTIVE', label: 'Active' },
  { key: 'OVERDUE', label: 'Overdue' },
  { key: 'UNSETTLED', label: 'Unsettled Fines' },
  { key: 'RETURNED', label: 'Returned' },
];

export default function AdminLoansPage() {
  const { showToast } = useToast();
  const [searchParams, setSearchParams] = useSearchParams();

  const initialTab = searchParams.get('tab');
  const [filterTab, setFilterTab] = useState(
    FILTER_TABS.some((t) => t.key === initialTab) ? initialTab : 'ACTIVE'
  );
  const [queryInput, setQueryInput] = useState('');
  const [debouncedQuery, setDebouncedQuery] = useState('');
  const [page, setPage] = useState(0);

  const [summary, setSummary] = useState({
    activeLoans: 0,
    overdueLoans: 0,
    dueSoonLoans: 0,
    returnedLoans: 0,
    assessedFinePaise: 0,
    unsettledFinePaise: 0,
    settledFinePaise: 0,
  });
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

  // Issue dialog state
  const [issueOpen, setIssueOpen] = useState(false);
  const [students, setStudents] = useState([]);
  const [availableBooks, setAvailableBooks] = useState([]);
  const [optionsLoading, setOptionsLoading] = useState(false);
  const [selectedStudentId, setSelectedStudentId] = useState('');
  const [selectedBookId, setSelectedBookId] = useState('');
  const [issueError, setIssueError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  // Return, renew & settle fine dialogs
  const [returnDialog, setReturnDialog] = useState({ open: false, loan: null });
  const [returnError, setReturnError] = useState('');
  const [renewDialog, setRenewDialog] = useState({ open: false, loan: null });
  const [renewError, setRenewError] = useState('');
  const [settleDialog, setSettleDialog] = useState({ open: false, loan: null });
  const [settleError, setSettleError] = useState('');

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
    const params = {
      page,
      size: PAGE_SIZE,
      q: debouncedQuery,
    };
    if (filterTab === 'ACTIVE') params.status = 'ACTIVE';
    if (filterTab === 'RETURNED') params.status = 'RETURNED';
    if (filterTab === 'OVERDUE') {
      params.status = 'ACTIVE';
      params.overdueOnly = true;
    }
    if (filterTab === 'UNSETTLED') {
      params.unsettledFineOnly = true;
    }

    Promise.all([
      fetchLoans(params, controller.signal),
      fetchCirculationSummary(controller.signal),
    ])
      .then(([loansPage, stats]) => {
        if (controller.signal.aborted) return;
        setError('');
        setPageData(loansPage);
        if (stats) setSummary(stats);
        setLoading(false);
      })
      .catch((err) => {
        const parsed = normalizeApiError(err, 'Could not load circulation records.');
        if (!parsed.cancelled && !controller.signal.aborted) {
          setError(parsed.message);
          setLoading(false);
        }
      });
    return () => controller.abort();
  }, [filterTab, debouncedQuery, page, reloadKey]);

  function refreshAll() {
    setLoading(true);
    setReloadKey((k) => k + 1);
  }

  const openIssueModal = useCallback(async (preferredStudentId = '') => {
    setIssueError('');
    setSelectedStudentId('');
    setSelectedBookId('');
    setIssueOpen(true);
    setOptionsLoading(true);
    try {
      const [studentsPage, booksPage] = await Promise.all([
        fetchStudents({ page: 0, size: 50 }),
        fetchBooks({ page: 0, size: 50, availableOnly: true, sort: 'title' }),
      ]);
      const studentList = (studentsPage.items || []).filter((s) => s.active);
      const bookList = (booksPage.items || []).map((entry) => entry.book);
      setStudents(studentList);
      setAvailableBooks(bookList);
      if (preferredStudentId && studentList.some((s) => s.id === preferredStudentId)) {
        setSelectedStudentId(preferredStudentId);
      } else if (studentList.length > 0) {
        setSelectedStudentId(studentList[0].id);
      }
      if (bookList.length > 0) setSelectedBookId(bookList[0].id);
    } catch (err) {
      setIssueError(normalizeApiError(err, 'Could not load student or book options.').message);
    } finally {
      setOptionsLoading(false);
    }
  }, []);

  useEffect(() => {
    const action = searchParams.get('action');
    const stuId = searchParams.get('studentId') || '';
    const tabParam = searchParams.get('tab');
    if (action === 'issue' || (tabParam && FILTER_TABS.some((t) => t.key === tabParam))) {
      const timer = window.setTimeout(() => {
        if (tabParam && FILTER_TABS.some((t) => t.key === tabParam)) {
          setFilterTab(tabParam);
          setPage(0);
        }
        if (action === 'issue') {
          openIssueModal(stuId);
        }
        const next = new URLSearchParams(searchParams);
        next.delete('action');
        next.delete('studentId');
        next.delete('tab');
        setSearchParams(next, { replace: true });
      }, 0);
      return () => window.clearTimeout(timer);
    }
    return undefined;
  }, [searchParams, setSearchParams, openIssueModal]);

  async function handleIssueSubmit(e) {
    e.preventDefault();
    if (!selectedStudentId || !selectedBookId) {
      setIssueError('Select both an eligible student and an available book title.');
      return;
    }
    setSubmitting(true);
    setIssueError('');
    try {
      const created = await issueLoan({
        studentId: selectedStudentId,
        bookId: selectedBookId,
      });
      showToast({
        title: 'Book issued',
        description: `Issued "${created.bookTitle}" to ${created.studentName} (Due ${created.dueDate}).`,
      });
      setIssueOpen(false);
      refreshAll();
    } catch (err) {
      setIssueError(normalizeApiError(err, 'Unable to issue book.').message);
    } finally {
      setSubmitting(false);
    }
  }

  async function handleConfirmReturn() {
    if (!returnDialog.loan) return;
    setSubmitting(true);
    setReturnError('');
    try {
      const updated = await returnLoan(returnDialog.loan.id);
      const fineNote =
        updated.finePaise > 0
          ? ` Assessed overdue fine: ${formatCurrencyPaise(updated.finePaise)}.`
          : ' Returned within due date (no fine).';
      showToast({
        title: 'Book returned',
        description: `"${updated.bookTitle}" checked back in.${fineNote}`,
      });
      setReturnDialog({ open: false, loan: null });
      refreshAll();
    } catch (err) {
      setReturnError(normalizeApiError(err, 'Could not complete book return.').message);
    } finally {
      setSubmitting(false);
    }
  }

  async function handleConfirmRenew() {
    if (!renewDialog.loan) return;
    setSubmitting(true);
    setRenewError('');
    try {
      const updated = await renewLoan(renewDialog.loan.id);
      showToast({
        title: 'Loan renewed (+7 days)',
        description: `Extended "${updated.bookTitle}" due date to ${updated.dueDate}.`,
      });
      setRenewDialog({ open: false, loan: null });
      refreshAll();
    } catch (err) {
      setRenewError(normalizeApiError(err, 'Could not renew this loan.').message);
    } finally {
      setSubmitting(false);
    }
  }

  async function handleConfirmSettleFine() {
    if (!settleDialog.loan) return;
    setSubmitting(true);
    setSettleError('');
    try {
      const updated = await settleLoanFine(settleDialog.loan.id);
      showToast({
        title: 'Fine settled',
        description: `Marked ${formatCurrencyPaise(updated.finePaise)} fine as settled for ${updated.studentName}.`,
      });
      setSettleDialog({ open: false, loan: null });
      refreshAll();
    } catch (err) {
      setSettleError(normalizeApiError(err, 'Could not settle fine record.').message);
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <AppShell>
      <div className="space-y-6">
        <PageHeader
          eyebrow="Issue &amp; Return"
          title="Circulation Desk: Loans, Returns &amp; Fines"
          description="Select student and book → review availability &amp; limits → issue or record returns. Overdue fines accrue at ₹5 per day and are settled offline at the desk."
          actions={
            <Button onClick={() => openIssueModal()}>
              <Plus className="h-4 w-4" />
              Issue book
            </Button>
          }
        />

        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
          <StatCard
            label="Active Loans"
            value={loading ? '—' : summary.activeLoans}
            caption={`${summary.dueSoonLoans} due within 2 days`}
            icon={BookCheck}
          />
          <StatCard
            label="Overdue Loans"
            value={loading ? '—' : summary.overdueLoans}
            caption="Past 14-day return window"
            icon={AlertTriangle}
          />
          <StatCard
            label="Unsettled Fines"
            value={loading ? '—' : formatCurrencyPaise(summary.unsettledFinePaise)}
            caption={`${formatCurrencyPaise(summary.assessedFinePaise)} total assessed on returns`}
            icon={Coins}
          />
          <StatCard
            label="Returned History"
            value={loading ? '—' : summary.returnedLoans}
            caption="Completed check-in records"
            icon={ArrowLeftRight}
          />
        </div>

        {/* Filters & Search */}
        <div className="flex flex-col gap-3 rounded-[10px] border border-[#E3E1D9] bg-white p-4 lg:flex-row lg:items-center lg:justify-between">
          <div
            role="tablist"
            aria-label="Filter loan status"
            className="flex flex-wrap gap-1 rounded-lg border border-[#E3E1D9] bg-[#F7F6F2] p-1"
          >
            {FILTER_TABS.map((t) => (
              <button
                key={t.key}
                type="button"
                role="tab"
                aria-selected={filterTab === t.key}
                onClick={() => {
                  if (t.key !== filterTab) {
                    setLoading(true);
                    setFilterTab(t.key);
                    setPage(0);
                  }
                }}
                className={cn(
                  'rounded-md px-3 py-1.5 text-xs font-medium transition-colors',
                  filterTab === t.key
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
              aria-label="Search loans"
              placeholder="Search student, code, or book title..."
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
          <ErrorState message={error} onRetry={refreshAll} />
        ) : loading ? (
          <div className="space-y-3 rounded-[10px] border border-[#E3E1D9] bg-white p-4">
            {[1, 2, 3, 4, 5].map((n) => (
              <Skeleton key={n} className="h-12 w-full" />
            ))}
          </div>
        ) : pageData.items.length === 0 ? (
          <EmptyState
            title="No loans match this filter"
            description="Adjust the status tab or search term, or issue a new loan from the circulation desk."
            actionLabel="Issue Book"
            onAction={openIssueModal}
          />
        ) : (
          <>
            <Table>
              <TableHeader>
                <TableRow>
                  <TableHead>Student</TableHead>
                  <TableHead>Book</TableHead>
                  <TableHead>Issued</TableHead>
                  <TableHead>Due</TableHead>
                  <TableHead>Status</TableHead>
                  <TableHead>Fine</TableHead>
                  <TableHead className="text-right">Actions</TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                {pageData.items.map((loan) => (
                  <TableRow key={loan.id}>
                    <TableCell>
                      <p className="font-medium text-[#202622]">{loan.studentName}</p>
                      <p className="font-mono text-[11px] text-[#5A625D]">
                        {loan.studentCode || loan.studentId}
                      </p>
                    </TableCell>
                    <TableCell>
                      <Link
                        to={`/app/books/${loan.bookId}`}
                        className="font-medium text-[#202622] hover:text-[#263F35] hover:underline"
                      >
                        {loan.bookTitle}
                      </Link>
                      <p className="text-xs text-[#5A625D]">{loan.bookAuthor}</p>
                    </TableCell>
                    <TableCell className="font-mono text-xs text-[#5A625D] tabular-nums">
                      {formatIsoDate(loan.issueDate)}
                    </TableCell>
                    <TableCell className="font-mono text-xs text-[#202622] tabular-nums">
                      {formatIsoDate(loan.dueDate)}
                      {loan.renewalCount > 0 && (
                        <span className="block text-[11px] text-[#5A625D]">
                          Renewed ({loan.renewalCount}/1)
                        </span>
                      )}
                      {loan.returnDate && (
                        <span className="block text-[11px] text-[#5A625D]">
                          Ret: {loan.returnDate}
                        </span>
                      )}
                    </TableCell>
                    <TableCell>
                      <LoanStatusBadge loan={loan} />
                    </TableCell>
                    <TableCell>
                      <FineStatusBadge loan={loan} />
                    </TableCell>
                    <TableCell className="text-right">
                      <div className="inline-flex flex-wrap justify-end gap-1.5">
                        {loan.status === 'ACTIVE' &&
                          !loan.overdue &&
                          loan.renewalCount < 1 && (
                            <Button
                              variant="outline"
                              size="sm"
                              onClick={() => {
                                setRenewError('');
                                setRenewDialog({ open: true, loan });
                              }}
                            >
                              <CalendarPlus className="h-3.5 w-3.5 text-[#263F35]" />
                              Renew
                            </Button>
                          )}
                        {loan.status === 'ACTIVE' && (
                          <Button
                            variant="outline"
                            size="sm"
                            onClick={() => {
                              setReturnError('');
                              setReturnDialog({ open: true, loan });
                            }}
                          >
                            <RotateCcw className="h-3.5 w-3.5" />
                            Record return
                          </Button>
                        )}
                        {loan.status === 'RETURNED' &&
                          loan.finePaise > 0 &&
                          !loan.fineSettled && (
                            <Button
                              variant="outline"
                              size="sm"
                              onClick={() => {
                                setSettleError('');
                                setSettleDialog({ open: true, loan });
                              }}
                            >
                              <CheckCircle2 className="h-3.5 w-3.5 text-[#265B43]" />
                              Mark fine settled
                            </Button>
                          )}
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

        {/* Issue Book Dialog */}
        <Dialog
          open={issueOpen}
          onClose={() => !submitting && setIssueOpen(false)}
          title="Issue Book to Student"
          description="Select an active student (max 3 active loans) and an available title. Loan duration defaults to 14 calendar days."
        >
          {issueError && (
            <Alert variant="destructive" className="mb-4">
              <AlertDescription>{issueError}</AlertDescription>
            </Alert>
          )}
          {optionsLoading ? (
            <div className="space-y-3 py-2">
              <Skeleton className="h-10 w-full" />
              <Skeleton className="h-10 w-full" />
            </div>
          ) : (
            <form onSubmit={handleIssueSubmit} className="space-y-4">
              <div className="space-y-1.5">
                <Label htmlFor="issue-student">Student Member *</Label>
                <Select
                  id="issue-student"
                  value={selectedStudentId}
                  onChange={(e) => setSelectedStudentId(e.target.value)}
                  required
                >
                  <option value="" disabled>
                    Select student...
                  </option>
                  {students.map((s) => (
                    <option key={s.id} value={s.id}>
                      {s.name} ({s.studentCode || s.email})
                    </option>
                  ))}
                </Select>
              </div>

              <div className="space-y-1.5">
                <Label htmlFor="issue-book">Available Book *</Label>
                <Select
                  id="issue-book"
                  value={selectedBookId}
                  onChange={(e) => setSelectedBookId(e.target.value)}
                  required
                >
                  <option value="" disabled>
                    Select available title...
                  </option>
                  {availableBooks.map((b) => (
                    <option key={b.id} value={b.id}>
                      {b.title} — {b.author} ({b.availableCopies} free)
                    </option>
                  ))}
                </Select>
              </div>

              <div className="rounded-lg border border-[#E3E1D9] bg-[#F7F6F2] p-3 text-xs text-[#5A625D]">
                Late returns incur ₹5 per overdue calendar day after the 14-day return window.
              </div>

              <div className="flex justify-end gap-2 border-t border-[#E3E1D9] pt-4">
                <Button
                  variant="outline"
                  onClick={() => setIssueOpen(false)}
                  disabled={submitting}
                >
                  Cancel
                </Button>
                <Button
                  type="submit"
                  disabled={submitting || !selectedStudentId || !selectedBookId}
                >
                  {submitting ? 'Issuing...' : 'Issue book'}
                </Button>
              </div>
            </form>
          )}
        </Dialog>

        {/* Return Confirmation Dialog */}
        <Dialog
          open={returnDialog.open}
          onClose={() => !submitting && setReturnDialog({ open: false, loan: null })}
          title="Record Book Return"
          description="Verify physical copy condition before restoring copy availability and freezing any overdue fine."
        >
          {returnError && (
            <Alert variant="destructive" className="mb-4">
              <AlertDescription>{returnError}</AlertDescription>
            </Alert>
          )}
          {returnDialog.loan && (
            <div className="space-y-4">
              <div className="space-y-1.5 rounded-lg border border-[#E3E1D9] bg-[#F7F6F2] p-3 text-xs text-[#5A625D]">
                <p>
                  <strong className="text-[#202622]">Title:</strong> {returnDialog.loan.bookTitle}
                </p>
                <p>
                  <strong className="text-[#202622]">Borrower:</strong>{' '}
                  {returnDialog.loan.studentName} ({returnDialog.loan.studentCode})
                </p>
                <p>
                  <strong className="text-[#202622]">Due Date:</strong>{' '}
                  <span className="font-mono">{returnDialog.loan.dueDate}</span>
                </p>
                <p>
                  <strong className="text-[#202622]">Calculated Fine:</strong>{' '}
                  <span className="font-mono font-semibold text-[#202622]">
                    {formatCurrencyPaise(returnDialog.loan.finePaise)}
                  </span>
                </p>
              </div>

              <div className="flex justify-end gap-2 border-t border-[#E3E1D9] pt-4">
                <Button
                  variant="outline"
                  onClick={() => setReturnDialog({ open: false, loan: null })}
                  disabled={submitting}
                >
                  Cancel
                </Button>
                <Button onClick={handleConfirmReturn} disabled={submitting}>
                  {submitting ? 'Recording...' : 'Record return'}
                </Button>
              </div>
            </div>
          )}
        </Dialog>

        {/* Renew Loan Confirmation Dialog */}
        <Dialog
          open={renewDialog.open}
          onClose={() => !submitting && setRenewDialog({ open: false, loan: null })}
          title="Renew Active Loan (+7 Days)"
          description="Extends an eligible non-overdue, once-per-loan checkout by 7 calendar days when no other student is waiting."
        >
          {renewError && (
            <Alert variant="destructive" className="mb-4">
              <AlertDescription>{renewError}</AlertDescription>
            </Alert>
          )}
          {renewDialog.loan && (
            <div className="space-y-4">
              <div className="space-y-1.5 rounded-lg border border-[#E3E1D9] bg-[#F7F6F2] p-3 text-xs text-[#5A625D]">
                <p>
                  <strong className="text-[#202622]">Title:</strong> {renewDialog.loan.bookTitle}
                </p>
                <p>
                  <strong className="text-[#202622]">Borrower:</strong>{' '}
                  {renewDialog.loan.studentName} ({renewDialog.loan.studentCode})
                </p>
                <p>
                  <strong className="text-[#202622]">Current Due Date:</strong>{' '}
                  <span className="font-mono">{renewDialog.loan.dueDate}</span>
                </p>
              </div>
              <div className="flex justify-end gap-2 border-t border-[#E3E1D9] pt-4">
                <Button
                  variant="outline"
                  onClick={() => setRenewDialog({ open: false, loan: null })}
                  disabled={submitting}
                >
                  Cancel
                </Button>
                <Button onClick={handleConfirmRenew} disabled={submitting}>
                  {submitting ? 'Renewing...' : 'Renew (+7 days)'}
                </Button>
              </div>
            </div>
          )}
        </Dialog>

        {/* Settle Fine Confirmation Dialog */}
        <Dialog
          open={settleDialog.open}
          onClose={() => !submitting && setSettleDialog({ open: false, loan: null })}
          title="Mark Fine as Settled"
          description="Records an offline fine settlement collected in person at the library desk (no online payment is processed)."
        >
          {settleError && (
            <Alert variant="destructive" className="mb-4">
              <AlertDescription>{settleError}</AlertDescription>
            </Alert>
          )}
          {settleDialog.loan && (
            <div className="space-y-4">
              <p className="text-sm text-[#202622]">
                Settle{' '}
                <strong className="font-mono">
                  {formatCurrencyPaise(settleDialog.loan.finePaise)}
                </strong>{' '}
                assessed on <strong>{settleDialog.loan.bookTitle}</strong> for{' '}
                <strong>{settleDialog.loan.studentName}</strong>?
              </p>
              <div className="flex justify-end gap-2 border-t border-[#E3E1D9] pt-4">
                <Button
                  variant="outline"
                  onClick={() => setSettleDialog({ open: false, loan: null })}
                  disabled={submitting}
                >
                  Cancel
                </Button>
                <Button onClick={handleConfirmSettleFine} disabled={submitting}>
                  {submitting ? 'Recording...' : 'Mark fine as settled'}
                </Button>
              </div>
            </div>
          )}
        </Dialog>
      </div>
    </AppShell>
  );
}
