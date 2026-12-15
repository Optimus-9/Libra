function PageHeader({ eyebrow, title, description, actions }) {
  return (
    <div className="flex flex-col gap-3 border-b border-[#E3E1D9] pb-5 sm:flex-row sm:items-end sm:justify-between">
      <div>
        {eyebrow && (
          <p className="text-[11px] font-semibold uppercase tracking-[0.08em] text-[#B68D57]">
            {eyebrow}
          </p>
        )}
        <h1 className="font-editorial mt-1 text-2xl font-semibold tracking-tight text-[#202622] sm:text-[28px]">
          {title}
        </h1>
        {description && (
          <p className="mt-1.5 max-w-2xl text-sm leading-relaxed text-[#5A625D]">
            {description}
          </p>
        )}
      </div>
      {actions && <div className="flex shrink-0 flex-wrap items-center gap-2">{actions}</div>}
    </div>
  );
}

export { PageHeader };
