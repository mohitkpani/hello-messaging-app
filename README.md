# 💬 HELLO – Real-Time Messaging Application

<div align="center">

<p align="center">
  <img src="hello-frontend/src/assets/hello-banner.png" width="230" height="200" alt="HELLO Logo">
</p>

### 🌐 Connect. Chat. Stay in Touch.

**A modern, full-stack, real-time one-to-one messaging application.**

<br/>

[🚀 **LIVE DEMO**](https://hello-frontend-nine.vercel.app)

<br/>

![React](https://img.shields.io/badge/React-20232A?style=for-the-badge&logo=react&logoColor=61DAFB)
![Vite](https://img.shields.io/badge/Vite-646CFF?style=for-the-badge&logo=vite&logoColor=white)
![Java](https://img.shields.io/badge/Java_21-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-6DB33F?style=for-the-badge&logo=springboot&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-316192?style=for-the-badge&logo=postgresql&logoColor=white)

</div>

---

## 🌟 About HELLO

**HELLO** is a modern messaging application designed to make private communication simple, fast, and reliable.

Built with React and Spring Boot, HELLO provides real-time one-to-one conversations, online presence, typing indicators, message status updates, and file sharing through a responsive interface.

## ✨ Key Features

| Feature                     | Description                              |
| --------------------------- | ---------------------------------------- |
| 🔐 Email OTP Authentication | Verify users through email OTP           |
| 💬 One-to-One Chat          | Private conversations between users      |
| ⚡ Real-Time Messaging      | Instant communication using WebSockets   |
| ✓ Message Status            | Sent, delivered and read indicators      |
| ⌨️ Typing Indicators        | See when someone is typing               |
| 🟢 Online Presence          | Online and offline user status           |
| 📎 File Sharing             | Share images, PDFs, documents and videos |
| ☁️ Cloud Storage            | Supabase Storage integration             |
| 👤 Profile Management       | Update profile details and pictures      |
| 🗑️ Delete for Everyone      | Remove sent messages                     |
| 📱 Responsive Design        | Mobile and desktop support               |

## 🛠️ Technology Stack

### 🎨 Frontend

- ⚛️ React.js
- ⚡ Vite
- 🟨 JavaScript
- 🔗 Axios
- 🔄 SockJS
- 💬 STOMP

### ⚙️ Backend

- ☕ Java 21
- 🍃 Spring Boot
- 🔒 Spring Security
- 🗄️ Spring Data JPA
- 🔌 Spring WebSocket
- 🔑 JWT Authentication
- 📦 Maven

### 🗃️ Database & Cloud Services

- 🐘 PostgreSQL
- 🌐 Neon Database
- ☁️ Supabase Storage
- 📧 Brevo Email API

### 🚀 Deployment & Tools

- ▲ Vercel – Frontend Hosting
- 🌍 Render – Backend Hosting
- 🐙 GitHub – Version Control
- 🖥️ Visual Studio Code / Spring Tool Suite

## 🏗️ Project Architecture

```text
HELLO
│
├── hello-frontend/
│   ├── public/
│   ├── src/
│   │   ├── components/
│   │   ├── pages/
│   │   ├── services/
│   │   └── assets/
│   ├── package.json
│   └── vite.config.js
│
├── Hello/
│   ├── src/main/java/
│   │   └── com/hello/
│   │       ├── config/
│   │       ├── controller/
│   │       ├── service/
│   │       ├── repository/
│   │       ├── security/
│   │       └── entity/
│   ├── src/main/resources/
│   ├── pom.xml
│   └── Dockerfile
│
├── assets/
│   └── hello-banner.png
│
└── README.md
```

## 🔄 How HELLO Works

1. 🔐 Users register or verify their email using OTP.
2. 🔑 The backend authenticates users and issues JWT tokens.
3. 👥 Users discover other users and start private conversations.
4. ⚡ Messages are exchanged through WebSocket connections.
5. ✓ Message delivery and read statuses are updated.
6. ☁️ File attachments are stored using Supabase Storage.

## 💻 Run Locally

### 📋 Prerequisites

Make sure you have installed:

- Java 21
- Node.js and npm
- PostgreSQL
- Git

### 1️⃣ Clone the Repository

```bash
git clone https://github.com/mohitkpani/hello-messaging-app.git

cd hello-messaging-app
```

### 2️⃣ Start the Backend

```bash
cd Hello
```

Configure your local database connection and required environment variables.

**Windows:**

```powershell
.\mvnw.cmd spring-boot:run
```

**Linux / macOS:**

```bash
./mvnw spring-boot:run
```

Backend runs locally at:

`http://localhost:8080`

### 3️⃣ Start the Frontend

Open another terminal:

```bash
cd hello-frontend

npm install

npm run dev
```

Frontend runs locally at:

`http://localhost:5173`

## 🔐 Environment Configuration

Configure the required credentials and environment variables for:

- PostgreSQL / Neon Database
- JWT Authentication
- Supabase Storage
- Brevo Email API

⚠️ **Important:** Never commit passwords, API keys, JWT secrets, or other sensitive credentials to GitHub.

## 🚀 Live Application

<div align="center">

### Ready to experience HELLO?

💬 Connect with people. Communicate in real time.

<br/>

[🌐 **OPEN HELLO – LIVE DEMO**](https://hello-frontend-nine.vercel.app)

</div>

## 🔮 Future Improvements

- 👥 Group Conversations
- 🔔 Push Notifications
- 🔍 Message Search
- 🎨 Additional Chat Customization

## 👨‍💻 Author

**Mohit Kumar Pani**

🐙 [GitHub Profile](https://github.com/mohitkpani)

---

<div align="center">

### 💚 HELLO

**Connecting people, one message at a time.**

⭐ If you like this project, consider giving the repository a star!

</div>
