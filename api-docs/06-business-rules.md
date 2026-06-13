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
- SCHEDULED → ACTIVE (start, CREATOR)
- ACTIVE → COMPLETED (end, CREATOR/MODERATOR)
- SCHEDULED → CANCELLED (cancel, CREATOR/MODERATOR)
- ACTIVE → CANCELLED
- ACTIVE → DEPLETED (otomatik, son creator/moderator 300sn sonra)
- SİLİNMİŞ debate'ler soft-delete

## Dosya
- Max 50 MB
- Desteklenen: PDF, PNG, JPEG, GIF, WebP, CSV, DOCX, PPTX
- Profil resmi: sadece PNG, JPEG, GIF, WebP
- Dosya adı max 30 karakter
- Upload URL 5dk, Download URL 15dk geçerli
- Confirm 5dk içinde yapılmazsa cleanup
- Profil resmi eski foto otomatik temizler
- Profil resmi WS event publish ETMEZ

## Tag
- Sadece mevcut tag'ler kullanılabilir
- Yeni tag oluşturulamaz

## Reaction
- Bir argüman için tek reaksiyon (add → change → remove)
- ACCEPTED katılımcı tepki verebilir
- Redis-first write, MongoDB'ye scheduled flush

## Chat & Argüman
- Sadece ACCEPTED katılımcı gönderebilir
- Düzenleme/silme: sadece mesaj/argüman sahibi (moderator silebilir)
- Observer gönderebilir mi? → HAYIR (OBSERVER_NOT_ALLOWED)

## Presence
- Online = WS SUBSCRIBE /topic/debate/{id} yapmış
- Offline = UNSUBSCRIBE veya disconnect
- Heartbeat REST endpoint yok — WS-driven

## Yetki Özeti
| İşlem | Yetki |
|-------|-------|
| Debate oluştur | Herkes |
| Debate güncelle/sil | CREATOR |
| start/end/cancel | CREATOR (end/cancel: CREATOR + MODERATOR) |
| invite/approve/kick | CREATOR + MODERATOR |
| moderator ata/kaldır | SADECE CREATOR |
| side change | CREATOR + MODERATOR |
| leave | Kendisi (CREATOR hariç) |
| vote open/close | CREATOR + MODERATOR |

## Referanslar
- Auth/kullanıcı: 01-authentication.md
- Debate lifecycle: 02-debate-lifecycle.md
- Katılımcı akışı: 03-participant-flow.md
- Chat/argüman/reaction/oy: 04-interactions.md
- Dosya: 05-file-upload.md
- Error code'lar: 07-error-codes.md
- WebSocket: 08-websocket.md
- Presence: 09-presence.md
