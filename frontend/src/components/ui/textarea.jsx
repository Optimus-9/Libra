import { cn } from '@/lib/utils';

function Textarea({ className, ...props }) {
  return (
    <textarea
      className={cn(
        'libra-input-surface flex min-h-[84px] w-full rounded-lg border border-[#C4C0B5] bg-white px-3 py-2 text-sm text-[#202622] placeholder:text-[#7E8580] transition-colors focus-visible:outline-none focus-visible:border-[#263F35] focus-visible:ring-2 focus-visible:ring-[#263F35]/20 disabled:cursor-not-allowed disabled:bg-[#F0EFE9] disabled:opacity-70',
        className
      )}
      {...props}
    />
  );
}

export { Textarea };
