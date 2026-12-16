import { HashRouter, Route, Routes } from 'react-router-dom';
import { AuthProvider } from '@/context/AuthContext';
import { ThemeProvider } from '@/context/ThemeContext';
import { ToastProvider } from '@/context/ToastContext';
import { ProtectedRoute } from '@/components/ProtectedRoute';
import AboutPage from '@/pages/AboutPage';
import AdminAnalyticsPage from '@/pages/AdminAnalyticsPage';
import AdminBooksPage from '@/pages/AdminBooksPage';
import AdminLoansPage from '@/pages/AdminLoansPage';
import AdminReservationsPage from '@/pages/AdminReservationsPage';
import AdminStudentsPage from '@/pages/AdminStudentsPage';
import BookDetailPage from '@/pages/BookDetailPage';
import BooksPage from '@/pages/BooksPage';
import LandingPage from '@/pages/LandingPage';
import LibrarianDashboardPage from '@/pages/LibrarianDashboardPage';
import LoginPage from '@/pages/LoginPage';
import NotFoundPage from '@/pages/NotFoundPage';
import NotificationsPage from '@/pages/NotificationsPage';
import ReadingInsightsPage from '@/pages/ReadingInsightsPage';
import StudentDashboardPage from '@/pages/StudentDashboardPage';
import StudentLoansPage from '@/pages/StudentLoansPage';
import StudentReservationsPage from '@/pages/StudentReservationsPage';

export default function App() {
  return (
    <ThemeProvider>
      <ToastProvider>
        <AuthProvider>
          <HashRouter>
            <Routes>
            <Route path="/" element={<LandingPage />} />
            <Route path="/about" element={<AboutPage />} />
            <Route path="/login" element={<LoginPage />} />

            <Route
              path="/app/dashboard"
              element={
                <ProtectedRoute allowedRoles={['STUDENT']}>
                  <StudentDashboardPage />
                </ProtectedRoute>
              }
            />
            <Route
              path="/app/my-loans"
              element={
                <ProtectedRoute allowedRoles={['STUDENT']}>
                  <StudentLoansPage />
                </ProtectedRoute>
              }
            />
            <Route
              path="/app/my-reservations"
              element={
                <ProtectedRoute allowedRoles={['STUDENT']}>
                  <StudentReservationsPage />
                </ProtectedRoute>
              }
            />
            <Route
              path="/app/notifications"
              element={
                <ProtectedRoute allowedRoles={['STUDENT']}>
                  <NotificationsPage />
                </ProtectedRoute>
              }
            />
            <Route
              path="/app/insights"
              element={
                <ProtectedRoute allowedRoles={['STUDENT']}>
                  <ReadingInsightsPage />
                </ProtectedRoute>
              }
            />
            <Route
              path="/app/books"
              element={
                <ProtectedRoute allowedRoles={['STUDENT', 'LIBRARIAN']}>
                  <BooksPage />
                </ProtectedRoute>
              }
            />
            <Route
              path="/app/books/:id"
              element={
                <ProtectedRoute allowedRoles={['STUDENT', 'LIBRARIAN']}>
                  <BookDetailPage />
                </ProtectedRoute>
              }
            />

            <Route
              path="/admin/dashboard"
              element={
                <ProtectedRoute allowedRoles={['LIBRARIAN']}>
                  <LibrarianDashboardPage />
                </ProtectedRoute>
              }
            />
            <Route
              path="/admin/analytics"
              element={
                <ProtectedRoute allowedRoles={['LIBRARIAN']}>
                  <AdminAnalyticsPage />
                </ProtectedRoute>
              }
            />
            <Route
              path="/admin/loans"
              element={
                <ProtectedRoute allowedRoles={['LIBRARIAN']}>
                  <AdminLoansPage />
                </ProtectedRoute>
              }
            />
            <Route
              path="/admin/reservations"
              element={
                <ProtectedRoute allowedRoles={['LIBRARIAN']}>
                  <AdminReservationsPage />
                </ProtectedRoute>
              }
            />
            <Route
              path="/admin/books"
              element={
                <ProtectedRoute allowedRoles={['LIBRARIAN']}>
                  <AdminBooksPage />
                </ProtectedRoute>
              }
            />
            <Route
              path="/admin/students"
              element={
                <ProtectedRoute allowedRoles={['LIBRARIAN']}>
                  <AdminStudentsPage />
                </ProtectedRoute>
              }
            />

            <Route path="*" element={<NotFoundPage />} />
            </Routes>
          </HashRouter>
        </AuthProvider>
      </ToastProvider>
    </ThemeProvider>
  );
}
