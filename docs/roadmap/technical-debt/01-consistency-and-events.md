# Teknik Borç — Tutarlılık ve Event Zinciri

Kapsam: debate-service kalıcılık tutarlılığı, outbox/event kaybı ve reaction flush idempotency borçları; Redis ana kaynak kabulü korunur.

| ID | Bulgu | Kanıt | Durum |
|---|---|---|---|
| B2 | `closeVote` sonucu Redis cache'ten okur; cache boşsa `NO_CONTEST` kalıcılaşıyor | `VoteService:100-115` | açık |
| B4 | `cancel` kilitsiz okuma + full-entity save → lost update | `DebateService:229-237` | açık |
| B5 | Outbox retention 1 saat, yalnız zamana bakar → CDC lag'inde event kaybı | `OutboxCleanupScheduler:19-28` | açık |
| B6 | `finalFlush` insert→clear sırası → retry'de duplicate/DLT | `ReactionSyncProcessor:68-72` | açık |

## B2 — Vote close cache-null fallback (revize)

- Kanıt: `VoteService:100-115` — sayılar `DebateVoteCacheService.getCachedVoteCounts`'tan gelir; cache boş (null) ise `buildTeamOutcome` FOR/AGAINST = 0'la çalışır.
- Etki: Cache miss'te `NO_CONTEST` sonucu `DebateOutcome` olarak PG'ye kalıcı yazılır; gerçek oy dağılımı yok sayılır.
- Yapılacak: Redis ana kaynak olarak kalır; sadece cache boşsa PG'den `COUNT` ile fallback yapılır, sonuç cache'e geri yazılır.
- Çıkış kriteri: Cache dolu → PG'ye sorgu yok; cache boş → doğru sonuç; fallback için unit/integration testi.
- Durum: açık.

## B4 — Cancel lost update

- Kanıt: `DebateService.cancel:229-237` — `findActiveById` kilitsiz okuyup snapshot'ın tamamını `save` ile full-entity yazımı olarak kalıcılar.
- Etki: Okuma-save arasındaki pencerede başka akışın statü/voteStatus yazımı eski snapshot'la ezilir (lost update).
- Yapılacak: `start`/`end` modelindeki gibi koşullu `@Modifying UPDATE` (`cancelIfValid`, `WHERE status='SCHEDULED'`); güncellenen satır 0 ise state hatası.
- Çıkış kriteri: Eşzamanlı akışta lost update yok; cancel akışında full-entity save kalmaz.
- Durum: açık.

## B5 — Outbox retention ve CDC lag

- Kanıt: `OutboxCleanupScheduler:19-28` — `outbox-retention-hours` varsayılan 1; temizlik yalnız `created_at`'e bakar, yayın durumu umursanmaz.
- Etki: Debezium/Kafka lag'i retention'ı aşarsa yayınlanmamış outbox satırı silinir → `debate.events`'te kalıcı event kaybı ve dar replay penceresi.
- Yapılacak: Retention 24 saat (varsayılan + config-server değeri); Debezium lag alarmı eklenir, temizlikten bağımsız sinyal.
- Çıkış kriteri: Retention varsayılan ≥ 24 saat; lag alarmı tanımlı ve tetiklenebiliyor.
- Durum: açık.

## B6 — Final flush idempotency

- Kanıt: `ReactionSyncProcessor:68-72` — bulk yazımlar 68-70'te, `clearPending` 72'de; insert ile clear arasında çökme penceresi var.
- Etki: Yazım başarılı olup clear öncesi hata/crash olursa retry aynı pending batch'i yeniden işler → `bulkSave` duplicate `DebateReactionDocument` üretir; 3 retry sonunda DLT.
- Yapılacak: `bulkSave` upsert idempotency (`session.debateId` + `argumentId` + `user.userId` anahtarı); retry aynı batch'te yeni document üretmez.
- Çıkış kriteri: Birbirini izleyen iki flush document sayısını değiştirmez (idempotency testi); duplicate ve DLT kaynağı kapanır.
- Durum: açık.

## Kapsam dışı

- B3, B7: iptal (kapsam görünümü değişti, borç madde sayılmıyor).
- B9: kapsam dışı (talimat).
- B10: çözüldü — kapasite limitleri `DebatePatchRequest`/`DebateUpdateRequest` DTO'larından kaldırıldı, yalnız debate create'te set edilir (→ [task-05](../../operations/livekit/tasks/task-05-capacity-limits.md)).
