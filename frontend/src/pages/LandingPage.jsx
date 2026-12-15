import { Link } from 'react-router-dom';
import { ArrowRight, BookCheck, Compass, Search, ShieldCheck, Sparkles, Users } from 'lucide-react';
import { useAuth } from '@/hooks/useAuth';
import { BookCover } from '@/components/BookCover';
import { PublicHeader } from '@/components/PublicHeader';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';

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
  const workspacePath = isLibrarian ? '/admin/dashboard' : '/app/dashboard';

  return (
    <div className="min-h-screen bg-[#F7F6F2] text-[#202622]">
      <PublicHeader />

      {/* Editorial Hero */}
      <section className="mx-auto max-w-6xl px-4 pb-16 pt-12 sm:px-6 lg:py-20">
        <div className="grid items-center gap-12 lg:grid-cols-12">
          <div className="lg:col-span-7">
            <Badge variant="accent">Academic Digital Library</Badge>
            <h1 className="font-editorial mt-5 text-4xl font-semibold leading-[1.12] tracking-tight text-[#202622] sm:text-5xl">
              Discover. Borrow. Read. Repeat.
            </h1>
            <p className="mt-5 max-w-xl text-base leading-relaxed text-[#5A625D]">
              Libra brings editorial calm and precision to campus library operations. Explore
              curated academic collections, locate exact physical racks and shelves, and manage
              titles and member records cleanly in one place.
            </p>
            <div className="mt-8 flex flex-wrap items-center gap-3">
              <Link to={user ? workspacePath : '/login'}>
                <Button size="lg">
                  {user ? 'Open your workspace' : 'Sign in to Libra'}
                  <ArrowRight className="h-4 w-4" />
                </Button>
              </Link>
              <Link
                to="/about"
                className="px-2 py-2 text-sm font-medium text-[#5A625D] transition-colors hover:text-[#202622]"
              >
                About the Library
              </Link>
            </div>
            <p className="mt-4 text-xs text-[#5A625D]">
              Role-separated access for students and librarians. No public sign-up required.
            </p>
          </div>

          {/* Curated Bookstore Showcase */}
          <div className="lg:col-span-5">
            <div className="rounded-[10px] border border-[#E3E1D9] bg-white p-6 shadow-[0_1px_3px_rgba(32,38,34,0.05)]">
              <div className="flex items-center justify-between border-b border-[#E3E1D9] pb-3">
                <span className="text-[11px] font-semibold uppercase tracking-[0.08em] text-[#B68D57]">
                  Curated Collection Preview
                </span>
                <span className="font-mono text-[11px] text-[#5A625D]">7 Disciplines</span>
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
                Sign in to browse the live catalogue, filter by availability, and inspect exact
                floor, rack, and shelf coordinates.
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
              Designed for Clarity
            </p>
            <h2 className="font-editorial mt-2 text-2xl font-semibold tracking-tight text-[#202622] sm:text-3xl">
              Designed for calm, dependable campus reading and catalogue workflows.
            </h2>
          </div>

          <div className="mt-10 grid gap-6 md:grid-cols-3">
            <div className="rounded-[10px] border border-[#E3E1D9] bg-[#F7F6F2]/60 p-6">
              <div className="flex h-9 w-9 items-center justify-center rounded-lg bg-[#263F35] text-white">
                <Compass className="h-4 w-4" strokeWidth={1.75} />
              </div>
              <h3 className="mt-4 text-base font-semibold text-[#202622]">
                Physical Shelf Locator
              </h3>
              <p className="mt-2 text-sm leading-relaxed text-[#5A625D]">
                Every volume displays exact floor, rack, and shelf coordinates so students can
                walk directly to the right bay in the stacks.
              </p>
            </div>

            <div className="rounded-[10px] border border-[#E3E1D9] bg-[#F7F6F2]/60 p-6">
              <div className="flex h-9 w-9 items-center justify-center rounded-lg bg-[#263F35] text-white">
                <Search className="h-4 w-4" strokeWidth={1.75} />
              </div>
              <h3 className="mt-4 text-base font-semibold text-[#202622]">
                Catalogue Search &amp; Filtering
              </h3>
              <p className="mt-2 text-sm leading-relaxed text-[#5A625D]">
                Search across titles, authors, ISBNs, and tags with instant discipline, stock
                availability, and sort controls.
              </p>
            </div>

            <div className="rounded-[10px] border border-[#E3E1D9] bg-[#F7F6F2]/60 p-6">
              <div className="flex h-9 w-9 items-center justify-center rounded-lg bg-[#263F35] text-white">
                <Sparkles className="h-4 w-4" strokeWidth={1.75} />
              </div>
              <h3 className="mt-4 text-base font-semibold text-[#202622]">
                Curated Multi-Discipline Collection
              </h3>
              <p className="mt-2 text-sm leading-relaxed text-[#5A625D]">
                Organised reading shelves spanning Programming, Computer Science, Mathematics,
                Science, Literature, History, and Self-development.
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
              <h3 className="text-base font-semibold text-[#202622]">For Students</h3>
            </div>
            <ul className="mt-4 space-y-2.5 text-sm text-[#5A625D]">
              <li>• Browse active books across seven academic and literary disciplines.</li>
              <li>• Check live copy availability and exact floor, rack, and shelf locations.</li>
              <li>• View personal department and preferred reading categories in your workspace.</li>
            </ul>
          </div>

          <div className="rounded-[10px] border border-[#E3E1D9] bg-white p-6">
            <div className="flex items-center gap-2.5">
              <Users className="h-5 w-5 text-[#B68D57]" />
              <h3 className="text-base font-semibold text-[#202622]">For Librarians</h3>
            </div>
            <ul className="mt-4 space-y-2.5 text-sm text-[#5A625D]">
              <li>• Add new volumes, edit metadata, adjust stock safely, and soft-archive titles.</li>
              <li>• Provision student accounts and update academic profiles securely.</li>
              <li>• Monitor copy counts and category distribution across the entire collection.</li>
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
            <Link to="/about" className="font-medium text-[#202622] hover:underline">
              About Libra
            </Link>
            <Link to="/login" className="font-medium text-[#263F35] hover:underline">
              Sign in
            </Link>
          </div>
        </div>
      </footer>
    </div>
  );
}
