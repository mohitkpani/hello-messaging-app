
import { useEffect, useRef, useState } from "react";
import { useNavigate } from "react-router-dom";
import { ArrowLeft, Camera, Save } from "lucide-react";

import userService from "../services/userService";
import "./ProfilePage.css";

function ProfilePage() {
    const navigate = useNavigate();
    const fileInputRef = useRef(null);

    const [profile, setProfile] = useState({
        name: "",
        email: "",
        phoneNumber: "",
        about: "",
        profilePicture: "",
    });

    const [selectedFile, setSelectedFile] = useState(null);
    const [preview, setPreview] = useState("");
    const [loading, setLoading] = useState(true);
    const [saving, setSaving] = useState(false);
    const [error, setError] = useState("");
    const [success, setSuccess] = useState("");

    // Load profile information
    useEffect(() => {
        let active = true;

        const loadProfile = async () => {
            try {
                setLoading(true);
                setError("");

                const data = await userService.getMyProfile();

                if (!active) return;

                setProfile({
                    name: data.name || "",
                    email: data.email || "",
                    phoneNumber: data.phoneNumber || "",
                    about: data.about || "",
                    profilePicture: data.profilePicture || "",
                });
            } catch (err) {
                if (active) {
                    setError(
                        err.response?.data?.message ||
                        "Unable to load your profile."
                    );
                }
            } finally {
                if (active) {
                    setLoading(false);
                }
            }
        };

        loadProfile();

        return () => {
            active = false;
        };
    }, []);

    // Clean up temporary preview URLs
    useEffect(() => {
        return () => {
            if (preview) {
                URL.revokeObjectURL(preview);
            }
        };
    }, [preview]);

    // Handle name and About changes
    const handleChange = (event) => {
        const { name, value } = event.target;

        setProfile((previous) => ({
            ...previous,
            [name]: value,
        }));

        setSuccess("");
        setError("");
    };

    // Select and validate profile photo
    const handlePhotoSelect = (event) => {
        const file = event.target.files?.[0];

        if (!file) return;

        setError("");
        setSuccess("");

        const allowedTypes = [
            "image/jpeg",
            "image/png",
            "image/webp",
        ];

        if (!allowedTypes.includes(file.type)) {
            setError("Please select a JPEG, PNG or WebP image.");
            event.target.value = "";
            return;
        }

        if (file.size > 5 * 1024 * 1024) {
            setError("Profile picture cannot exceed 5 MB.");
            event.target.value = "";
            return;
        }

        setSelectedFile(file);
        setPreview(URL.createObjectURL(file));
    };

    // Save profile information and selected photo
    const handleSave = async (event) => {
        event.preventDefault();

        if (saving) return;

        if (!profile.name.trim()) {
            setError("Name cannot be empty.");
            return;
        }

        try {
            setSaving(true);
            setError("");
            setSuccess("");

            // Step 1: Upload selected photo, if any
            if (selectedFile) {
                await userService.uploadProfilePicture(selectedFile);
            }

            // Step 2: Update name and About
            await userService.updateMyProfile({
                name: profile.name.trim(),
                about: profile.about.trim(),
            });

            // Step 3: Fetch updated profile and fresh signed photo URL
            const freshProfile = await userService.getMyProfile();

            setProfile({
                name: freshProfile.name || "",
                email: freshProfile.email || "",
                phoneNumber: freshProfile.phoneNumber || "",
                about: freshProfile.about || "",
                profilePicture: freshProfile.profilePicture || "",
            });

            // Step 4: Clear selected photo and preview
            setSelectedFile(null);
            setPreview("");

            if (fileInputRef.current) {
                fileInputRef.current.value = "";
            }

            setSuccess("Your profile has been updated successfully.");
        } catch (err) {
            setError(
                err.response?.data?.message ||
                err.message ||
                "Unable to update your profile. Please try again."
            );
        } finally {
            setSaving(false);
        }
    };

    const displayedPicture = preview || profile.profilePicture;

    if (loading) {
        return (
            <div className="profile-page-loading">
                Loading your profile...
            </div>
        );
    }

    return (
        <div className="profile-page">

            {/* Header */}
            <header className="profile-page-header">
                <button
                    type="button"
                    className="profile-back-button"
                    onClick={() => navigate("/chat")}
                    aria-label="Back to dashboard"
                >
                    <ArrowLeft size={21} />
                </button>

                <div>
                    <h1>Edit profile</h1>
                    <p>Manage your HELLO account information</p>
                </div>
            </header>

            <main className="profile-page-content">
                <form onSubmit={handleSave}>

                    {/* Profile photo section */}
                    <section className="profile-photo-section">

                        <div className="profile-photo-wrapper">
                            <div className="profile-photo-preview">
                                {displayedPicture ? (
                                    <img
                                        src={displayedPicture}
                                        alt="Profile"
                                    />
                                ) : (
                                    <span>
                                        {profile.name
                                            .charAt(0)
                                            .toUpperCase() || "U"}
                                    </span>
                                )}
                            </div>

                            <button
                                type="button"
                                className="profile-photo-button"
                                onClick={() =>
                                    fileInputRef.current?.click()
                                }
                                aria-label="Change profile photo"
                            >
                                <Camera size={18} />
                            </button>
                        </div>

                        <h2>{profile.name || "Your name"}</h2>
                        <p>Upload a profile photo</p>

                        <input
                            ref={fileInputRef}
                            type="file"
                            accept="image/jpeg,image/png,image/webp"
                            hidden
                            onChange={handlePhotoSelect}
                        />

                        <button
                            type="button"
                            className="profile-choose-photo"
                            onClick={() =>
                                fileInputRef.current?.click()
                            }
                        >
                            Change photo
                        </button>

                        <small>
                            JPEG, PNG or WebP. Maximum 5 MB.
                        </small>
                    </section>

                    {/* Personal information */}
                    <section className="profile-form-section">
                        <h3>Personal information</h3>

                        <label htmlFor="profile-name">
                            Display name
                        </label>

                        <input
                            id="profile-name"
                            name="name"
                            type="text"
                            maxLength={50}
                            value={profile.name}
                            onChange={handleChange}
                            placeholder="Enter your name"
                            required
                        />

                        <label htmlFor="profile-about">
                            About
                        </label>

                        <textarea
                            id="profile-about"
                            name="about"
                            maxLength={150}
                            rows={4}
                            value={profile.about}
                            onChange={handleChange}
                            placeholder="Write something about yourself..."
                        />

                        <div className="profile-character-count">
                            {profile.about.length}/150
                        </div>
                    </section>

                    {/* Account information */}
                    <section className="profile-form-section">
                        <h3>Account information</h3>

                        <label htmlFor="profile-phone">
                            Phone number
                        </label>

                        <input
                            id="profile-phone"
                            type="text"
                            value={profile.phoneNumber}
                            readOnly
                        />

                        <label htmlFor="profile-email">
                            Email address
                        </label>

                        <input
                            id="profile-email"
                            type="email"
                            value={profile.email}
                            readOnly
                        />

                        <p className="profile-readonly-note">
                            Phone number and email are managed by your account.
                        </p>
                    </section>

                    {/* Error message */}
                    {error && (
                        <div className="profile-message profile-error">
                            {error}
                        </div>
                    )}

                    {/* Success message */}
                    {success && (
                        <div className="profile-message profile-success">
                            {success}
                        </div>
                    )}

                    {/* Save button */}
                    <button
                        type="submit"
                        className="profile-save-button"
                        disabled={saving}
                    >
                        <Save size={18} />
                        {saving ? "Saving..." : "Save changes"}
                    </button>

                </form>
            </main>
        </div>
    );
}

export default ProfilePage;
