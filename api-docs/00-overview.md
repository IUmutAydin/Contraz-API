# Debate App API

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
| user-service | Auth, kullanıcı, profil |
| debate-service | Debate, katılımcı, oy, chat, argüman, presence |
| file-service | Dosya (presigned S3) |

## Endpoint Kategorileri
| Kategori | Prefix | Servis |
|----------|--------|--------|
| Auth | /auth/* | user-service |
| Kullanıcı | /user/me/* | user-service |
| Debate | /debates/* | debate-service |
| Dosya | /files/* | file-service |
| Presence | /presence/* | debate-service |
| WebSocket | /ws | debate-service |

## Auth
Client → JWT Bearer → Gateway → Header enrichment → Downstream
WebSocket: STOMP CONNECT frame'inde aynı token
