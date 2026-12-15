import { Badge } from '@/components/ui/badge';

function AvailabilityBadge({ availableCopies, totalCopies, archived }) {
  if (archived) {
    return <Badge variant="neutral">Archived</Badge>;
  }
  if (availableCopies > 0) {
    return (
      <Badge variant="success" className="tabular-nums">
        {availableCopies} of {totalCopies} available
      </Badge>
    );
  }
  return <Badge variant="warning">Out of stock</Badge>;
}

function MatchBadge({ matchType }) {
  if (!matchType) return null;
  if (matchType === 'EXACT') {
    return <Badge variant="primary">Exact match</Badge>;
  }
  if (matchType === 'PARTIAL') {
    return <Badge variant="accent">Match</Badge>;
  }
  return <Badge variant="accent">Similar match</Badge>;
}

export { AvailabilityBadge, MatchBadge };
