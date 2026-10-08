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
| Kullanıcı | User | /user/me/* | user-service | 01-authentication.md |
| Kullanıcı Arama / Public Profil | User Profile | /users/search, /users/{id}/profile | user-service | 01-authentication.md |
| Profil | Profile | /user/me/profile | user-service | 01-authentication.md |
| Social Graph | Social Graph | /users/*, /user/me/* | user-service | 10-client-social-and-notifications.md |
| Club | Club | /clubs/* | user-service | 11-clubs.md |
| Debate | Debate | /debates/* (CRUD, list) | debate-service | 02-debate-lifecycle.md |
| Debate Session | Debate Session | /debates/{id}/start\|end\|cancel | debate-service | 02-debate-lifecycle.md |
| Katılımcı | Debate Participant | /debates/{id}/join\|invite\|... | debate-service | 03-participant-flow.md |
| Chat | Debate Chat | /debates/{id}/chat* | debate-service | 04-interactions.md |
| Argüman & Reaction | Debate Action | /debates/{id}/argument* | debate-service | 04-interactions.md |
| Oylama | Debate Vote | /debates/{id}/vote* | debate-service | 04-interactions.md |
| Voice | Voice Chat | /debates/{id}/voice/*, /debates/{id}/mic/* | debate-service | 02-debate-lifecycle.md |
| Presence | Presence | /presence/* | debate-service | 09-presence.md |
| Profil Resmi ve Club Banner | Profile Pictures, Club Banner | /files/profile-pictures/*, /files/clubs/* | file-service | 05-file-upload.md, 11-clubs.md |
| Notifications | Notifications | /notifications/* | notification-service | 10-client-social-and-notifications.md |
| Moderation | Moderation | /admin/moderation/*, /users/{id}/*/reports, /clubs/{id}/reports, /debates/{id}/*/reports | user-service, debate-service | 12-moderation-and-reporting.md |
| WebSocket | — (Swagger'da yok) | /ws/debate, /ws/notifications | debate-service, notification-service | 08-websocket.md, 10-client-social-and-notifications.md |

## Auth
Client → JWT Bearer → Gateway → Header enrichment → Downstream
WebSocket: Mobil/native istemci HTTP handshake ve SockJS transport isteklerinde `Authorization: Bearer <token>` gönderir; query JWT ve STOMP CONNECT token'ı kullanılmaz.
Detay: 08-websocket.md — Server-push-only mimarisi, client STOMP üzerinden mesaj göndermez.

## Hangi Dosyayı Ne Zaman Okumalı?
| Senaryo | Okunacak Dosyalar |
|---------|-------------------|
| Auth/login ekranı | 01-authentication.md |
| Debate oluşturma/listeleme | 02-debate-lifecycle.md |
| Debate canlı oturum | 02 + 03 + 04 + 08 (bir kez) |
| Katılımcı yönetimi | 03-participant-flow.md |
| Chat/argüman/reaction | 04-interactions.md |
| Oylama akışı | 04-interactions.md |
| Profil resmi yükleme | 05-file-upload.md |
| Club oluşturma/üyelik/banner | 11-clubs.md, 05-file-upload.md |
| Voice chat | 02-debate-lifecycle.md |
| Online/offline göstergesi | 09-presence.md |
| WS bağlantı kurma | 08-websocket.md (bir kez) |
| Social Graph ve profil ilişkileri | 10-client-social-and-notifications.md |
| Notification inbox ve notification WS | 10-client-social-and-notifications.md |
| Report oluşturma ve moderation admin akışı | 12-moderation-and-reporting.md |
| Error handling | 07-error-codes.md (lookup) |
| Genel kural kontrolü | 06-business-rules.md (checklist) |

## Ek Dokümanlar
- 07-error-codes.md — Tüm business error code'lar + ExceptionResponse formatı
- 08-websocket.md — WS bağlantı protokolü, server-push-only mimarisi
- 09-presence.md — Presence (online/offline) + depletion timer
- 10-client-social-and-notifications.md — Social Graph ve notification client sync akışları
- 11-clubs.md — Club, club membership, club-scope debate ve banner kapsamı
- 12-moderation-and-reporting.md — Report, evidence, admin action ve moderation notification sözleşmesi
