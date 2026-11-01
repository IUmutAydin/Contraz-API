# Sözleşme — LiveKit Webhook Alıcısı

Gerekçe: ses gerçeği (oda/egress) yalnız webhook ile gözlenir; debate durumu Kafka'da kalır — ikisi asla aynı kararın yazıcısı olmaz.

## Uç nokta
- `POST http://127.0.0.1:8088/api/v1/debates/voice/webhook` — LiveKit `webhook.urls` hedefi; prod compose `127.0.0.1:8088:8088` loopback publish.
- `Content-Type: application/webhook+json`; gateway route **YOK**; JWT istenmez — HMAC yeterli.

## Doğrulama
- `WebhookReceiver(apiKey, secret).receive(rawBody, authHeader)` — bean, `contraz-webhook` çifti (`LIVEKIT_WEBHOOK_API_KEY/SECRET`).
- `@RequestBody String rawBody` raw gövde tek kez okunur; bozuk imza → 401 + İngilizce log.

## İşlenen olaylar
| Olay | Aksiyon | Idempotency |
|---|---|---|
| `room_started` | egress start, koşulsuz (D1 → [task-05](../tasks/task-05-egress-recording.md)) | PG'de satır yoksa STARTED yaz (durum kontrolü) |
| `egress_started` | PG `status=STARTED` + `egress_id` | `egress_id` unique + status kontrolü |
| `egress_updated` | `size_bytes` tazele | overwrite |
| `egress_ended` | READY/FAILED + `object_key` (`EgressInfo` filename) + duration | finalize tek sefer |
| `room_finished` | fallback finalize (`egress_ended` gelmediyse) | finalize tek sefer |

## İşlenmeyen olaylar
- `participant_*`, `track_*`: state LiveKit attributes'ta tek gerçek, sunucu kopyası tutulmaz → idempotent 200.
- Unknown event → idempotent 200 + İngilizce debug log.

## Idempotency
- Dedupe `voice_recordings.egress_id` unique constraint + `status` kontrolü; Redis'e anahtar yazılmaz.
- at-least-once kabul; sıralama garantisi yok; kayıp webhook `listEgress` reconciler ile telafi edilir (task-05).

## Hata
- İstek 200 hızlı döner; işleme bounded executor'da async — istek thread'i LiveKit çağrısında blokta kalmaz (B9).
- Handler hatası → İngilizce log + reconciler; retransmit yok varsayımı.
