### Authentication endpoints

`[Auth required]` means the request must include `Authorization: Bearer <accessToken>`.

- `POST /api/auth/register` - creates a USER account with a BCrypt password hash.
- `POST /api/auth/login` - verifies credentials and returns access and refresh JWTs.
- `POST /api/auth/refresh` - exchanges a valid refresh JWT for a new token pair.
- `POST /api/auth/logout` `[Auth required]` - accepts `{ "refreshToken": "<refreshToken>" }` in the body and revokes both tokens.
- `POST /api/auth/change-password` `[Auth required]` - accepts `{ "currentPassword": "...", "newPassword": "..." }`. It verifies the current password, stores a BCrypt hash, and invalidates all existing access and refresh tokens. Sign in again after a successful change.
- `GET /api/auth/me` `[Auth required]` - returns the current user.

Existing MySQL databases must apply this migration once before starting the updated backend:

```powershell
Get-Content -Path "backend\src\database\migrations\001_add_user_token_version.sql" |
  mysql --user="<MYSQL_USERNAME>" --password secondhand_market
```

Fresh databases receive the column from `src/database/schema_web_mua_ban_do_cu.sql`.

### User profile endpoints

- `GET /api/users/me` `[Auth required]` - returns the user's ID, full name, email, and phone.
- `PUT /api/users/me` `[Auth required]` - updates the user's full name and phone. The request body must contain `fullName` and `phone`; email is read-only.
- `PUT /api/users/me/avatar` `[Auth required]` - uploads or replaces the user's avatar as multipart field `file`.
- `DELETE /api/users/me/avatar` `[Auth required]` - removes the user's avatar.

Avatar uploads must be JPEG or PNG images of at most 5 MB; the backend validates image signatures and saves each file as `<userId>.jpg` or `<userId>.png` under `uploads/user_avatar` by default. Product images are stored under `uploads/products` by default. The directories can be overridden with `USER_AVATAR_UPLOAD_DIR` and `UPLOAD_DIR`, respectively. The public image URL is returned as `avatarUrl`. Profile responses intentionally omit password hashes, role, account status, and access/refresh tokens.

### Admin account management

All `/api/admin/**` endpoints require an authenticated account with the ADMIN role.

- `GET /api/admin/accounts` - lists accounts, sorted by ID ascending. Optional query parameters: `query` (case-insensitive partial match on full name or email), `status` (`ACTIVE` or `LOCKED`), `page` (1-based, default `1`), and `size` (default `20`, maximum `50`). Search and status filters can be combined; filtering is applied before pagination, and `totalItems`/`totalPages` reflect only matching accounts. Each item includes ID, full name, email, role, and status.
- `GET /api/admin/accounts/{userId}` - returns basic account details, including phone, avatar URL, and lock reason when locked, plus counts of orders where the account is buyer or seller, owned products, and reports against the account or its products.
- `PATCH /api/admin/accounts/{userId}/lock` - locks an account and returns `204`; requires `{ "lockReason": "..." }` (1-500 non-whitespace characters). Administrators cannot lock themselves or accounts with the ADMIN role. Locking invalidates existing sessions and prevents login or token refresh until the account is unlocked. Pending and confirmed orders involving the account are cancelled; its products are hidden from public catalog/search/detail queries, and product creation/edit/listing actions are blocked while locked. The account is notified in Vietnamese and a `LOCK_USER` audit record is written with a Vietnamese reason. Repeating the request does not send duplicate notifications or audit records.
- `PATCH /api/admin/accounts/{userId}/unlock` - unlocks an account and returns `204`, clears its lock reason, restores public product visibility and product listing/editing actions, and notifies the account in Vietnamese. The account can log in again, but prior sessions remain invalid. A `UNLOCK_USER` audit record is written with a Vietnamese reason. Cancelled orders remain cancelled. Repeating the request does not send duplicate notifications or audit records.

### Seller order decisions

- `POST /api/orders/{orderId}/accept` `[Auth required]` - confirms a pending order.
- `POST /api/orders/{orderId}/reject` `[Auth required]` - rejects a pending order; requires `{ "reason": "..." }` (1-500 non-whitespace characters).
- `POST /api/orders/{orderId}/cancel` `[Auth required]` - cancels a pending or confirmed order; requires `{ "reason": "..." }` (1-500 non-whitespace characters). Either buyer or seller may cancel.

For accept/reject, the user must match the order's `seller_id`; otherwise the request is forbidden. Cancellation is allowed to either party. Responses include the order ID, resulting status, rejection or cancellation reason (if applicable), and decision timestamp.
Successful cancellation notifies both parties; rejection notifies only the buyer. Both outcomes return the order's products to `SELLING`.