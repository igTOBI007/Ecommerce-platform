# E-Commerce Platform

A full-stack e-commerce application built step by step with Spring Boot, PostgreSQL and React.

> Work in progress. This README grows as the project does.

## Tech Stack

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

```
ecommerce-platform/
├── backend/     Spring Boot API
├── docs/        Design notes
└── frontend/    React app (coming in Phase 7)
```

## Domain Model

```mermaid
erDiagram
    USERS }o--o{ ROLES : "user_roles"
    USERS ||--o| CARTS : owns
    USERS ||--o{ ORDERS : places
    CARTS ||--o{ CART_ITEMS : contains
    ORDERS ||--o{ ORDER_ITEMS : contains
    CATEGORIES ||--o{ PRODUCTS : groups
    PRODUCTS ||--o{ CART_ITEMS : "added to"
    PRODUCTS ||--o{ ORDER_ITEMS : "ordered as"
```

| Entity | Purpose |
|---|---|
| User, Role | Accounts and their permissions (many-to-many) |
| Category, Product | The catalog, where each product belongs to one category |
| Cart, CartItem | A user's current basket, one cart per user |
| Order, OrderItem | A completed purchase, with the price recorded at purchase time |

The reasoning behind these choices is in [docs/domain-model.md](docs/domain-model.md).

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

### 5. Run the tests

The repository tests use their own database, so they never touch development data. Create it once:

```sql
CREATE DATABASE ecommerce_test OWNER ecommerce_user;
```

Then run the tests, using the same `DB_PASSWORD` variable:

```powershell
cd backend
.\mvnw.cmd test
```

## Status

Phase 2 (domain model) is complete: entities, repositories and repository tests. Next: authentication.