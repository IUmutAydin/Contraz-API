# task-03 — Voice State: LiveKit Attributes (`cz.*`)

Ön koşul: task-02 (45x kodlar, bulk semantiği, 6-arg `updateParticipant` imzası doğrulandı).

Kapsam: tek yazıcı `VoiceStateService` + `cz.*` şemasına geçiş + token attributes. Sözleşme → [../contract/attributes.md](../contract/attributes.md).

## Dokunulacak dosyalar

- `service/livekit/VoiceStateService.java` (yeni)
- `mapper/livekit/VoiceAttributesMapper.java` (yeni, MapStruct)
- `service/livekit/LiveKitRoomService.java`, `service/livekit/LiveKitTokenService.java`, `service/livekit/VoiceService.java`
- `unit/service/livekit/VoiceAttributesMapperTest.java`, `unit/service/livekit/VoiceStateServiceTest.java` (yeni)

## Adımlar

1. [ ] `VoiceAttributesMapper` (MapStruct): state → `Map<String,String>` `cz.*` 11 anahtar, şemayla birebir (→ attributes.md §Şema).
2. [ ] `VoiceStateService` — tek yazıcı: `update(debateId, userId, delta, permission)` base map + delta üretip `updateParticipant(room, identity, metadata, name, permission, attributes)` **tek çağrıyla** gönderir.
3. [ ] `LiveKitRoomService`: 6-arg `updateParticipant(..., Map<String,String> attributes)` overload; `updateMicMetadata`/`updateRaiseHandMetadata` silinir (B1 kapanır; metadata state taşımaz).
4. [ ] Hand akışı: `requestMic` → `cz.hand=1`/`cz.handAt`; `POST /voice/hand/lower` → `cz.hand=0`; yeni `POST /voice/hand/{userId}/clear` (moderatör) → `cz.hand=0`; RAISED değilse 455 (`cz.hand` değerinden kontrol).
5. [ ] Mic grant/revoke/team/mute-all/grant-all → `VoiceStateService` üzerinden `cz.mic/cz.micBy/cz.micAt` + permission aynı çağrıda; revoke ek adım `mutePublishedTrack(cz.track, true)` (B5).
6. [ ] `cz.track` keşfi: revoke öncesi canlı `listParticipants` → yayında track sid; attribute'da saklanır.
7. [ ] D8 join grant: CREATOR/MODERATOR `generateToken` akışında server `updateParticipant` ile `cz.role/cz.side` + `canPublish=true` tek çağrı (rejoin'de otomatik yenilenmez, join'de yeniden verilir).
8. [ ] `LiveKitTokenService`: `accessToken.getAttributes().putAll(mapper.toAttributes(...))` (cz.v, cz.role, cz.side); `cz.v` şema sürümü sabiti mapper'dan gelir.

## Kabul kriterleri

- [ ] Mapper snapshot testi: her state kombinasyonu → `cz.*` map; şema değişikliği diff olarak yakalanır.
- [ ] Merge testi: mic yazımı `cz.hand`/`cz.track` değerlerini korur.
- [ ] Tek çağrı testi: `cz.mic` + `canPublish` set aynı `updateParticipant` isteğinde (verify tek HTTP).
- [ ] `scripts/dev.sh test-pattern "*Voice*,*Attributes*" --service debate-service` yeşil.

## Yapma

- Redis/PG'ye voice state yazma — PG yalnız `voice_recordings` (task-05).
- `metadata`'ya state koyma (replace davranışı state'i ezer).
- Client'a attribute yazma izni (`CanUpdateOwnMetadata=true` veya write endpoint).
