import { ChevronLeft, ChevronRight } from 'lucide-react';
import { Button } from '@/components/ui/button';

function Pagination({ page, size, totalItems, totalPages, onPageChange }) {
  if (totalItems === 0) {
    return null;
  }

  const start = page * size + 1;
  const end = Math.min((page + 1) * size, totalItems);

  return (
    <div className="flex flex-col items-center justify-between gap-3 border-t border-[#E3E1D9] pt-4 sm:flex-row">
      <p className="text-xs text-[#5A625D] tabular-nums">
        Showing <span className="font-medium text-[#202622]">{start}</span>–
        <span className="font-medium text-[#202622]">{end}</span> of{' '}
        <span className="font-medium text-[#202622]">{totalItems}</span>
      </p>
      <div className="flex items-center gap-2">
        <Button
          variant="outline"
          size="sm"
          disabled={page <= 0}
          onClick={() => onPageChange(page - 1)}
        >
          <ChevronLeft className="h-3.5 w-3.5" />
          Previous
        </Button>
        <span className="px-2 text-xs text-[#5A625D] tabular-nums">
          Page <span className="font-medium text-[#202622]">{page + 1}</span> of{' '}
          <span className="font-medium text-[#202622]">{Math.max(totalPages, 1)}</span>
        </span>
        <Button
          variant="outline"
          size="sm"
          disabled={page + 1 >= totalPages}
          onClick={() => onPageChange(page + 1)}
        >
          Next
          <ChevronRight className="h-3.5 w-3.5" />
        </Button>
      </div>
    </div>
  );
}

export { Pagination };
