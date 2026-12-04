import api from "./api";

const userService = {
  // Get logged-in user's profile
  getMyProfile: async () => {
    const response = await api.get("/api/users/me");
    return response.data;
  },

  // Update logged-in user's name and About
  updateMyProfile: async (profileData) => {
    const response = await api.put("/api/users/me", profileData);
    return response.data;
  },

  // Upload profile picture to Supabase through backend
  uploadProfilePicture: async (file) => {
    const formData = new FormData();
    formData.append("file", file);

    const response = await api.post("/api/users/me/profile-picture", formData, {
      headers: {
        "Content-Type": "multipart/form-data",
      },
    });

    return response.data;
  },

  // Check whether a phone number is registered
  checkUser: async (phoneNumber) => {
    const response = await api.get("/api/users/check", {
      params: { phoneNumber },
    });
    return response.data;
  },

  // Search user by phone number
  searchUser: async (phoneNumber) => {
    const response = await api.get("/api/users/search", {
      params: { phoneNumber },
    });
    return response.data;
  },

  // Get user's online status and last seen
  getUserPresence: async (phoneNumber) => {
    const response = await api.get(
      `/api/users/${encodeURIComponent(phoneNumber)}/presence`,
    );
    return response.data;
  },
};

export default userService;
