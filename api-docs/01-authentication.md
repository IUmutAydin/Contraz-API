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

Detay: Swagger → Auth
