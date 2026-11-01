# task-04 — Oda Yaşam Döngüsü (B7)

Ön koşul: task-02 + task-03 (45x kodlar ve attributes imzaları hazır).

Kapsam: explicit `createRoom`, token öncesi oda garantisi, idempotent closeRoom. Sunucu tarafı: [sfu-vm.md §L2](../server/sfu-vm.md).

## Dokunulacak dosyalar

- `service/livekit/LiveKitRoomService.java` (explicit `createRoom`)
- `service/livekit/VoiceService.java` (token öncesi oda garantisi)
- `unit/service/livekit/{LiveKitRoomServiceTest,VoiceServiceTest}.java`

## Adımlar

1. [ ] `LiveKitRoomService.createRoom`: explicit parametreler — `emptyTimeout 120`, `departureTimeout 30`, `maxParticipants` (debate ayarı), `metadata` debate snapshot; idempotent (aynı roomName → aynı sonuç, 452 tolerans).
2. [ ] `VoiceService.generateToken` + refresh: token üretmeden önce idempotent `createRoom` — sunucu `room.auto_create=false` iken ilk katılımcı `room not found` almaz (B7).
3. [ ] `closeRoom` idempotent: `deleteRoom` 452 → İngilizce warn + yut (mevcut davranış); `DebateVoiceConsumer` COMPLETED/CANCELLED/DEPLETED akışı korunur.
4. [ ] Boş oda kapanışı LiveKit'e bırakılır (`empty_timeout`/`departure_timeout`); sunucu tarafı ek job/`@Scheduled` yok.
5. [ ] "Kim odada" sorusu canlı `listParticipants` ile cevaplanır; cevap cache/Mongo kopyasına yazılmaz.

## Kabul kriterleri

- [ ] `createRoom` idempotent: ikinci çağrı aynı sonucu döner; oda yokken token üretilmez (test).
- [ ] `closeRoom` idempotent: oda yok 452 → İngilizce uyarı log + akış hatası yok.
- [ ] `scripts/dev.sh test-pattern "*Room*" --service debate-service` yeşil.

## Yapma

- Sunucu tarafı boş oda kapanma job'u; oda ömrünü takip eden ek state.
- Room/participant kopyasını Redis/Mongo'ya yazma (canlı `listParticipants` yeterli).
- `maxParticipants`'ı sabite bağlama; debate ayarı parametreyle geçer.
