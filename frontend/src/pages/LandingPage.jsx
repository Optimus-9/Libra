import { useState } from 'react';
import { Link } from 'react-router-dom';
import {
  ArrowRight,
  BookCheck,
  Compass,
  HelpCircle,
  Search,
  ShieldCheck,
  Sparkles,
  UserCheck,
  Users,
} from 'lucide-react';
import { useAuth } from '@/hooks/useAuth';
import { BookCover } from '@/components/BookCover';
import { PublicHeader } from '@/components/PublicHeader';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Dialog } from '@/components/ui/dialog';

const SHOWCASE_VOLUMES = [
  {
    title: 'Effective Java',
    author: 'Joshua Bloch',
    category: 'Programming',
    coverUrl: null,
  },
  {
    title: 'Introduction to Algorithms',
    author: 'Thomas H. Cormen et al.',
    category: 'Computer Science',
    coverUrl: null,
  },
  {
    title: 'Linear Algebra Done Right',
    author: 'Sheldon Axler',
    category: 'Mathematics',
    coverUrl: null,
  },
  {
    title: 'The Guide',
    author: 'R. K. Narayan',
    category: 'Literature',
    coverUrl: null,
  },
];

export default function LandingPage() {
  const { user, isLibrarian } = useAuth();
  const [accountHelpOpen, setAccountHelpOpen] = useState(false);
  const workspacePath = isLibrarian ? '/admin/dashboard' : '/app/dashboard';

  return (
    <div className="min-h-screen bg-[#F7F6F2] text-[#202622]">
      <PublicHeader />

      {/* Editorial Hero */}
      <section className="mx-auto max-w-6xl px-4 pb-16 pt-12 sm:px-6 lg:py-20">
        <div className="grid items-center gap-12 lg:grid-cols-12">
          <div className="lg:col-span-7">
            <Badge variant="accent">Campus Library Portal</Badge>
            <h1 className="font-editorial mt-5 text-4xl font-semibold leading-[1.12] tracking-tight text-[#202622] sm:text-5xl">
              Discover. Locate. Borrow. Repeat.
            </h1>
            <p className="mt-5 max-w-xl text-base leading-relaxed text-[#5A625D]">
              Libra connects campus readers with the physical book collection. Search titles even with
              typos, inspect live copy availability, find exact floor, rack, and shelf coordinates,
              and track due dates or reservation queues in one place.
            </p>
            <div className="mt-8 flex flex-wrap items-center gap-3">
              <Link to={user ? workspacePath : '/login'}>
                <Button size="lg">
                  {user ? 'Open your workspace' : 'Sign in to Libra'}
                  <ArrowRight className="h-4 w-4" />
                </Button>
              </Link>
              <Button variant="outline" size="lg" onClick={() => setAccountHelpOpen(true)}>
                <HelpCircle className="h-4 w-4" />
                How to get an account
              </Button>
              <Link
                to="/about"
                className="px-2 py-2 text-sm font-medium text-[#5A625D] transition-colors hover:text-[#202622]"
              >
                How Libra works
              </Link>
            </div>

            <div className="mt-6 rounded-[10px] border border-[#E3E1D9] bg-white p-4">
              <div className="flex items-start gap-3">
                <UserCheck className="mt-0.5 h-4 w-4 shrink-0 text-[#263F35]" />
                <div className="text-xs leading-relaxed text-[#5A625D]">
                  <p className="font-semibold text-[#202622]">New to Libra? Need a student account?</p>
                  <p className="mt-1">
                    Student accounts are created by your librarian. Visit the library desk with your
                    student ID to receive your sign-in details, then sign in with your assigned{' '}
                    <strong className="text-[#202622]">email address</strong> and password.
                  </p>
                </div>
              </div>
            </div>
          </div>

          {/* Curated Bookstore Showcase */}
          <div className="lg:col-span-5">
            <div className="rounded-[10px] border border-[#E3E1D9] bg-white p-6 shadow-[0_1px_3px_rgba(32,38,34,0.05)]">
              <div className="flex items-center justify-between border-b border-[#E3E1D9] pb-3">
                <span className="text-[11px] font-semibold uppercase tracking-[0.08em] text-[#B68D57]">
                  Curated Collection Preview
                </span>
                <span className="font-mono text-[11px] text-[#5A625D]">Multi-Discipline</span>
              </div>
              <div className="mt-5 grid grid-cols-2 gap-4">
                {SHOWCASE_VOLUMES.map((vol) => (
                  <div key={vol.title} className="space-y-2">
                    <BookCover
                      title={vol.title}
                      author={vol.author}
                      category={vol.category}
                      coverUrl={vol.coverUrl}
                    />
                  </div>
                ))}
              </div>
              <p className="mt-4 border-t border-[#E3E1D9] pt-3 text-xs text-[#5A625D]">
                Sign in to browse live catalogue availability, inspect shelf coordinates, or reserve
                checked-out titles.
              </p>
            </div>
          </div>
        </div>
      </section>

      {/* Capabilities */}
      <section className="border-y border-[#E3E1D9] bg-white">
        <div className="mx-auto max-w-6xl px-4 py-16 sm:px-6">
          <div className="max-w-2xl">
            <p className="text-[11px] font-semibold uppercase tracking-[0.08em] text-[#B68D57]">
              How Borrowing Works
            </p>
            <h2 className="font-editorial mt-2 text-2xl font-semibold tracking-tight text-[#202622] sm:text-3xl">
              Designed for clear catalogue discovery and desk circulation.
            </h2>
          </div>

          <div className="mt-10 grid gap-6 md:grid-cols-3">
            <div className="rounded-[10px] border border-[#E3E1D9] bg-[#F7F6F2]/60 p-6">
              <div className="flex h-9 w-9 items-center justify-center rounded-lg bg-[#263F35] text-white">
                <Search className="h-4 w-4" strokeWidth={1.75} />
              </div>
              <h3 className="mt-4 text-base font-semibold text-[#202622]">
                1. Find Books &amp; Check Availability
              </h3>
              <p className="mt-2 text-sm leading-relaxed text-[#5A625D]">
                Search across titles, authors, ISBNs, and tags—even with small spelling mistakes—to
                see how many copies are available on the shelf right now.
              </p>
            </div>

            <div className="rounded-[10px] border border-[#E3E1D9] bg-[#F7F6F2]/60 p-6">
              <div className="flex h-9 w-9 items-center justify-center rounded-lg bg-[#263F35] text-white">
                <Compass className="h-4 w-4" strokeWidth={1.75} />
              </div>
              <h3 className="mt-4 text-base font-semibold text-[#202622]">
                2. Locate the Exact Shelf
              </h3>
              <p className="mt-2 text-sm leading-relaxed text-[#5A625D]">
                Every title displays its recorded floor, rack, and shelf coordinates so you can pick
                it up in person or bring it to the librarian desk for checkout.
              </p>
            </div>

            <div className="rounded-[10px] border border-[#E3E1D9] bg-[#F7F6F2]/60 p-6">
              <div className="flex h-9 w-9 items-center justify-center rounded-lg bg-[#263F35] text-white">
                <Sparkles className="h-4 w-4" strokeWidth={1.75} />
              </div>
              <h3 className="mt-4 text-base font-semibold text-[#202622]">
                3. Reserve Out-of-Stock Titles
              </h3>
              <p className="mt-2 text-sm leading-relaxed text-[#5A625D]">
                When all copies are out on loan, join the waiting queue from the book page and
                collect your held copy when notified.
              </p>
            </div>
          </div>
        </div>
      </section>

      {/* Dual-role workflows */}
      <section className="mx-auto max-w-6xl px-4 py-16 sm:px-6">
        <div className="grid gap-6 md:grid-cols-2">
          <div className="rounded-[10px] border border-[#E3E1D9] bg-white p-6">
            <div className="flex items-center gap-2.5">
              <BookCheck className="h-5 w-5 text-[#263F35]" />
              <h3 className="text-base font-semibold text-[#202622]">Student Journey</h3>
            </div>
            <ul className="mt-4 space-y-2.5 text-sm text-[#5A625D]">
              <li>• Get your account credentials from the librarian and sign in with email.</li>
              <li>• Search the catalogue, check free copies, and locate exact physical shelves.</li>
              <li>• Visit the library desk to borrow an available book, then track due dates in My loans.</li>
            </ul>
          </div>

          <div className="rounded-[10px] border border-[#E3E1D9] bg-white p-6">
            <div className="flex items-center gap-2.5">
              <Users className="h-5 w-5 text-[#B68D57]" />
              <h3 className="text-base font-semibold text-[#202622]">Librarian Desk</h3>
            </div>
            <ul className="mt-4 space-y-2.5 text-sm text-[#5A625D]">
              <li>• Create student accounts, assign institutional student codes, and update profiles.</li>
              <li>• Add books, edit shelf locations, adjust stock safely, and archive retired titles.</li>
              <li>• Issue and return loans, fulfill ready reservation holds, and record offline fines.</li>
            </ul>
          </div>
        </div>
      </section>

      <footer className="border-t border-[#E3E1D9] bg-[#F0EFE9]/60">
        <div className="mx-auto flex max-w-6xl flex-col items-start justify-between gap-3 px-4 py-6 text-xs text-[#5A625D] sm:flex-row sm:items-center sm:px-6">
          <div className="flex items-center gap-2">
            <ShieldCheck className="h-4 w-4 text-[#263F35]" />
            <span>Libra Digital Library · Academic Collection &amp; Catalogue</span>
          </div>
          <div className="flex items-center gap-4">
            <button
              type="button"
              onClick={() => setAccountHelpOpen(true)}
              className="font-medium text-[#202622] hover:underline focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#263F35]"
            >
              How to get an account
            </button>
            <Link to="/about" className="font-medium text-[#202622] hover:underline">
              How Libra works
            </Link>
            <Link to="/login" className="font-medium text-[#263F35] hover:underline">
              Sign in
            </Link>
          </div>
        </div>
      </footer>

      <Dialog
        open={accountHelpOpen}
        onClose={() => setAccountHelpOpen(false)}
        title="How to get a student account"
        description="Student accounts are managed directly by library staff to protect member records."
      >
        <div className="space-y-4 text-xs leading-relaxed text-[#5A625D]">
          <p className="text-sm text-[#202622]">
            Student accounts are created by your librarian. Visit the library desk with your student
            ID to receive your sign-in details.
          </p>
          <ol className="list-decimal space-y-2 pl-5">
            <li>
              <strong className="text-[#202622]">Bring your student ID:</strong> Present your
              institutional student identifier at the library circulation desk.
            </li>
            <li>
              <strong className="text-[#202622]">Account creation:</strong> The librarian records
              your name, student code, email address, and an initial password.
            </li>
            <li>
              <strong className="text-[#202622]">Sign in with your email:</strong> On the sign-in
              page, enter the <strong className="text-[#202622]">email address</strong> assigned to
              your account and your password—not your student code.
            </li>
          </ol>
          <p className="rounded-lg border border-[#E3E1D9] bg-[#F7F6F2] p-3">
            Public self-registration and online password resets are disabled. If you forget your
            password or need your email confirmed, speak with your librarian at the desk.
          </p>
          <div className="flex justify-end gap-2 border-t border-[#E3E1D9] pt-3">
            <Button variant="outline" onClick={() => setAccountHelpOpen(false)}>
              Close
            </Button>
            <Link to="/login" onClick={() => setAccountHelpOpen(false)}>
              <Button>Go to Sign in</Button>
            </Link>
          </div>
        </div>
      </Dialog>
    </div>
  );
}
