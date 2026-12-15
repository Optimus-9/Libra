import { cn } from '@/lib/utils';

function StatCard({ label, value, caption, icon, className }) {
  const Icon = icon;
  return (
    <div
      className={cn(
        'rounded-[10px] border border-[#E3E1D9] bg-white p-5 shadow-[0_1px_2px_rgba(32,38,34,0.04)]',
        className
      )}
    >
      <div className="flex items-center justify-between gap-2">
        <span className="text-[11px] font-semibold uppercase tracking-[0.06em] text-[#5A625D]">
          {label}
        </span>
        {Icon && (
          <div className="flex h-7 w-7 items-center justify-center rounded-md bg-[#F0EFE9] text-[#263F35]">
            <Icon className="h-4 w-4" strokeWidth={1.75} />
          </div>
        )}
      </div>
      <p className="mt-2.5 text-2xl font-semibold tracking-tight text-[#202622] tabular-nums">
        {value}
      </p>
      {caption && <p className="mt-1 text-xs text-[#5A625D]">{caption}</p>}
    </div>
  );
}

export { StatCard };
