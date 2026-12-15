import { cn } from '@/lib/utils';

function Label({ className, ...props }) {
  return (
    <label
      className={cn('block text-xs font-medium text-[#202622]', className)}
      {...props}
    />
  );
}

export { Label };
