# E-Commerce Platform

A full-stack e-commerce application built step by step with Spring Boot, PostgreSQL and React.

> Work in progress. This README grows as the project does.

# Tech Stack

**Backend**
- Java 21, Spring Boot 4
- Spring Data JPA (Hibernate), PostgreSQL
- Spring Security with JWT authentication (planned)
- Maven

**Frontend** (planned)
- React with Vite
- React Router, Axios
- Tailwind CSS

**Tools**
- Git and GitHub, Postman
- Docker and GitHub Actions (planned)

## Planned Features

- User registration and login with JWT and role-based access (user and admin)
- Product catalog with categories, search, filters, sorting and pagination
- Shopping cart, checkout and order history
- Admin dashboard for managing products, categories and orders
- API documentation with Swagger
- Live deployment

## Repository Structure
ecommerce-platform/
├── backend/     Spring Boot API
└── frontend/    React app (coming in Phase 7)

## Getting Started (backend)

### Prerequisites

- JDK 21
- PostgreSQL
- Git

Maven is not required, because the project includes the Maven Wrapper.

### 1. Create the database

Log in to PostgreSQL as an administrator and run:

```sql
CREATE USER ecommerce_user WITH PASSWORD 'choose-a-password';
CREATE DATABASE ecommerce_db OWNER ecommerce_user;
```

### 2. Set environment variables

The backend reads its database settings from environment variables. `DB_PASSWORD` is required. `DB_URL` and `DB_USERNAME` are optional and default to local values. See `backend/.env.example` for the full list.

In PowerShell:

```powershell
[Environment]::SetEnvironmentVariable("DB_PASSWORD", "choose-a-password", "User")
```

Open a new terminal afterwards so the variable is picked up.

### 3. Run the application

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

Alternatively, run `EcommerceApplication` from your IDE.

### 4. Check that it works

```powershell
Invoke-RestMethod http://localhost:8080/api/health
```

The response should contain `status` with the value `UP`.

## Status

Phase 1 (backend foundation) is complete. Next: the domain model.