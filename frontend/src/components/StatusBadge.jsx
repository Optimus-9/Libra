import { Archive, BookmarkCheck, Check, Clock, AlertTriangle } from 'lucide-react';
import { Badge } from '@/components/ui/badge';
import { formatCurrencyPaise } from '@/lib/formatters';

function AvailabilityBadge({ availableCopies, totalCopies, archived }) {
  if (archived) {
    return (
      <Badge variant="neutral">
        <Archive className="h-3 w-3" />
        Archived
      </Badge>
    );
  }
  if (availableCopies > 0) {
    return (
      <Badge variant="success" className="tabular-nums">
        <Check className="h-3 w-3" />
        {availableCopies} of {totalCopies} available
      </Badge>
    );
  }
  return (
    <Badge variant="warning">
      <Clock className="h-3 w-3" />
      No copies available
    </Badge>
  );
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

function LoanStatusBadge({ loan }) {
  if (!loan) return null;
  if (loan.status === 'RETURNED') {
    return <Badge variant="neutral">Returned</Badge>;
  }
  if (loan.overdue) {
    return (
      <Badge variant="destructive" className="tabular-nums">
        <AlertTriangle className="h-3 w-3" />
        Overdue · {loan.overdueDays}d
      </Badge>
    );
  }
  if (loan.dueSoon) {
    return (
      <Badge variant="warning">
        <Clock className="h-3 w-3" />
        Due soon
      </Badge>
    );
  }
  return (
    <Badge variant="success">
      <Check className="h-3 w-3" />
      Active
    </Badge>
  );
}

function FineStatusBadge({ loan }) {
  if (!loan) return null;
  if (loan.finePaise <= 0) {
    return <span className="text-xs text-[#7E8580] tabular-nums">₹0</span>;
  }
  if (loan.status === 'ACTIVE') {
    return (
      <Badge variant="destructive" className="tabular-nums">
        {formatCurrencyPaise(loan.finePaise)} accruing
      </Badge>
    );
  }
  if (loan.fineSettled) {
    return (
      <Badge variant="success" className="tabular-nums">
        {formatCurrencyPaise(loan.finePaise)} settled
      </Badge>
    );
  }
  return (
    <Badge variant="warning" className="tabular-nums">
      {formatCurrencyPaise(loan.finePaise)} unsettled
    </Badge>
  );
}

function ReservationStatusBadge({ status, waitingPosition }) {
  if (!status) return null;
  if (status === 'READY') {
    return (
      <Badge variant="success">
        <BookmarkCheck className="h-3 w-3" />
        Ready to collect
      </Badge>
    );
  }
  if (status === 'WAITING') {
    return (
      <Badge variant="warning" className="tabular-nums">
        <Clock className="h-3 w-3" />
        {waitingPosition ? `Waiting · #${waitingPosition}` : 'Waiting'}
      </Badge>
    );
  }
  if (status === 'FULFILLED') {
    return <Badge variant="primary">Collected</Badge>;
  }
  if (status === 'EXPIRED') {
    return <Badge variant="destructive">Expired</Badge>;
  }
  return <Badge variant="neutral">Cancelled</Badge>;
}

export { AvailabilityBadge, FineStatusBadge, LoanStatusBadge, MatchBadge, ReservationStatusBadge };
