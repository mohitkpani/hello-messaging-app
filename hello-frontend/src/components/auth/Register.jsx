
import { useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { User, Phone, Mail, ArrowRight, MessageCircle } from "lucide-react";
import { registerSendOtp } from "../../services/authService";
import "./Register.css";

function Register() {
    const [form, setForm] = useState({
        name: "",
        phoneNumber: "",
        email: "",
    });

    const [loading, setLoading] = useState(false);
    const [error, setError] = useState("");
    const navigate = useNavigate();

    const handleChange = (e) => {
        setForm({ ...form, [e.target.name]: e.target.value });
    };

    const handleSubmit = async (e) => {
        e.preventDefault();
        setError("");

        if (!/^[0-9]{10}$/.test(form.phoneNumber.trim())) {
            setError("Enter a valid 10-digit mobile number.");
            return;
        }

        try {
            setLoading(true);

            await registerSendOtp(
                form.name,
                form.phoneNumber,
                form.email
            );

            navigate("/verify-otp", {
                state: {
                    ...form,
                    email: form.email.trim().toLowerCase(),
                    mode: "register",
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
            <div className="auth-card register-card">
                <div className="auth-logo">
                    <div className="auth-logo-icon">
                        <MessageCircle size={25} />
                    </div>
                    <span>HELLO</span>
                </div>

                <div className="auth-heading">
                    <h1>Create your account</h1>
                    <p>Join HELLO and start connecting with people.</p>
                </div>

                <form onSubmit={handleSubmit}>
                    <label htmlFor="name">Full name</label>
                    <div className="auth-input-wrapper">
                        <User size={19} />
                        <input
                            id="name"
                            name="name"
                            type="text"
                            placeholder="Enter your full name"
                            value={form.name}
                            onChange={handleChange}
                            required
                            maxLength={100}
                        />
                    </div>

                    <label htmlFor="phoneNumber">Mobile number</label>
                    <div className="auth-input-wrapper">
                        <Phone size={19} />
                        <input
                            id="phoneNumber"
                            name="phoneNumber"
                            type="tel"
                            placeholder="10-digit mobile number"
                            value={form.phoneNumber}
                            onChange={handleChange}
                            required
                            maxLength={10}
                        />
                    </div>

                    <label htmlFor="registerEmail">Email address</label>
                    <div className="auth-input-wrapper">
                        <Mail size={19} />
                        <input
                            id="registerEmail"
                            name="email"
                            type="email"
                            placeholder="Enter your email"
                            value={form.email}
                            onChange={handleChange}
                            required
                        />
                    </div>

                    {error && <p className="auth-error">{error}</p>}

                    <button
                        type="submit"
                        className="auth-button"
                        disabled={loading}
                    >
                        {loading ? "Sending OTP..." : "Create account"}
                        {!loading && <ArrowRight size={19} />}
                    </button>
                </form>

                <p className="auth-footer">
                    Already have an account? <Link to="/">Sign in</Link>
                </p>

                <div className="auth-security">
                    We'll verify your email before creating your account.
                </div>
            </div>
        </div>
    );
}

export default Register;
