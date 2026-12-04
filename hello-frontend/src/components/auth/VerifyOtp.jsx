
import { useState } from "react";
import { Link, useLocation, useNavigate } from "react-router-dom";
import { ArrowRight, Mail, MessageCircle } from "lucide-react";
import {
    registerVerifyOtp,
    completeRegistration,
    loginVerifyOtp,
    saveAuthSession,
} from "../../services/authService";
import "./VerifyOtp.css";

function VerifyOtp() {
    const location = useLocation();
    const navigate = useNavigate();

    const details = location.state;

    const [otp, setOtp] = useState("");
    const [loading, setLoading] = useState(false);
    const [error, setError] = useState("");

    // Prevent opening OTP screen without starting authentication.
    if (!details?.email || !details?.mode) {
        return (
            <div className="otp-page">
                <div className="otp-card">
                    <h2>Verification session not found</h2>
                    <p>Please start again from the login or registration page.</p>
                    <Link to="/" className="otp-back-link">Go to login</Link>
                </div>
            </div>
        );
    }

    const handleSubmit = async (e) => {
        e.preventDefault();
        setError("");

        if (!/^[0-9]{6}$/.test(otp)) {
            setError("Please enter the 6-digit OTP.");
            return;
        }

        try {
            setLoading(true);

            if (details.mode === "register") {
                await registerVerifyOtp(details.email, otp);

                const response = await completeRegistration(
                    details.name,
                    details.phoneNumber,
                    details.email
                );

                saveAuthSession(response.data);
            } else {
                const response = await loginVerifyOtp(details.email, otp);
                saveAuthSession(response.data);
            }

            navigate("/chat", { replace: true });
        } catch (err) {
            setError(
                err.response?.data?.message ||
                err.response?.data?.error ||
                "OTP verification failed. Please try again."
            );
        } finally {
            setLoading(false);
        }
    };

    return (
        <div className="otp-page">
            <div className="otp-card">
                <div className="otp-logo">
                    <MessageCircle size={25} />
                </div>

                <h1>Verify your email</h1>

                <p className="otp-description">
                    We've sent a verification code to
                </p>

                <div className="otp-email">
                    <Mail size={17} />
                    <span>{details.email}</span>
                </div>

                <form onSubmit={handleSubmit}>
                    <label htmlFor="otp">Enter 6-digit OTP</label>

                    <input
                        id="otp"
                        className="otp-input"
                        type="text"
                        inputMode="numeric"
                        autoComplete="one-time-code"
                        placeholder="000000"
                        value={otp}
                        onChange={(e) =>
                            setOtp(e.target.value.replace(/\D/g, "").slice(0, 6))
                        }
                        maxLength={6}
                        required
                    />

                    {error && <p className="auth-error">{error}</p>}

                    <button
                        type="submit"
                        className="auth-button"
                        disabled={loading}
                    >
                        {loading ? "Verifying..." : "Verify and continue"}
                        {!loading && <ArrowRight size={19} />}
                    </button>
                </form>

                <Link to={details.mode === "register" ? "/register" : "/"} className="otp-back-link">
                    Back
                </Link>
            </div>
        </div>
    );
}

export default VerifyOtp;
