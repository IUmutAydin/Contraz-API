# Katılımcı Akışı

PUBLIC:      join ──▶ ACCEPTED
INVITE_ONLY: join ──▶ JOIN_REQUESTED ──▶ approve ──▶ ACCEPTED
             invite ──▶ INVITED ──▶ accept/decline
             leave ──▶ LEFT
             kick ──▶ KICKED

| İşlem | Yetki |
|--------|-------|
| join | Herkes |
| invite/approve | CREATOR, MODERATOR |
| accept/decline | Kendi |
| kick | CREATOR, MODERATOR |
| leave | Kendisi (CREATOR hariç) |
| side change | CREATOR, MODERATOR |
| moderator ata/kaldır | CREATOR |

CREATOR kaldırılamaz. Kapasite: max 20 (observer hariç).
WS: /topic/debate/{id} (herkese), /user/{id}/queue/notifications (kişiye)

Detay: Swagger → Debate Participant
