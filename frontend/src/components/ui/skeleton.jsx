import { cn } from '@/lib/utils';

function Skeleton({ className, ...props }) {
  return (
    <div
      className={cn('animate-pulse rounded-md bg-[#E3E1D9]/70', className)}
      {...props}
    />
  );
}

export { Skeleton };
