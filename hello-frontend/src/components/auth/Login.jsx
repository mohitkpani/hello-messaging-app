
import { useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { Mail, ArrowRight, MessageCircle } from "lucide-react";
import { loginSendOtp } from "../../services/authService";
import "./Login.css";

function Login() {
    const [email, setEmail] = useState("");
    const [loading, setLoading] = useState(false);
    const [error, setError] = useState("");

    const navigate = useNavigate();

    const handleSubmit = async (e) => {
        e.preventDefault();
        setError("");

        if (!email.trim()) {
            setError("Please enter your email address.");
            return;
        }

        try {
            setLoading(true);

            await loginSendOtp(email);

            navigate("/verify-otp", {
                state: {
                    email: email.trim().toLowerCase(),
                    mode: "login",
                },
            });
        } catch (err) {
            setError(
                err.response?.data?.message ||
                err.response?.data?.error ||
                "Unable to send OTP. Please try again."
            );
        } finally {
            setLoading(false);
        }
    };

    return (
        <div className="auth-page">
            <div className="auth-card">
                <div className="auth-logo">
                    <div className="auth-logo-icon">
                        <MessageCircle size={25} />
                    </div>
                    <span>HELLO</span>
                </div>

                <div className="auth-heading">
                    <h1>Welcome back</h1>
                    <p>Sign in to continue your conversations.</p>
                </div>

                <form onSubmit={handleSubmit}>
                    <label htmlFor="email">Email address</label>

                    <div className="auth-input-wrapper">
                        <Mail size={19} />
                        <input
                            id="email"
                            type="email"
                            placeholder="Enter your email"
                            value={email}
                            onChange={(e) => setEmail(e.target.value)}
                            required
                        />
                    </div>

                    {error && <p className="auth-error">{error}</p>}

                    <button
                        type="submit"
                        className="auth-button"
                        disabled={loading}
                    >
                        {loading ? "Sending OTP..." : "Continue with email"}
                        {!loading && <ArrowRight size={19} />}
                    </button>
                </form>

                <p className="auth-footer">
                    New to HELLO? <Link to="/register">Create an account</Link>
                </p>

                <div className="auth-security">
                    Your account is protected with email verification.
                </div>
            </div>
        </div>
    );
}

export default Login;
