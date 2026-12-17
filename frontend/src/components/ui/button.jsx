import { cva } from 'class-variance-authority';
import { cn } from '@/lib/utils';

const buttonVariants = cva(
  'inline-flex items-center justify-center gap-2 whitespace-nowrap rounded-lg text-sm font-medium transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#263F35] focus-visible:ring-offset-2 focus-visible:ring-offset-[#F7F6F2] disabled:pointer-events-none disabled:opacity-50 cursor-pointer',
  {
    variants: {
      variant: {
        default: 'bg-[#263F35] text-white hover:bg-[#1D3129]',
        outline:
          'border border-[#CFCBC0] bg-white text-[#202622] hover:bg-[#F0EFE9] hover:border-[#CFCBC0]',
        secondary: 'bg-[#F0EFE9] text-[#202622] hover:bg-[#E3E1D9]',
        ghost: 'text-[#202622] hover:bg-[#F0EFE9]',
        destructive: 'bg-[#B42318] text-white hover:bg-[#931C13]',
      },
      size: {
        default: 'h-9 px-4 py-2',
        sm: 'h-8 px-3 text-xs',
        lg: 'h-10 px-5 text-sm',
        icon: 'h-9 w-9',
      },
    },
    defaultVariants: {
      variant: 'default',
      size: 'default',
    },
  }
);

function Button({ className, variant, size, type = 'button', ...props }) {
  return (
    <button
      type={type}
      className={cn(buttonVariants({ variant, size, className }))}
      {...props}
    />
  );
}

export { Button };
