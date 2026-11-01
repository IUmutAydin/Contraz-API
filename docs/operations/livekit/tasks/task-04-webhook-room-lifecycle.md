# task-04 — Webhook Alıcı ve Oda Yaşam Döngüsü (B7, B8)

Ön koşul: task-02 + task-03 (45x kodlar ve attributes imzaları hazır).

Kapsam: imzalı webhook receiver, explicit `createRoom`, idempotent closeRoom, egress bağlantı noktaları. Sözleşme → [../contract/webhooks.md](../contract/webhooks.md); sunucu tarafı: [sfu-vm.md §L2/L4](../server/sfu-vm.md).

## Dokunulacak dosyalar

- `controller/debate/VoiceWebhookController.java` (yeni)
- `service/livekit/LiveKitWebhookService.java` (yeni)
- `config/LiveKitConfig.java` (`WebhookReceiver` bean)
- `properties/LiveKitProperties.java` (`webhook.apiKey`/`webhook.apiSecret`)
- `security/SecurityConfig.java` + `security/HeaderAuthFilter.java` (muafiyet)
- `livekit/LiveKitRoomService.java` (`createRoom` explicit), `livekit/VoiceService.java` (token öncesi ensureRoom)
- config-server `debate-service.yml` (webhook env değerleri)

## Adımlar

1. [ ] `LiveKitProperties`: `webhook.apiKey`/`webhook.apiSecret` (`LIVEKIT_WEBHOOK_API_KEY/SECRET`); config-server `debate-service.yml` değerleri.
2. [ ] `LiveKitConfig.webhookReceiver` bean: `new WebhookReceiver(apiKey, secret)` (`contraz-webhook` çifti).
3. [ ] `VoiceWebhookController`: `@PostMapping("/voice/webhook")`, `@RequestBody String rawBody` + `Authorization` header → `LiveKitWebhookService.receive(rawBody, authHeader)`.
4. [ ] `LiveKitWebhookService.receive`: `WebhookReceiver.receive(rawBody, authHeader)` imza doğrulama; bozuk imza → 401 + İngilizce log; geçerli ise 3 grup yönlendirme: `room_started`, `egress_started/updated/ended`, `room_finished`.
5. [ ] 200 hızlı dön; işleme bounded executor'da async — istek thread'i LiveKit çağrısında blokta kalmaz (B9).
6. [ ] `room_started` noktası: `LiveKitEgressService.startForDebate(debateId)` — task-05'te doldurulur; task-04'te hook log + 200 no-op.
7. [ ] `room_finished` noktası: fallback finalize çağrısı (`LiveKitRecordingService`) — task-05'te doldurulur; task-04'te log + 200 no-op.
8. [ ] `SecurityConfig`: `/debates/voice/webhook` permitAll + `HeaderAuthFilter` muafiyet listesi (HMAC doğrulama yetkilendirme sağlar).
9. [ ] `LiveKitRoomService.createRoom`: explicit parametreler — `emptyTimeout 120`, `departureTimeout 30`, `maxParticipants` (debate ayarı), `metadata` debate snapshot; idempotent (aynı roomName → sonuç uyumu, 452 tolerans).
10. [ ] `VoiceService.generateToken` + refresh: token öncesi idempotent `createRoom` — `room.auto_create=false` iken join 'room not found' olmasın (B7).
11. [ ] `closeRoom` idempotent: `deleteRoom` 452 → İngilizce warn + yut (mevcut davranış); `DebateVoiceConsumer` akışı korunur — `stopEgress` çağrısı task-05'te eklenir.
12. [ ] Smoke: `curl -i -X POST http://127.0.0.1:8088/api/v1/debates/voice/webhook -H "Content-Type: application/webhook+json" -d '{"event":"room_started"}'` → 401 ([sfu-vm.md §L4](../server/sfu-vm.md)).

## Kabul kriterleri

- [ ] İmzasız istek 401 (integration test + curl smoke).
- [ ] Tekrar eden `egress_started` ikinci kez gelirse çift PG satırı açılmaz (dedupe task-05'te `egress_id` unique ile).
- [ ] `createRoom` idempotent: ikinci çağrı aynı sonucu döner; token akışı oda yokken token üretmez (test).
- [ ] `scripts/dev.sh test-pattern "*Webhook*" --service debate-service` yeşil.

## Yapma

- Gateway'e webhook route ekleme; HMAC yerine JWT zorunlu tutma.
- Redis'te dedupe anahtarı tutma (idempotency PG unique + status kontrolüyle).
- `participant_*`/`track_*` işleme; webhook'tan Mongo/Redis kopya yazma.
