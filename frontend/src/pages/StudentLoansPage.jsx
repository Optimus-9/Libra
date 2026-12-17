import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { AlertTriangle, BookCheck, Clock, Coins, Info, Library } from 'lucide-react';
import { fetchMyLoans, fetchStudentDashboard, normalizeApiError } from '@/api/client';
import { formatCurrencyPaise, formatIsoDate } from '@/lib/formatters';
import { AppShell } from '@/components/AppShell';
import { EmptyState, ErrorState } from '@/components/EmptyState';
import { PageHeader } from '@/components/PageHeader';
import { StatCard } from '@/components/StatCard';
import { FineStatusBadge, LoanStatusBadge } from '@/components/StatusBadge';
import { Button } from '@/components/ui/button';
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
  { key: 'ALL', label: 'All Loans' },
  { key: 'ACTIVE', label: 'Active' },
  { key: 'RETURNED', label: 'Returned History' },
];

export default function StudentLoansPage() {
  const navigate = useNavigate();
  const [tab, setTab] = useState('ALL');
  const [loans, setLoans] = useState([]);
  const [summary, setSummary] = useState({
    activeLoanCount: 0,
    overdueCount: 0,
    dueSoonCount: 0,
    completedLoanCount: 0,
    currentFinePaise: 0,
    unsettledFinePaise: 0,
    maxActiveLoans: 3,
  });
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [reloadKey, setReloadKey] = useState(0);

  useEffect(() => {
    const controller = new AbortController();
    Promise.all([
      fetchMyLoans(tab === 'ALL' ? {} : { status: tab }, controller.signal),
      fetchStudentDashboard(controller.signal),
    ])
      .then(([loanList, dash]) => {
        if (controller.signal.aborted) return;
        setError('');
        setLoans(loanList || []);
        if (dash) setSummary(dash);
        setLoading(false);
      })
      .catch((err) => {
        const parsed = normalizeApiError(err, 'Could not load your borrowing history.');
        if (!parsed.cancelled && !controller.signal.aborted) {
          setError(parsed.message);
          setLoading(false);
        }
      });
    return () => controller.abort();
  }, [tab, reloadKey]);

  function handleTabChange(nextTab) {
    if (nextTab === tab) return;
    setLoading(true);
    setTab(nextTab);
  }

  function handleRetry() {
    setError('');
    setLoading(true);
    setReloadKey((k) => k + 1);
  }

  const totalPendingFine = (summary.currentFinePaise || 0) + (summary.unsettledFinePaise || 0);

  return (
    <AppShell>
      <div className="space-y-6">
        <PageHeader
          eyebrow="My Loans"
          title="My Loans &amp; Borrowing History"
          description="Track active checkouts, upcoming due dates, completed returns, and any overdue fines (₹5 per overdue calendar day)."
          actions={
            <Link to="/app/books">
              <Button variant="outline">
                <Library className="h-4 w-4" />
                Find books
              </Button>
            </Link>
          }
        />

        <div className="flex items-start gap-2.5 rounded-[10px] border border-[#E3E1D9] bg-[#F0EFE9]/60 px-4 py-3 text-xs leading-relaxed text-[#5A625D]">
          <Info className="mt-0.5 h-4 w-4 shrink-0 text-[#263F35]" />
          <p>
            <strong className="text-[#202622]">Renewals &amp; fine settlement:</strong> Eligible
            non-overdue loans can be renewed once (+7 days) by visiting a librarian at the desk,
            provided no other student has reserved the book. Any assessed fines are settled offline at
            the library desk.
          </p>
        </div>

        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
          <StatCard
            label="Active Loans"
            value={loading ? '—' : `${summary.activeLoanCount} / ${summary.maxActiveLoans}`}
            caption="Borrowing allowance used"
            icon={BookCheck}
          />
          <StatCard
            label="Due Soon"
            value={loading ? '—' : summary.dueSoonCount}
            caption="Due within the next 2 days"
            icon={Clock}
          />
          <StatCard
            label="Overdue"
            value={loading ? '—' : summary.overdueCount}
            caption="Requires prompt desk return"
            icon={AlertTriangle}
          />
          <StatCard
            label="Pending Fines"
            value={loading ? '—' : formatCurrencyPaise(totalPendingFine)}
            caption="₹5 per overdue calendar day"
            icon={Coins}
          />
        </div>

        {/* Filter tabs */}
        <div
          role="tablist"
          aria-label="Filter borrowing records"
          className="inline-flex rounded-lg border border-[#E3E1D9] bg-white p-1"
        >
          {TABS.map((item) => (
            <button
              key={item.key}
              type="button"
              role="tab"
              aria-selected={tab === item.key}
              onClick={() => handleTabChange(item.key)}
              className={cn(
                'rounded-md px-3.5 py-1.5 text-xs font-medium transition-colors',
                tab === item.key
                  ? 'bg-[#263F35] text-white'
                  : 'text-[#5A625D] hover:text-[#202622]'
              )}
            >
              {item.label}
            </button>
          ))}
        </div>

        {error ? (
          <ErrorState message={error} onRetry={handleRetry} />
        ) : loading ? (
          <div className="space-y-3 rounded-[10px] border border-[#E3E1D9] bg-white p-4">
            {[1, 2, 3, 4].map((n) => (
              <Skeleton key={n} className="h-12 w-full" />
            ))}
          </div>
        ) : loans.length === 0 ? (
          <EmptyState
            title="No loan records in this view"
            description={
              tab === 'ACTIVE'
                ? 'You have no books checked out right now. Browse the catalogue to pick your next read.'
                : 'No historical returns are recorded on your account yet.'
            }
            actionLabel="Find books"
            onAction={() => navigate('/app/books')}
          />
        ) : (
          <Table>
            <TableHeader>
              <TableRow>
                <TableHead>Book Title</TableHead>
                <TableHead>Issued</TableHead>
                <TableHead>Due Date</TableHead>
                <TableHead>Returned</TableHead>
                <TableHead>Status</TableHead>
                <TableHead className="text-right">Fine</TableHead>
              </TableRow>
            </TableHeader>
            <TableBody>
              {loans.map((loan) => (
                <TableRow key={loan.id}>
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
                  </TableCell>
                  <TableCell className="font-mono text-xs text-[#5A625D] tabular-nums">
                    {formatIsoDate(loan.returnDate)}
                  </TableCell>
                  <TableCell>
                    <LoanStatusBadge loan={loan} />
                  </TableCell>
                  <TableCell className="text-right">
                    <FineStatusBadge loan={loan} />
                  </TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
        )}
      </div>
    </AppShell>
  );
}
