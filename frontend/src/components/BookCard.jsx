import { Link } from 'react-router-dom';
import { MapPin } from 'lucide-react';
import { BookCover } from '@/components/BookCover';
import { AvailabilityBadge, MatchBadge } from '@/components/StatusBadge';

function BookCard({ book, matchType, backSearch = '' }) {
  const hasLocation = Boolean(book.floor?.trim() && book.rack?.trim() && book.shelf?.trim());

  return (
    <Link
      to={`/app/books/${book.id}`}
      state={backSearch ? { backSearch } : undefined}
      className="group flex flex-col overflow-hidden rounded-[10px] border border-[#E3E1D9] bg-white p-4 shadow-[0_1px_2px_rgba(32,38,34,0.04)] transition-colors hover:border-[#CFCBC0] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#263F35]"
    >
      <div className="mx-auto w-full max-w-[172px]">
        <BookCover
          title={book.title}
          author={book.author}
          category={book.category}
          coverUrl={book.coverUrl}
        />
      </div>

      <div className="mt-4 flex flex-1 flex-col">
        <div className="flex flex-wrap items-center gap-1.5">
          <span className="text-[11px] font-semibold uppercase tracking-[0.05em] text-[#B68D57]">
            {book.category}
          </span>
          <MatchBadge matchType={matchType} />
        </div>

        <h3 className="font-editorial mt-1.5 line-clamp-2 text-[16px] font-semibold leading-snug text-[#202622] group-hover:text-[#263F35]">
          {book.title}
        </h3>
        <p className="mt-1 truncate text-xs text-[#5A625D]">{book.author}</p>

        <div className="mt-auto space-y-2 pt-3.5">
          <div className="flex items-center gap-1.5 font-mono text-[11px] text-[#5A625D]">
            <MapPin className="h-3.5 w-3.5 shrink-0 text-[#B68D57]" />
            <span className="truncate">
              {hasLocation
                ? `Floor ${book.floor} · ${book.rack} · ${book.shelf}`
                : 'Location unassigned'}
            </span>
          </div>
          <AvailabilityBadge
            availableCopies={book.availableCopies}
            totalCopies={book.totalCopies}
            archived={book.archived}
          />
        </div>
      </div>
    </Link>
  );
}

export { BookCard };
