import api from "./api";

const attachmentService = {
  // Upload an attachment to a message
  uploadAttachment: async (messageId, file) => {
    const formData = new FormData();
    formData.append("file", file);

    const response = await api.post(
      `/api/attachments/upload/${messageId}`,
      formData,
    );

    return response.data;
  },

  // Get a temporary download URL for an attachment
  getDownloadUrl: async (attachmentId) => {
    const response = await api.get(`/api/attachments/${attachmentId}/download`);

    return response.data;
  },
};

export default attachmentService;
