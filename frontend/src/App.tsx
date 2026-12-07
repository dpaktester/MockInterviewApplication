import { Route, Routes } from 'react-router-dom';
import RequireAuth from './components/RequireAuth';
import AppLayout from './layouts/AppLayout';
import PublicLayout from './layouts/PublicLayout';
import AdminAuditPage from './pages/AdminAuditPage';
import AdminCoveragePage from './pages/AdminCoveragePage';
import AdminDashboardPage from './pages/AdminDashboardPage';
import AdminImportPage from './pages/AdminImportPage';
import AdminQuestionBankPage from './pages/AdminQuestionBankPage';
import AdminQuestionReviewPage from './pages/AdminQuestionReviewPage';
import AdminSettingsPage from './pages/AdminSettingsPage';
import AdminUsersPage from './pages/AdminUsersPage';
import DashboardPage from './pages/DashboardPage';
import ForgotPasswordPage from './pages/ForgotPasswordPage';
import InterviewListPage from './pages/InterviewListPage';
import InterviewReviewPage from './pages/InterviewReviewPage';
import InterviewRunnerPage from './pages/InterviewRunnerPage';
import InterviewSetupPage from './pages/InterviewSetupPage';
import JobDescriptionPage from './pages/JobDescriptionPage';
import LandingPage from './pages/LandingPage';
import LoginPage from './pages/LoginPage';
import PracticePage from './pages/PracticePage';
import ProfilePage from './pages/ProfilePage';
import ProgressPage from './pages/ProgressPage';
import QuestionBankPage from './pages/QuestionBankPage';
import RecruiterCandidatesPage from './pages/RecruiterCandidatesPage';
import RecruiterQueuePage from './pages/RecruiterQueuePage';
import RegisterPage from './pages/RegisterPage';
import ResetPasswordPage from './pages/ResetPasswordPage';
import ResultPage from './pages/ResultPage';
import ResumePage from './pages/ResumePage';
import SkillBrowserPage from './pages/SkillBrowserPage';
import RecruiterSessionPage from './pages/RecruiterSessionPage';
import { ForbiddenPage, NotFoundPage } from './pages/StatusPages';

/**
 * The route table.
 *
 * Public routes render on their own; everything else goes through
 * {@link RequireAuth} and then the signed-in shell. Role restrictions are
 * declared on the guard, next to the route, so the set of roles that can
 * reach a page is readable in one place — and is re-checked on the server.
 */
export default function App() {
  return (
    <Routes>
      <Route element={<PublicLayout />}>
        <Route path="/" element={<LandingPage />} />
        <Route path="/login" element={<LoginPage />} />
        <Route path="/register" element={<RegisterPage />} />
        <Route path="/forgot-password" element={<ForgotPasswordPage />} />
        <Route path="/reset-password" element={<ResetPasswordPage />} />
        <Route path="*" element={<NotFoundPage />} />
      </Route>

      <Route element={<RequireAuth />}>
        <Route element={<AppLayout />}>
          <Route path="/dashboard" element={<DashboardPage />} />
          <Route path="/forbidden" element={<ForbiddenPage />} />
          {/* Recruiters and administrators open results from the review
              queue, so this route is not candidate-only; the server decides
              who may read a given session. */}
          <Route path="/results/:id" element={<ResultPage />} />
          {/* Both candidates and recruiters work with job descriptions and
              browse the taxonomy; the server scopes what each may see. */}
          <Route path="/job-descriptions" element={<JobDescriptionPage />} />
          <Route path="/skills" element={<SkillBrowserPage />} />
        </Route>
      </Route>

      <Route element={<RequireAuth roles={['ROLE_CANDIDATE']} />}>
        <Route element={<AppLayout />}>
          <Route path="/profile" element={<ProfilePage />} />
          <Route path="/interviews" element={<InterviewListPage />} />
          <Route path="/interviews/new" element={<InterviewSetupPage />} />
          <Route path="/interviews/:id" element={<InterviewRunnerPage />} />
          <Route
            path="/interviews/:id/review"
            element={<InterviewReviewPage />}
          />
          <Route path="/progress" element={<ProgressPage />} />
          <Route path="/practice" element={<PracticePage />} />
          <Route path="/resume" element={<ResumePage />} />
        </Route>
      </Route>

      {/* Question authoring. Deliberately excludes ROLE_RECRUITER: an
          interviewer must not write the questions they later grade. */}
      <Route element={<RequireAuth roles={['ROLE_CANDIDATE', 'ROLE_ADMIN']} />}>
        <Route element={<AppLayout />}>
          <Route path="/questions" element={<QuestionBankPage />} />
        </Route>
      </Route>

      <Route element={<RequireAuth roles={['ROLE_RECRUITER', 'ROLE_ADMIN']} />}>
        <Route element={<AppLayout />}>
          <Route path="/recruiter/queue" element={<RecruiterQueuePage />} />
          <Route
            path="/recruiter/sessions/:id"
            element={<RecruiterSessionPage />}
          />
        </Route>
      </Route>

      <Route
        element={
          <RequireAuth
            roles={['ROLE_RECRUITER', 'ROLE_ADMIN', 'ROLE_ORG_MANAGER']}
          />
        }
      >
        <Route element={<AppLayout />}>
          <Route
            path="/recruiter/candidates"
            element={<RecruiterCandidatesPage />}
          />
        </Route>
      </Route>

      <Route element={<RequireAuth roles={['ROLE_ADMIN']} />}>
        <Route element={<AppLayout />}>
          <Route path="/admin" element={<AdminDashboardPage />} />
          <Route path="/admin/questions" element={<AdminQuestionBankPage />} />
          <Route path="/admin/import" element={<AdminImportPage />} />
          <Route
            path="/admin/questions/review"
            element={<AdminQuestionReviewPage />}
          />
          <Route path="/admin/coverage" element={<AdminCoveragePage />} />
          <Route path="/admin/users" element={<AdminUsersPage />} />
          <Route path="/admin/audit" element={<AdminAuditPage />} />
          <Route path="/admin/settings" element={<AdminSettingsPage />} />
        </Route>
      </Route>
    </Routes>
  );
}
