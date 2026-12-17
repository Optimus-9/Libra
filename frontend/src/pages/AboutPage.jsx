import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { ArrowLeft, BookOpen, Compass, Database, Server, UserCheck, Users } from 'lucide-react';
import { fetchApplicationHealth, fetchDatabaseHealth } from '@/api/client';
import { useAuth } from '@/hooks/useAuth';
import { PublicHeader } from '@/components/PublicHeader';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';

export default function AboutPage() {
  const { user, isLibrarian } = useAuth();
  const [health, setHealth] = useState({ app: 'Checking...', db: 'Checking...', ok: false });

  useEffect(() => {
    const controller = new AbortController();
    Promise.allSettled([
      fetchApplicationHealth(controller.signal),
      fetchDatabaseHealth(controller.signal),
    ]).then(([appRes, dbRes]) => {
      if (controller.signal.aborted) return;
      const appOk = appRes.status === 'fulfilled' && appRes.value.data?.status === 'UP';
      const dbOk =
        dbRes.status === 'fulfilled' &&
        dbRes.value.httpStatus === 200 &&
        dbRes.value.data?.status === 'UP';
      setHealth({
        app: appOk ? 'UP (200)' : 'Unavailable',
        db: dbOk ? 'Reachable (200)' : 'Unavailable (503)',
        ok: appOk && dbOk,
      });
    });
    return () => controller.abort();
  }, []);

  return (
    <div className="min-h-screen bg-[#F7F6F2] text-[#202622]">
      <PublicHeader />

      <main className="mx-auto max-w-4xl px-4 py-10 sm:px-6 sm:py-14">
        <Link
          to={user ? (isLibrarian ? '/admin/dashboard' : '/app/dashboard') : '/'}
          className="inline-flex items-center gap-1.5 text-xs font-medium text-[#5A625D] hover:text-[#202622]"
        >
          <ArrowLeft className="h-3.5 w-3.5" />
          Back
        </Link>

        <p className="mt-6 text-[11px] font-semibold uppercase tracking-[0.08em] text-[#B68D57]">
          Library Guide
        </p>
        <h1 className="font-editorial mt-2 text-3xl font-semibold tracking-tight text-[#202622]">
          About &amp; How to Use Libra
        </h1>
        <p className="mt-3 text-sm leading-relaxed text-[#5A625D] sm:text-base">
          Libra helps students discover books, check real-time shelf availability, locate exact
          shelves, and track loans or reservations, while giving librarians clear tools to issue,
          return, manage stock, and maintain student records.
        </p>

        <Card className="mt-8">
          <CardHeader>
            <div className="flex items-center gap-2">
              <UserCheck className="h-4 w-4 text-[#263F35]" />
              <CardTitle>Getting Started with a Student Account</CardTitle>
            </div>
            <CardDescription>How accounts, student IDs, and sign-in work</CardDescription>
          </CardHeader>
          <CardContent className="space-y-2.5 text-xs leading-relaxed text-[#5A625D]">
            <p>
              <strong className="text-[#202622]">Account creation:</strong> Student accounts are
              created by your librarian. Visit the library desk with your institutional student ID
              to receive your assigned <strong className="text-[#202622]">email address</strong> and
              initial password.
            </p>
            <p>
              <strong className="text-[#202622]">Email vs. Student ID:</strong> Always sign in using
              your assigned email address and password. Your student ID (student code) identifies
              your library record at the desk during borrowing and returns.
            </p>
          </CardContent>
        </Card>

        <div className="mt-6 grid gap-5 sm:grid-cols-2">
          <Card>
            <CardHeader>
              <div className="flex items-center gap-2">
                <BookOpen className="h-4 w-4 text-[#263F35]" />
                <CardTitle>Student Workflows</CardTitle>
              </div>
              <CardDescription>From search to desk checkout and queues</CardDescription>
            </CardHeader>
            <CardContent className="space-y-2.5 text-xs leading-relaxed text-[#5A625D]">
              <p>
                <strong className="text-[#202622]">Borrowing an available book:</strong> Open{' '}
                <em>Find books</em>, verify free copies and shelf coordinates (Floor, Rack, Shelf),
                and visit the library desk so the librarian can issue the copy to you.
              </p>
              <p>
                <strong className="text-[#202622]">Reserving out-of-stock books:</strong> When a
                book has zero free copies, join its waiting queue from the book details page. Once a
                copy returns, your status updates to <em>Ready to collect</em> for 48 hours.
              </p>
              <p>
                <strong className="text-[#202622]">Renewals &amp; fines:</strong> Eligible active
                loans can be extended once (+7 days) by the librarian if not overdue and no reader
                is waiting. Overdue fines accrue at ₹5 per calendar day and are settled in person at
                the library desk.
              </p>
            </CardContent>
          </Card>

          <Card>
            <CardHeader>
              <div className="flex items-center gap-2">
                <Users className="h-4 w-4 text-[#B68D57]" />
                <CardTitle>Librarian Workflows</CardTitle>
              </div>
              <CardDescription>Inventory, locations, members, and desk circulation</CardDescription>
            </CardHeader>
            <CardContent className="space-y-2.5 text-xs leading-relaxed text-[#5A625D]">
              <p>
                <strong className="text-[#202622]">Books &amp; locations:</strong> Add titles, edit
                bibliographic details or recorded shelf coordinates separately from stock changes, and
                soft-archive retired volumes when no copies are on loan or held.
              </p>
              <p>
                <strong className="text-[#202622]">Students:</strong> Register student accounts with
                unique institutional codes and login emails, and keep department and reading
                preferences updated.
              </p>
              <p>
                <strong className="text-[#202622]">Issue &amp; return desk:</strong> Check out
                copies to students, record returns to update inventory and waiting queues, process
                eligible renewals, and mark overdue fines settled at the desk.
              </p>
            </CardContent>
          </Card>
        </div>

        <Card className="mt-6">
          <CardHeader className="flex flex-row items-center justify-between gap-4">
            <div className="flex items-start gap-2.5">
              <Compass className="mt-0.5 h-4 w-4 text-[#263F35]" />
              <div>
                <CardTitle>Library Service Status</CardTitle>
                <CardDescription>
                  Live availability of the digital catalogue and collection records
                </CardDescription>
              </div>
            </div>
            <Badge variant={health.ok ? 'success' : 'warning'}>
              {health.ok ? 'Operational' : 'Check Status'}
            </Badge>
          </CardHeader>
          <CardContent className="grid gap-3 sm:grid-cols-2">
            <div className="flex items-center justify-between rounded-lg border border-[#E3E1D9] bg-[#F7F6F2] px-4 py-3 text-xs">
              <span className="flex items-center gap-2 font-medium text-[#202622]">
                <Server className="h-4 w-4 text-[#263F35]" />
                Catalogue Service
              </span>
              <span className="font-mono text-[#5A625D]">{health.app}</span>
            </div>
            <div className="flex items-center justify-between rounded-lg border border-[#E3E1D9] bg-[#F7F6F2] px-4 py-3 text-xs">
              <span className="flex items-center gap-2 font-medium text-[#202622]">
                <Database className="h-4 w-4 text-[#263F35]" />
                Collection Database
              </span>
              <span className="font-mono text-[#5A625D]">{health.db}</span>
            </div>
          </CardContent>
        </Card>

        <div className="mt-8 flex flex-wrap gap-3">
          <Link to={user ? (isLibrarian ? '/admin/dashboard' : '/app/dashboard') : '/login'}>
            <Button>{user ? 'Return to Workspace' : 'Sign in to Libra'}</Button>
          </Link>
        </div>
      </main>
    </div>
  );
}
