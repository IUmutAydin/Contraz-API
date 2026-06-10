# İş Kuralları (Business Rules)

Domain iş kuralları. Endpoint'den bağımsız, kural bazlı referans.

---

## Oylama Kuralları

| Kural | Detay |
|-------|-------|
| Kim oy verebilir | Sadece `side=OBSERVER` ve `status=ACCEPTED` katılımcılar |
| Oylama durumu | `CLOSED` (varsayılan) → `OPEN` → `CLOSED` → `COMPLETED` |
| Oy verme zamanı | Sadece `OPEN` durumunda |
| Oy değiştirme | ❌ Bir kez verilen oy kesin, değiştirilemez |
| Tekrar oy | ❌ Kullanıcı başına tartışma başına 1 oy (PG UNIQUE constraint) |
| Concurrent çift oy | UNIQUE constraint korur → 500 döner (kabul edilen race condition) |
| Oylama aç/kapat | Sadece Creator veya Moderator |
| Sonuç kesinleşme | Tartışma `COMPLETED` olduğunda |

---

## Katılımcı Kuralları

### Katılım Türüne Göre Davranış

| Visibility | Join Sonucu |
|------------|-------------|
| `PUBLIC` | Otomatik `ACCEPTED`, taraf: `OBSERVER` |
| `INVITE_ONLY` | `JOIN_REQUESTED` → Creator/Moderator onayı gerekli |

### Katılımcı Sınırları

| Kural | Detay |
|-------|-------|
| `maxParticipants` | Tartışma başına üst sınır (aşılırsa 413 `DEBATE_FULL`) |
| Creator katılamaz | Creator otomatik `OBSERVER` tarafında, `CREATOR` rolünde |
| Bekleyen istek | Zaten bekleyen katılım isteği varsa 408 |

### Rol ve Yetki

| İşlem | Creator | Moderator | Participant |
|-------|---------|-----------|-------------|
| Tartışma güncelle | ✅ | ❌ | ❌ |
| Tartışma başlat/bitir | ✅ | ❌ | ❌ |
| Katılımcı davet | ✅ | ✅ | ❌ |
| Katılım onayla | ✅ | ✅ | ❌ |
| Katılımcı at (kick) | ✅ | ✅ | ❌ |
| Moderator ata/kaldır | ✅ | ❌ | ❌ |
| Taraf değiştir | ✅ | ✅ | ❌ |
| Oylama aç/kapat | ✅ | ✅ | ❌ |
| Argüman sil (başkasının) | ✅ | ✅ | ❌ |
| Mesaj sil (başkasının) | ✅ | ✅ | ❌ |

### Korumalı Roller

| Kural | Detay |
|-------|-------|
| `CREATOR` rolü kaldırılamaz | 410 `CANNOT_REMOVE_CREATOR_ROLE` |
| Creator/Moderator ayrılamaz | Önce rol transferi gerekli (410) |
| Creator silinemez | Tartışma varken kullanıcı silinemez |

---

## Tartışma Durum Geçişleri

```
DRAFT ──schedule──▶ SCHEDULED ──start──▶ LIVE ──end──▶ COMPLETED
                                       │
                                       ├──cancel──▶ CANCELLED
                                       └──deplete──▶ DEPLETED
```

| Geçiş | Kim yapabilir |
|-------|--------------|
| `SCHEDULED` → `LIVE` | Creator |
| `LIVE` → `COMPLETED` | Creator |
| `LIVE` → `CANCELLED` | Creator |
| `LIVE` → `DEPLETED` | Otomatik (son moderator 300s çevrimdışı) |

---

## Dosya Kuralları

### Boyut ve Tür Kısıtlamaları

| Dosya Türü | Maks Boyut | Desteklenen Formatlar |
|------------|-----------|----------------------|
| Tartışma dosyası | 50 MB (52 428 800 bayt) | PDF, PNG, JPEG, GIF, WebP, CSV, DOCX, PPTX |
| Profil resmi | 50 MB (52 428 800 bayt) | PNG, JPEG, GIF, WebP |

### Upload İzinleri

| Taraf | Upload | Erişim |
|-------|--------|--------|
| FOR / AGAINST | ✅ | ✅ |
| CREATOR | ✅ | ✅ |
| MODERATOR | ✅ | ✅ |
| OBSERVER | ❌ | ✅ |
| Katılımcı olmayan | ❌ | ❌ |

### Dosya Lifecycle

```
PENDING (5dk) ──confirm──▶ COMPLETED
   │
   ├──S3'e yüklenmedi──▶ FAILED (10dk sonra temizlenir)
   └──delete────────────▶ DELETED
```

| Kural | Detay |
|-------|-------|
| Presigned upload URL | 5 dakika geçerli |
| Presigned download URL | 15 dakika geçerli |
| Onaylanmamış dosya | 5 dakika sonra otomatik FAILED |
| FAILED dosyalar | 10 dakika sonra otomatik temizlenir |
| S3 doğrulama | Confirm sırasında S3 HEAD isteği ile varlık kontrolü |
| Profil resmi eventi | ❌ Outbox event publish edilmez (bilinçli karar) |
| Debate dosya eventi | ✅ Confirm ve delete'te outbox event publish edilir |

---

## Tag Kuralları

| Kural | Detay |
|-------|-------|
| Sadece mevcut tag'ler | Yeni tag oluşturulamaz, sadece mevcut tag'ler seçilebilir |
| Case-insensitive | `teknoloji` = `Teknoloji` = `TEKNOLOJI` |
| Trimmed | Baştaki ve sondaki boşluklar kaldırılır |
| Debate ile oluşturma | ❌ Tag'ler bağımsız yönetilir |

---

## Self-İşlem Kuralları

| Kural | Detay |
|-------|-------|
| Kendini takip | ❌ Kendi kendini takip edemez |
| Kendi tartışmasına katılma | Creator otomatik OBSERVER/CREATOR olarak eklenir, tekrar katılamaz |
| Kendi mesajını silme | ✅ Mesaj sahibi veya moderator |
| Kendi argümanını silme | ✅ Argüman sahibi veya moderator |

---

## Soft Delete Davranışı

### Kullanıcı Silme

| Katman | Soft Delete | Hard Delete |
|--------|-------------|-------------|
| PostgreSQL | Dokunulmaz | Dokunulmaz |
| MongoDB | `deleted=true`, ad→`[Deleted User]`, PII null | Document silinir |
| Redis | Cache invalidate | Cache invalidate |

### Tartışma Silme

| Katman | İşlem |
|--------|-------|
| PostgreSQL | `deleted=true` |
| Outbox | Delete event publish edilir |
| MongoDB | Event consumer temizler |
| Redis | Event consumer temizler |

### Chat Mesaj Silme

| İşlem | Detay |
|-------|-------|
| İçerik | Boşaltılır (boş string) |
| `deleted` alanı | `true` olur |
| MongoDB | Document kalır (soft delete) |

---

## Tepki (Reaction) Pattern

```
LIVE (Redis-first):
  addReaction/updateReaction/deleteReaction
    → ReactionCacheService (Lua atomic script)
    → Redis güncellenir + pending queue'ya eklenir

FLUSH (5 saniyede bir):
  ReactionSyncProcessor @Scheduled(5s)
    → Per-item flush → ReactionService (MongoDB yazma)

COMPLETED:
  ReactionFlushConsumer
    → finalFlush() → Redis key'leri silinir
```

| Kural | Detay |
|-------|-------|
| Kullanıcı başına tepki | Argüman başına 1 tepki (416 `DUPLICATE_REACTION`) |
| Tepki değiştirme | PUT ile mevcut tepki değiştirilir |
| Tepki silme | DELETE ile kaldırılır |
| Atomic | Lua script ile Redis'te atomik güncelleme |

---

## İlgili Dokümanlar

- [Oylama Endpoint'leri](08-endpoints-voting.md) — Oylama işlemleri
- [Participant Endpoint'leri](07-endpoints-participants.md) — Katılımcı yönetimi
- [Argüman Endpoint'leri](10-endpoints-arguments.md) — Tepki pattern detayları
- [Dosya Endpoint'leri](11-endpoints-files.md) — Dosya lifecycle
- [WebSocket](13-websocket.md) — Depletion timer
