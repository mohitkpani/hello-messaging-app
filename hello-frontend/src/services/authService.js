import api from "./api";

// ================================
// REGISTRATION APIs
// ================================

// Send OTP to new user's email
export const registerSendOtp = (name, phoneNumber, email) => {
  return api.post("/api/auth/register/send-otp", null, {
    params: {
      name: name.trim(),
      phoneNumber: phoneNumber.trim(),
      email: email.trim().toLowerCase(),
    },
  });
};

// Verify registration email OTP
export const registerVerifyOtp = (email, otp) => {
  return api.post("/api/auth/register/verify-otp", null, {
    params: {
      email: email.trim().toLowerCase(),
      otp: otp.trim(),
    },
  });
};

// Complete new-user registration
export const completeRegistration = (name, phoneNumber, email) => {
  return api.post("/api/auth/register/complete", null, {
    params: {
      name: name.trim(),
      phoneNumber: phoneNumber.trim(),
      email: email.trim().toLowerCase(),
    },
  });
};

// ================================
// LOGIN APIs
// ================================

// Send login OTP
export const loginSendOtp = (email) => {
  return api.post("/api/auth/login/send-otp", null, {
    params: {
      email: email.trim().toLowerCase(),
    },
  });
};

// Verify login OTP
export const loginVerifyOtp = (email, otp) => {
  return api.post("/api/auth/login/verify-otp", null, {
    params: {
      email: email.trim().toLowerCase(),
      otp: otp.trim(),
    },
  });
};

// ================================
// AUTHENTICATION HELPERS
// ================================

// Save authentication details after successful login/registration
export const saveAuthSession = (data) => {
  localStorage.setItem("hello_token", data.token);
  localStorage.setItem(
    "hello_user",
    JSON.stringify({
      userId: data.userId,
      name: data.name,
      email: data.email,
      phoneNumber: data.phoneNumber,
    }),
  );
};

// Get logged-in user
export const getCurrentUser = () => {
  const user = localStorage.getItem("hello_user");
  return user ? JSON.parse(user) : null;
};

// Check whether user is authenticated
export const isAuthenticated = () => {
  return Boolean(localStorage.getItem("hello_token"));
};

// Logout
export const logout = () => {
  localStorage.removeItem("hello_token");
  localStorage.removeItem("hello_user");
};
