### Authentication endpoints

- `POST /api/auth/register` - creates a USER account with a BCrypt password hash.
- `POST /api/auth/login` - verifies credentials and returns access and refresh JWTs.
- `POST /api/auth/refresh` - exchanges a valid refresh JWT for a new token pair.
- `POST /api/auth/logout` - requires the access token in `Authorization: Bearer <accessToken>` and `{ "refreshToken": "<refreshToken>" }` in the body; revokes both tokens.
- `GET /api/auth/me` - requires `Authorization: Bearer <accessToken>` and returns the current user.

### User profile endpoints

- `GET /api/users/me` - returns the authenticated user's ID, full name, email, and phone.
- `PUT /api/users/me` - updates the authenticated user's full name and phone. The request body must contain `fullName` and `phone`; email is read-only.

Both endpoints require `Authorization: Bearer <accessToken>`. Profile responses intentionally omit password hashes, role, account status, and access/refresh tokens.