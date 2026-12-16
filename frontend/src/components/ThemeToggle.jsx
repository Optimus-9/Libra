import { Moon, Sun } from 'lucide-react';
import { useTheme } from '@/hooks/useTheme';
import { cn } from '@/lib/utils';

function ThemeToggle({ compact = false, className }) {
  const { isDark, toggleTheme } = useTheme();
  const Icon = isDark ? Sun : Moon;

  return (
    <button
      type="button"
      onClick={toggleTheme}
      aria-label={isDark ? 'Switch to light theme' : 'Switch to dark theme'}
      aria-pressed={isDark}
      title={isDark ? 'Switch to light theme' : 'Switch to dark theme'}
      className={cn(
        'inline-flex h-8 items-center justify-center gap-1.5 rounded-lg border border-[#E3E1D9] bg-white px-2.5 text-xs font-medium text-[#202622] transition-colors hover:bg-[#F0EFE9] hover:border-[#CFCBC0] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#263F35] focus-visible:ring-offset-2 focus-visible:ring-offset-[#F7F6F2] cursor-pointer',
        compact && 'w-8 px-0',
        className
      )}
    >
      <Icon className="h-3.5 w-3.5 text-[#B68D57]" strokeWidth={1.75} />
      {!compact && <span className="hidden sm:inline">{isDark ? 'Light' : 'Dark'}</span>}
    </button>
  );
}

export { ThemeToggle };
