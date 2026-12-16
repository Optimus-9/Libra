import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { BookCheck, BookOpenCheck, Check, Library, Target, TrendingUp } from 'lucide-react';
import {
  fetchBookCategories,
  fetchReadingInsights,
  normalizeApiError,
  updateMyPreferences,
} from '@/api/client';
import { useAuth } from '@/hooks/useAuth';
import { useToast } from '@/hooks/useToast';
import { AppShell } from '@/components/AppShell';
import { CategoryDemandChart } from '@/components/AnalyticsCharts';
import { EmptyState, ErrorState } from '@/components/EmptyState';
import { PageHeader } from '@/components/PageHeader';
import { StatCard } from '@/components/StatCard';
import { Alert, AlertDescription } from '@/components/ui/alert';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Skeleton } from '@/components/ui/skeleton';
import { cn } from '@/lib/utils';

export default function ReadingInsightsPage() {
  const { refreshUser } = useAuth();
  const { showToast } = useToast();

  const [insights, setInsights] = useState({
    year: new Date().getFullYear(),
    completedThisYear: 0,
    totalCompletedLoans: 0,
    activeLoans: 0,
    readingGoal: 12,
    goalProgressPercent: 0,
    preferredCategories: [],
    categoryCounts: [],
  });
  const [availableCategories, setAvailableCategories] = useState([]);
  const [goalInput, setGoalInput] = useState('12');
  const [selectedCategories, setSelectedCategories] = useState([]);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [saveError, setSaveError] = useState('');
  const [error, setError] = useState('');
  const [reloadKey, setReloadKey] = useState(0);

  useEffect(() => {
    const controller = new AbortController();
    Promise.all([
      fetchReadingInsights(controller.signal),
      fetchBookCategories(controller.signal),
    ])
      .then(([data, cats]) => {
        if (controller.signal.aborted) return;
        setError('');
        if (data) {
          setInsights(data);
          setGoalInput(String(data.readingGoal ?? 12));
          setSelectedCategories(data.preferredCategories || []);
        }
        setAvailableCategories(cats || []);
        setLoading(false);
      })
      .catch((err) => {
        const parsed = normalizeApiError(err, 'Could not load reading insights.');
        if (!parsed.cancelled && !controller.signal.aborted) {
          setError(parsed.message);
          setLoading(false);
        }
      });
    return () => controller.abort();
  }, [reloadKey]);

  function toggleCategory(cat) {
    setSaveError('');
    setSelectedCategories((prev) => {
      if (prev.includes(cat)) {
        return prev.filter((item) => item !== cat);
      }
      if (prev.length >= 10) {
        setSaveError('You can select up to 10 preferred subjects.');
        return prev;
      }
      return [...prev, cat];
    });
  }

  async function handleSavePreferences(e) {
    e.preventDefault();
    const numericGoal = Number.parseInt(goalInput, 10);
    if (!Number.isInteger(numericGoal) || numericGoal < 1 || numericGoal > 100) {
      setSaveError('Annual loan completion goal must be a whole number between 1 and 100.');
      return;
    }

    setSaving(true);
    setSaveError('');
    try {
      await updateMyPreferences({
        readingGoal: numericGoal,
        preferredCategories: selectedCategories,
      });
      await refreshUser();
      showToast({
        title: 'Preferences updated',
        description: `Saved goal (${numericGoal} completed loans) and ${selectedCategories.length} preferred subject(s).`,
      });
      setLoading(true);
      setReloadKey((k) => k + 1);
    } catch (err) {
      setSaveError(normalizeApiError(err, 'Could not update reading preferences.').message);
    } finally {
      setSaving(false);
    }
  }

  return (
    <AppShell>
      <div className="space-y-8">
        <PageHeader
          eyebrow="Circulation Insights"
          title="Reading Insights &amp; Loan Goals"
          description="Monitor your completed loans for the current calendar year, subject distribution, and recommendation preferences."
          actions={
            <Link to="/app/books">
              <Button variant="outline">
                <Library className="h-4 w-4" />
                Browse Catalogue
              </Button>
            </Link>
          }
        />

        {error ? (
          <ErrorState
            message={error}
            onRetry={() => {
              setError('');
              setLoading(true);
              setReloadKey((k) => k + 1);
            }}
          />
        ) : (
          <>
            <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
              <StatCard
                label={`Completed Loans (${insights.year})`}
                value={loading ? '—' : insights.completedThisYear}
                caption="Returned loans in library calendar year"
                icon={BookOpenCheck}
              />
              <StatCard
                label="Goal Progress"
                value={loading ? '—' : `${insights.goalProgressPercent}%`}
                caption={`${insights.completedThisYear} of ${insights.readingGoal} target completed loans`}
                icon={Target}
              />
              <StatCard
                label="Active Loans"
                value={loading ? '—' : insights.activeLoans}
                caption="Currently checked out volumes"
                icon={BookCheck}
              />
              <StatCard
                label="All-Time Completed"
                value={loading ? '—' : insights.totalCompletedLoans}
                caption={`${insights.preferredCategories.length} preferred subject(s)`}
                icon={TrendingUp}
              />
            </div>

            <div className="grid gap-6 lg:grid-cols-2">
              {/* Annual Goal Progress & Preferences */}
              <Card>
                <CardHeader>
                  <CardTitle>{insights.year} Completed Loan Goal</CardTitle>
                  <CardDescription>
                    Track annual borrowing returns. Note: completed loans record returned volumes
                    rather than self-reported reading completion.
                  </CardDescription>
                </CardHeader>
                <CardContent className="space-y-6">
                  {loading ? (
                    <Skeleton className="h-36 w-full" />
                  ) : (
                    <>
                      <div className="space-y-2 rounded-lg border border-[#E3E1D9] bg-[#F7F6F2] p-4">
                        <div className="flex items-center justify-between text-xs">
                          <span className="font-medium text-[#202622]">
                            Annual Progress ({insights.completedThisYear} / {insights.readingGoal}{' '}
                            completed loans)
                          </span>
                          <span className="font-mono font-semibold text-[#263F35] tabular-nums">
                            {insights.goalProgressPercent}%
                          </span>
                        </div>
                        <div
                          role="progressbar"
                          aria-valuenow={insights.goalProgressPercent}
                          aria-valuemin={0}
                          aria-valuemax={100}
                          aria-label="Annual completed loan goal progress"
                          className="h-2.5 w-full overflow-hidden rounded-full bg-[#E3E1D9]"
                        >
                          <div
                            className="h-full bg-[#263F35] transition-all"
                            style={{ width: `${insights.goalProgressPercent}%` }}
                          />
                        </div>
                      </div>

                      <form onSubmit={handleSavePreferences} className="space-y-4">
                        {saveError && (
                          <Alert variant="destructive">
                            <AlertDescription>{saveError}</AlertDescription>
                          </Alert>
                        )}

                        <div className="space-y-1.5">
                          <Label htmlFor="reading-goal">
                            Annual Completed-Loan Target (1–100)
                          </Label>
                          <Input
                            id="reading-goal"
                            type="number"
                            min={1}
                            max={100}
                            step={1}
                            value={goalInput}
                            onChange={(e) => setGoalInput(e.target.value)}
                            required
                            className="max-w-[160px] font-mono tabular-nums"
                          />
                        </div>

                        <div className="space-y-2">
                          <Label>Preferred Subjects (Used for Personalized Recommendations)</Label>
                          <div className="flex flex-wrap gap-2">
                            {availableCategories.map((cat) => {
                              const active = selectedCategories.includes(cat);
                              return (
                                <button
                                  key={cat}
                                  type="button"
                                  onClick={() => toggleCategory(cat)}
                                  aria-pressed={active}
                                  className={cn(
                                    'inline-flex items-center gap-1.5 rounded-md border px-3 py-1.5 text-xs font-medium transition-colors',
                                    active
                                      ? 'border-[#263F35] bg-[#263F35] text-white'
                                      : 'border-[#E3E1D9] bg-white text-[#5A625D] hover:border-[#263F35] hover:text-[#202622]'
                                  )}
                                >
                                  {active && <Check className="h-3 w-3" />}
                                  {cat}
                                </button>
                              );
                            })}
                          </div>
                        </div>

                        <div className="flex justify-end border-t border-[#E3E1D9] pt-4">
                          <Button type="submit" disabled={saving}>
                            {saving ? 'Saving...' : 'Save Preferences'}
                          </Button>
                        </div>
                      </form>
                    </>
                  )}
                </CardContent>
              </Card>

              {/* Category Breakdown */}
              <Card>
                <CardHeader>
                  <CardTitle>Your Borrowing by Subject</CardTitle>
                  <CardDescription>
                    Distribution across your active and historical loans (including archived
                    reference titles).
                  </CardDescription>
                </CardHeader>
                <CardContent className="space-y-4">
                  {loading ? (
                    <Skeleton className="h-64 w-full sm:h-72" />
                  ) : insights.categoryCounts.length === 0 ? (
                    <EmptyState
                      title="No borrowing history recorded yet"
                      description="Once you borrow and return books from the catalogue, your subject frequency breakdown appears here."
                    />
                  ) : (
                    <>
                      <CategoryDemandChart data={insights.categoryCounts} />
                      <div className="flex flex-wrap gap-2 border-t border-[#E3E1D9] pt-3">
                        {insights.categoryCounts.map((item) => (
                          <Badge key={item.category} variant="neutral" className="tabular-nums">
                            {item.category}: {item.count}{' '}
                            {item.count === 1 ? 'loan' : 'loans'}
                          </Badge>
                        ))}
                      </div>
                    </>
                  )}
                </CardContent>
              </Card>
            </div>
          </>
        )}
      </div>
    </AppShell>
  );
}
