<p align="center">
  <img src="https://img.shields.io/badge/Node.js-v20+-339933?style=for-the-badge&logo=node.js&logoColor=white" />
  <img src="https://img.shields.io/badge/TypeScript-3178C6?style=for-the-badge&logo=typescript&logoColor=white" />
  <img src="https://img.shields.io/badge/React-19-61DAFB?style=for-the-badge&logo=react&logoColor=black" />
  <img src="https://img.shields.io/badge/PostgreSQL-4169E1?style=for-the-badge&logo=postgresql&logoColor=white" />
  <img src="https://img.shields.io/badge/Prisma-2D3748?style=for-the-badge&logo=prisma&logoColor=white" />
  <img src="https://img.shields.io/badge/Socket.io-010101?style=for-the-badge&logo=socket.io&logoColor=white" />
  <img src="https://img.shields.io/badge/TailwindCSS-v4-06B6D4?style=for-the-badge&logo=tailwindcss&logoColor=white" />
</p>

<h1 align="center">🏆 S-Mart — Fullstack E-Commerce Platform</h1>

<p align="center">
  <strong>A production-ready, fullstack e-commerce platform built with Clean Architecture & Domain-Driven Design.</strong>
  <br />
  Featuring real-time chat, AI-powered semantic search, VNPay payment integration, and a comprehensive admin dashboard.
</p>

<p align="center">
  <a href="https://s-mart-ecommerce.vercel.app/"><strong>🌐 Live Demo</strong></a> &nbsp;·&nbsp;
  <a href="#-architecture"><strong>🏗 Architecture</strong></a> &nbsp;·&nbsp;
  <a href="#-features"><strong>✨ Features</strong></a> &nbsp;·&nbsp;
  <a href="#-getting-started"><strong>🚀 Getting Started</strong></a>
</p>

---

<p align="center">
  <img src="doc/demo-screenshot.png" alt="S-Mart Homepage" width="100%" />
</p>

---

## ✨ Features

| Category | Details |
|---|---|
| **🔐 Authentication** | JWT + BCrypt, OTP email verification, Google OAuth 2.0, Role-based access (Admin/Customer) |
| **🛒 Shopping** | Product variants (Size/Color), real-time cart sync, coupon system, product reviews with images |
| **💳 Payment** | VNPay (Sandbox) integration, COD support, auto order status management |
| **💬 Real-time Chat** | Socket.io-based live chat between customers & admin with unread message indicators |
| **🔔 Notifications** | Instant push notifications for order status changes via WebSocket |
| **🤖 AI Search** | Google Gemini vector embeddings for semantic search — understands intent, not just keywords |
| **🔍 Text Search** | Vietnamese-optimized search (diacritics-insensitive, multi-field, tokenized) |
| **📊 Admin Dashboard** | Revenue charts (monthly/yearly), order analytics, product/category/user CRUD, PDF report export |
| **☁️ Cloud Upload** | Cloudinary integration for product & review images |

---

## 🏗 Architecture

The backend follows **Clean Architecture** with **Domain-Driven Design (DDD)** principles, ensuring clear separation of concerns and high maintainability.

```
backend/
├── src/
│   ├── domain/                # 🧠 Core Business Logic (Zero Dependencies)
│   │   ├── entities/          #    Order, Product, User entities
│   │   ├── value-objects/     #    Money, Email, OrderStatus
│   │   ├── services/          #    Domain services (pricing, validation)
│   │   └── __tests__/         #    Unit tests for domain logic
│   │
│   ├── application/           # 📋 Use Cases & Business Rules
│   │   └── use-cases/         #    PlaceOrder, ProcessPayment, etc.
│   │
│   ├── infrastructure/        # 🔧 External Concerns
│   │   ├── persistence/       #    Prisma ORM repositories
│   │   ├── external-services/ #    VNPay, Cloudinary, Gemini AI
│   │   ├── security/          #    JWT, BCrypt implementations
│   │   ├── socket/            #    Socket.io real-time services
│   │   └── config/            #    Environment & app configuration
│   │
│   └── interface/             # 🌐 HTTP Layer
│       ├── routes/            #    Express route handlers
│       └── middlewares/       #    Auth, CORS, error handling
│
frontend/
├── src/
│   ├── components/            #    Reusable UI components
│   ├── pages/                 #    Route-level page components
│   │   └── admin/             #    Admin dashboard pages
│   ├── layouts/               #    MainLayout, AdminLayout, AuthLayout
│   ├── services/              #    API service layer (Axios)
│   ├── context/               #    AuthContext, CartContext (React Context)
│   └── hooks/                 #    Custom hooks (useUnreadChat, etc.)
```

### System Design

```mermaid
graph TB
    subgraph Frontend["Frontend (React + Vite)"]
        UI[UI Components]
        CTX[Context State]
        SVC[API Services]
    end

    subgraph Backend["Backend (Node.js + TypeScript)"]
        RT[Express Routes]
        UC[Use Cases]
        DOM[Domain Layer]
        REPO[Prisma Repositories]
    end

    subgraph External["External Services"]
        DB[(PostgreSQL)]
        VNPAY[VNPay Gateway]
        GEMINI[Google Gemini AI]
        CLOUD[Cloudinary CDN]
        SMTP[SMTP Email]
    end

    UI --> CTX
    CTX --> SVC
    SVC -->|REST API| RT
    SVC <-->|WebSocket| SOCK[Socket.io]
    RT --> UC --> DOM --> REPO --> DB
    UC --> VNPAY
    UC --> GEMINI
    UC --> CLOUD
    UC --> SMTP
    SOCK --> RT
```

---

## 🛠 Tech Stack

### Backend
| Technology | Purpose |
|---|---|
| **Node.js v20+** & **TypeScript** | Runtime & type safety |
| **Express.js** | HTTP framework |
| **Prisma ORM** | Type-safe database access & migrations |
| **PostgreSQL** | Primary relational database |
| **Socket.io** | Real-time bidirectional communication |
| **JWT + BCrypt** | Authentication & password hashing |
| **Google Gemini AI** | Vector embeddings for semantic search |
| **Cloudinary** | Cloud-based image management |
| **Nodemailer** | Email OTP & notifications |

### Frontend
| Technology | Purpose |
|---|---|
| **React 19** + **Vite** | SPA framework & build tool |
| **TailwindCSS v4** | Utility-first CSS framework |
| **Framer Motion** | Animations & transitions |
| **Recharts** | Dashboard data visualization |
| **Socket.io-client** | Real-time WebSocket client |
| **React Router v6** | Client-side routing |
| **React Toastify** | Toast notifications |

---

## 🚀 Getting Started

### Prerequisites

- **Node.js** v20+ & **npm**
- **PostgreSQL** (local or cloud instance)

### 1. Clone the Repository

```bash
git clone https://github.com/huynh159/sport-ecommerce.git
cd sport-ecommerce
```

### 2. Setup Backend

```bash
cd backend
cp .env.example .env        # Configure your environment variables
npm install
npx prisma db push          # Push schema to database
npx prisma db seed          # Seed sample data
npm run dev                 # Start dev server at http://localhost:8080
```

### 3. Setup Frontend

```bash
cd frontend
npm install
npm run dev                 # Start dev server at http://localhost:3001
```

### 4. Demo Accounts

| Role | Email | Password |
|---|---|---|
| 🔑 Admin | `admin@smart.com` | `123456` |
| 👤 Customer | `customer@gmail.com` | `123456` |

---

## 📁 Project Documentation

| Document | Description |
|---|---|
| [`CODEMAP.md`](CODEMAP.md) | **Code flow map** — traces every feature from frontend → backend → database |
| [`doc/API_Documentation.md`](doc/API_Documentation.md) | Complete REST API endpoint reference |
| [`doc/PROJECT_STATUS.md`](doc/PROJECT_STATUS.md) | Project completion status & milestones |
| [`rules.md`](rules.md) | OOD compliance rules & domain logic patterns |

---

## 🧪 Testing

```bash
cd backend
npm test                    # Run domain layer unit tests (Vitest)
```

Domain layer tests cover:
- Order entity state machine (PENDING → CONFIRMED → SHIPPING → DELIVERED)
- Money value object validation
- Pricing strategy patterns

---

## 📦 Deployment

| Service | Platform | URL |
|---|---|---|
| Frontend | Vercel | [s-mart-ecommerce.vercel.app](https://s-mart-ecommerce.vercel.app/) |
| Backend | Render | `sport-shop-backend.onrender.com` |
| Database | PostgreSQL (Cloud) | Managed instance |

---

<p align="center">
  Built with ❤️ using Clean Architecture & Domain-Driven Design
</p>
