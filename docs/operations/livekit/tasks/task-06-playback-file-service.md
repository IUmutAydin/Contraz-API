# task-06 — Playback: playbackToken + file-service Presign (D4)

Ön koşul: task-05 (PG `voice_recordings` READY kayıtları mevcut).

Kapsam: debate-service kısa ömürlü `playbackToken` + file-service presign endpoint. Yetki matrisi → [../contract/permissions.md](../contract/permissions.md); AWS SDK debate-service'e eklenmez, servisler arası REST yok.

## Dokunulacak dosyalar

- debate-service: `controller/debate/VoiceController.java`, `service/livekit/PlaybackTokenService.java` (yeni), `properties/LiveKitProperties.java`, `dto/response/debate/RecordingMetadataResponse.java` (yeni), config-server `debate-service.yml`
- file-service: `controller/recordings/RecordingPlaybackController.java` (yeni), `service/recordings/RecordingPlaybackService.java` (yeni), `config/S3Config.java`, `properties/S3Properties.java`

## Adımlar

1. [ ] Config: debate-service + file-service'e `RECORDING_PLAYBACK_SECRET` (paylaşılan HMAC anahtar, env); `LiveKitProperties.playbackTokenTtlSeconds: 120`.
2. [ ] `PlaybackTokenService`: payload `recordingId|debateId|objectKey|userId|exp` → HMAC-SHA256 base64url imza; `sign/verify/exp` kontrolü; TTL 120 sn.
3. [ ] `VoiceController` + `VoiceService`: `GET /debates/{id}/recording` — `ensureReadAccess` + kick/block (D6: KICKED 451); `READY` değilse 457; dönen: `status, durationSeconds, sizeBytes, playbackToken, expiresAt` (`RecordingMetadataResponse`, @Builder).
4. [ ] Token payload `objectKey` PG'den: `voice/{debateId}/.../{room}-{time}.ogg`.
5. [ ] file-service `S3Config`: ikinci `S3Presigner` bean (`R2_VOICE_READ` credential, bucket `contraz-voice`); mevcut presigner profile picture/banner'da kalır.
6. [ ] `RecordingPlaybackService`: `POST /files/recordings/playback` (`{playbackToken}`) → HMAC + `exp` doğrulama (403) → `S3Presigner` 15 dk presigned GET (`Range` destekli) → `{url, expiresAt, sizeBytes}`.
7. [ ] file-service auth: `HeaderAuthFilter` + X-Gateway-Secret akışı korunur; token doğrulama servise taşınır.
8. [ ] Test debate-service: 457 (READY değil), 451 (KICKED), token imza/exp round trip.
9. [ ] Test file-service: bozuk/expired token 403; geçerli token → URL + `expiresAt` 15 dk.

## Kabul kriterleri

- [ ] `scripts/dev.sh test debate-service` + `scripts/dev.sh test file-service` yeşil.
- [ ] Presigned URL ile `Range: bytes=0-1` isteği HTTP 206; URL 15 dk sonra 403.
- [ ] `GET /debates/{id}/recording`: READY değilken 457, KICKED 451.
- [ ] playbackToken 120 sn TTL; file-service yalnız imzalı geçerli token ile URL üretir.

## Yapma

- debate-service'e AWS SDK ekleme (AGENTS kural 4).
- Servisler arası REST çağrısı; file-service'te debate erişim kontrolü yapma (yetki token imzasında taşınır).
- playbackToken TTL artırma veya kısa süreli URL'i cache'leme.
