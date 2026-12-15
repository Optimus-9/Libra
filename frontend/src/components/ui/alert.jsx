import { cn } from '@/lib/utils';

const alertVariants = {
  neutral: 'border-[#E3E1D9] bg-white text-[#202622]',
  warning: 'border-[#9A5A13]/25 bg-[#FBF3E8] text-[#7A450C]',
  destructive: 'border-[#B42318]/25 bg-[#FDF0EF] text-[#8E1C13]',
  success: 'border-[#265B43]/25 bg-[#EBF3EE] text-[#1D4734]',
};

function Alert({ className, variant = 'neutral', ...props }) {
  return (
    <div
      role="status"
      className={cn(
        'relative w-full rounded-lg border px-4 py-3 text-sm',
        alertVariants[variant] ?? alertVariants.neutral,
        className
      )}
      {...props}
    />
  );
}

function AlertTitle({ className, ...props }) {
  return <h4 className={cn('font-semibold leading-snug', className)} {...props} />;
}

function AlertDescription({ className, ...props }) {
  return <div className={cn('mt-1 text-sm leading-relaxed opacity-90', className)} {...props} />;
}

export { Alert, AlertTitle, AlertDescription };
