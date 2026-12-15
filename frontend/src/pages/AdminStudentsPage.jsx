import { useEffect, useState } from 'react';
import { Edit3, Search, UserPlus } from 'lucide-react';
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
  const [createError, setCreateError] = useState('');
  const [createFieldErrors, setCreateFieldErrors] = useState({});

  const [editDialog, setEditDialog] = useState({ open: false, student: null });
  const [editValues, setEditValues] = useState({
    name: '',
    department: '',
    preferredCategoriesText: '',
  });
  const [editError, setEditError] = useState('');
  const [submitting, setSubmitting] = useState(false);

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

  async function handleCreateStudent(e) {
    e.preventDefault();
    setCreateError('');
    setCreateFieldErrors({});

    if (createValues.password.length < 10) {
      setCreateFieldErrors({ password: 'Password must be at least 10 characters long.' });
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
        title: 'Student provisioned',
        description: `${created.name} (${created.studentCode}) added to the directory.`,
      });
      setCreateOpen(false);
      setCreateValues(EMPTY_CREATE);
      refreshList();
    } catch (err) {
      const parsed = normalizeApiError(err, 'Could not create student.');
      setCreateError(parsed.message);
      setCreateFieldErrors(parsed.fieldErrors || {});
    } finally {
      setSubmitting(false);
    }
  }

  async function handleUpdateStudent(e) {
    e.preventDefault();
    setEditError('');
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
      setEditError(normalizeApiError(err, 'Could not update profile.').message);
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <AppShell>
      <div className="space-y-6">
        <PageHeader
          eyebrow="Member Directory"
          title="Student Management"
          description="Search registered students, provision new member accounts, and update academic profiles."
          actions={
            <Button
              onClick={() => {
                setCreateValues(EMPTY_CREATE);
                setCreateError('');
                setCreateFieldErrors({});
                setCreateOpen(true);
              }}
            >
              <UserPlus className="h-4 w-4" />
              Add Student
            </Button>
          }
        />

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
          <ErrorState
            message={error}
            onRetry={refreshList}
          />
        ) : loading ? (
          <div className="space-y-3 rounded-[10px] border border-[#E3E1D9] bg-white p-4">
            {[1, 2, 3, 4].map((n) => (
              <Skeleton key={n} className="h-12 w-full" />
            ))}
          </div>
        ) : pageData.items.length === 0 ? (
          <EmptyState
            title="No students found"
            description="No student accounts match your current search filter."
          />
        ) : (
          <>
            <Table>
              <TableHeader>
                <TableRow>
                  <TableHead>Student</TableHead>
                  <TableHead>Code</TableHead>
                  <TableHead>Department</TableHead>
                  <TableHead>Preferred Categories</TableHead>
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
                          setEditValues({
                            name: student.name || '',
                            department: student.department || '',
                            preferredCategoriesText: (student.preferredCategories || []).join(', '),
                          });
                          setEditDialog({ open: true, student });
                        }}
                      >
                        <Edit3 className="h-3.5 w-3.5" />
                        Edit Profile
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

        {/* Create Student Dialog */}
        <Dialog
          open={createOpen}
          onClose={() => !submitting && setCreateOpen(false)}
          title="Provision Student Account"
          description="Create a new student account with an initial password."
        >
          {createError && (
            <Alert variant="destructive" className="mb-4">
              <AlertDescription>{createError}</AlertDescription>
            </Alert>
          )}
          <form onSubmit={handleCreateStudent} className="space-y-4">
            <div className="grid gap-4 sm:grid-cols-2">
              <div className="space-y-1.5">
                <Label htmlFor="stu-name">Full Name *</Label>
                <Input
                  id="stu-name"
                  value={createValues.name}
                  onChange={(e) => setCreateValues((v) => ({ ...v, name: e.target.value }))}
                  required
                />
              </div>
              <div className="space-y-1.5">
                <Label htmlFor="stu-code">Student Code *</Label>
                <Input
                  id="stu-code"
                  placeholder="STU-2026-020"
                  value={createValues.studentCode}
                  onChange={(e) =>
                    setCreateValues((v) => ({ ...v, studentCode: e.target.value }))
                  }
                  required
                />
              </div>
            </div>

            <div className="space-y-1.5">
              <Label htmlFor="stu-email">Email Address *</Label>
              <Input
                id="stu-email"
                type="email"
                placeholder="student.name@student.libra.test"
                value={createValues.email}
                onChange={(e) => setCreateValues((v) => ({ ...v, email: e.target.value }))}
                required
              />
            </div>

            <div className="space-y-1.5">
              <Label htmlFor="stu-password">Initial Password (min 10 chars, max 72 bytes) *</Label>
              <Input
                id="stu-password"
                type="password"
                value={createValues.password}
                onChange={(e) => setCreateValues((v) => ({ ...v, password: e.target.value }))}
                required
              />
              {createFieldErrors.password && (
                <p className="text-xs text-[#B42318]">{createFieldErrors.password}</p>
              )}
            </div>

            <div className="grid gap-4 sm:grid-cols-2">
              <div className="space-y-1.5">
                <Label htmlFor="stu-dept">Department</Label>
                <Input
                  id="stu-dept"
                  placeholder="Computer Science"
                  value={createValues.department}
                  onChange={(e) =>
                    setCreateValues((v) => ({ ...v, department: e.target.value }))
                  }
                />
              </div>
              <div className="space-y-1.5">
                <Label htmlFor="stu-cats">Preferred Categories</Label>
                <Input
                  id="stu-cats"
                  placeholder="Programming, Mathematics"
                  value={createValues.preferredCategoriesText}
                  onChange={(e) =>
                    setCreateValues((v) => ({ ...v, preferredCategoriesText: e.target.value }))
                  }
                />
              </div>
            </div>

            <div className="flex justify-end gap-2 border-t border-[#E3E1D9] pt-4">
              <Button variant="outline" onClick={() => setCreateOpen(false)} disabled={submitting}>
                Cancel
              </Button>
              <Button type="submit" disabled={submitting}>
                {submitting ? 'Creating...' : 'Create Student'}
              </Button>
            </div>
          </form>
        </Dialog>

        {/* Edit Student Profile Dialog */}
        <Dialog
          open={editDialog.open}
          onClose={() => !submitting && setEditDialog({ open: false, student: null })}
          title="Edit Student Profile"
          description="Updates editable profile fields only (name, department, preferred categories)."
        >
          {editError && (
            <Alert variant="destructive" className="mb-4">
              <AlertDescription>{editError}</AlertDescription>
            </Alert>
          )}
          <form onSubmit={handleUpdateStudent} className="space-y-4">
            <div className="space-y-1.5">
              <Label htmlFor="edit-stu-name">Full Name *</Label>
              <Input
                id="edit-stu-name"
                value={editValues.name}
                onChange={(e) => setEditValues((v) => ({ ...v, name: e.target.value }))}
                required
              />
            </div>
            <div className="space-y-1.5">
              <Label htmlFor="edit-stu-dept">Department</Label>
              <Input
                id="edit-stu-dept"
                value={editValues.department}
                onChange={(e) => setEditValues((v) => ({ ...v, department: e.target.value }))}
              />
            </div>
            <div className="space-y-1.5">
              <Label htmlFor="edit-stu-cats">Preferred Categories (comma-separated)</Label>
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
                {submitting ? 'Saving...' : 'Save Profile'}
              </Button>
            </div>
          </form>
        </Dialog>
      </div>
    </AppShell>
  );
}
