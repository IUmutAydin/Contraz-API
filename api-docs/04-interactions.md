# Etkileşimler

## Chat & Argüman
REST ile geçmiş, WS ile canlı

| Chat | Yetki |
|------|-------|
| send | ACCEPTED |
| edit/delete | Mesaj sahibi |

| Argüman | Yetki |
|---------|-------|
| create | ACCEPTED |
| edit | Sahibi |
| delete | Sahibi |

## Reaction
Argüman ile birlikte gelir. Tek reaksiyon.
add/change/remove: ACCEPTED (kendi)

## Oylama
REST ile sonuç, WS ile canlı

| İşlem | Yetki |
|--------|-------|
| vote | OBSERVER + ACCEPTED |
| open/close | CREATOR, MODERATOR |

Oy değiştirilebilir, oylama OPEN olmalı.

Detay: Swagger → Vote, Chat, Action
