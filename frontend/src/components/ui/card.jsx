import { cn } from '@/lib/utils';

function Card({ className, ...props }) {
  return (
    <div
      className={cn(
        'rounded-[10px] border border-[#E3E1D9] bg-white text-[#202622] shadow-[0_1px_2px_rgba(32,38,34,0.04)]',
        className
      )}
      {...props}
    />
  );
}

function CardHeader({ className, ...props }) {
  return <div className={cn('flex flex-col space-y-1.5 p-5', className)} {...props} />;
}

function CardTitle({ className, ...props }) {
  return (
    <h3
      className={cn('text-[15px] font-semibold leading-snug tracking-tight text-[#202622]', className)}
      {...props}
    />
  );
}

function CardDescription({ className, ...props }) {
  return <p className={cn('text-sm text-[#5A625D]', className)} {...props} />;
}

function CardContent({ className, ...props }) {
  return <div className={cn('p-5 pt-0', className)} {...props} />;
}

function CardFooter({ className, ...props }) {
  return <div className={cn('flex items-center p-5 pt-0', className)} {...props} />;
}

export { Card, CardHeader, CardTitle, CardDescription, CardContent, CardFooter };
