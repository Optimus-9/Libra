import { cn } from '@/lib/utils';

function Select({ className, children, ...props }) {
  return (
    <select
      className={cn(
        'libra-input-surface flex h-9 w-full rounded-lg border border-[#C4C0B5] bg-white px-3 py-1.5 text-sm text-[#202622] transition-colors focus-visible:outline-none focus-visible:border-[#263F35] focus-visible:ring-2 focus-visible:ring-[#263F35]/20 disabled:cursor-not-allowed disabled:bg-[#F0EFE9] disabled:opacity-70',
        className
      )}
      {...props}
    >
      {children}
    </select>
  );
}

export { Select };
