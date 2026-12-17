import { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { ArrowRight, CheckCircle2, Edit3, Eye, EyeOff, Search, UserPlus, X } from 'lucide-react';
import {
  createStudent,
  fetchStudents,
  normalizeApiError,
  updateStudentProfile,
} from '@/api/client';
import { useToast } from '@/hooks/useToast';
import { AppShell } from '@/components/AppShell';
import { EmptyState, ErrorState } from '@/components/EmptyState';
import { PageHeader } from '@/components/PageHeader';
import { Pagination } from '@/components/Pagination';
import { Alert, AlertDescription } from '@/components/ui/alert';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Dialog } from '@/components/ui/dialog';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Skeleton } from '@/components/ui/skeleton';
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from '@/components/ui/table';

const PAGE_SIZE = 12;

const EMPTY_CREATE = {
  name: '',
  email: '',
  password: '',
  department: '',
  studentCode: '',
  preferredCategoriesText: '',
};

export default function AdminStudentsPage() {
  const { showToast } = useToast();
  const [searchParams, setSearchParams] = useSearchParams();

  const [queryInput, setQueryInput] = useState('');
  const [debouncedQuery, setDebouncedQuery] = useState('');
  const [page, setPage] = useState(0);

  const [pageData, setPageData] = useState({
    items: [],
    page: 0,
    size: PAGE_SIZE,
    totalItems: 0,
    totalPages: 0,
  });
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [reloadKey, setReloadKey] = useState(0);

  const [createOpen, setCreateOpen] = useState(false);
  const [createValues, setCreateValues] = useState(EMPTY_CREATE);
  const [showCreatePassword, setShowCreatePassword] = useState(false);
  const [createError, setCreateError] = useState('');
  const [createFieldErrors, setCreateFieldErrors] = useState({});
  const [createdBanner, setCreatedBanner] = useState(null);

  const [editDialog, setEditDialog] = useState({ open: false, student: null });
  const [editValues, setEditValues] = useState({
    name: '',
    department: '',
    preferredCategoriesText: '',
  });
  const [editError, setEditError] = useState('');
  const [editFieldErrors, setEditFieldErrors] = useState({});
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    if (searchParams.get('action') === 'create') {
      const timer = window.setTimeout(() => {
        setCreateValues(EMPTY_CREATE);
        setCreateError('');
        setCreateFieldErrors({});
        setShowCreatePassword(false);
        setCreateOpen(true);
        const next = new URLSearchParams(searchParams);
        next.delete('action');
        setSearchParams(next, { replace: true });
      }, 0);
      return () => window.clearTimeout(timer);
    }
    return undefined;
  }, [searchParams, setSearchParams]);

  useEffect(() => {
    const t = window.setTimeout(() => {
      setDebouncedQuery(queryInput);
      setPage(0);
    }, 300);
    return () => window.clearTimeout(t);
  }, [queryInput]);

  useEffect(() => {
    const controller = new AbortController();
    fetchStudents({ q: debouncedQuery, page, size: PAGE_SIZE }, controller.signal)
      .then((data) => {
        if (!controller.signal.aborted) {
          setError('');
          setPageData(data);
          setLoading(false);
        }
      })
      .catch((err) => {
        const parsed = normalizeApiError(err, 'Could not load students.');
        if (!parsed.cancelled && !controller.signal.aborted) {
          setError(parsed.message);
          setLoading(false);
        }
      });
    return () => controller.abort();
  }, [debouncedQuery, page, reloadKey]);

  function refreshList() {
    setError('');
    setLoading(true);
    setReloadKey((k) => k + 1);
  }

  function parseCategories(text) {
    return text
      .split(',')
      .map((s) => s.trim())
      .filter(Boolean);
  }

  function openCreateStudentModal() {
    setCreateValues(EMPTY_CREATE);
    setCreateError('');
    setCreateFieldErrors({});
    setShowCreatePassword(false);
    setCreateOpen(true);
  }

  async function handleCreateStudent(e) {
    e.preventDefault();
    setCreateError('');
    setCreateFieldErrors({});

    const localErrors = {};
    if (!createValues.name.trim()) localErrors.name = 'Full name is required.';
    if (!createValues.studentCode.trim()) localErrors.studentCode = 'Student code is required.';
    if (!createValues.email.trim()) localErrors.email = 'Sign-in email address is required.';
    if (createValues.password.length < 10) {
      localErrors.password = 'Initial password must be at least 10 characters long.';
    } else if (new TextEncoder().encode(createValues.password).length > 72) {
      localErrors.password = 'Initial password must not exceed 72 UTF-8 bytes.';
    }
    if (Object.keys(localErrors).length > 0) {
      setCreateFieldErrors(localErrors);
      setCreateError('Check the highlighted fields below.');
      return;
    }

    setSubmitting(true);
    try {
      const created = await createStudent({
        name: createValues.name.trim(),
        email: createValues.email.trim(),
        password: createValues.password,
        department: createValues.department.trim() || null,
        studentCode: createValues.studentCode.trim(),
        preferredCategories: parseCategories(createValues.preferredCategoriesText),
      });
      showToast({
        title: 'Student account created',
        description: `${created.name} (${created.studentCode}) added to the student directory.`,
      });
      setCreatedBanner({
        id: created.id,
        name: created.name,
        email: created.email,
        studentCode: created.studentCode,
      });
      setCreateOpen(false);
      setCreateValues(EMPTY_CREATE);
      setShowCreatePassword(false);
      refreshList();
    } catch (err) {
      const parsed = normalizeApiError(err, 'Could not create student.');
      const mappedFields = { ...(parsed.fieldErrors || {}) };
      if (parsed.code === 'DUPLICATE_EMAIL' && !mappedFields.email) {
        mappedFields.email = parsed.message;
      }
      if (parsed.code === 'DUPLICATE_STUDENT_CODE' && !mappedFields.studentCode) {
        mappedFields.studentCode = parsed.message;
      }
      setCreateError(parsed.message);
      setCreateFieldErrors(mappedFields);
    } finally {
      setSubmitting(false);
    }
  }

  async function handleUpdateStudent(e) {
    e.preventDefault();
    setEditError('');
    setEditFieldErrors({});
    if (!editValues.name.trim()) {
      setEditFieldErrors({ name: 'Full name is required.' });
      return;
    }

    setSubmitting(true);
    try {
      const updated = await updateStudentProfile(editDialog.student.id, {
        name: editValues.name.trim(),
        department: editValues.department.trim() || null,
        preferredCategories: parseCategories(editValues.preferredCategoriesText),
      });
      showToast({
        title: 'Profile updated',
        description: `Saved updates for ${updated.name}.`,
      });
      setEditDialog({ open: false, student: null });
      refreshList();
    } catch (err) {
      const parsed = normalizeApiError(err, 'Could not update profile.');
      setEditError(parsed.message);
      setEditFieldErrors(parsed.fieldErrors || {});
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <AppShell>
      <div className="space-y-6">
        <PageHeader
          eyebrow="Students"
          title="Student Accounts &amp; Directory"
          description="Create student accounts, look up institutional student IDs, and maintain department and subject preferences."
          actions={
            <Button onClick={openCreateStudentModal}>
              <UserPlus className="h-4 w-4" />
              Add student
            </Button>
          }
        />

        {createdBanner && (
          <div
            role="status"
            className="flex flex-col justify-between gap-4 rounded-[10px] border border-[#265B43]/30 bg-[#EBF3EE] p-4 sm:flex-row sm:items-center"
          >
            <div className="flex items-start gap-3">
              <CheckCircle2 className="mt-0.5 h-5 w-5 shrink-0 text-[#265B43]" />
              <div className="space-y-1 text-xs">
                <p className="font-semibold text-[#1D4734]">
                  Student account created: {createdBanner.name}
                </p>
                <p className="text-[#1D4734]">
                  Student ID:{' '}
                  <span className="font-mono font-semibold">{createdBanner.studentCode}</span> ·
                  Sign-in email: <span className="font-medium">{createdBanner.email}</span>
                </p>
                <p className="text-[#265B43]">
                  Share the assigned email address and initial password directly at the desk—no
                  automated email is sent.
                </p>
              </div>
            </div>
            <div className="flex shrink-0 flex-wrap items-center gap-2">
              <Link to={`/admin/loans?action=issue&studentId=${encodeURIComponent(createdBanner.id)}`}>
                <Button size="sm">
                  Issue a book
                  <ArrowRight className="h-3.5 w-3.5" />
                </Button>
              </Link>
              <Button
                variant="outline"
                size="sm"
                onClick={() => setCreatedBanner(null)}
                aria-label="Dismiss confirmation"
              >
                <X className="h-3.5 w-3.5" />
                Dismiss
              </Button>
            </div>
          </div>
        )}

        <div className="rounded-[10px] border border-[#E3E1D9] bg-white p-4">
          <div className="relative max-w-md">
            <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-[#5A625D]" />
            <Input
              type="search"
              aria-label="Search students"
              placeholder="Search name, email, student code, or department..."
              value={queryInput}
              onChange={(e) => {
                setLoading(true);
                setQueryInput(e.target.value);
              }}
              className="pl-9"
            />
          </div>
        </div>

        {error ? (
          <ErrorState message={error} onRetry={refreshList} />
        ) : loading ? (
          <div className="space-y-3 rounded-[10px] border border-[#E3E1D9] bg-white p-4">
            {[1, 2, 3, 4].map((n) => (
              <Skeleton key={n} className="h-12 w-full" />
            ))}
          </div>
        ) : pageData.items.length === 0 ? (
          <EmptyState
            title="No students found"
            description={
              queryInput
                ? 'No student accounts match your current search query.'
                : 'No student accounts are recorded yet.'
            }
            actionLabel="Add student"
            onAction={openCreateStudentModal}
          />
        ) : (
          <>
            <Table>
              <TableHeader>
                <TableRow>
                  <TableHead>Student</TableHead>
                  <TableHead>Student Code</TableHead>
                  <TableHead>Department</TableHead>
                  <TableHead>Preferred Subjects</TableHead>
                  <TableHead>Status</TableHead>
                  <TableHead className="text-right">Actions</TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                {pageData.items.map((student) => (
                  <TableRow key={student.id}>
                    <TableCell>
                      <p className="font-medium text-[#202622]">{student.name}</p>
                      <p className="text-xs text-[#5A625D]">{student.email}</p>
                    </TableCell>
                    <TableCell className="font-mono text-xs text-[#202622]">
                      {student.studentCode || '—'}
                    </TableCell>
                    <TableCell className="text-xs text-[#5A625D]">
                      {student.department || '—'}
                    </TableCell>
                    <TableCell>
                      <div className="flex flex-wrap gap-1">
                        {(student.preferredCategories || []).length === 0 ? (
                          <span className="text-xs text-[#7E8580]">None set</span>
                        ) : (
                          student.preferredCategories.map((cat) => (
                            <Badge key={cat} variant="neutral">
                              {cat}
                            </Badge>
                          ))
                        )}
                      </div>
                    </TableCell>
                    <TableCell>
                      <Badge variant={student.active ? 'success' : 'neutral'}>
                        {student.active ? 'Active' : 'Inactive'}
                      </Badge>
                    </TableCell>
                    <TableCell className="text-right">
                      <Button
                        variant="outline"
                        size="sm"
                        onClick={() => {
                          setEditError('');
                          setEditFieldErrors({});
                          setEditValues({
                            name: student.name || '',
                            department: student.department || '',
                            preferredCategoriesText: (student.preferredCategories || []).join(', '),
                          });
                          setEditDialog({ open: true, student });
                        }}
                      >
                        <Edit3 className="h-3.5 w-3.5" />
                        Edit profile
                      </Button>
                    </TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>

            <Pagination
              page={pageData.page}
              size={pageData.size}
              totalItems={pageData.totalItems}
              totalPages={pageData.totalPages}
              onPageChange={(nextPage) => {
                setLoading(true);
                setPage(nextPage);
              }}
            />
          </>
        )}

        {/* Create Student Account Dialog */}
        <Dialog
          open={createOpen}
          onClose={() => !submitting && setCreateOpen(false)}
          title="Create Student Account"
          description="Register a student profile with an institutional student code and initial login credentials."
          maxWidth="max-w-xl"
        >
          {createError && (
            <Alert variant="destructive" className="mb-4" role="alert">
              <AlertDescription>{createError}</AlertDescription>
            </Alert>
          )}
          <form onSubmit={handleCreateStudent} className="space-y-5" noValidate>
            {/* Section 1: Student details */}
            <div className="space-y-3 rounded-lg border border-[#E3E1D9] bg-[#F7F6F2] p-3.5">
              <p className="text-[11px] font-semibold uppercase tracking-[0.06em] text-[#5A625D]">
                1. Student details
              </p>
              <div className="grid gap-3 sm:grid-cols-2">
                <div className="space-y-1.5">
                  <Label htmlFor="stu-name">Full name *</Label>
                  <Input
                    id="stu-name"
                    placeholder="Ananya Verma"
                    value={createValues.name}
                    onChange={(e) => setCreateValues((v) => ({ ...v, name: e.target.value }))}
                    required
                  />
                  {createFieldErrors.name && (
                    <p className="text-xs text-[#B42318]">{createFieldErrors.name}</p>
                  )}
                </div>
                <div className="space-y-1.5">
                  <Label htmlFor="stu-dept">Department (optional)</Label>
                  <Input
                    id="stu-dept"
                    placeholder="Computer Science"
                    value={createValues.department}
                    onChange={(e) => setCreateValues((v) => ({ ...v, department: e.target.value }))}
                  />
                </div>
              </div>
            </div>

            {/* Section 2: Student ID / student code */}
            <div className="space-y-2 rounded-lg border border-[#E3E1D9] bg-[#F7F6F2] p-3.5">
              <p className="text-[11px] font-semibold uppercase tracking-[0.06em] text-[#5A625D]">
                2. Student ID / student code
              </p>
              <div className="space-y-1.5">
                <Label htmlFor="stu-code">Student code *</Label>
                <Input
                  id="stu-code"
                  placeholder="STU-2026-020"
                  value={createValues.studentCode}
                  onChange={(e) => setCreateValues((v) => ({ ...v, studentCode: e.target.value }))}
                  required
                />
                <p className="text-[11px] text-[#5A625D]">
                  College or library-assigned identifier (normalized uppercase). Used at the desk
                  for circulation; not the internal database ID and not the sign-in username.
                </p>
                {createFieldErrors.studentCode && (
                  <p className="text-xs font-medium text-[#B42318]">
                    {createFieldErrors.studentCode}
                  </p>
                )}
              </div>
            </div>

            {/* Section 3: Sign-in details */}
            <div className="space-y-3 rounded-lg border border-[#E3E1D9] bg-[#F7F6F2] p-3.5">
              <p className="text-[11px] font-semibold uppercase tracking-[0.06em] text-[#5A625D]">
                3. Sign-in details
              </p>
              <div className="space-y-1.5">
                <Label htmlFor="stu-email">Email address (used to sign in) *</Label>
                <Input
                  id="stu-email"
                  type="email"
                  placeholder="student.name@example.test"
                  value={createValues.email}
                  onChange={(e) => setCreateValues((v) => ({ ...v, email: e.target.value }))}
                  required
                />
                <p className="text-[11px] text-[#5A625D]">
                  The student uses this email address with their password on the Sign in page.
                </p>
                {createFieldErrors.email && (
                  <p className="text-xs font-medium text-[#B42318]">{createFieldErrors.email}</p>
                )}
              </div>

              <div className="space-y-1.5">
                <Label htmlFor="stu-password">
                  Initial password (min 10 characters, max 72 UTF-8 bytes) *
                </Label>
                <div className="relative">
                  <Input
                    id="stu-password"
                    type={showCreatePassword ? 'text' : 'password'}
                    autoComplete="new-password"
                    value={createValues.password}
                    onChange={(e) => setCreateValues((v) => ({ ...v, password: e.target.value }))}
                    className="pr-10"
                    required
                  />
                  <button
                    type="button"
                    onClick={() => setShowCreatePassword((s) => !s)}
                    aria-label={showCreatePassword ? 'Hide password' : 'Show password'}
                    className="absolute inset-y-0 right-0 flex items-center px-3 text-[#5A625D] hover:text-[#202622]"
                  >
                    {showCreatePassword ? (
                      <EyeOff className="h-4 w-4" />
                    ) : (
                      <Eye className="h-4 w-4" />
                    )}
                  </button>
                </div>
                <p className="text-[11px] text-[#5A625D]">
                  Provide this password directly to the student—no welcome email is sent.
                </p>
                {createFieldErrors.password && (
                  <p className="text-xs font-medium text-[#B42318]">{createFieldErrors.password}</p>
                )}
              </div>
            </div>

            {/* Section 4: Optional preferences */}
            <div className="space-y-2">
              <Label htmlFor="stu-cats">Preferred subjects (optional, comma-separated)</Label>
              <Input
                id="stu-cats"
                placeholder="Programming, Mathematics"
                value={createValues.preferredCategoriesText}
                onChange={(e) =>
                  setCreateValues((v) => ({ ...v, preferredCategoriesText: e.target.value }))
                }
              />
            </div>

            <div className="flex justify-end gap-2 border-t border-[#E3E1D9] pt-4">
              <Button variant="outline" onClick={() => setCreateOpen(false)} disabled={submitting}>
                Cancel
              </Button>
              <Button type="submit" disabled={submitting}>
                {submitting ? 'Creating account...' : 'Create student account'}
              </Button>
            </div>
          </form>
        </Dialog>

        {/* Edit Student Profile Dialog */}
        <Dialog
          open={editDialog.open}
          onClose={() => !submitting && setEditDialog({ open: false, student: null })}
          title="Edit Student Profile"
          description="Updates editable academic details only. Student code and sign-in email remain read-only."
        >
          {editError && (
            <Alert variant="destructive" className="mb-4" role="alert">
              <AlertDescription>{editError}</AlertDescription>
            </Alert>
          )}
          {editDialog.student && (
            <form onSubmit={handleUpdateStudent} className="space-y-4">
              <div className="grid gap-3 rounded-lg border border-[#E3E1D9] bg-[#F7F6F2] p-3 text-xs sm:grid-cols-2">
                <div>
                  <p className="text-[11px] font-semibold uppercase tracking-[0.05em] text-[#5A625D]">
                    Student ID (immutable)
                  </p>
                  <p className="mt-0.5 font-mono font-medium text-[#202622]">
                    {editDialog.student.studentCode}
                  </p>
                </div>
                <div>
                  <p className="text-[11px] font-semibold uppercase tracking-[0.05em] text-[#5A625D]">
                    Sign-in email (immutable)
                  </p>
                  <p className="mt-0.5 truncate text-[#202622]">{editDialog.student.email}</p>
                </div>
              </div>

              <div className="space-y-1.5">
                <Label htmlFor="edit-stu-name">Full name *</Label>
                <Input
                  id="edit-stu-name"
                  value={editValues.name}
                  onChange={(e) => setEditValues((v) => ({ ...v, name: e.target.value }))}
                  required
                />
                {editFieldErrors.name && (
                  <p className="text-xs text-[#B42318]">{editFieldErrors.name}</p>
                )}
              </div>
              <div className="space-y-1.5">
                <Label htmlFor="edit-stu-dept">Department (optional)</Label>
                <Input
                  id="edit-stu-dept"
                  value={editValues.department}
                  onChange={(e) => setEditValues((v) => ({ ...v, department: e.target.value }))}
                />
              </div>
              <div className="space-y-1.5">
                <Label htmlFor="edit-stu-cats">Preferred subjects (optional, comma-separated)</Label>
                <Input
                  id="edit-stu-cats"
                  value={editValues.preferredCategoriesText}
                  onChange={(e) =>
                    setEditValues((v) => ({ ...v, preferredCategoriesText: e.target.value }))
                  }
                />
              </div>
              <div className="flex justify-end gap-2 border-t border-[#E3E1D9] pt-4">
                <Button
                  variant="outline"
                  onClick={() => setEditDialog({ open: false, student: null })}
                  disabled={submitting}
                >
                  Cancel
                </Button>
                <Button type="submit" disabled={submitting}>
                  {submitting ? 'Saving...' : 'Save profile'}
                </Button>
              </div>
            </form>
          )}
        </Dialog>
      </div>
    </AppShell>
  );
}
