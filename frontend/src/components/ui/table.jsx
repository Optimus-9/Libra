import { cn } from '@/lib/utils';

function Table({ className, ...props }) {
  return (
    <div className="w-full overflow-x-auto rounded-[10px] border border-[#E3E1D9] bg-white shadow-[0_1px_2px_rgba(32,38,34,0.04)]">
      <table className={cn('w-full border-collapse text-left text-sm', className)} {...props} />
    </div>
  );
}

function TableHeader({ className, ...props }) {
  return <thead className={cn('border-b border-[#E3E1D9] bg-[#F0EFE9]/70', className)} {...props} />;
}

function TableBody({ className, ...props }) {
  return <tbody className={cn('divide-y divide-[#E3E1D9]', className)} {...props} />;
}

function TableRow({ className, ...props }) {
  return (
    <tr
      className={cn('transition-colors hover:bg-[#F7F6F2]/70', className)}
      {...props}
    />
  );
}

function TableHead({ className, ...props }) {
  return (
    <th
      className={cn(
        'px-4 py-3 text-[11px] font-semibold uppercase tracking-[0.05em] text-[#5A625D]',
        className
      )}
      {...props}
    />
  );
}

function TableCell({ className, ...props }) {
  return <td className={cn('px-4 py-3 align-middle text-[13px] text-[#202622]', className)} {...props} />;
}

export { Table, TableHeader, TableBody, TableRow, TableHead, TableCell };
