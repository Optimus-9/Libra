import { useState } from 'react';
import { BookOpen } from 'lucide-react';
import { cn } from '@/lib/utils';

const CATEGORY_PALETTES = {
  Programming: { bg: '#263F35', spine: '#1B2E26', accent: '#B68D57', text: '#F7F6F2' },
  'Computer Science': { bg: '#2B3A42', spine: '#1E292F', accent: '#C49F6B', text: '#F7F6F2' },
  Mathematics: { bg: '#3E3A32', spine: '#2D2923', accent: '#C8A36E', text: '#F7F6F2' },
  Science: { bg: '#2F463D', spine: '#21332C', accent: '#B68D57', text: '#F7F6F2' },
  Literature: { bg: '#4A312C', spine: '#36231F', accent: '#D0AE7A', text: '#F7F6F2' },
  History: { bg: '#4D3E2D', spine: '#382C1F', accent: '#D1B180', text: '#F7F6F2' },
  'Self-development': { bg: '#354037', spine: '#252E27', accent: '#C59E68', text: '#F7F6F2' },
};

const DEFAULT_PALETTE = { bg: '#263F35', spine: '#1B2E26', accent: '#B68D57', text: '#F7F6F2' };

function BookCover({ title, author, category, coverUrl, size = 'md', className }) {
  const [failedUrl, setFailedUrl] = useState(null);
  const [loadedUrl, setLoadedUrl] = useState(null);
  const showImage = Boolean(coverUrl) && failedUrl !== coverUrl;
  const isImageReady = showImage && loadedUrl === coverUrl;
  const palette = CATEGORY_PALETTES[category] || DEFAULT_PALETTE;

  const sizeClasses =
    size === 'lg'
      ? 'w-44 sm:w-52 aspect-[2/3] p-5'
      : size === 'sm'
        ? 'w-12 aspect-[2/3] p-1.5'
        : 'w-full aspect-[2/3] p-4';

  const overlayImage = showImage ? (
    <>
      <img
        src={coverUrl}
        alt={`Cover of ${title}`}
        loading="lazy"
        onLoad={(e) => {
          const { naturalWidth, naturalHeight } = e.currentTarget;
          if (naturalWidth < 10 || naturalHeight < 10) {
            setFailedUrl(coverUrl);
          } else {
            setLoadedUrl(coverUrl);
          }
        }}
        onError={() => setFailedUrl(coverUrl)}
        className={cn(
          'absolute inset-0 h-full w-full object-cover transition-opacity duration-200',
          isImageReady ? 'opacity-100' : 'opacity-0'
        )}
      />
      {isImageReady && (
        <div className="pointer-events-none absolute inset-y-0 left-0 w-1.5 bg-black/15" />
      )}
    </>
  ) : null;

  if (size === 'sm') {
    return (
      <div
        style={{ backgroundColor: palette.bg, color: palette.text }}
        className={cn(
          'relative flex shrink-0 items-center justify-center overflow-hidden rounded-md border border-black/10',
          sizeClasses,
          className
        )}
      >
        <div
          style={{ backgroundColor: palette.spine }}
          className="absolute inset-y-0 left-0 w-1.5"
        />
        <BookOpen className="h-4 w-4 opacity-80" strokeWidth={1.6} />
        {overlayImage}
      </div>
    );
  }

  return (
    <div
      style={{ backgroundColor: palette.bg, color: palette.text }}
      className={cn(
        'relative flex flex-col justify-between overflow-hidden rounded-lg border border-black/10 shadow-[0_2px_8px_rgba(32,38,34,0.1)]',
        sizeClasses,
        className
      )}
    >
      <div
        style={{ backgroundColor: palette.spine }}
        className="absolute inset-y-0 left-0 w-2.5"
      />
      <div
        style={{ backgroundColor: palette.accent }}
        className="ml-2 h-0.5 w-8 opacity-90"
      />
      <div className="ml-2 flex flex-1 flex-col justify-center py-2">
        <p
          style={{ color: palette.accent }}
          className="text-[10px] font-semibold uppercase tracking-[0.08em]"
        >
          {category || 'Library Volume'}
        </p>
        <p
          className={cn(
            'font-editorial mt-1.5 font-semibold leading-snug tracking-tight',
            size === 'lg' ? 'text-lg line-clamp-4' : 'text-[15px] line-clamp-3'
          )}
        >
          {title}
        </p>
      </div>
      <div className="ml-2 border-t border-white/15 pt-2">
        <p className="truncate text-[11px] opacity-85">{author}</p>
      </div>
      {overlayImage}
    </div>
  );
}

export { BookCover };
