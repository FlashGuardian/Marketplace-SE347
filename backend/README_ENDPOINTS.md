# Backend API endpoints

Endpoint details are collapsed by default. Expand an endpoint to see what it does, its request requirements, and related behavior.

`[Auth required]` means the request must include `Authorization: Bearer <accessToken>`. All `/api/admin/**` endpoints require an authenticated account with the ADMIN role.

## Authentication

<details>
<summary><code>POST /api/auth/register</code></summary>

Creates a USER account with a BCrypt password hash.

</details>

<details>
<summary><code>POST /api/auth/login</code></summary>

Verifies credentials and returns access and refresh JWTs. Locked accounts cannot log in.

</details>

<details>
<summary><code>POST /api/auth/refresh</code></summary>

Exchanges a valid refresh JWT for a new token pair. Locked accounts cannot refresh tokens.

</details>

<details>
<summary><code>POST /api/auth/logout</code> `[Auth required]`</summary>

Accepts `{ "refreshToken": "<refreshToken>" }` in the body and revokes both tokens.

</details>

<details>
<summary><code>POST /api/auth/change-password</code> `[Auth required]`</summary>

Accepts `{ "currentPassword": "...", "newPassword": "..." }`. It verifies the current password, stores a BCrypt hash, and invalidates all existing access and refresh tokens. Sign in again after a successful change.

</details>

<details>
<summary><code>GET /api/auth/me</code> `[Auth required]`</summary>

Returns the current user.

</details>

<details>
<summary>Existing database migration</summary>

Existing MySQL databases must apply this migration once before starting the updated backend:

```powershell
Get-Content -Path "backend\src\database\migrations\001_add_user_token_version.sql" |
  mysql --user="<MYSQL_USERNAME>" --password secondhand_market
```

Fresh databases receive the column from `src/database/schema_web_mua_ban_do_cu.sql`.

</details>

## User profile

<details>
<summary><code>GET /api/users/me</code> `[Auth required]`</summary>

Returns the user's ID, full name, email, and phone.

</details>

<details>
<summary><code>PUT /api/users/me</code> `[Auth required]`</summary>

Updates the user's full name and phone. The request body must contain `fullName` and `phone`; email is read-only.

</details>

<details>
<summary><code>PUT /api/users/me/avatar</code> `[Auth required]`</summary>

Uploads or replaces the user's avatar as multipart field `file`.

</details>

<details>
<summary><code>DELETE /api/users/me/avatar</code> `[Auth required]`</summary>

Removes the user's avatar.

</details>

<details>
<summary>Avatar and product image storage</summary>

Avatar uploads must be JPEG or PNG images of at most 5 MB; the backend validates image signatures and saves each file as `<userId>.jpg` or `<userId>.png` under `uploads/user_avatar` by default. Product images are stored under `uploads/products` by default. The directories can be overridden with `USER_AVATAR_UPLOAD_DIR` and `UPLOAD_DIR`, respectively. The public image URL is returned as `avatarUrl`. Profile responses intentionally omit password hashes, role, account status, and access/refresh tokens.

</details>

## Admin accounts

<details>
<summary><code>GET /api/admin/accounts</code></summary>

Lists accounts, sorted by ID ascending. Optional query parameters:

- `query`: case-insensitive partial match on full name or email.
- `status`: `ACTIVE` or `LOCKED`.
- `page`: 1-based, default `1`.
- `size`: default `20`, maximum `50`.

Search and status filters can be combined; filtering is applied before pagination, and `totalItems`/`totalPages` reflect only matching accounts. Each item includes ID, full name, email, role, and status.

</details>

<details>
<summary><code>GET /api/admin/accounts/{userId}</code></summary>

Returns basic account details, including phone, avatar URL, and lock reason when locked, plus counts of orders where the account is buyer or seller, owned products, and reports against the account or its products.

</details>

<details>
<summary><code>PATCH /api/admin/accounts/{userId}/lock</code></summary>

Locks an account and returns `204`. Requires `{ "lockReason": "..." }` (1-500 non-whitespace characters). Administrators cannot lock themselves or accounts with the ADMIN role.

Locking invalidates existing sessions and prevents login or token refresh until the account is unlocked. Pending and confirmed orders involving the account are cancelled; its products are hidden from public catalog/search/detail queries, and product creation/edit/listing actions are blocked while locked. The account is notified in Vietnamese and a `LOCK_USER` audit record is written with a Vietnamese reason.

Repeating the request does not send duplicate notifications or audit records.

</details>

<details>
<summary><code>PATCH /api/admin/accounts/{userId}/unlock</code></summary>

Unlocks an account and returns `204`, clears its lock reason, restores public product visibility and product listing/editing actions, and notifies the account in Vietnamese. The account can log in again, but prior sessions remain invalid.

A `UNLOCK_USER` audit record is written with a Vietnamese reason. Cancelled orders remain cancelled. Repeating the request does not send duplicate notifications or audit records.

</details>

## Admin audit logs

<details>
<summary><code>GET /api/admin/audit-logs</code></summary>

Lists audit records; requires an authenticated ADMIN. Results are paginated (1-based `page`, default `1`; `size`, default `20`, maximum `50`) and sorted by `createdAt` descending by default, with ID as a stable tie-breaker. Each item includes `id`, `adminId`, `action`, `targetType`, `targetId`, `reason`, and `createdAt`.

Optional filters:

- `query`: searches action and reason (up to 100 characters).
- `adminId`, `targetType` (`USER`, `CATEGORY`, `PRODUCT`, `REPORT`, `ORDER`), `targetId`.
- `from`, `to`: inclusive ISO local date-times, e.g. `2026-12-11T00:00:00`.
- `sortBy`: `createdAt`, `action`, `adminId`, `targetType`, or `targetId`.
- `sortDirection`: `ASC` or `DESC`.

Filtering, searching, pagination, and sorting are performed by the backend; the frontend should provide the controls and send the selected query parameters rather than downloading all audit records for local processing.

</details>

## User order list and decisions

<details>
<summary><code>GET /api/orders/mine?party=BUYER</code> `[Auth required]`</summary>

Lists orders where the authenticated user is a buyer. Set `party=SELLER` to list orders where the user is the seller. Results are ordered newest first and include order code, status and Vietnamese status label, total, expiry/completion timestamps, cancellation or rejection reason, and product snapshot names and prices.

</details>

<details>
<summary><code>POST /api/orders/{orderId}/accept</code> `[Auth required]`</summary>

Confirms a pending order. The user must match the order's `seller_id`; otherwise the request is forbidden.

</details>

<details>
<summary><code>POST /api/orders/{orderId}/reject</code> `[Auth required]`</summary>

Rejects a pending order and requires `{ "reason": "..." }` (1-500 non-whitespace characters). The user must match the order's `seller_id`; otherwise the request is forbidden. Rejection notifies only the buyer and returns the product to `SELLING`.

</details>

<details>
<summary><code>POST /api/orders/{orderId}/cancel</code> `[Auth required]`</summary>

Cancels a pending or confirmed order and requires `{ "reason": "..." }` (1-500 non-whitespace characters). Either buyer or seller may cancel. Successful cancellation notifies both parties and returns the product to `SELLING`.

</details>

<details>
<summary><code>POST /api/orders/{orderId}/ship</code> `[Auth required]`</summary>

Moves a confirmed order to `SHIPPING`. Only the order's seller may perform this action.

</details>

<details>
<summary><code>POST /api/orders/{orderId}/received</code> `[Auth required]`</summary>

Confirms receipt and moves a shipping order to `COMPLETED`. Only the order's buyer may perform this action.

</details>

For order decisions, responses include the order ID, resulting status, rejection or cancellation reason (if applicable), and decision timestamp.
