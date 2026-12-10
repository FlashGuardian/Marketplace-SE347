### Authentication endpoints

- `POST /api/auth/register` - creates a USER account with a BCrypt password hash.
- `POST /api/auth/login` - verifies credentials and returns access and refresh JWTs.
- `POST /api/auth/refresh` - exchanges a valid refresh JWT for a new token pair.
- `POST /api/auth/logout` - requires the access token in `Authorization: Bearer <accessToken>` and `{ "refreshToken": "<refreshToken>" }` in the body; revokes both tokens.
- `POST /api/auth/change-password` - requires a valid access token and `{ "currentPassword": "...", "newPassword": "..." }`. It verifies the current password, stores a BCrypt hash, and invalidates all existing access and refresh tokens. Sign in again after a successful change.
- `GET /api/auth/me` - requires `Authorization: Bearer <accessToken>` and returns the current user.

Existing MySQL databases must apply this migration once before starting the updated backend:

```powershell
Get-Content -Path "backend\src\database\migrations\001_add_user_token_version.sql" |
  mysql --user="<MYSQL_USERNAME>" --password secondhand_market
```

Fresh databases receive the column from `src/database/schema_web_mua_ban_do_cu.sql`.

### User profile endpoints

- `GET /api/users/me` - returns the authenticated user's ID, full name, email, and phone.
- `PUT /api/users/me` - updates the authenticated user's full name and phone. The request body must contain `fullName` and `phone`; email is read-only.
- `PUT /api/users/me/avatar` - uploads or replaces the authenticated user's avatar as multipart field `file`.
- `DELETE /api/users/me/avatar` - removes the authenticated user's avatar.

All profile endpoints require `Authorization: Bearer <accessToken>`. Avatar uploads must be JPEG or PNG images of at most 5 MB; the backend validates image signatures and saves each file as `<userId>.jpg` or `<userId>.png` under `uploads/user_avatar` by default. Product images are stored under `uploads/products` by default. The directories can be overridden with `USER_AVATAR_UPLOAD_DIR` and `UPLOAD_DIR`, respectively. The public image URL is returned as `avatarUrl`. Profile responses intentionally omit password hashes, role, account status, and access/refresh tokens.