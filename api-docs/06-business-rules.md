# İş Kuralları (Quick Checklist)

Bu dosya saf kural listesidir. Akış detayları, WS event listeleri ve error code tabloları ilgili dosyalardadır (01-05, 07, 08).

## Oy
- SADECE side=OBSERVER ve status=ACCEPTED katılımcı oy verebilir
- Oylama OPEN olmalı
- Oy değiştirilebilir (FOR ↔ AGAINST)
- OBSERVER olmayanlar (FOR/AGAINST tarafı) oy veremez

## Katılımcı
- PUBLIC debate: join anında ACCEPTED
- INVITE_ONLY debate: join → JOIN_REQUESTED → approve → ACCEPTED
- INVITE_ONLY debate: invite → INVITED → accept/decline
- CREATOR kaldırılamaz (kick/leave)
- CREATOR moderator rolünü kaybedemez
- Max 20 katılımcı (OBSERVER hariç — observer'lar limite sayılmaz)

## Durum (Debate)
- DRAFT / SCHEDULED → LIVE (start, CREATOR/MODERATOR)
- LIVE → COMPLETED (end, CREATOR/MODERATOR)
- DRAFT / SCHEDULED / LIVE → CANCELLED (cancel, CREATOR/MODERATOR)
- LIVE → DEPLETED (otomatik, son creator/moderator 300sn sonra)
- SİLİNMİŞ debate'ler soft-delete

## Dosya
- Max 50 MB
- Profil resmi: sadece PNG, JPEG, GIF, WebP
- Dosya adı max 30 karakter
- Upload URL 5dk, Download URL 15dk geçerli
- Confirm 5dk içinde yapılmazsa cleanup
- Profil resmi eski foto otomatik temizler
- Profil resmi **otomatik** güncellenir (file-service event bridge)
- Client `PUT /user/me/profile` ile pp set edemez (alan artık request'te yok)
- Profil resmi WS event publish ETMEZ

## Tag
- Sadece mevcut tag'ler kullanılabilir
- Yeni tag oluşturulamaz

## Reaction
- Bir argüman için tek reaksiyon (add → change → remove)
- Reaction write authenticated kullanıcı kimliğiyle yapılır
- Mevcut write yolu debate, argument veya participant varlığını doğrulamaz
- Redis-first write, MongoDB'ye scheduled flush

## Chat & Argüman
- Chat: ACCEPTED katılımcı gönderebilir; OBSERVER dahildir
- Argüman: debate LIVE olmalı; ACCEPTED ve FOR/AGAINST tarafındaki katılımcı gönderebilir
- Düzenleme/silme: sadece mesaj/argüman sahibi; CREATOR/MODERATOR override'ı yoktur
- Yeni reply parent'ı aynı debate içinde bulunmalı ve silinmemiş olmalıdır
- Response ve WS payload'ında `replyTo`, parent UUID yerine güncel preview nesnesidir

## Presence
- Online = WS SUBSCRIBE /topic/debate/{id} yapmış
- Offline = UNSUBSCRIBE veya disconnect
- Heartbeat REST endpoint yok — WS-driven

## Voice Chat (LiveKit)
- Token REST üzerinden alınır, gerçek ses LiveKit SFU üzerinden akar
- canPublish: CREATOR/MODERATOR her zaman, OBSERVER moderator izniyle
- mic/grant/revoke/team/grant-all/mute-all: SADECE CREATOR + MODERATOR
- mic/request: ACCEPTED katılımcı
- OBSERVER moderator izniyle mic alabilir, el kaldırabilir
- teamMic (FOR/AGAINST): seçili tarafa mic verilince diğer tüm accepted katılımcılar (OBSERVER dahil) mute edilir

## Yetki Özeti
| İşlem | Yetki |
|-------|-------|
| Debate oluştur | Herkes |
| Debate güncelle/sil | CREATOR |
| start/end/cancel | CREATOR + MODERATOR |
| invite/approve/kick | CREATOR + MODERATOR |
| moderator ata/kaldır | SADECE CREATOR |
| side change | CREATOR + MODERATOR |
| leave | Kendisi (CREATOR hariç) |
| vote open/close | CREATOR + MODERATOR |
| voice token | ACCEPTED (herkes bağlanabilir) |
| mic grant/revoke/team/grant-all/mute-all | CREATOR + MODERATOR |
| mic request | ACCEPTED |

## Referanslar
- Auth/kullanıcı: 01-authentication.md
- Debate lifecycle: 02-debate-lifecycle.md
- Katılımcı akışı: 03-participant-flow.md
- Chat/argüman/reaction/oy: 04-interactions.md
- Dosya: 05-file-upload.md
- Error code'lar: 07-error-codes.md
- WebSocket: 08-websocket.md
- Presence: 09-presence.md
