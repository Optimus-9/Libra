import { useCallback, useState } from 'react';
import { CheckCircle2, AlertTriangle, Info, X } from 'lucide-react';
import { ToastContext } from '@/context/contexts';
import { cn } from '@/lib/utils';

export function ToastProvider({ children }) {
  const [toasts, setToasts] = useState([]);

  const dismiss = useCallback((id) => {
    setToasts((prev) => prev.filter((item) => item.id !== id));
  }, []);

  const showToast = useCallback(
    ({ title, description, variant = 'success', duration = 4000 }) => {
      const id = `${Date.now()}-${Math.random().toString(36).slice(2, 7)}`;
      setToasts((prev) => [...prev, { id, title, description, variant }]);
      if (duration > 0) {
        window.setTimeout(() => {
          dismiss(id);
        }, duration);
      }
    },
    [dismiss]
  );

  return (
    <ToastContext.Provider value={{ showToast, dismiss }}>
      {children}
      <div
        aria-live="polite"
        className="pointer-events-none fixed bottom-4 left-4 right-4 z-50 flex flex-col gap-2 sm:left-auto sm:w-full sm:max-w-sm"
      >
        {toasts.map((t) => {
          const Icon =
            t.variant === 'destructive'
              ? AlertTriangle
              : t.variant === 'info'
                ? Info
                : CheckCircle2;
          return (
            <div
              key={t.id}
              className={cn(
                'libra-dialog-surface pointer-events-auto flex items-start gap-3 rounded-lg border bg-white p-3.5 shadow-[0_8px_24px_-6px_rgba(32,38,34,0.14)]',
                t.variant === 'destructive'
                  ? 'border-[#B42318]/30 text-[#8E1C13]'
                  : t.variant === 'info'
                    ? 'border-[#CFCBC0] text-[#202622]'
                    : 'border-[#265B43]/30 text-[#1D4734]'
              )}
            >
              <Icon className="mt-0.5 h-4 w-4 shrink-0" />
              <div className="min-w-0 flex-1 text-xs">
                <p className="font-semibold text-[#202622]">{t.title}</p>
                {t.description && (
                  <p className="mt-0.5 leading-relaxed text-[#5A625D]">{t.description}</p>
                )}
              </div>
              <button
                type="button"
                onClick={() => dismiss(t.id)}
                aria-label="Dismiss notification"
                className="rounded p-0.5 text-[#5A625D] hover:bg-[#F0EFE9] hover:text-[#202622]"
              >
                <X className="h-3.5 w-3.5" />
              </button>
            </div>
          );
        })}
      </div>
    </ToastContext.Provider>
  );
}
