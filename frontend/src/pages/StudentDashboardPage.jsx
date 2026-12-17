import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import {
  AlertTriangle,
  ArrowRight,
  BookCheck,
  CheckCircle2,
  ClipboardList,
  Clock,
  Coins,
  Compass,
  HelpCircle,
  MapPin,
  Sparkles,
  X,
} from 'lucide-react';
import {
  fetchBookCategories,
  fetchMyLoans,
  fetchRecommendations,
  fetchStudentDashboard,
  normalizeApiError,
} from '@/api/client';
import { formatCurrencyPaise } from '@/lib/formatters';
import { useAuth } from '@/hooks/useAuth';
import { AppShell } from '@/components/AppShell';
import { BookCover } from '@/components/BookCover';
import { EmptyState, ErrorState } from '@/components/EmptyState';
import { PageHeader } from '@/components/PageHeader';
import { StatCard } from '@/components/StatCard';
import { AvailabilityBadge, FineStatusBadge, LoanStatusBadge } from '@/components/StatusBadge';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Skeleton } from '@/components/ui/skeleton';

export default function StudentDashboardPage() {
  const navigate = useNavigate();
  const { user } = useAuth();
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [recommendations, setRecommendations] = useState([]);
  const [showWhyGuide, setShowWhyGuide] = useState(false);
  const [showWorkflowGuide, setShowWorkflowGuide] = useState(() => {
    try {
      return window.localStorage.getItem('libra-hide-borrowing-guide') !== '1';
    } catch {
      return true;
    }
  });
  const [categories, setCategories] = useState([]);
  const [activeLoans, setActiveLoans] = useState([]);
  const [summary, setSummary] = useState({
    activeLoanCount: 0,
    overdueCount: 0,
    dueSoonCount: 0,
    completedLoanCount: 0,
    currentFinePaise: 0,
    unsettledFinePaise: 0,
    maxActiveLoans: 3,
  });
  const [reloadKey, setReloadKey] = useState(0);

  useEffect(() => {
    const controller = new AbortController();
    Promise.all([
      fetchRecommendations(controller.signal),
      fetchBookCategories(controller.signal),
      fetchStudentDashboard(controller.signal),
      fetchMyLoans({ status: 'ACTIVE' }, controller.signal),
    ])
      .then(([recList, categoryList, dash, myActiveLoans]) => {
        if (controller.signal.aborted) return;
        setError('');
        setRecommendations(recList || []);
        setCategories(categoryList || []);
        if (dash) setSummary(dash);
        setActiveLoans(myActiveLoans || []);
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

  function handleToggleWorkflowGuide(visible) {
    setShowWorkflowGuide(visible);
    try {
      if (visible) {
        window.localStorage.removeItem('libra-hide-borrowing-guide');
      } else {
        window.localStorage.setItem('libra-hide-borrowing-guide', '1');
      }
    } catch {
      // Ignore storage failures cleanly.
    }
  }

  const totalPendingFine = (summary.currentFinePaise || 0) + (summary.unsettledFinePaise || 0);

  return (
    <AppShell>
      <div className="space-y-8">
        <PageHeader
          eyebrow="Home"
          title={`Welcome, ${user?.name || 'Reader'}`}
          description="Monitor your active loans, upcoming due dates, and explore personalized book recommendations currently on the shelf."
          actions={
            <>
              {!showWorkflowGuide && (
                <Button variant="ghost" size="sm" onClick={() => handleToggleWorkflowGuide(true)}>
                  <HelpCircle className="h-4 w-4 text-[#B68D57]" />
                  How borrowing works
                </Button>
              )}
              <Link to="/app/my-loans">
                <Button variant="outline">
                  <ClipboardList className="h-4 w-4" />
                  My loans
                </Button>
              </Link>
              <Link to="/app/books">
                <Button>
                  Find books
                  <ArrowRight className="h-4 w-4" />
                </Button>
              </Link>
            </>
          }
        />

        {showWorkflowGuide && (
          <div className="rounded-[10px] border border-[#E3E1D9] bg-white p-4 shadow-[0_1px_2px_rgba(32,38,34,0.04)]">
            <div className="flex items-start justify-between gap-3">
              <div className="flex items-start gap-2.5">
                <Compass className="mt-0.5 h-4 w-4 shrink-0 text-[#263F35]" />
                <div className="space-y-1.5 text-xs leading-relaxed text-[#5A625D]">
                  <p className="font-semibold text-[#202622]">How borrowing works in Libra</p>
                  <p>
                    <strong className="text-[#202622]">Available books:</strong> Find a book in{' '}
                    <Link to="/app/books" className="font-medium text-[#263F35] hover:underline">
                      Find books
                    </Link>{' '}
                    → check free copies and shelf coordinates → visit the library desk to borrow it
                    → track its due date in{' '}
                    <Link to="/app/my-loans" className="font-medium text-[#263F35] hover:underline">
                      My loans
                    </Link>
                    .
                  </p>
                  <p>
                    <strong className="text-[#202622]">Out-of-stock books:</strong> Join the queue →
                    check status in{' '}
                    <Link
                      to="/app/my-reservations"
                      className="font-medium text-[#263F35] hover:underline"
                    >
                      My reservations
                    </Link>{' '}
                    → collect at the desk within 48 hours once{' '}
                    <strong className="text-[#202622]">Ready to collect</strong>.
                  </p>
                </div>
              </div>
              <button
                type="button"
                onClick={() => handleToggleWorkflowGuide(false)}
                aria-label="Hide borrowing guide"
                className="rounded-md p-1 text-[#5A625D] hover:bg-[#F0EFE9] hover:text-[#202622] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#263F35]"
              >
                <X className="h-4 w-4" />
              </button>
            </div>
          </div>
        )}

        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
          <StatCard
            label="Active Loans"
            value={loading ? '—' : `${summary.activeLoanCount} / ${summary.maxActiveLoans}`}
            caption={`${summary.completedLoanCount} completed returns`}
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
            caption={summary.overdueCount > 0 ? 'Return promptly at desk' : 'All active items on track'}
            icon={AlertTriangle}
          />
          <StatCard
            label="Pending Fines"
            value={loading ? '—' : formatCurrencyPaise(totalPendingFine)}
            caption={
              totalPendingFine > 0
                ? 'Accrued + unsettled fines'
                : 'No outstanding library fines'
            }
            icon={Coins}
          />
        </div>

        {/* Active Borrowings & Browse by Subject */}
        <div className="grid gap-4 lg:grid-cols-3">
          <div className="rounded-[10px] border border-[#E3E1D9] bg-white p-5 lg:col-span-2">
            <div className="flex items-center justify-between gap-2">
              <div>
                <h2 className="text-sm font-semibold text-[#202622]">Current Checkouts</h2>
                <p className="mt-0.5 text-xs text-[#5A625D]">
                  Live return deadlines and fine accrual across your borrowed volumes.
                </p>
              </div>
              <Link to="/app/my-loans" className="text-xs font-medium text-[#263F35] hover:underline">
                Full history
              </Link>
            </div>

            {loading ? (
              <div className="mt-4 space-y-2">
                <Skeleton className="h-12 w-full" />
                <Skeleton className="h-12 w-full" />
              </div>
            ) : activeLoans.length === 0 ? (
              <p className="mt-4 rounded-lg border border-dashed border-[#E3E1D9] bg-[#F7F6F2] p-4 text-xs text-[#5A625D]">
                You currently have no active loans. Visit the catalogue to find titles on shelf.
              </p>
            ) : (
              <div className="mt-4 divide-y divide-[#E3E1D9] rounded-lg border border-[#E3E1D9]">
                {activeLoans.map((loan) => (
                  <div
                    key={loan.id}
                    className="flex flex-wrap items-center justify-between gap-3 px-4 py-3 text-xs"
                  >
                    <div className="min-w-0">
                      <Link
                        to={`/app/books/${loan.bookId}`}
                        className="font-medium text-[#202622] hover:text-[#263F35] hover:underline"
                      >
                        {loan.bookTitle}
                      </Link>
                      <p className="mt-0.5 font-mono text-[11px] text-[#5A625D]">
                        Issued {loan.issueDate} · Due {loan.dueDate}
                      </p>
                    </div>
                    <div className="flex items-center gap-2">
                      <LoanStatusBadge loan={loan} />
                      <FineStatusBadge loan={loan} />
                    </div>
                  </div>
                ))}
              </div>
            )}
          </div>

          <div className="rounded-[10px] border border-[#E3E1D9] bg-white p-5">
            <h2 className="text-sm font-semibold text-[#202622]">Browse by Subject</h2>
            <p className="mt-1 text-xs text-[#5A625D]">
              Select a discipline to filter the catalogue immediately.
            </p>
            <div className="mt-4 flex flex-wrap gap-2">
              {loading ? (
                <>
                  <Skeleton className="h-7 w-24" />
                  <Skeleton className="h-7 w-28" />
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
            {user?.studentCode && (
              <p className="mt-4 border-t border-[#E3E1D9] pt-3 font-mono text-[11px] text-[#5A625D]">
                Student ID: {user.studentCode} · {user.department || 'Academic Member'}
              </p>
            )}
          </div>
        </div>

        {/* Personalized Recommendations */}
        <section>
          <div className="mb-4 flex flex-wrap items-start justify-between gap-3">
            <div>
              <div className="flex items-center gap-2">
                <Sparkles className="h-4 w-4 text-[#B68D57]" />
                <h2 className="text-base font-semibold text-[#202622]">Recommended for you</h2>
              </div>
              <p className="mt-0.5 text-xs text-[#5A625D]">
                Available unread books ranked from your borrowing history, preferred subjects, and
                campus popularity.
              </p>
            </div>
            <div className="flex items-center gap-3">
              <button
                type="button"
                onClick={() => setShowWhyGuide((prev) => !prev)}
                aria-expanded={showWhyGuide}
                className="inline-flex items-center gap-1.5 rounded-md border border-[#E3E1D9] bg-white px-2.5 py-1 text-xs font-medium text-[#202622] transition-colors hover:border-[#263F35]"
              >
                <HelpCircle className="h-3.5 w-3.5 text-[#B68D57]" />
                Why recommended?
              </button>
              <Link to="/app/books" className="text-xs font-medium text-[#263F35] hover:underline">
                View all titles
              </Link>
            </div>
          </div>

          {showWhyGuide && (
            <div className="mb-4 rounded-[10px] border border-[#B68D57]/35 bg-[#F4EDE2]/60 px-4 py-3 text-xs leading-relaxed text-[#202622]">
              <p className="font-semibold">How Libra selects these titles</p>
              <p className="mt-1 text-[#5A625D]">
                Suggestions exclude archived, out-of-stock, and previously borrowed volumes. Each
                candidate is scored transparently from your top borrowed and preferred subjects (+5),
                most borrowed author (+3), matching subject tags (+2), and top campus demand (+1),
                falling back to popular or newly added books when no prior history exists.
              </p>
            </div>
          )}

          {error ? (
            <ErrorState message={error} onRetry={handleRetry} />
          ) : loading ? (
            <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
              {[1, 2, 3].map((n) => (
                <div key={n} className="rounded-[10px] border border-[#E3E1D9] bg-white p-4">
                  <Skeleton className="mx-auto aspect-[2/3] w-36" />
                  <Skeleton className="mt-4 h-4 w-3/4" />
                  <Skeleton className="mt-2 h-3 w-1/2" />
                </div>
              ))}
            </div>
          ) : recommendations.length === 0 ? (
            <EmptyState
              title="No unread recommendations available"
              description="All currently available titles have already been borrowed or no copies are on the shelf right now."
              actionLabel="Browse full catalogue"
              onAction={() => navigate('/app/books')}
            />
          ) : (
            <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
              {recommendations.map(({ book, reasons }) => (
                <Link
                  key={book.id}
                  to={`/app/books/${book.id}`}
                  className="group flex flex-col overflow-hidden rounded-[10px] border border-[#E3E1D9] bg-white p-4 shadow-[0_1px_2px_rgba(32,38,34,0.04)] transition-colors hover:border-[#CFCBC0] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#263F35]"
                >
                  <div className="mx-auto w-full max-w-[164px]">
                    <BookCover
                      title={book.title}
                      author={book.author}
                      category={book.category}
                      coverUrl={book.coverUrl}
                    />
                  </div>

                  <div className="mt-4 flex flex-1 flex-col">
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <span className="text-[11px] font-semibold uppercase tracking-[0.05em] text-[#B68D57]">
                        {book.category}
                      </span>
                      <AvailabilityBadge
                        availableCopies={book.availableCopies}
                        totalCopies={book.totalCopies}
                        archived={book.archived}
                      />
                    </div>

                    <h3 className="font-editorial mt-1.5 line-clamp-2 text-[16px] font-semibold leading-snug text-[#202622] group-hover:text-[#263F35]">
                      {book.title}
                    </h3>
                    <p className="mt-1 truncate text-xs text-[#5A625D]">{book.author}</p>

                    <div className="mt-3 flex items-center gap-1.5 font-mono text-[11px] text-[#5A625D]">
                      <MapPin className="h-3.5 w-3.5 shrink-0 text-[#B68D57]" />
                      <span className="truncate">
                        Floor {book.floor} · {book.rack} · {book.shelf}
                      </span>
                    </div>

                    {reasons?.length > 0 && (
                      <ul className="mt-3 space-y-1 border-t border-[#E3E1D9] pt-3">
                        {reasons.map((reason) => (
                          <li
                            key={reason}
                            className="flex items-start gap-1.5 text-[11px] leading-snug text-[#263F35]"
                          >
                            <CheckCircle2 className="mt-0.5 h-3 w-3 shrink-0 text-[#B68D57]" />
                            <span>{reason}</span>
                          </li>
                        ))}
                      </ul>
                    )}
                  </div>
                </Link>
              ))}
            </div>
          )}
        </section>
      </div>
    </AppShell>
  );
}
