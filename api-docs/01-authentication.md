# Auth Akışı

Register → Activate → Login → Token → Refresh → Logout

1. POST /auth/register     → 202 (aktivasyon kodu email, 10dk)
2. GET  /auth/activate     → 200 (hesap aktif)
3. POST /auth/authenticate → 200 { token, refreshToken }
4. Authorization: Bearer <token>
5. POST /auth/refresh      → 200 (rotation)
6. POST /auth/logout       → 204

Token: Access JWT 15dk, Refresh UUID 7gün
Diğer: GET /auth/check-username, POST /auth/resend-activation

Detay: Swagger → Authentication
Kullanıcı/Profil: Swagger → User / Profile

## Profil Güncelleme

`PUT /user/me/profile` ile güncellenebilen alanlar: **bio, education, location**.

`profilePictureId` artık bu endpoint'te **YOK** — profil resmi sadece file-service event bridge üzerinden otomatik set edilir (Detay: 05-file-upload.md). `ProfileResponse.profilePictureId` read-only'dir ve değeri public CDN URL'sidir (eski metadata ID değil).

## Token Refresh Rotation
Refresh token kullanıldığında rotate edilir: eski refresh token revoke edilir, yeni token çifti (access + refresh) verilir. Access token blacklist yok — doğal expire olur (15dk).

## WS Token Kullanımı
Login'den alınan JWT access token, WebSocket bağlantısı için de kullanılır. Detay: 08-websocket.md

## Error Code'lar
Endpoint başına dönebilecek error code numaraları (sadece numara, açıklama 07-error-codes.md'de):

| Endpoint | Error Codes |
|----------|-------------|
| POST /auth/register | 309 (USER_ALREADY_EXISTS) |
| GET /auth/activate-account | 305 (ACTIVATION_TOKEN_INVALID), 310 (ACCOUNT_ALREADY_ACTIVATED) |
| POST /auth/authenticate | 304 (BAD_CREDENTIALS), 314 (ACCOUNT_DISABLED), 315 (ACCOUNT_LOCKED) |
| POST /auth/refresh | 313 (REFRESH_TOKEN_INVALID) |
| POST /auth/resend-activation | 307 (USER_NOT_FOUND), 310 |
| PUT /user/me | 307 (USER_NOT_FOUND), 312 (INCORRECT_PASSWORD) |
| PATCH /user/me | 307, 312 |
| DELETE /user/me | 307, 312 |
| PUT /user/me/profile | 307 |
| POST /user/me/change-email | 307, 312 |
| POST /user/me/confirm-email | 305, 312 |
| POST /user/me/change-password | 307, 312 |
| POST /user/me/confirm-password | 305, 312 |
