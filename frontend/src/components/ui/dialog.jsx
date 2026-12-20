import { useEffect, useRef } from 'react';
import { X } from 'lucide-react';
import { cn } from '@/lib/utils';

const FOCUSABLE_SELECTOR =
  'button:not([disabled]), [href], input:not([disabled]), select:not([disabled]), textarea:not([disabled]), [tabindex]:not([tabindex="-1"])';

function Dialog({ open, onClose, title, description, children, maxWidth = 'max-w-lg' }) {
  const panelRef = useRef(null);
  const previousFocusRef = useRef(null);
  const onCloseRef = useRef(onClose);

  useEffect(() => {
    onCloseRef.current = onClose;
  }, [onClose]);

  useEffect(() => {
    if (!open) return undefined;
    previousFocusRef.current =
      document.activeElement instanceof HTMLElement ? document.activeElement : null;

    const focusTimer = window.setTimeout(() => {
      const panel = panelRef.current;
      if (!panel) return;
      if (panel.contains(document.activeElement)) return;
      const firstInput = panel.querySelector(
        'input:not([disabled]), select:not([disabled]), textarea:not([disabled])'
      );
      const firstFocusable = firstInput || panel.querySelector(FOCUSABLE_SELECTOR);
      firstFocusable?.focus();
    }, 10);

    const handleKey = (e) => {
      if (e.key === 'Escape') {
        e.preventDefault();
        onCloseRef.current?.();
        return;
      }
      if (e.key === 'Tab' && panelRef.current) {
        const focusables = Array.from(panelRef.current.querySelectorAll(FOCUSABLE_SELECTOR)).filter(
          (el) => el.offsetParent !== null
        );
        if (focusables.length === 0) return;
        const first = focusables[0];
        const last = focusables[focusables.length - 1];
        if (e.shiftKey && document.activeElement === first) {
          e.preventDefault();
          last.focus();
        } else if (!e.shiftKey && document.activeElement === last) {
          e.preventDefault();
          first.focus();
        }
      }
    };

    window.addEventListener('keydown', handleKey);
    return () => {
      window.clearTimeout(focusTimer);
      window.removeEventListener('keydown', handleKey);
      const previousFocus = previousFocusRef.current;
      if (previousFocus && previousFocus.isConnected && typeof previousFocus.focus === 'function') {
        previousFocus.focus();
      }
    };
  }, [open]);

  if (!open) {
    return null;
  }

  return (
    <div
      className="libra-backdrop fixed inset-0 z-50 flex items-center justify-center bg-[#202622]/45 p-4"
      role="dialog"
      aria-modal="true"
      aria-labelledby="libra-dialog-title"
      aria-describedby={description ? 'libra-dialog-desc' : undefined}
      onClick={(e) => {
        if (e.target === e.currentTarget) {
          onClose?.();
        }
      }}
    >
      <div
        ref={panelRef}
        className={cn(
          'libra-dialog-surface max-h-[90vh] w-full overflow-y-auto rounded-[10px] border border-[#E3E1D9] bg-white p-6 text-[#202622] shadow-[0_12px_32px_-8px_rgba(32,38,34,0.18)]',
          maxWidth
        )}
      >
        <div className="flex items-start justify-between gap-4 border-b border-[#E3E1D9] pb-3.5">
          <div>
            <h2 id="libra-dialog-title" className="text-base font-semibold text-[#202622]">
              {title}
            </h2>
            {description && (
              <p id="libra-dialog-desc" className="mt-1 text-xs leading-relaxed text-[#5A625D]">
                {description}
              </p>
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
