
import { useEffect, useMemo, useState } from "react";
import {
    MessageCircle,
    Search,
    Users,
    CircleUserRound,
    Settings,
    LogOut,
    Menu,
    RefreshCw,
    UserPlus,
    X,
} from "lucide-react";
import { useNavigate } from "react-router-dom";

import {
    getCurrentUser,
    logout,
} from "../../services/authService";

import userService from "../../services/userService";
import contactService from "../../services/contactService";
import conversationService from "../../services/conversationService";

import "./ChatDashboard.css";

function ChatDashboard() {
    const [activeTab, setActiveTab] = useState("chats");
    const [search, setSearch] = useState("");

    const [profile, setProfile] = useState(null);
    const [contacts, setContacts] = useState([]);
    const [conversations, setConversations] = useState([]);

    const [loading, setLoading] = useState(true);
    const [actionLoading, setActionLoading] = useState("");
    const [error, setError] = useState("");
    const [notice, setNotice] = useState("");

    // Add contact states
    const [showAddContact, setShowAddContact] = useState(false);
    const [phoneSearch, setPhoneSearch] = useState("");
    const [searchedUser, setSearchedUser] = useState(null);
    const [searchingUser, setSearchingUser] = useState(false);

    const navigate = useNavigate();
    const loggedInUser = getCurrentUser();

    // Load dashboard data
    const loadDashboard = async () => {
        setLoading(true);
        setError("");

        try {
            const results = await Promise.allSettled([
                userService.getMyProfile(),
                contactService.getContacts(),
                conversationService.getConversations(),
            ]);

            if (results[0].status === "fulfilled") {
                setProfile(results[0].value);
            }

            if (results[1].status === "fulfilled") {
                setContacts(results[1].value || []);
            }

            if (results[2].status === "fulfilled") {
                setConversations(results[2].value || []);
            }

            if (results.some(result => result.status === "rejected")) {
                setError(
                    "Some dashboard information could not be loaded. Please refresh."
                );
            }
        } catch {
            setError("Unable to load dashboard information.");
        } finally {
            setLoading(false);
        }
    };

    useEffect(() => {
        loadDashboard();
    }, []);

    const currentPhone =
        profile?.phoneNumber || loggedInUser?.phoneNumber;

    const displayName =
        profile?.name || loggedInUser?.name || "HELLO User";

    const avatarLetter = displayName.charAt(0).toUpperCase();

    // Find the other participant in a conversation
    const getOtherParticipant = (conversation) => {
        const first = conversation.userOne;
        const second = conversation.userTwo;

        const firstPhone =
            typeof first === "string" ? first : first?.phoneNumber;

        const secondPhone =
            typeof second === "string" ? second : second?.phoneNumber;

        if (firstPhone === currentPhone) return secondPhone || null;
        if (secondPhone === currentPhone) return firstPhone || null;

        return null;
    };

    const getContactForConversation = (conversation) => {
        const otherPhone = getOtherParticipant(conversation);

        return contacts.find(
            contact => contact.phoneNumber === otherPhone
        );
    };

    // Search contacts
    const filteredContacts = useMemo(() => {
        const query = search.trim().toLowerCase();

        if (!query) return contacts;

        return contacts.filter(contact =>
            `${contact.name || ""} ${contact.phoneNumber || ""}`
                .toLowerCase()
                .includes(query)
        );
    }, [contacts, search]);

    // Search conversations
    const filteredConversations = useMemo(() => {
        const query = search.trim().toLowerCase();

        if (!query) return conversations;

        return conversations.filter(conversation => {
            const otherPhone = getOtherParticipant(conversation);

            const contact = contacts.find(
                item => item.phoneNumber === otherPhone
            );

            const searchableText = [
                contact?.name,
                contact?.phoneNumber,
                otherPhone,
            ]
                .filter(Boolean)
                .join(" ")
                .toLowerCase();

            return searchableText.includes(query);
        });
    }, [conversations, contacts, search, currentPhone]);

    // Change navigation tab
    const handleTabChange = (tab) => {
        setActiveTab(tab);
        setSearch("");
        setNotice("");
        setError("");
        setShowAddContact(false);
        setSearchedUser(null);
    };

    // Logout
    const handleLogout = () => {
        logout();
        navigate("/", { replace: true });
    };

    // Search registered HELLO user
    const handleSearchUser = async () => {
        const phone = phoneSearch.trim();

        if (!/^\d{10}$/.test(phone)) {
            setError("Enter a valid 10-digit phone number.");
            return;
        }

        if (phone === currentPhone) {
            setError("You cannot add your own number.");
            return;
        }

        setSearchingUser(true);
        setError("");
        setNotice("");
        setSearchedUser(null);

        try {
            const result = await userService.searchUser(phone);

            if (!result || !result.phoneNumber) {
                setError("No registered HELLO user found.");
                return;
            }

            const alreadyAdded = contacts.some(
                contact => contact.phoneNumber === result.phoneNumber
            );

            if (alreadyAdded) {
                setError("This user is already in your contacts.");
                return;
            }

            setSearchedUser(result);
        } catch (err) {
            setError(
                err.response?.data?.message ||
                "User not found or unable to search."
            );
        } finally {
            setSearchingUser(false);
        }
    };

    // Add searched user to contacts
    const handleAddContact = async () => {
        if (!searchedUser?.phoneNumber) return;

        const phone = searchedUser.phoneNumber;

        setActionLoading(phone);
        setError("");
        setNotice("");

        try {
            await contactService.addContact(phone);

            const updatedContacts =
                await contactService.getContacts();

            setContacts(updatedContacts || []);

            setNotice(
                `${searchedUser.name} added to your contacts.`
            );

            setSearchedUser(null);
            setPhoneSearch("");
            setShowAddContact(false);
        } catch (err) {
            setError(
                err.response?.data?.message ||
                "Unable to add this contact."
            );
        } finally {
            setActionLoading("");
        }
    };

    // Start conversation and open the individual chat page
    const handleStartConversation = async (phoneNumber) => {
        setActionLoading(phoneNumber);
        setError("");
        setNotice("");

        try {
            const result =
                await conversationService.startConversation(phoneNumber);

            if (!result?.conversationId) {
                throw new Error(
                    "Conversation ID was not returned by the server."
                );
            }

            const updatedConversations =
                await conversationService.getConversations();

            setConversations(updatedConversations || []);
            setActiveTab("chats");
            setSearch("");

            navigate(`/chat/${result.conversationId}`);
        } catch (err) {
            setError(
                err.response?.data?.message ||
                err.message ||
                "Unable to start conversation. Please try again."
            );
        } finally {
            setActionLoading("");
        }
    };

    // Open an existing conversation
    const handleOpenConversation = (conversationId) => {
        if (!conversationId) return;

        navigate(`/chat/${conversationId}`);
    };

    // Open profile editing page
    const handleEditProfile = () => {
        navigate("/profile");
    };

    return (
        <div className="hello-dashboard">

            {/* Sidebar */}
            <aside className="hello-sidebar">

                {/* Header */}
                <header className="hello-sidebar-header">
                    <div className="hello-brand">
                        <div className="hello-brand-icon">
                            <MessageCircle size={25} />
                        </div>
                        <span>HELLO</span>
                    </div>

                    <div className="hello-header-actions">
                        <button
                            className="hello-icon-button"
                            title="New chat"
                            onClick={() => handleTabChange("contacts")}
                        >
                            <MessageCircle size={21} />
                        </button>

                        <button
                            className="hello-icon-button"
                            title="Settings"
                            onClick={() => handleTabChange("settings")}
                        >
                            <Menu size={22} />
                        </button>
                    </div>
                </header>

                {/* Navigation */}
                <nav className="hello-navigation">
                    <button
                        className={activeTab === "chats" ? "active" : ""}
                        onClick={() => handleTabChange("chats")}
                    >
                        <MessageCircle size={19} />
                        <span>Chats</span>
                    </button>

                    <button
                        className={activeTab === "contacts" ? "active" : ""}
                        onClick={() => handleTabChange("contacts")}
                    >
                        <Users size={19} />
                        <span>Contacts</span>
                    </button>

                    <button
                        className={activeTab === "profile" ? "active" : ""}
                        onClick={() => handleTabChange("profile")}
                    >
                        <CircleUserRound size={19} />
                        <span>Profile</span>
                    </button>
                </nav>

                {/* Search */}
                {activeTab !== "profile" &&
                    activeTab !== "settings" && (
                        <div className="hello-search">
                            <Search size={19} />

                            <input
                                type="text"
                                placeholder={
                                    activeTab === "contacts"
                                        ? "Search contacts"
                                        : "Search conversations"
                                }
                                value={search}
                                onChange={e => setSearch(e.target.value)}
                            />
                        </div>
                    )}

                {/* Main Sidebar Content */}
                <div className="hello-conversation-list">

                    {error && (
                        <div className="hello-dashboard-message error">
                            {error}
                        </div>
                    )}

                    {notice && (
                        <div className="hello-dashboard-message success">
                            {notice}
                        </div>
                    )}

                    {loading ? (
                        <div className="hello-empty-list">
                            <RefreshCw size={28} />
                            <p>Loading your HELLO account...</p>
                        </div>
                    ) : (
                        <>

                            {/* Chats */}
                            {activeTab === "chats" && (
                                <>
                                    {filteredConversations.length === 0 ? (
                                        <div className="hello-empty-list">
                                            <MessageCircle size={35} />
                                            <h3>No conversations yet</h3>
                                            <p>
                                                Start a conversation with someone
                                                from your contacts.
                                            </p>

                                            <button
                                                className="hello-list-action"
                                                onClick={() =>
                                                    handleTabChange("contacts")
                                                }
                                            >
                                                Find contacts
                                            </button>
                                        </div>
                                    ) : (
                                        filteredConversations.map(
                                            conversation => {
                                                const contact =
                                                    getContactForConversation(
                                                        conversation
                                                    );

                                                const name =
                                                    contact?.name ||
                                                    getOtherParticipant(
                                                        conversation
                                                    ) ||
                                                    "Conversation";

                                                return (
                                                    <div
                                                        className="hello-person-row"
                                                        key={conversation.conversationId}
                                                        onClick={() =>
                                                            handleOpenConversation(
                                                                conversation.conversationId
                                                            )
                                                        }
                                                        onKeyDown={event => {
                                                            if (
                                                                event.key === "Enter" ||
                                                                event.key === " "
                                                            ) {
                                                                event.preventDefault();
                                                                handleOpenConversation(
                                                                    conversation.conversationId
                                                                );
                                                            }
                                                        }}
                                                        role="button"
                                                        tabIndex={0}
                                                        style={{ cursor: "pointer" }}
                                                    >
                                                        <div className="hello-person-avatar">
                                                            {contact?.profilePicture ? (
                                                                <img
                                                                    src={contact.profilePicture}
                                                                    alt={name}
                                                                />
                                                            ) : (
                                                                name.charAt(0).toUpperCase()
                                                            )}
                                                        </div>

                                                        <div className="hello-person-details">
                                                            <h3>{name}</h3>
                                                            <p>
                                                                {contact?.phoneNumber ||
                                                                    "Conversation"}
                                                            </p>
                                                        </div>
                                                    </div>
                                                );
                                            }
                                        )
                                    )}
                                </>
                            )}

                            {/* Contacts */}
                            {activeTab === "contacts" && (
                                <>
                                    <div className="hello-add-contact">
                                        <button
                                            className="hello-add-contact-toggle"
                                            onClick={() => {
                                                setShowAddContact(!showAddContact);
                                                setSearchedUser(null);
                                                setPhoneSearch("");
                                                setError("");
                                                setNotice("");
                                            }}
                                        >
                                            {showAddContact ? (
                                                <>
                                                    <X size={17} />
                                                    Cancel
                                                </>
                                            ) : (
                                                <>
                                                    <UserPlus size={17} />
                                                    Add Contact
                                                </>
                                            )}
                                        </button>

                                        {showAddContact && (
                                            <div className="hello-add-contact-form">
                                                <input
                                                    type="tel"
                                                    maxLength={10}
                                                    placeholder="Enter 10-digit phone number"
                                                    value={phoneSearch}
                                                    onChange={e => {
                                                        setPhoneSearch(
                                                            e.target.value.replace(
                                                                /\D/g,
                                                                ""
                                                            )
                                                        );
                                                        setSearchedUser(null);
                                                        setError("");
                                                    }}
                                                />

                                                <button
                                                    onClick={handleSearchUser}
                                                    disabled={searchingUser}
                                                >
                                                    {searchingUser
                                                        ? "Searching..."
                                                        : "Search"}
                                                </button>

                                                {searchedUser && (
                                                    <div className="hello-search-result">
                                                        <div className="hello-person-avatar">
                                                            {searchedUser.profilePicture ? (
                                                                <img
                                                                    src={searchedUser.profilePicture}
                                                                    alt={searchedUser.name}
                                                                />
                                                            ) : (
                                                                searchedUser.name
                                                                    ?.charAt(0)
                                                                    .toUpperCase() || "U"
                                                            )}
                                                        </div>

                                                        <div className="hello-person-details">
                                                            <h3>{searchedUser.name}</h3>
                                                            <p>{searchedUser.phoneNumber}</p>
                                                        </div>

                                                        <button
                                                            className="hello-chat-action"
                                                            onClick={handleAddContact}
                                                            disabled={
                                                                actionLoading ===
                                                                searchedUser.phoneNumber
                                                            }
                                                        >
                                                            {actionLoading ===
                                                                searchedUser.phoneNumber
                                                                ? "Adding..."
                                                                : "Add"}
                                                        </button>
                                                    </div>
                                                )}
                                            </div>
                                        )}
                                    </div>

                                    {filteredContacts.length === 0 ? (
                                        <div className="hello-empty-list">
                                            <Users size={35} />
                                            <h3>No contacts found</h3>
                                            <p>
                                                {contacts.length === 0
                                                    ? "Search for a registered HELLO user to add your first contact."
                                                    : "Try another name or phone number."}
                                            </p>
                                        </div>
                                    ) : (
                                        filteredContacts.map(contact => (
                                            <div
                                                className="hello-person-row"
                                                key={contact.id}
                                            >
                                                <div className="hello-person-avatar">
                                                    {contact.profilePicture ? (
                                                        <img
                                                            src={contact.profilePicture}
                                                            alt={contact.name}
                                                        />
                                                    ) : (
                                                        contact.name
                                                            ?.charAt(0)
                                                            .toUpperCase() || "U"
                                                    )}
                                                </div>

                                                <div className="hello-person-details">
                                                    <h3>{contact.name}</h3>
                                                    <p>{contact.phoneNumber}</p>
                                                </div>

                                                <button
                                                    className="hello-chat-action"
                                                    disabled={
                                                        actionLoading ===
                                                        contact.phoneNumber
                                                    }
                                                    onClick={() =>
                                                        handleStartConversation(
                                                            contact.phoneNumber
                                                        )
                                                    }
                                                >
                                                    {actionLoading ===
                                                        contact.phoneNumber
                                                        ? "Opening..."
                                                        : "Chat"}
                                                </button>
                                            </div>
                                        ))
                                    )}
                                </>
                            )}

                            {/* Profile */}
                            {activeTab === "profile" && (
                                <div className="hello-profile">

                                    <div className="hello-profile-avatar">
                                        {profile?.profilePicture ? (
                                            <img
                                                src={profile.profilePicture}
                                                alt={displayName}
                                            />
                                        ) : (
                                            avatarLetter
                                        )}
                                    </div>

                                    <h3>{displayName}</h3>

                                    <p>
                                        {profile?.email ||
                                            loggedInUser?.email ||
                                            ""}
                                    </p>

                                    <p>{currentPhone || ""}</p>

                                    <p>
                                        {profile?.about ||
                                            "Hey there! I am using HELLO."}
                                    </p>

                                    {/* Edit Profile Button */}
                                    <button
                                        type="button"
                                        className="hello-edit-profile-button"
                                        onClick={handleEditProfile}
                                    >
                                        Edit Profile
                                    </button>

                                </div>
                            )}

                            {/* Settings */}
                            {activeTab === "settings" && (
                                <div className="hello-empty-list">
                                    <Settings size={35} />
                                    <h3>Settings</h3>

                                    <button
                                        className="hello-logout-button"
                                        onClick={handleLogout}
                                    >
                                        <LogOut size={18} />
                                        Log out
                                    </button>
                                </div>
                            )}

                        </>
                    )}
                </div>

                {/* Footer */}
                <footer className="hello-sidebar-footer">
                    <button onClick={handleLogout}>
                        <LogOut size={19} />
                        Log out
                    </button>
                </footer>

            </aside>

            {/* Main Chat Area */}
            <main className="hello-main">
                <div className="hello-welcome">
                    <div className="hello-welcome-icon">
                        <MessageCircle size={48} />
                    </div>

                    <h1>Welcome to HELLO</h1>

                    <p>
                        Send messages, share files and stay connected
                        with the people who matter.
                    </p>

                    <button
                        className="hello-start-button"
                        onClick={() => handleTabChange("contacts")}
                    >
                        <MessageCircle size={19} />
                        Start a conversation
                    </button>
                </div>
            </main>

        </div>
    );
}

export default ChatDashboard;
