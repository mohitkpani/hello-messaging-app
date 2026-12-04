import api from "./api";

const contactService = {
  // Get all saved contacts
  getContacts: async () => {
    const response = await api.get("/api/contacts");
    return response.data;
  },

  // Add a contact using phone number
  addContact: async (phoneNumber) => {
    const response = await api.post("/api/contacts/add", null, {
      params: { phoneNumber },
    });
    return response.data;
  },

  // Remove a contact using phone number
  removeContact: async (phoneNumber) => {
    const response = await api.delete("/api/contacts/remove", {
      params: { phoneNumber },
    });
    return response.data;
  },
};

export default contactService;
