import { cva } from 'class-variance-authority';
import { cn } from '@/lib/utils';

const badgeVariants = cva(
  'inline-flex items-center gap-1.5 rounded-md border px-2 py-0.5 text-xs font-medium tracking-tight',
  {
    variants: {
      variant: {
        neutral: 'border-[#E3E1D9] bg-[#F0EFE9] text-[#202622]',
        primary: 'border-[#263F35]/20 bg-[#263F35]/10 text-[#263F35]',
        accent: 'border-[#B68D57]/35 bg-[#F4EDE2] text-[#7D5C31]',
        success: 'border-[#265B43]/25 bg-[#EBF3EE] text-[#265B43]',
        warning: 'border-[#9A5A13]/25 bg-[#FBF3E8] text-[#9A5A13]',
        destructive: 'border-[#B42318]/25 bg-[#FDF0EF] text-[#B42318]',
      },
    },
    defaultVariants: {
      variant: 'neutral',
    },
  }
);

function Badge({ className, variant, ...props }) {
  return <span className={cn(badgeVariants({ variant }), className)} {...props} />;
}

export { Badge };
