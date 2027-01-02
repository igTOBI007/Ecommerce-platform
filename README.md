# E-Commerce Platform

A full-stack e-commerce application built step by step with Spring Boot, PostgreSQL and React.

> Work in progress. This README grows as the project does.

## Tech Stack

**Backend**
- Java 21, Spring Boot 4
- Spring Data JPA (Hibernate), PostgreSQL
- Spring Security with JWT (OAuth2 resource server support, HS256)
- Maven

**Frontend** (planned)
- React with Vite
- React Router, Axios
- Tailwind CSS

**Tools**
- Git and GitHub, Postman
- Docker and GitHub Actions (planned)

## Features

- User registration and login with JWT and role-based access (user and admin): done
- Product catalog with categories, search, filters, sorting and pagination: done
- Shopping cart with stock checks: done
- Checkout, order history and cancelling: done
- Admin order management with status rules: done
- Admin dashboard (user interface): planned
- API documentation with Swagger: planned
- Live deployment: planned

## Engineering Highlights

- **No overselling:** checkout checks and reduces stock in one atomic SQL statement. A test runs 20 concurrent buyers against 5 units, and exactly 5 succeed.
- **All-or-nothing checkout:** stock, order and cart change in one transaction. A test proves that a failed checkout leaves the database unchanged.
- **Measured performance:** batch fetching reduced listing ten orders from 22 SQL statements to 4, and a test guards against regressions.
- **Private by design:** users come from the signed token, and another customer's order returns 404.

The reasoning is in [docs/domain-model.md](docs/domain-model.md).

## Repository Structure

```
ecommerce-platform/
├── backend/     Spring Boot API
├── docs/        Design notes and the Postman collection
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
| Order, OrderItem | A placed order with its status, and the price recorded at purchase time |

The reasoning behind these choices is in [docs/domain-model.md](docs/domain-model.md).

## API

A Postman collection is in [docs/postman](docs/postman/ecommerce-platform.postman_collection.json). Import it and run the folders top to bottom: **Auth** (register and log in, as a user and as an admin), **Categories**, **Products**, **Cart**, **Orders**, **Admin orders**, and finally **Cleanup**. Each run leaves one demo category and product behind, because ordered products cannot be deleted.

### How authentication works

1. `POST /api/auth/register` creates an account with the role `ROLE_USER`.
2. `POST /api/auth/login` returns a signed JWT in `accessToken`.
3. Send the token with every protected request in the header `Authorization: Bearer <accessToken>`.

Tokens last 60 minutes. The user's roles are stored inside the token, so a user whose roles change must log in again to receive a token with the new roles.

### Endpoints

| Method | Path | Access | Description |
|---|---|---|---|
| GET | `/api/health` | Public | Reports that the API is running |
| POST | `/api/auth/register` | Public | Creates a user account |
| POST | `/api/auth/login` | Public | Returns a JWT for valid credentials |
| GET | `/api/users/me` | Any logged-in user | Returns the current user's details |
| GET | `/api/admin/ping` | `ROLE_ADMIN` | Confirms admin access |
| GET | `/api/categories` | Public | Lists categories, sorted by name |
| GET | `/api/categories/{id}` | Public | Returns one category |
| POST | `/api/categories` | `ROLE_ADMIN` | Creates a category (201 with a `Location` header) |
| PUT | `/api/categories/{id}` | `ROLE_ADMIN` | Updates a category |
| DELETE | `/api/categories/{id}` | `ROLE_ADMIN` | Deletes a category (204), refused with 409 while products use it |
| GET | `/api/products` | Public | Searches, filters, sorts and pages through products |
| GET | `/api/products/{id}` | Public | Returns one product |
| POST | `/api/products` | `ROLE_ADMIN` | Creates a product (201 with a `Location` header) |
| PUT | `/api/products/{id}` | `ROLE_ADMIN` | Updates a product |
| DELETE | `/api/products/{id}` | `ROLE_ADMIN` | Deletes a product (204), refused with 409 while carts or orders use it |
| GET | `/api/cart` | Any logged-in user | Returns the user's cart with totals |
| POST | `/api/cart/items` | Any logged-in user | Adds a product, or increases its quantity |
| PUT | `/api/cart/items/{productId}` | Any logged-in user | Changes a quantity |
| DELETE | `/api/cart/items/{productId}` | Any logged-in user | Removes one product |
| DELETE | `/api/cart` | Any logged-in user | Empties the cart |
| POST | `/api/orders` | Any logged-in user | Places an order from the cart (201 with a `Location` header) |
| GET | `/api/orders` | Any logged-in user | Lists the user's own orders, newest first |
| GET | `/api/orders/{id}` | The order's owner | Returns one order |
| POST | `/api/orders/{id}/cancel` | The order's owner | Cancels a pending order and returns the stock |
| GET | `/api/admin/orders` | `ROLE_ADMIN` | Lists all orders, newest first, optionally filtered by `status` |
| PUT | `/api/admin/orders/{id}/status` | `ROLE_ADMIN` | Changes the status of an order |

### Register

`POST /api/auth/register`

```json
{
  "fullName": "Demo User",
  "email": "demo@example.com",
  "password": "password123"
}
```

The full name is required, the email must be valid, and the password must be 8 to 72 characters. Response `201 Created`:

```json
{
  "id": 1,
  "fullName": "Demo User",
  "email": "demo@example.com",
  "roles": ["ROLE_USER"],
  "createdAt": "2026-12-23T10:00:00Z"
}
```

### Login

`POST /api/auth/login`

```json
{
  "email": "demo@example.com",
  "password": "password123"
}
```

Response `200 OK`:

```json
{
  "accessToken": "<the JWT>",
  "tokenType": "Bearer",
  "expiresInSeconds": 3600,
  "user": {
    "id": 1,
    "fullName": "Demo User",
    "email": "demo@example.com",
    "roles": ["ROLE_USER"],
    "createdAt": "2026-12-23T10:00:00Z"
  }
}
```

### Categories

`POST /api/categories` and `PUT /api/categories/{id}` take:

```json
{
  "name": "Phones",
  "description": "Smartphones"
}
```

The name is required (at most 100 characters) and must be unique, ignoring case. The description is optional (at most 500 characters).

### Products

`POST /api/products` and `PUT /api/products/{id}` take:

```json
{
  "name": "Pixel 9",
  "description": "A phone",
  "price": 799.5,
  "stockQuantity": 10,
  "imageUrl": null,
  "categoryId": 3
}
```

The name is required, the price must be at least 0.01 with at most two decimals, the stock cannot be negative, and the category must exist (otherwise 404).

### Listing products

`GET /api/products` accepts these optional query parameters:

| Parameter | Meaning |
|---|---|
| `search` | Text the product name contains (case-insensitive) |
| `categoryId` | Only products in this category |
| `minPrice`, `maxPrice` | Price range (a minimum above the maximum gives 400) |
| `page` | Page number, starting at 0 |
| `size` | Page size, 20 by default and 100 at most |
| `sort` | `name`, `price`, `createdAt` or `stockQuantity`, followed by `,asc` or `,desc` (any other field gives 400) |

Example: `GET /api/products?search=pixel&minPrice=500&sort=price,asc&page=0&size=10`

Response `200 OK`:

```json
{
  "content": [
    {
      "id": 1,
      "name": "Pixel 9",
      "description": "A phone",
      "price": 799.50,
      "stockQuantity": 10,
      "imageUrl": null,
      "categoryId": 3,
      "categoryName": "Phones",
      "createdAt": "2026-12-23T10:00:00Z"
    }
  ],
  "page": {
    "size": 10,
    "number": 0,
    "totalElements": 1,
    "totalPages": 1
  }
}
```

### Cart

`POST /api/cart/items` takes a product and a quantity from 1 to 100:

```json
{
  "productId": 1,
  "quantity": 2
}
```

`PUT /api/cart/items/{productId}` takes only the `quantity`. Every cart endpoint responds `200 OK` with the updated cart:

```json
{
  "items": [
    {
      "productId": 1,
      "productName": "Pixel 9",
      "imageUrl": null,
      "unitPrice": 799.50,
      "quantity": 2,
      "lineTotal": 1599.00,
      "availableStock": 10
    }
  ],
  "totalQuantity": 2,
  "totalAmount": 1599.00
}
```

The cart always shows current prices and does not reserve stock. Checkout checks the stock again.

### Placing an order

`POST /api/orders` turns the user's cart into an order. It needs only an address (at most 500 characters), because the items come from the cart and the prices from the database:

```json
{
  "shippingAddress": "12 MG Road, Bengaluru 560001"
}
```

Response `201 Created`:

```json
{
  "id": 1,
  "status": "PENDING",
  "totalAmount": 1599.00,
  "shippingAddress": "12 MG Road, Bengaluru 560001",
  "createdAt": "2026-12-31T06:55:28Z",
  "items": [
    {
      "productId": 1,
      "productName": "Pixel 9",
      "quantity": 2,
      "unitPrice": 799.50,
      "lineTotal": 1599.00
    }
  ]
}
```

The order keeps the prices paid, even if a product's price changes later. Order lists accept `page` and `size` (10 by default for customers, 20 for admins, 100 at most) and are always sorted newest first.

### Order status

```mermaid
stateDiagram-v2
    [*] --> PENDING
    PENDING --> PAID
    PAID --> SHIPPED
    SHIPPED --> DELIVERED
    PENDING --> CANCELLED
    PAID --> CANCELLED
    DELIVERED --> [*]
    CANCELLED --> [*]
```

Any other change gives 409. Customers can cancel only while an order is `PENDING`, and admins can also cancel a `PAID` order. Cancelling returns the stock.

Admins change a status with `PUT /api/admin/orders/{id}/status`:

```json
{
  "status": "PAID"
}
```

### Creating an admin account

The write endpoints for the catalog and the admin order endpoints need `ROLE_ADMIN`. Register an account normally, then give it the role in the database:

```sql
INSERT INTO user_roles (user_id, role_id)
SELECT u.id, r.id FROM users u, roles r
WHERE u.email = 'admin@example.com' AND r.name = 'ROLE_ADMIN';
```

Log in again afterwards, because the roles are part of the token.

### Error responses

| Status | When |
|---|---|
| 400 Bad Request | The request body or a query parameter breaks a rule (for example an invalid price, an unknown sort field or an unknown order status), or the cart is empty at checkout |
| 401 Unauthorized | Wrong credentials at login, or a missing, malformed or expired token |
| 403 Forbidden | A valid token without the required role |
| 404 Not Found | The category, product or order does not exist, the product is not in the cart, or the order belongs to someone else |
| 409 Conflict | The email or category name is already taken, a category or product is still in use and cannot be deleted, there is not enough stock, or the order status change is not allowed |

A wrong password and an unknown email return the same 401 response, so the API does not reveal which emails have accounts.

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

The backend reads its settings from environment variables. `DB_PASSWORD` and `JWT_SECRET` are required. `DB_URL` and `DB_USERNAME` are optional and default to local values. See `backend/.env.example` for the full list.

In PowerShell, set the database password and generate a random signing secret (it is not printed):

```powershell
[Environment]::SetEnvironmentVariable("DB_PASSWORD", "choose-a-password", "User")

$bytes = New-Object byte[] 32
[System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
[Environment]::SetEnvironmentVariable("JWT_SECRET", [Convert]::ToBase64String($bytes), "User")
```

Open a new terminal afterwards so the variables are picked up.

### 3. Run the application

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

Alternatively, run `EcommerceApplication` from your IDE. On first start, the roles `ROLE_USER` and `ROLE_ADMIN` are created automatically.

### 4. Check that it works

```powershell
Invoke-RestMethod http://localhost:8080/api/health
```

The response should contain `status` with the value `UP`.

### 5. Run the tests

The tests use their own database, so they never touch development data. Create it once:

```sql
CREATE DATABASE ecommerce_test OWNER ecommerce_user;
```

Then run the tests, using the same `DB_PASSWORD` variable:

```powershell
cd backend
.\mvnw.cmd test
```

## Status

Phase 5 (cart and orders) is complete: cart, checkout, order history, cancelling and admin order management, covered by 226 automated tests. Next: consistent error responses and API documentation with Swagger.
