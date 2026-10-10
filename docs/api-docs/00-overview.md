# Contraz-API API

## Domain
| Domain | Kullanım |
|--------|----------|
| api.contraz.app | REST API + WebSocket |
| media.contraz.app | Dosya |

## Swagger
api.contraz.app/swagger-ui.html (dev)

## Servisler
| Servis | Sorumluluk |
|--------|------------|
| user-service | Auth, kullanıcı/profil, social graph, Club/membership, email |
| debate-service | Debate, Club scope, katılımcı, oy, chat, argüman, reaction, presence, voice |
| file-service | Profil resmi ve Club banner (presigned S3) |
| notification-service | Kalıcı notification inbox ve notification WebSocket |

## Endpoint Kategorileri
| Kategori | Swagger Tag | Prefix | Servis | api-docs |
|----------|-------------|--------|--------|----------|
| Auth | Authentication | /auth/* | user-service | 01-authentication.md |
| Mobil OAuth | OAuth Authentication | /auth/oauth/* | user-service | 02-oauth-mobile-client-integration.md |
| Kullanıcı | User | /user/me/* | user-service | 01-authentication.md |
| Kullanıcı Arama / Public Profil | User Profile | /users/search, /users/{id}/profile | user-service | 01-authentication.md |
| Profil | Profile | /user/me/profile | user-service | 01-authentication.md |
| Legal documents | Legal Documents | /auth/legal-documents/current, /user/me/legal-acceptances | user-service | 14-legal-acceptance.md |
| Social Graph | Social Graph | /users/*, /user/me/* | user-service | 11-client-social-and-notifications.md |
| Club | Club | /clubs/* | user-service | 12-clubs.md |
| Debate | Debate | /debates/* (CRUD, list) | debate-service | 03-debate-lifecycle.md |
| Debate Session | Debate Session | /debates/{id}/start\|end\|cancel | debate-service | 03-debate-lifecycle.md |
| Katılımcı | Debate Participant | /debates/{id}/join\|invite\|... | debate-service | 04-participant-flow.md |
| Chat | Debate Chat | /debates/{id}/chat* | debate-service | 05-interactions.md |
| Argüman & Reaction | Debate Action | /debates/{id}/argument* | debate-service | 05-interactions.md |
| Oylama | Debate Vote | /debates/{id}/vote* | debate-service | 05-interactions.md |
| Voice | Voice Chat | /debates/{id}/voice/*, /debates/{id}/mic/* | debate-service | 03-debate-lifecycle.md |
| Presence | Presence | /presence/* | debate-service | 10-presence.md |
| Profil Resmi ve Club Banner | Profile Pictures, Club Banner | /files/profile-pictures/*, /files/clubs/* | file-service | 06-file-upload.md, 12-clubs.md |
| Notifications | Notifications | /notifications/* | notification-service | 11-client-social-and-notifications.md |
| Moderation | Moderation | /admin/moderation/*, /users/{id}/*/reports, /clubs/{id}/reports, /debates/{id}/*/reports | user-service, debate-service | 13-moderation-and-reporting.md |
| WebSocket | — (Swagger'da yok) | /ws/debate, /ws/notifications | debate-service, notification-service | 09-websocket.md, 11-client-social-and-notifications.md |

## Auth
Parola veya mobil OAuth → uygulama access/refresh token'ları → JWT Bearer → Gateway → Header enrichment → Downstream
Mobil OAuth: Android Google; iOS Google/Apple. Web OAuth bu sürümde desteklenmez. Giriş ve yeni hesap onboarding ayrıntıları: 02-oauth-mobile-client-integration.md.
WebSocket: Mobil/native istemci HTTP handshake ve SockJS transport isteklerinde `Authorization: Bearer <token>` gönderir; query JWT ve STOMP CONNECT token'ı kullanılmaz.
Detay: 09-websocket.md — Server-push-only mimarisi, client STOMP üzerinden mesaj göndermez.

## Hangi Dosyayı Ne Zaman Okumalı?
| Senaryo | Okunacak Dosyalar |
|---------|-------------------|
| Parola ile auth/login | 01-authentication.md, 14-legal-acceptance.md |
| Mobil OAuth giriş, onboarding ve hesap silme | 01-authentication.md, 02-oauth-mobile-client-integration.md, 14-legal-acceptance.md |
| Debate oluşturma/listeleme | 03-debate-lifecycle.md |
| Debate canlı oturum | 03 + 04 + 05 + 09 (bir kez) |
| Katılımcı yönetimi | 04-participant-flow.md |
| Chat/argüman/reaction | 05-interactions.md |
| Oylama akışı | 05-interactions.md |
| Profil resmi yükleme | 06-file-upload.md |
| Club oluşturma/üyelik/banner | 12-clubs.md, 06-file-upload.md |
| Voice chat | 03-debate-lifecycle.md |
| Online/offline göstergesi | 10-presence.md |
| WS bağlantı kurma | 09-websocket.md (bir kez) |
| Social Graph ve profil ilişkileri | 11-client-social-and-notifications.md |
| Notification inbox ve notification WS | 11-client-social-and-notifications.md |
| Report oluşturma ve moderation admin akışı | 13-moderation-and-reporting.md |
| Error handling | 08-error-codes.md (lookup) |
| Genel kural kontrolü | 07-business-rules.md (checklist) |

## Ek Dokümanlar
- 02-oauth-mobile-client-integration.md — Android Google ve iOS Google/Apple istemci akışları
- 08-error-codes.md — Tüm business error code'lar + ExceptionResponse formatı
- 09-websocket.md — WS bağlantı protokolü, server-push-only mimarisi
- 10-presence.md — Presence (online/offline) + depletion timer
- 11-client-social-and-notifications.md — Social Graph ve notification client sync akışları
- 12-clubs.md — Club, club membership, club-scope debate ve banner kapsamı
- 13-moderation-and-reporting.md — Report, evidence, admin action ve moderation notification sözleşmesi
- 14-legal-acceptance.md — 18+ yaş kontrolü, güncel legal documents ve kullanıcı kabul API'si
