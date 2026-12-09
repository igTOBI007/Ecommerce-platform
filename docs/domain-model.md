# Domain Model – Design Notes

## Entities

| Entity | Table | Description |
|---|---|---|
| User | `users` | Stores user account details, including a unique email and password hash. |
| Role | `roles` | Defines user roles, such as `ROLE_USER` and `ROLE_ADMIN`. |
| Category | `categories` | Organizes products into different categories. Each category has a unique name. |
| Product | `products` | Stores product details, including price, available stock and category. |
| Cart | `carts` | Represents a user's shopping cart. Each user can have only one cart. |
| CartItem | `cart_items` | Stores the products added to a cart along with their quantities. |
| Order | `orders` | Stores completed purchases, including order status, total amount and shipping address. |
| OrderItem | `order_items` | Stores purchased products, quantities and the price of each product at the time of purchase. |

## Key Design Decisions

### 1. Handling Money
`BigDecimal` is used to store product prices instead of `double`. This helps avoid calculation errors when working with money. The database stores these values using `numeric(12,2)`.

### 2. Keeping Order Prices Unchanged
When a customer places an order, the current product price is saved in `OrderItem.unitPrice`. This ensures that changing a product's price later does not affect previous orders. A repository test is also included to verify this behaviour.

### 3. Table Naming
The tables are named `users` and `orders` instead of `user` and `order`, because these names can conflict with reserved SQL keywords.

### 4. Managing User Roles
Roles are defined using an enum and stored as strings in the database. The `Role` entity has its own table and is connected to users through the `user_roles` table. This allows one user to have multiple roles. A database check constraint ensures that only valid role names are stored.

### 5. Entity Relationships
Two-way relationships are used between `Cart` and `CartItem`, and between `Order` and `OrderItem`, because the parent entities manage their children's lifecycle. Other relationships are kept one-way to avoid unnecessary complexity. Repository queries are used whenever reverse access is required.

### 6. Cascade Operations
Cart items are automatically removed when deleted from a cart using `orphanRemoval`. For orders, cascade operations are used when saving order items, but individual order items cannot be deleted. This helps protect the purchase history.

### 7. Data Fetching
Many-to-one relationships use lazy loading, which means related data is fetched only when needed. User roles are loaded eagerly because they are required during login and authorization checks.

### 8. Database Constraints
Important rules are enforced directly by the database:
- Each user must have a unique email address.
- Role names must be unique.
- Category names must be unique.
- Each user can have only one cart.
- A product can appear only once in a particular cart.

### 9. Database Schema Management
During development, `ddl-auto: update` is used to automatically create and update database tables based on the entity classes. For production environments, a migration tool such as Flyway is a better option because it provides controlled database schema updates.