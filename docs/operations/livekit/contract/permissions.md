# Sözleşme — Token Grant, Endpoint Yetkileri ve Hata Kodları

Gerekçe: transport grant'leri token'da rol bazlı taşınır; token'da publish içermeyen ACCEPTED katılımcı için izin yalnız server `updateParticipant` grant'i ile açılır.

## Token grant matrisi
| Rol | RoomJoin | RoomName | CanPublish | CanSubscribe | CanPublishData | RoomAdmin | RoomRecord | CanUpdateOwnMetadata |
|---|---|---|---|---|---|---|---|---|
| CREATOR | ✓ | ✓ | **true** | true | false | **true** | false | false |
| MODERATOR | ✓ | ✓ | **true** | true | false | false | false | false |
| ACCEPTED FOR/AGAINST | ✓ | ✓ | false (grant ile server → true) | true | false | false | false | false |
| ACCEPTED OBSERVER | ✓ | ✓ | false (grant ile server → true) | true | false | false | false | false |
| DECLINED/KICKED | ✗ → 451 | ✗ | ✗ | ✗ | ✗ | ✗ | ✗ | ✗ |
| Non-participant | ✗ → 451 | ✗ | ✗ | ✗ | ✗ | ✗ | ✗ | ✗ |

- `RoomAdmin` yalnız CREATOR; `CanPublishData`/`RoomRecord`/`CanUpdateOwnMetadata` kimseye verilmez.

## Endpoint yetki matrisi (9 endpoint × 5 rol)
| Endpoint | CREATOR | MODERATOR | ACCEPTED (FOR/AGAINST) | ACCEPTED OBS. | KICKED/DECLINED |
|---|---|---|---|---|---|
| `POST /voice/token` + `/voice/token/refresh` | ✓ | ✓ | ✓ | ✓ | 451 |
| `POST /mic/grant` | ✓ | ✓ | 451 | 451 | 451 |
| `POST /mic/revoke` (moderatörü de kapsar, D8) | ✓ | ✓ | 451 | 451 | 451 |
| `POST /mic/team` | ✓ | ✓ | 451 | 451 | 451 |
| `POST /mic/mute-all` | ✓ | ✓ | 451 | 451 | 451 |
| `POST /mic/grant-all` | ✓ | ✓ | 451 | 451 | 451 |
| `POST /mic/request` (hand raise) | 204 no-op | 204 no-op | ✓ | ✓ | 451 |
| `POST /voice/hand/lower` | n/a (el yok) | n/a | ✓ kendi eli | ✓ kendi eli | 451 |
| `POST /voice/hand/{userId}/clear` | ✓ | ✓ | 451 | 451 | 451 |

- Non-participant tüm endpoint'lerde 451.
- `GET /voice/state` **YOK**: state attribute okuma + token'dan kurulur; ayrı endpoint eklenmez (→ [attributes.md](attributes.md)).

## Hata kodları (45x, `BusinessErrorCodes`)
| Kod | Ad | HTTP | Ne zaman |
|---|---|---|---|
| 450 | `VOICE_PROVIDER_UNAVAILABLE` | 503 | LiveKit altyapı/5xx ve diğer başarısız LiveKit yanıtları; LiveKit status kodu log + metrik |
| 451 | `VOICE_ACTION_FORBIDDEN` | 403 | rol/status/uygunluk uygun değil (yetki hataları) |
| 452 | `VOICE_SPEAKER_CAPACITY_REACHED` | 409 | sahne tavanı dolu — mic/grant, mic/team, grant-all |

- 453–457 (`VOICE_PARTICIPANT_NOT_FOUND`, `VOICE_EGRESS_NOT_FOUND`, `VOICE_HAND_NOT_RAISED`, `VOICE_BUDGET_EXHAUSTED`, `VOICE_RECORDING_NOT_READY`) ve eski 452 `VOICE_ROOM_NOT_FOUND` kaldırıldı. LiveKit HTTP 404 hata değil no-op'tur (aşağıdaki matris); `execute` her başarısız yanıtta 450 fırlatır.

## No-op matrisi (204, hata yok)
LiveKit 404 (oda/katılımcı yok) ve tamamlandığı anlama gelen durumlar her zaman sessiz no-op'tur; tek yetki hatası tablo dışıdır.

| Aksiyon | No-op durumu | Davranış |
|---|---|---|
| `mic/grant` | hedef debatte yok (cache miss) | 204; LiveKit update çağrılmaz |
| `mic/grant` | hedef zaten granted, moderatör/creator hedefi | 204; sahne sayımı umursanmaz, grant idempotent yazılır |
| `mic/grant` tavan dolu (452) | — | hedef granted değil ve moderatör/creator değilse 452 |
| `mic/revoke` | hedef debatte yok (cache miss) | 204; LiveKit update çağrılmaz |
| `mic/revoke` | hedef zaten revoked | 204; revoke idempotent yazılır |
| `mic/team` / `grant-all` | hedef küme boş | 204; tavan kontrolü ve tüm yazımlar (diğer taraf revoke dahil) yapılmaz |
| `mic/team` / `grant-all` | hedeflerden odada/debatte olmayanlar | sessizce atlanır (hata yok) |
| `mic/mute-all` | oda boş | 204; çağrı yok |
| `mic/request` (raise) | el zaten kaldırılmış | 204; `cz.handAt` korunur, yazım yok |
| `voice/hand/lower` / `clear` | el zaten inik | 204; yazım yok |
| **Yetki hataları (no-op değil)** | katılımcı değil / kicked / declined → **451** | token, hand ve status tabanlı hatalar korunur|

## Kapasite kodları

| Kod | Ad | HTTP | Ne zaman |
|---|---|---|---|
| 404 | `DEBATE_CAPACITY_REACHED` | 409 | oda tam — creator + moderator + FOR/AGAINST + OBSERVER toplamı `maxParticipants` (200) |
| 407 | `DEBATE_DEBATER_CAPACITY_REACHED` | 409 | debater tavanı tam — FOR + AGAINST toplamı `maxDebaters` (20); observers sayılmaz |

- 405/451 `CREATOR_PERMISSION_REQUIRED` / `VOICE_ACTION_FORBIDDEN` için kullanımda; konuşmacı tavanı 452 `VOICE_SPEAKER_CAPACITY_REACHED` kodunu kullanır.
- Kapasite sayacı Redis'te tutulmaz; join/accept/approve FOR UPDATE satır kilidi + PG COUNT ile zorlanır.

## Capacity limits

| Limit | Değer | Kaynak |
|---|---|---|
| `maxParticipants` | 200 (varsayılan = üst sınır) | debate create (`DebateCreateRequest`); update/patch limit alanı içermez, mevcut limit değiştirilemez |
| `maxDebaters` | 20 (FOR + AGAINST; OBSERVER hariç) | debate create |
| `maxSpeakers` | 10 | `livekit.max-speakers` (`LIVEKIT_MAX_SPEAKERS` env) — moderatör/creator hariç canPublish grant'li aynı anda konuşanlar |

- Oda (`maxParticipants`) ve debater (`maxDebaters`) tavanları `join` / `accept` / `approve` / `changeSide` noktalarında FOR UPDATE + PG `COUNT` ile zorlanır; `changeSide` OBSERVER → FOR/AGAINST geçişinde debater tavanına bakar.
- `invite` kapasite ön kontrolü yapmaz — davet koltuk tüketmez; tavan davet edeni reddetmez.
- Konuşmacı tavanı (`maxSpeakers`) `mic/grant`, `mic/team`, `grant-all` noktalarında canlı `listParticipants` + `permission.canPublish` sayımıyla zorlanır; sayım-grant penceresi nedeniyle tekil grant'ta 1–2 overshoot toleransı gösterilir.
- Batch (`mic/team`, `grant-all`): `activeSpeakerCount + hedef sayısı > maxSpeakers` ise hiçbir LiveKit çağrısı yapılmaz — kısmi grant yok; hedef küme boşsa işlem tamamen no-op'tur (tavan kontrolü yapılmaz). LiveKit odası yoksa snapshot boş döner ve tavan uygulanmaz (no-op).

## Kural notları
- D8 (revize): moderatör/creator token'da publish edebilir; ACCEPTED grant ile açılır. Kürsü süresi sunucuda zorlanmadığı için bu bir bypass değil.
- Moderatör de revoke edilebilir (token ayrıcalığı yok); hariç tutulan tek rol CREATOR.
- OBSERVER yalnız bireysel grant alır; `mic/team` yalnız FOR/AGAINST (AGENTS #28).
- Konuşmacı tavanı: sayım `listParticipants` + `permission.canPublish` üzerinden, creator/moderator hariç; aşılırsa grant/team/grant-all 452 döner, batch'te hiç uygulanmaz — kısmi grant yok. LiveKit odası yoksa snapshot boş döner ve tavan uygulanmaz (no-op).
- KICKED/DECLINED token alamaz (451); eski token penceresi TTL 15 dk + refresh kontrolüyle daraltılır (Y3).
