import { Client } from "@stomp/stompjs";
import SockJS from "sockjs-client";

let stompClient = null;
let connectionPromise = null;
let pendingResolve = null;
let pendingReject = null;

// Keep subscriptions so they can be restored after reconnection.
const subscriptions = new Map();

// WebSocket URL for local development and production.
const getWebSocketUrl = () => {
  const apiUrl = import.meta.env.VITE_API_URL;

  if (apiUrl) {
    return `${apiUrl.replace(/\/$/, "")}/ws`;
  }

  return "/ws";
};

function subscribeEntry(client, key, entry) {
  if (!client?.connected || entry.subscription) {
    return;
  }

  entry.subscription = client.subscribe(entry.destination, (message) => {
    try {
      const data = JSON.parse(message.body);

      entry.callbacks.forEach((callback) => {
        try {
          callback(data);
        } catch (error) {
          console.error("WebSocket callback error:", error);
        }
      });
    } catch (error) {
      console.error("Unable to parse WebSocket message:", error);
    }
  });
}

function restoreSubscriptions(client) {
  subscriptions.forEach((entry) => {
    entry.subscription = null;
    subscribeEntry(client, entry.key, entry);
  });
}

function registerSubscription(key, destination, callback) {
  let entry = subscriptions.get(key);

  if (!entry) {
    entry = {
      key,
      destination,
      callbacks: new Set(),
      subscription: null,
    };

    subscriptions.set(key, entry);
  }

  entry.callbacks.add(callback);

  return entry;
}

function removeSubscriptionCallback(key, callback) {
  const entry = subscriptions.get(key);

  if (!entry) {
    return;
  }

  entry.callbacks.delete(callback);

  if (entry.callbacks.size === 0) {
    entry.subscription?.unsubscribe();
    subscriptions.delete(key);
  }
}

const webSocketService = {
  connect: () => {
    if (stompClient?.connected) {
      return Promise.resolve(stompClient);
    }

    if (connectionPromise) {
      return connectionPromise;
    }

    connectionPromise = new Promise((resolve, reject) => {
      pendingResolve = resolve;
      pendingReject = reject;

      // Reuse the existing client during automatic reconnection.
      if (stompClient) {
        if (!stompClient.active) {
          stompClient.activate();
        }
        return;
      }

      const client = new Client({
        webSocketFactory: () => new SockJS(getWebSocketUrl()),

        beforeConnect: async () => {
          const token = localStorage.getItem("hello_token");

          if (!token) {
            throw new Error("Authentication token not found.");
          }

          client.connectHeaders = {
            Authorization: `Bearer ${token}`,
          };
        },

        reconnectDelay: 5000,
        heartbeatIncoming: 10000,
        heartbeatOutgoing: 10000,

        onConnect: () => {
          console.log("WebSocket connected.");

          // Restore all active subscriptions.
          restoreSubscriptions(client);

          const resolveConnection = pendingResolve;

          connectionPromise = null;
          pendingResolve = null;
          pendingReject = null;

          resolveConnection?.(client);
        },

        onStompError: (frame) => {
          console.error(
            "WebSocket STOMP error:",
            frame.headers.message,
            frame.body,
          );

          const rejectConnection = pendingReject;

          connectionPromise = null;
          pendingResolve = null;
          pendingReject = null;

          rejectConnection?.(new Error("WebSocket connection failed."));
        },

        onWebSocketError: (error) => {
          console.error("WebSocket connection error:", error);
        },

        onWebSocketClose: () => {
          console.warn("WebSocket connection closed.");

          // Old subscription handles are no longer valid.
          subscriptions.forEach((entry) => {
            entry.subscription = null;
          });

          const rejectConnection = pendingReject;

          connectionPromise = null;
          pendingResolve = null;
          pendingReject = null;

          rejectConnection?.(new Error("WebSocket connection closed."));
        },
      });

      stompClient = client;
      client.activate();
    });

    return connectionPromise;
  },

  // Subscribe to normal conversation messages.
  subscribeConversation: async (conversationId, callback) => {
    const key = `conversation:${conversationId}`;
    const destination = `/topic/conversation/${conversationId}`;

    const entry = registerSubscription(key, destination, callback);

    try {
      const client = await webSocketService.connect();
      subscribeEntry(client, key, entry);
    } catch (error) {
      removeSubscriptionCallback(key, callback);
      throw error;
    }

    return {
      unsubscribe: () => {
        removeSubscriptionCallback(key, callback);
      },
    };
  },

  // Subscribe to notifications.
  subscribeNotifications: async (phoneNumber, callback) => {
    const key = `notifications:${phoneNumber}`;
    const destination = `/topic/notifications/${phoneNumber}`;

    const entry = registerSubscription(key, destination, callback);

    try {
      const client = await webSocketService.connect();
      subscribeEntry(client, key, entry);
    } catch (error) {
      removeSubscriptionCallback(key, callback);
      throw error;
    }

    return {
      unsubscribe: () => {
        removeSubscriptionCallback(key, callback);
      },
    };
  },

  // Send typing status to the backend.
  sendTypingStatus: async (conversationId, typing) => {
    const client = await webSocketService.connect();

    client.publish({
      destination: `/app/typing/${conversationId}`,
      body: JSON.stringify({
        typing: Boolean(typing),
      }),
    });
  },

  // Subscribe to typing events in a conversation.
  subscribeTyping: async (conversationId, callback) => {
    const key = `typing:${conversationId}`;
    const destination = `/topic/conversation/${conversationId}/typing`;

    const entry = registerSubscription(key, destination, callback);

    try {
      const client = await webSocketService.connect();
      subscribeEntry(client, key, entry);
    } catch (error) {
      removeSubscriptionCallback(key, callback);
      throw error;
    }

    return {
      unsubscribe: () => {
        removeSubscriptionCallback(key, callback);
      },
    };
  },

  disconnect: async () => {
    const client = stompClient;

    stompClient = null;
    connectionPromise = null;
    pendingResolve = null;
    pendingReject = null;

    subscriptions.forEach((entry) => {
      entry.subscription?.unsubscribe();
    });

    subscriptions.clear();

    if (client) {
      await client.deactivate();
    }
  },

  isConnected: () => {
    return Boolean(stompClient?.connected);
  },
};

export default webSocketService;
