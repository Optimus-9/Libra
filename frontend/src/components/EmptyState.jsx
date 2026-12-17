import { BookOpen, AlertTriangle, RefreshCw } from 'lucide-react';
import { Button } from '@/components/ui/button';

function EmptyState({ icon, title, description, actionLabel, onAction }) {
  const Icon = icon || BookOpen;
  return (
    <div className="flex flex-col items-center justify-center rounded-[10px] border border-dashed border-[#CFCBC0] bg-white/70 px-6 py-12 text-center">
      <div className="flex h-11 w-11 items-center justify-center rounded-lg bg-[#F0EFE9] text-[#263F35]">
        <Icon className="h-5 w-5" strokeWidth={1.75} />
      </div>
      <h3 className="mt-4 text-sm font-semibold text-[#202622]">{title}</h3>
      <p className="mt-1.5 max-w-md text-xs leading-relaxed text-[#5A625D]">{description}</p>
      {actionLabel && onAction && (
        <Button variant="outline" size="sm" className="mt-4" onClick={onAction}>
          {actionLabel}
        </Button>
      )}
    </div>
  );
}

function ErrorState({ title = 'Unable to load data', message, onRetry }) {
  return (
    <div
      role="alert"
      className="flex flex-col items-center justify-center rounded-[10px] border border-[#B42318]/25 bg-[#FDF0EF] px-6 py-10 text-center"
    >
      <div className="flex h-10 w-10 items-center justify-center rounded-lg border border-[#B42318]/25 bg-white text-[#B42318]">
        <AlertTriangle className="h-5 w-5" strokeWidth={1.75} />
      </div>
      <h3 className="mt-3 text-sm font-semibold text-[#8E1C13]">{title}</h3>
      <p className="mt-1 max-w-md text-xs leading-relaxed text-[#8E1C13]/90">{message}</p>
      {onRetry && (
        <Button variant="outline" size="sm" className="mt-4" onClick={onRetry}>
          <RefreshCw className="h-3.5 w-3.5" />
          Retry
        </Button>
      )}
    </div>
  );
}

export { EmptyState, ErrorState };
