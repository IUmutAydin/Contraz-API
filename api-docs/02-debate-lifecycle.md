# Debate Yaşam Döngüsü

SCHEDULED ──start──▶ ACTIVE ──end──▶ COMPLETED
     │                          
     └──cancel──▶ CANCELLED    

ACTIVE ──(son creator/mod, 300sn)──▶ DEPLETED

| İşlem | Yetki |
|--------|-------|
| Oluştur | Herkes |
| Güncelle/Sil | CREATOR |
| start | CREATOR |
| end/cancel | CREATOR, MODERATOR |
| DEPLETED | Otomatik (300sn) |

Oluşturma: format, visibility, maxParticipants (max 20, observer hariç), tags (mevcut)
Listeleme: GET /debates, /live, /tags

Detay: Swagger → Debate, Debate Session
