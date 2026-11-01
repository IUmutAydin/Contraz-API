# R2 Depolama — `contraz-voice` kayıt kovası

Kapsam: kova, API token'ları, anahtar düzeni, retention, playback sözleşmesi, maliyet. `s3` storage bloğunun config yeri: [egress-vm.md](egress-vm.md) §L1 · Kayıt uygulaması: [../tasks/task-05-egress-recording.md](../tasks/task-05-egress-recording.md) · Playback uygulaması: [../tasks/task-06-playback-file-service.md](../tasks/task-06-playback-file-service.md)

## Kova

- [ ] `contraz-voice`: **private**, public access kapalı, custom domain yok, versioning off (tek sürüm; retention karışıklığını önler)
- Erişim yalnız egress `egress-write` token'i ve file-service presign ile; CORS default boş — `<audio src="presigned">` CORS gerektirmez (WebAudio/fetch okumada gerektirirse `AllowedOrigins` eklenir)
- Multipart: R2 S3 API destekler; egress default multipart yapar — ek config yok

## Token'lar

| Token | Scope | Kullanım yeri |
|---|---|---|
| `egress-write` | yalnız `contraz-voice` object yazma | egress container env (`R2_EGRESS_*`, → [egress-vm.md](egress-vm.md)) |
| `backend-read` | yalnız `contraz-voice` object okuma (presign) | **file-service** env `R2_VOICE_READ_*` — debate-service'te R2 credential/SDK yok |

## Egress storage

- `s3` bloğu egress config'indedir (livekit.yaml'da DEĞİL).
- R2: `region: auto`; endpoint `https://<account-id>.r2.cloudflarestorage.com`.
- Path-style deploy öncesi doğrulanacak; egress sürümünde `s3` bloğunda alan varsa orada, yoksa request-level `S3Upload.setForcePathStyle(true)`.

## Anahtar düzeni

- İstek dizini: `voice/{debateId}/{yyyy}/{MM}/{dd}/`; LiveKit dosya adını `{room_name}-{time}.ogg` üretir.
- Nihai yol `EgressInfo` filename — PG `object_key`'e yazılır; R2'de yeniden adlandırma/normalizasyon YOK.
- S3 metadata/tag `debateId`: yetim taraması ve retention kapsamı.

## Retention

- [ ] R2 lifecycle: `voice/` prefix → 30 gün expire
- [ ] PG `voice_recordings` temizliği: 30 gün üstü READY/FAILED satırları; günlük 04:00, batch 500
- [ ] Yetim tarama: haftalık — PG'de karşılığı olmayan obje ↔ objesi olmayan PG satırı; `debateId` metadata ile eşle
- Erasure/hard delete talebi: kayıt objesi + PG satırı anında silinir (retention bekleme yok); silme audit logu: kim / ne zaman / hangi recording

## Playback sözleşmesi

1. debate-service `GET /debates/{id}/recording` — `ensureReadAccess` + kick/block kontrolü; READY değilse 457; `playbackToken` döner (HMAC-SHA256, TTL 120 sn; payload `recordingId|debateId|objectKey|userId|exp`).
2. Client token'ı doğrudan file-service'e taşır — servisler arası REST çağrısı yok.
3. `POST /files/recordings/playback` — file-service token'ı paylaşılan `RECORDING_PLAYBACK_SECRET` ile doğrular → `S3Presigner` 15 dk presigned GET → `{url, expiresAt, sizeBytes}`.
4. Client presigned URL'i `<audio src>` ile çalar; silinen objeye istek 403/404 → player "kayıt artık hazır değil".

- presign TTL 15 dk; `Range` destekli (R2 S3 API) — byte-range seek çalışır.
- HLS yalnız kayıt > 2 saat veya video talebi; o zamana kadar tek OGG/Opus dosya. Yetki matrisi → [../contract/permissions.md](../contract/permissions.md).

## Maliyet

| Kalem | Değer |
|---|---|
| Bitrate | 32 kbps mono Opus → **14.4 MB/saat** (`kbps × 3600 ÷ 8000`, decimal) |
| R2 storage | ≈ $0.015/GB-ay |
| Class A (PUT + multipart) | ≈ $4.50/milyon istek |
| Class B (GET/presign) | ≈ $0.36/milyon istek |
| R2 egress (download) | $0 |

Örnek: 1000 saat/ay @ 32 kbps → 30 gün penceresinde sabit ~14.4 GB ≈ $0.25/ay. Tüm fiyatlar **yaklaşık — deploy öncesi doğrula**; VM maliyeti → [sfu-vm.md](sfu-vm.md) §VM.
