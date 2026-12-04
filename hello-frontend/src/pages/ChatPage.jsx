
import { useCallback, useEffect, useRef, useState } from "react";
import { useNavigate, useParams } from "react-router-dom";
import {
    ArrowLeft,
    Send,
    Paperclip,
    FileText,
    Download,
    X,
    Image as ImageIcon,
    Trash2
} from "lucide-react";

import messageService from "../services/messageService";
import conversationService from "../services/conversationService";
import webSocketService from "../services/webSocketService";
import userService from "../services/userService";
import { getCurrentUser } from "../services/authService";

import "./ChatPage.css";

const MAX_FILE_SIZE = 25 * 1024 * 1024;

const ALLOWED_FILE_TYPES = [
    "image/jpeg",
    "image/png",
    "image/webp",
    "image/gif",
    "application/pdf",
    "application/msword",
    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
    "application/vnd.ms-excel",
    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
    "application/vnd.ms-powerpoint",
    "application/vnd.openxmlformats-officedocument.presentationml.presentation",
    "text/plain",
    "video/mp4",
    "video/webm",
    "video/quicktime"
];

function formatFileSize(bytes) {
    if (!bytes) return "0 KB";

    if (bytes < 1024 * 1024) {
        return `${(bytes / 1024).toFixed(1)} KB`;
    }

    return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
}

function ChatPage() {
    const { conversationId } = useParams();
    const navigate = useNavigate();

    const currentUser = getCurrentUser();
    const currentPhone = currentUser?.phoneNumber;

    const [messages, setMessages] = useState([]);
    const [conversationName, setConversationName] = useState("Chat");
    const [profilePicture, setProfilePicture] = useState("");
    const [isOnline, setIsOnline] = useState(false);

    const [isContactTyping, setIsContactTyping] = useState(false);

    const [input, setInput] = useState("");
    const [selectedFile, setSelectedFile] = useState(null);
    const [loading, setLoading] = useState(true);
    const [sending, setSending] = useState(false);
    const [uploading, setUploading] = useState(false);
    const [error, setError] = useState("");

    const bottomRef = useRef(null);
    const fileInputRef = useRef(null);

    // Typing indicator references
    const typingTimeoutRef = useRef(null);
    const contactTypingTimeoutRef = useRef(null);
    const isTypingRef = useRef(false);

    const scrollToBottom = () => {
        bottomRef.current?.scrollIntoView({ behavior: "smooth" });
    };

    // Add a new message or update an existing message.
    const addOrUpdateMessage = useCallback((newMessage) => {
        if (!newMessage?.messageId) return;

        setMessages((previous) => {
            const existingIndex = previous.findIndex(
                (message) =>
                    String(message.messageId) === String(newMessage.messageId)
            );

            if (existingIndex !== -1) {
                return previous.map((message, index) =>
                    index === existingIndex
                        ? { ...message, ...newMessage }
                        : message
                );
            }

            return [...previous, newMessage];
        });
    }, []);

    // Handle incoming WebSocket events.
    const handleWebSocketEvent = useCallback((data) => {
        // Handle message status updates.
        if (data.type === "STATUS_UPDATE") {
            setMessages((previous) =>
                previous.map((message) =>
                    String(message.messageId) === String(data.messageId)
                        ? { ...message, status: data.status }
                        : message
                )
            );

            return;
        }

        // Handle Delete for Everyone.
        if (data.type === "MESSAGE_DELETED") {
            setMessages((previous) =>
                previous.map((message) =>
                    String(message.messageId) === String(data.messageId)
                        ? {
                            ...message,
                            content: "This message was deleted",
                            deletedForEveryone: true,
                            attachments: [],
                            replyTo: null
                        }
                        : message
                )
            );

            return;
        }

        // Handle normal messages and attachment updates.
        if (data.messageId) {
            addOrUpdateMessage(data);
        }
    }, [addOrUpdateMessage]);

    // Refresh a particular message after attachment upload.
    const refreshMessage = useCallback(async (messageId) => {
        const response = await messageService.getMessages(conversationId);

        const loadedMessages = Array.isArray(response)
            ? response
            : response?.messages || [];

        const updatedMessage = loadedMessages.find(
            (message) =>
                String(message.messageId) === String(messageId)
        );

        if (updatedMessage) {
            addOrUpdateMessage(updatedMessage);
        }
    }, [conversationId, addOrUpdateMessage]);

    // Stop sending the typing event.
    const stopTyping = useCallback(() => {
        if (typingTimeoutRef.current) {
            clearTimeout(typingTimeoutRef.current);
            typingTimeoutRef.current = null;
        }

        if (isTypingRef.current) {
            isTypingRef.current = false;

            webSocketService.sendTypingStatus(conversationId, false)
                .catch((error) => {
                    console.error(
                        "Unable to send stop typing event:",
                        error
                    );
                });
        }
    }, [conversationId]);

    // Handle typing in the message input.
    const handleTypingInput = (value) => {
        setInput(value);

        if (!value.trim()) {
            stopTyping();
            return;
        }

        // Send typing=true only once until typing stops.
        if (!isTypingRef.current) {
            isTypingRef.current = true;

            webSocketService.sendTypingStatus(conversationId, true)
                .catch((error) => {
                    console.error(
                        "Unable to send typing event:",
                        error
                    );
                });
        }

        // Reset the inactivity timer on every keystroke.
        if (typingTimeoutRef.current) {
            clearTimeout(typingTimeoutRef.current);
        }

        typingTimeoutRef.current = setTimeout(() => {
            stopTyping();
        }, 1200);
    };

    // Initialize chat and WebSocket subscriptions.
    useEffect(() => {
        let active = true;
        let subscription = null;
        let typingSubscription = null;

        const initializeChat = async () => {
            try {
                setLoading(true);
                setError("");

                const [messageResponse, conversations] = await Promise.all([
                    messageService.getMessages(conversationId),
                    conversationService.getConversations()
                ]);

                if (!active) return;

                const loadedMessages = Array.isArray(messageResponse)
                    ? messageResponse
                    : messageResponse?.messages || [];

                setMessages(loadedMessages);

                const conversation = (conversations || []).find(
                    (item) =>
                        String(item.conversationId) === String(conversationId)
                );

                if (conversation) {
                    const otherPhone =
                        conversation.userOne === currentPhone
                            ? conversation.userTwo
                            : conversation.userOne;

                    if (otherPhone) {
                        setConversationName(otherPhone);

                        try {
                            const profile =
                                await userService.searchUser(otherPhone);

                            if (!active) return;

                            setConversationName(profile.name || otherPhone);
                            setProfilePicture(profile.profilePicture || "");
                        } catch (profileError) {
                            console.error(
                                "Unable to load contact profile:",
                                profileError
                            );
                        }

                        if (!active) return;

                        try {
                            const presence =
                                await userService.getUserPresence(otherPhone);

                            if (!active) return;

                            setIsOnline(Boolean(presence.online));
                        } catch (presenceError) {
                            console.error(
                                "Unable to load user presence:",
                                presenceError
                            );
                        }
                    }
                }

                if (!active) return;

                // Existing message subscription.
                subscription =
                    await webSocketService.subscribeConversation(
                        conversationId,
                        (data) => {
                            if (active) {
                                handleWebSocketEvent(data);
                            }
                        }
                    );

                // Typing subscription.
                const newTypingSubscription =
                    await webSocketService.subscribeTyping(
                        conversationId,
                        (data) => {
                            if (!active || data.sender === currentPhone) {
                                return;
                            }

                            setIsContactTyping(Boolean(data.typing));

                            if (contactTypingTimeoutRef.current) {
                                clearTimeout(contactTypingTimeoutRef.current);
                                contactTypingTimeoutRef.current = null;
                            }

                            // Automatically clear typing if stop event is missed.
                            if (data.typing) {
                                contactTypingTimeoutRef.current = setTimeout(
                                    () => {
                                        setIsContactTyping(false);
                                        contactTypingTimeoutRef.current = null;
                                    },
                                    3000
                                );
                            }
                        }
                    );

                // Handle the case where the chat was closed during subscription.
                if (active) {
                    typingSubscription = newTypingSubscription;
                    setLoading(false);
                } else {
                    newTypingSubscription?.unsubscribe();
                }
            } catch (err) {
                console.error("Unable to open chat:", err);

                if (active) {
                    setError(
                        err.response?.data?.message ||
                        err.message ||
                        "Unable to load this conversation."
                    );

                    setLoading(false);
                }
            }
        };

        initializeChat();

        return () => {
            active = false;

            subscription?.unsubscribe();
            typingSubscription?.unsubscribe();

            if (contactTypingTimeoutRef.current) {
                clearTimeout(contactTypingTimeoutRef.current);
                contactTypingTimeoutRef.current = null;
            }

            setIsContactTyping(false);

            // Stop typing when leaving the conversation.
            stopTyping();
        };
    }, [
        conversationId,
        currentPhone,
        handleWebSocketEvent,
        stopTyping
    ]);

    // Scroll to the latest message.
    useEffect(() => {
        scrollToBottom();
    }, [messages]);

    // Handle file selection.
    const handleFileSelect = (event) => {
        const file = event.target.files?.[0];

        // Allow selecting the same file again later.
        event.target.value = "";

        if (!file) return;

        if (file.size > MAX_FILE_SIZE) {
            setError("File size cannot exceed 25 MB.");
            return;
        }

        if (!ALLOWED_FILE_TYPES.includes(file.type)) {
            setError("This file type is not supported.");
            return;
        }

        setError("");
        setSelectedFile(file);
    };

    // Download an attachment.
    const handleDownload = async (attachment) => {
        try {
            setError("");

            const response = await messageService.downloadAttachment(
                attachment.attachmentId
            );

            if (!response?.signedUrl) {
                throw new Error("Download link could not be generated.");
            }

            window.open(
                response.signedUrl,
                "_blank",
                "noopener,noreferrer"
            );
        } catch (err) {
            console.error("Download failed:", err);

            setError(
                err.response?.data?.message ||
                err.message ||
                "Unable to download this file."
            );
        }
    };

    // Send a text message or attachment.
    const handleSendMessage = async (event) => {
        event.preventDefault();

        // Stop typing when the message is sent.
        stopTyping();

        const content = input.trim();
        const fileToSend = selectedFile;

        if ((!content && !fileToSend) || sending || uploading) return;

        let sentMessage = null;

        try {
            setSending(true);
            setError("");

            // The backend requires non-empty message content.
            const messageContent = content || fileToSend.name;

            sentMessage = await messageService.sendMessage(
                conversationId,
                messageContent
            );

            addOrUpdateMessage(sentMessage);
            setInput("");
            setSelectedFile(null);

            if (fileToSend) {
                setSending(false);
                setUploading(true);

                await messageService.uploadAttachment(
                    sentMessage.messageId,
                    fileToSend
                );

                // Reload this message so its saved attachment appears.
                await refreshMessage(sentMessage.messageId);
            }
        } catch (err) {
            console.error("Message or file upload failed:", err);

            setError(
                err.response?.data?.message ||
                err.message ||
                "Message or file could not be sent. Please try again."
            );

            // If the message was created but upload failed, keep it visible.
            if (sentMessage?.messageId) {
                try {
                    await refreshMessage(sentMessage.messageId);
                } catch (refreshError) {
                    console.error(
                        "Unable to refresh message:",
                        refreshError
                    );
                }
            }
        } finally {
            setSending(false);
            setUploading(false);
        }
    };

    // Delete one of your own messages for everyone.
    const handleDeleteMessage = async (messageId) => {
        const confirmed = window.confirm(
            "Are you sure you want to delete this message for everyone?"
        );

        if (!confirmed) return;

        try {
            setError("");

            await messageService.deleteMessageForEveryone(messageId);

            // Update this screen immediately.
            // The WebSocket event updates the other participant's screen.
            setMessages((previous) =>
                previous.map((message) =>
                    String(message.messageId) === String(messageId)
                        ? {
                            ...message,
                            content: "This message was deleted",
                            deletedForEveryone: true,
                            attachments: [],
                            replyTo: null
                        }
                        : message
                )
            );
        } catch (err) {
            console.error("Unable to delete message:", err);

            setError(
                err.response?.data?.message ||
                err.message ||
                "Unable to delete this message."
            );
        }
    };

    // Format message time.
    const formatTime = (dateValue) => {
        if (!dateValue) return "";

        const date = new Date(dateValue);

        if (Number.isNaN(date.getTime())) return "";

        return date.toLocaleTimeString([], {
            hour: "2-digit",
            minute: "2-digit"
        });
    };

    const isImage = (contentType) =>
        contentType?.startsWith("image/");

    const isVideo = (contentType) =>
        contentType?.startsWith("video/");

    return (
        <div className="chat-page">
            <header className="chat-page-header">
                <button
                    className="chat-back-button"
                    onClick={() => navigate("/chat")}
                    aria-label="Back to chats"
                >
                    <ArrowLeft size={22} />
                </button>

                <div className="chat-contact-avatar">
                    {profilePicture ? (
                        <img
                            src={profilePicture}
                            alt={conversationName}
                        />
                    ) : (
                        <span>
                            {conversationName.charAt(0).toUpperCase()}
                        </span>
                    )}
                </div>

                <div className="chat-contact-details">
                    <h2>{conversationName}</h2>

                    <p className={isContactTyping ? "chat-typing-status" : ""}>
                        {isContactTyping
                            ? "typing..."
                            : isOnline
                                ? "Online"
                                : "Offline"}
                    </p>
                </div>
            </header>

            <main className="chat-message-area">
                {loading && (
                    <p className="chat-info-message">
                        Loading messages...
                    </p>
                )}

                {!loading && error && (
                    <p className="chat-error-message">{error}</p>
                )}

                {!loading && !error && messages.length === 0 && (
                    <p className="chat-info-message">
                        No messages yet. Start the conversation!
                    </p>
                )}

                {messages.map((message) => {
                    const isOwnMessage = message.sender === currentPhone;
                    const attachments = message.attachments || [];
                    const isDeleted = message.deletedForEveryone;

                    return (
                        <div
                            key={message.messageId}
                            className={`chat-message-row ${isOwnMessage
                                    ? "own-message-row"
                                    : "other-message-row"
                                }`}
                        >
                            <div
                                className={`chat-message-bubble ${isOwnMessage
                                        ? "own-message"
                                        : "other-message"
                                    }`}
                            >
                                {message.content && (
                                    <p
                                        className={
                                            isDeleted ? "deleted-message" : ""
                                        }
                                    >
                                        {message.content}
                                    </p>
                                )}

                                {!isDeleted && attachments.map((attachment) => (
                                    <div
                                        className="chat-attachment-card"
                                        key={attachment.attachmentId}
                                    >
                                        <div className="chat-attachment-icon">
                                            {isImage(attachment.contentType)
                                                ? <ImageIcon size={23} />
                                                : <FileText size={23} />}
                                        </div>

                                        <div className="chat-attachment-details">
                                            <span className="chat-attachment-name">
                                                {attachment.fileName}
                                            </span>

                                            <span className="chat-attachment-size">
                                                {formatFileSize(attachment.fileSize)}
                                            </span>
                                        </div>

                                        <button
                                            type="button"
                                            className="chat-download-button"
                                            onClick={() => handleDownload(attachment)}
                                            aria-label={`Download ${attachment.fileName}`}
                                            title="Download file"
                                        >
                                            <Download size={19} />
                                        </button>
                                    </div>
                                ))}

                                <div className="chat-message-meta">
                                    <span>{formatTime(message.sentAt)}</span>

                                    {isOwnMessage && (
                                        <span className="chat-message-status">
                                            {message.status === "READ"
                                                ? "✓✓"
                                                : message.status === "DELIVERED"
                                                    ? "✓✓"
                                                    : "✓"}
                                        </span>
                                    )}

                                    {isOwnMessage && !isDeleted && (
                                        <button
                                            type="button"
                                            className="chat-delete-button"
                                            onClick={() =>
                                                handleDeleteMessage(message.messageId)
                                            }
                                            aria-label="Delete message for everyone"
                                            title="Delete for everyone"
                                        >
                                            <Trash2 size={15} />
                                        </button>
                                    )}
                                </div>
                            </div>
                        </div>
                    );
                })}

                <div ref={bottomRef} />
            </main>

            {error && !loading && (
                <div className="chat-inline-error">
                    {error}

                    <button
                        type="button"
                        onClick={() => setError("")}
                        aria-label="Dismiss error"
                    >
                        <X size={15} />
                    </button>
                </div>
            )}

            {selectedFile && (
                <div className="chat-selected-file">
                    <div className="chat-selected-file-icon">
                        <FileText size={22} />
                    </div>

                    <div className="chat-selected-file-details">
                        <span>{selectedFile.name}</span>
                        <small>{formatFileSize(selectedFile.size)}</small>
                    </div>

                    <button
                        type="button"
                        onClick={() => setSelectedFile(null)}
                        disabled={sending || uploading}
                        aria-label="Remove selected file"
                    >
                        <X size={19} />
                    </button>
                </div>
            )}

            <form
                className="chat-input-area"
                onSubmit={handleSendMessage}
            >
                <input
                    ref={fileInputRef}
                    className="chat-file-input"
                    type="file"
                    accept=".jpg,.jpeg,.png,.webp,.gif,.pdf,.doc,.docx,.xls,.xlsx,.ppt,.pptx,.txt,.mp4,.webm,.mov"
                    onChange={handleFileSelect}
                    disabled={loading || sending || uploading}
                />

                <button
                    type="button"
                    className="chat-attachment-button"
                    onClick={() => fileInputRef.current?.click()}
                    disabled={loading || sending || uploading}
                    aria-label="Attach a document"
                    title="Attach file"
                >
                    <Paperclip size={21} />
                </button>

                <input
                    type="text"
                    value={input}
                    onChange={(event) =>
                        handleTypingInput(event.target.value)
                    }
                    placeholder="Type a message..."
                    aria-label="Message"
                    disabled={loading || sending || uploading}
                />

                <button
                    type="submit"
                    disabled={
                        (!input.trim() && !selectedFile) ||
                        sending ||
                        uploading ||
                        loading
                    }
                    aria-label="Send message"
                >
                    {uploading
                        ? <span className="chat-send-loader" />
                        : <Send size={19} />}
                </button>
            </form>
        </div>
    );
}

export default ChatPage;
