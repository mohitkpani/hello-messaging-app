import api from "./api";

const conversationService = {
  // Get all conversations for the logged-in user
  getConversations: async () => {
    const response = await api.get("/api/conversations");
    return response.data;
  },

  // Start or get an existing conversation
  startConversation: async (phoneNumber) => {
    const response = await api.post("/api/conversations/start", null, {
      params: { phoneNumber },
    });
    return response.data;
  },
};

export default conversationService;
