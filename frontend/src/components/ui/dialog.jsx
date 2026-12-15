import { useEffect } from 'react';
import { X } from 'lucide-react';
import { cn } from '@/lib/utils';

function Dialog({ open, onClose, title, description, children, maxWidth = 'max-w-lg' }) {
  useEffect(() => {
    if (!open) return undefined;
    const handleKey = (e) => {
      if (e.key === 'Escape') {
        onClose?.();
      }
    };
    window.addEventListener('keydown', handleKey);
    return () => window.removeEventListener('keydown', handleKey);
  }, [open, onClose]);

  if (!open) {
    return null;
  }

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-[#202622]/40 p-4"
      role="dialog"
      aria-modal="true"
      aria-labelledby="libra-dialog-title"
      onClick={(e) => {
        if (e.target === e.currentTarget) {
          onClose?.();
        }
      }}
    >
      <div
        className={cn(
          'max-h-[90vh] w-full overflow-y-auto rounded-[10px] border border-[#E3E1D9] bg-white p-6 text-[#202622] shadow-[0_12px_32px_-8px_rgba(32,38,34,0.16)]',
          maxWidth
        )}
      >
        <div className="flex items-start justify-between gap-4 border-b border-[#E3E1D9] pb-3.5">
          <div>
            <h2 id="libra-dialog-title" className="text-base font-semibold text-[#202622]">
              {title}
            </h2>
            {description && (
              <p className="mt-1 text-xs leading-relaxed text-[#5A625D]">{description}</p>
            )}
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close dialog"
            className="rounded-md p-1 text-[#5A625D] transition-colors hover:bg-[#F0EFE9] hover:text-[#202622] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#263F35]"
          >
            <X className="h-4 w-4" />
          </button>
        </div>
        <div className="mt-4">{children}</div>
      </div>
    </div>
  );
}

export { Dialog };
