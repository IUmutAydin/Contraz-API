# task-05 — Egress Kayıt (D1) ve `voice_recordings`

Ön koşul: task-01..04 (webhook hook noktaları + `EgressServiceClient` API yüzeyi hazır). Egress VM kurulumu paralel: [egress-vm.md](../server/egress-vm.md).

Kapsam: V6 migration + egress start/stop/list + webhook durum geçişleri + reconciler + outbox. Kararlar: D1 (her debate koşulsuz kayıt), D3 (ayrı VM).

## Dokunulacak dosyalar

- `db/migration/V6__voice_recordings.sql` (yeni)
- `entity/debate/VoiceRecording.java`, `entity/debate/RecordingStatus.java` (yeni)
- `repository/debate/VoiceRecordingRepository.java` (yeni)
- `service/livekit/LiveKitEgressService.java`, `service/livekit/LiveKitRecordingService.java` (yeni)
- `config/LiveKitConfig.java` (`EgressServiceClient` bean)
- `service/livekit/LiveKitWebhookService.java` (task-04 hook'larına gerçek işleme)
- `kafka/consumer/voice/DebateVoiceConsumer.java` (stopEgress)
- `entity/outbox/EventType.java` + finalize outbox yazımı

## Adımlar

1. [ ] `V6__voice_recordings.sql`: `voice_recordings` — id (IDENTITY PK), `debate_id` UNIQUE FK → `debates(debate_id)`, `status` CHECK ('STARTED','FINALIZING','READY','FAILED'), `egress_id` UNIQUE, `object_key`, `duration_seconds`, `size_bytes`, `started_at` NOT NULL, `finished_at`, `error_message`, audit kolonları (`created_at`/`updated_at`/`deleted`); partial index `status` + `finished_at`. Yeni version migration; V1-V5'e dokunma.
2. [ ] `EventType`: `VOICE_RECORDING_READY`, `VOICE_RECORDING_FAILED` (eventClass ile).
3. [ ] `LiveKitConfig.egressServiceClient` bean.
4. [ ] `LiveKitEgressService.startForDebate(debateId)`: PG'de `STARTED/FINALIZING` satır varsa mevcut `egress_id` döner (idempotent); yoksa `startRoomCompositeEgress(roomName, EncodedFileOutput(OGG, filepath `voice/{debateId}/{yyyy}/{MM}/{dd}/`), layout null, preset null, EncodingOptions(OPUS, audioBitrate 32000, audioFrequency 48000), audioOnly=true, videoOnly=false)` + PG satırı (`STARTED`).
5. [ ] `LiveKitEgressService.stopForDebate(debateId)`: aktif egress → `stopEgress`; LiveKit 404 (454) → İngilizce warn + yut.
6. [ ] `LiveKitWebhookService` gerçek işleme (task-04 noktaları): `room_started` → `startForDebate` (D1 koşulsuz; start idempotent); `egress_started` → `status=STARTED` + `egress_id`; `egress_updated` → `size_bytes` overwrite; `egress_ended` → `READY`/`FAILED` + `object_key` = `EgressInfo` filename + `duration_seconds`; FAILED'da `error_message`.
7. [ ] `LiveKitRecordingService.finalizeFallback(debateId)`: `room_finished`'te `egress_ended` gelmemişse `listEgress` son durumunu PG'ye kapat.
8. [ ] `DebateVoiceConsumer` (COMPLETED/CANCELLED/DEPLETED): önce `stopForDebate` (454 warn + yut), sonra `closeRoom`.
9. [ ] Reconciler `@Scheduled` 15 dk: `listEgress(active)` ↔ PG karşılaştırma; PG satırı olmayan aktif egress → stop + finalize.
10. [ ] Finalize `@Transactional`: PG güncelleme + OutboxHelper (`VOICE_RECORDING_READY/FAILED`); payload `debateId, recordingId, status, durationSeconds, sizeBytes, startedAt, finishedAt, errorMessage`.

## Kabul kriterleri

- [ ] `scripts/dev.sh test debate-service` yeşil (migration, finalize, webhook idempotency).
- [ ] Smoke: canlı debate `room_started` → R2'de `contraz-voice` bucket'ında `voice/{debateId}/.../{room}-{time}.ogg`; stop sonrası PG `READY` + `object_key` R2 objesiyle birebir.
- [ ] Start idempotent: ikinci `room_started` yeni egress açmaz, mevcut `egress_id` döner.
- [ ] `egress_ended` kaybında reconciler PG'yi READY/FAILED'e kapatır.

## Yapma

- Egress'i SFU VM'e koyma (D3) — RoomComposite yükü ayrı VM'de kalır.
- Kayıt başlangıcını creator/moderator kararıyla koşullama (D1 koşulsuz).
- timeline/konuşma geçmişi üretme (kapsam dışı).
- `duration_seconds`/`size_bytes`'ı webhook `EgressInfo` dışında kaynaktan doldurma.
