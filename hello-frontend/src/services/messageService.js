import api from "./api";

const messageService = {
  // Get paginated message history
  getMessages: async (conversationId, page = 0, size = 20) => {
    const response = await api.get(`/api/messages/${conversationId}`, {
      params: { page, size },
    });
    return response.data;
  },

  // Send a text message
  sendMessage: async (conversationId, content, replyToMessageId = null) => {
    const response = await api.post(`/api/messages/${conversationId}`, {
      content,
      replyToMessageId,
    });
    return response.data;
  },

  // Upload an attachment to an existing message
  uploadAttachment: async (messageId, file) => {
    const formData = new FormData();
    formData.append("file", file);

    const response = await api.post(
      `/api/attachments/upload/${messageId}`,
      formData,
      {
        headers: {
          "Content-Type": "multipart/form-data",
        },
      },
    );

    return response.data;
  },

  // Get a temporary download URL for an attachment
  downloadAttachment: async (attachmentId) => {
    const response = await api.get(`/api/attachments/${attachmentId}/download`);
    return response.data;
  },

  // Mark incoming messages as read
  markMessagesAsRead: async (conversationId) => {
    const response = await api.patch(`/api/messages/${conversationId}/read`);
    return response.data;
  },

  // Delete a message for everyone
  deleteMessageForEveryone: async (messageId) => {
    const response = await api.delete(`/api/messages/${messageId}/everyone`);
    return response.data;
  },

  // Search messages in a conversation
  searchMessages: async (conversationId, keyword, page = 0, size = 20) => {
    const response = await api.get(`/api/messages/${conversationId}/search`, {
      params: { keyword, page, size },
    });
    return response.data;
  },
};

export default messageService;
