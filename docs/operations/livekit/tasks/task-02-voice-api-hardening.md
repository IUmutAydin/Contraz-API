# task-02 — Voice API Sertleştirme (B1-B10, Y1-Y3)

Ön koşul: task-01 tamamlandı (SDK 0.10.0, derleme + voice unit testleri yeşil).

Kapsam: bulk semantiği, transport sertleştirme, 45x hata taksonomisi, token TTL + refresh + hand lower. İzin matrisleri → [../contract/permissions.md](../contract/permissions.md); attribute şemasına geçiş task-03'te.

## Dokunulacak dosyalar

- `controller/debate/VoiceController.java` (+ refresh, hand lower; response record'ları `dto/response/debate/`)
- `service/livekit/VoiceService.java`, `service/livekit/LiveKitRoomService.java`, `service/livekit/LiveKitTokenService.java`
- `config/LiveKitConfig.java`, `properties/LiveKitProperties.java`
- `exception/handler/BusinessErrorCodes.java`
- config-server `debate-service.yml` (token TTL değeri)

## Adımlar

1. [ ] `BusinessErrorCodes` (mevcut 450/451 sonrası): 452 `VOICE_ROOM_NOT_FOUND`(404), 453 `VOICE_PARTICIPANT_NOT_FOUND`(404), 454 `VOICE_EGRESS_NOT_FOUND`(404, kullanılmıyor — egress kapsam dışı), 455 `VOICE_HAND_NOT_RAISED`(409), 456 `VOICE_BUDGET_EXHAUSTED`(409, rezerv — tetikleyici yok), 457 `VOICE_RECORDING_NOT_READY`(409, kullanılmıyor — kayıt kapsam dışı).
2. [ ] `LiveKitRoomService.execute`: LiveKit HTTP status ayrıştır — 404 → 452/453, diğer → 450; status kodu İngilizce log + `debateId` MDC (B10).
3. [ ] `VoiceService` bulk aksiyonları (`muteAll`, `grantAll`, `teamMic`): identity odada değilse NotFound → skip + İngilizce log; sonuç response `{succeeded, failed, skipped}` — hiçbir bulk 503'e düşmez (B4).
4. [ ] `LiveKitConfig.roomServiceClient`: OkHttp explicit timeout (connect 2s / read 5s / write 5s) + connection pool max 8 (B9).
5. [ ] Bulk `updateParticipant` çağrıları bounded executor'da: max 4-8 eşzamanlı; request thread blocking kalmaz.
6. [ ] `VoiceService.bulk*`: `@Transactional` içinden HTTP çıkar — participant snapshot'ları transaction'da topla, LiveKit çağrıları transaction dışında çalışsın.
7. [ ] `LiveKitRoomService.revokeMic`: `canPublish=false` permission set + `mutePublishedTrack(room, identity, aktif trackSid, true)` (B5); `cz.track` keşfi task-03'te attributes'a taşınır.
8. [ ] `VoiceService`: `muteAll`/`grantAll` her hedefe `updateMicMetadata` yazsın (task-03'te `cz.*`'a taşınır); `grantAll` ACCEPTED OBSERVER dahil, `teamMic` yalnız FOR/AGAINST (B4, Y1).
9. [ ] `VoiceService.revokeMic`: moderatör koruması kaldırılır; hariç tutulan tek rol CREATOR (server `updateParticipant` permission override token grant'ini ezer).
10. [ ] `LiveKitTokenService`: `CanPublish` CREATOR/MODERATOR'a `true`, ACCEPTED'a `false` (D8 revize, Y1), `RoomAdmin` yalnız CREATOR; `CanPublishData`/`RoomRecord`/`CanUpdateOwnMetadata` grant yok; `name` = profil adı (`UserProfileCacheService`, B6).
11. [ ] `LiveKitProperties`: `tokenTtlHours` → `tokenTtlMinutes: 15` (Y3); `AccessToken.setTtl` + `expiresAt` hesabı; config-server eş güncelle.
12. [ ] `VoiceController` + `VoiceService`: `POST /debates/{id}/voice/token/refresh` — yeni token üretir; KICKED/DECLINED 451.
13. [ ] `VoiceController` + `VoiceService`: `POST /debates/{id}/voice/hand/lower` — el zaten inikse **204 no-op** (455 fırlatılmaz); kullanıcı odada değilse 453 (Y2).

## Kabul kriterleri

- [ ] `scripts/dev.sh test-pattern "*Voice*" --service debate-service` yeşil.
- [ ] Bulk skip testi: odada olmayan identity bulk'u kırmaz; response `skipped` içerir.
- [ ] Token testi: CREATOR/MODERATOR `canPublish=true`, ACCEPTED `false`, TTL 15 dk, `name` profil adı.
- [ ] Lower: el zaten inikken 204 (idempotent); KICKED/DECLINED token + refresh 451.

## Yapma

- LiveKit iznini DB'ye (PG/Redis) yazma — task-03 attributes sözleşmesi.
- Yeni dependency ekleme.
- Grant/revoke'a retry ekleme (çift yazım üretir); retry yalnız idempotent op'larda (createRoom).
