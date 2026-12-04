
import { Navigate, Route, Routes } from "react-router-dom";

import ChatDashboard from "./components/chat/ChatDashboard";
import Login from "./components/auth/Login";
import Register from "./components/auth/Register";
import VerifyOtp from "./components/auth/VerifyOtp";
import ChatPage from "./pages/ChatPage";
import ProfilePage from "./pages/ProfilePage";

import { isAuthenticated } from "./services/authService";
import "./App.css";

function ProtectedRoute({ children }) {
  return isAuthenticated()
    ? children
    : <Navigate to="/" replace />;
}

function GuestRoute({ children }) {
  return isAuthenticated()
    ? <Navigate to="/chat" replace />
    : children;
}

function App() {
  return (
    <Routes>
      <Route
        path="/"
        element={
          <GuestRoute>
            <Login />
          </GuestRoute>
        }
      />

      <Route
        path="/register"
        element={
          <GuestRoute>
            <Register />
          </GuestRoute>
        }
      />

      <Route
        path="/verify-otp"
        element={
          <GuestRoute>
            <VerifyOtp />
          </GuestRoute>
        }
      />

      <Route
        path="/chat"
        element={
          <ProtectedRoute>
            <ChatDashboard />
          </ProtectedRoute>
        }
      />

      <Route
        path="/chat/:conversationId"
        element={
          <ProtectedRoute>
            <ChatPage />
          </ProtectedRoute>
        }
      />

      <Route
        path="/profile"
        element={
          <ProtectedRoute>
            <ProfilePage />
          </ProtectedRoute>
        }
      />

      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  );
}

export default App;
