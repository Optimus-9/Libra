import { cn } from '@/lib/utils';

function Input({ className, type = 'text', ...props }) {
  return (
    <input
      type={type}
      className={cn(
        'libra-input-surface flex h-9 w-full rounded-lg border border-[#C4C0B5] bg-white px-3 py-1.5 text-sm text-[#202622] placeholder:text-[#7E8580] transition-colors focus-visible:outline-none focus-visible:border-[#263F35] focus-visible:ring-2 focus-visible:ring-[#263F35]/20 disabled:cursor-not-allowed disabled:bg-[#F0EFE9] disabled:opacity-70',
        className
      )}
      {...props}
    />
  );
}

export { Input };
