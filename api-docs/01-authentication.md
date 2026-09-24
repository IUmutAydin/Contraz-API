# Auth Akışı

Register → Activate → Login → Token → Refresh → Logout

1. POST /auth/register     → 202 (aktivasyon kodu email, 10dk)
2. GET  /auth/activate-account → 200 (hesap aktif)
3. POST /auth/authenticate → 200 { token, refreshToken, roles }
4. Authorization: Bearer <token>
5. POST /auth/refresh      → 200 (rotation)
6. POST /auth/logout       → 204

Token: Access JWT 15dk, Refresh UUID 7gün
Diğer: GET /auth/check-username, POST /auth/resend-activation, POST /auth/forgot-password, POST /auth/reset-password

Authentication ve refresh response'ları `roles` alanında kullanıcının global rollerini döner. Client UI görünürlüğü için bu alanı kullanmalı; JWT decode etmek zorunda değildir. Access JWT içindeki `authorities` claim'i server yetkilendirmesi için tutulur. API yetkisi her zaman server tarafından kontrol edilir. Rol değişiminden sonra yeni rollerin access token'a yansıması için refresh veya yeniden login gerekir.

Detay: Swagger → Authentication
Kullanıcı/Profil: Swagger → User / Profile

## Kullanıcı ve Profil Endpoint'leri

| Endpoint | Amaç |
|----------|------|
| GET /user/me | Giriş yapan kullanıcının hesabı |
| PUT / PATCH /user/me | Hesap bilgilerini tam/kısmi güncelle |
| DELETE /user/me | Hesabı soft-delete et |
| POST /user/me/change-email | Email değişikliği başlat |
| POST /user/me/confirm-email | Email değişikliğini doğrula |
| POST /user/me/change-password | Şifre değişikliği başlat |
| POST /user/me/confirm-password | Şifre değişikliğini doğrula |
| GET /user/me/profile | Kendi profilini getir |
| PUT /user/me/profile | Kendi profilini güncelle |
| GET /users/search | Kullanıcı ara |
| GET /users/{id}/profile | Aktif ve kilitli olmayan public kullanıcı profilini ve sayfalı takipçi/takip edilen listelerini getir |

Club ve membership endpoint'leri için `11-clubs.md` esas alınmalıdır. Club listesi ve profili membership gerektirmez; private görünürlük yalnız join sonucunu etkiler.

## Profil Güncelleme

`PUT /user/me/profile` ile güncellenebilen alanlar: **bio, education, location**.

`profilePictureId` artık bu endpoint'te **YOK** — profil resmi sadece file-service event bridge üzerinden otomatik set edilir (Detay: 05-file-upload.md). `ProfileResponse.profilePictureId` read-only'dir ve değeri public CDN URL'sidir (eski metadata ID değil).

Public profile response'unda `followers` ve `following` alanları sayfalıdır; `page` ve `size` parametreleriyle kontrol edilir. Restricted profile response'unda bu iki alan serialize edilmez.

## Token Refresh Rotation
Refresh token kullanıldığında rotate edilir: eski refresh token revoke edilir, yeni token çifti (access + refresh) verilir. Access token blacklist yok — doğal expire olur (15dk).

## WS Token Kullanımı
Login'den alınan JWT access token, WebSocket bağlantısı için de kullanılır. Detay: 08-websocket.md

## Error Code'lar
Endpoint başına dönebilecek error code numaraları (sadece numara, açıklama 07-error-codes.md'de):

| Endpoint | Error Codes |
|----------|-------------|
| POST /auth/register | 311 (USER_ALREADY_EXISTS) |
| GET /auth/activate-account | 301 (VERIFICATION_TOKEN_INVALID), 302 (ACCOUNT_ALREADY_ACTIVATED) |
| POST /auth/authenticate | 300 (BAD_CREDENTIALS), 306 (ACCOUNT_DISABLED), 307 (ACCOUNT_LOCKED) |
| POST /auth/refresh | 307 (REFRESH_TOKEN_INVALID) |
| POST /auth/resend-activation | 302 (USER_NOT_FOUND), 304 (ACCOUNT_ALREADY_ACTIVATED) |
| PUT /user/me | 302 (USER_NOT_FOUND), 306 (INCORRECT_PASSWORD) |
| PATCH /user/me | 302 (USER_NOT_FOUND), 306 (INCORRECT_PASSWORD) |
| DELETE /user/me | 302 (USER_NOT_FOUND), 306 (INCORRECT_PASSWORD) |
| PUT /user/me/profile | 302 (USER_NOT_FOUND) |
| POST /user/me/change-email | 310 (USER_NOT_FOUND), 304 (INCORRECT_PASSWORD) |
| POST /user/me/confirm-email | 301 (VERIFICATION_TOKEN_INVALID), 310 (USER_NOT_FOUND) |
| POST /user/me/change-password | 310 (USER_NOT_FOUND), 304 (INCORRECT_PASSWORD) |
| POST /user/me/confirm-password | 301 (VERIFICATION_TOKEN_INVALID), 304 (INCORRECT_PASSWORD) |
