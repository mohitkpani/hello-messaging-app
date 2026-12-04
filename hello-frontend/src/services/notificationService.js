import api from "./api";

const notificationService = {
  // Get all notifications
  getNotifications: async () => {
    const response = await api.get("/api/notifications/notifications");
    return response.data;
  },

  // Get unread notification count
  getUnreadCount: async () => {
    const response = await api.get("/api/notifications/unread-count");
    return response.data;
  },

  // Mark a notification as read
  markAsRead: async (notificationId) => {
    const response = await api.patch(
      `/api/notifications/${notificationId}/read`,
    );
    return response.data;
  },
};

export default notificationService;
