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
| 450 | `VOICE_PROVIDER_UNAVAILABLE` | 503 | LiveKit altyapı/5xx; LiveKit status kodu log + metrik |
| 451 | `VOICE_ACTION_FORBIDDEN` | 403 | rol/status/uygunluk uygun değil |
| 452 | `VOICE_ROOM_NOT_FOUND` | 404 | oda yok/silinmiş; deleteRoom idempotent yolunda da |
| 453 | `VOICE_PARTICIPANT_NOT_FOUND` | 404 | identity odada değil; bulk'ta `skipped` |
| 454 | `VOICE_EGRESS_NOT_FOUND` | 404 | kullanılmıyor (egress kapsam dışı) |
| 455 | `VOICE_HAND_NOT_RAISED` | 409 | lower/clear'da el RAISED değil — yalnızca gerçekten uygunsuz durumlar için; hand lower/clear zaten inikse fırlatılmaz (204 no-op) |
| 456 | `VOICE_BUDGET_EXHAUSTED` | 409 | rezerv — tetikleyici yok (kürsü sunucuda kesilmez) |
| 457 | `VOICE_RECORDING_NOT_READY` | 409 | kullanılmıyor (kayıt kapsam dışı) |

## Kapasite kodları (task-05, `BusinessErrorCodes`)

| Kod | Ad | HTTP | Ne zaman |
|---|---|---|---|
| 404 | `DEBATE_CAPACITY_REACHED` | 409 | oda tam — creator + moderator + FOR/AGAINST + OBSERVER toplamı `maxParticipants` (200) |
| 407 | `DEBATE_DEBATER_CAPACITY_REACHED` | 409 | debater tavanı tam — FOR + AGAINST toplamı `maxDebaters` (20); observers sayılmaz |

- 405/451 `CREATOR_PERMISSION_REQUIRED` / `VOICE_ACTION_FORBIDDEN` için kullanımda; konuşmacı tavanı (task-05 yarı 2) yeni kod almadı — mevcut 451 kullanılır.
- Kapasite sayacı Redis'te tutulmaz; join/accept/approve FOR UPDATE satır kilidi + PG COUNT ile zorlanır.

## Kural notları
- D8 (revize): moderatör/creator token'da publish edebilir; ACCEPTED grant ile açılır. Kürsü süresi sunucuda zorlanmadığı için bu bir bypass değil.
- Moderatör de revoke edilebilir (token ayrıcalığı yok); hariç tutulan tek rol CREATOR.
- OBSERVER yalnız bireysel grant alır; `mic/team` yalnız FOR/AGAINST (AGENTS #28).
- Konuşmacı tavanı (task-05 yarı 2): sayım `listParticipants` + `permission.canPublish` üzerinden, creator/moderator hariç; aşılırsa grant/team/grant-all 451 döner, batch'te hiç uygulanmaz — kısmi grant yok.
- KICKED/DECLINED token alamaz (451); eski token penceresi TTL 15 dk + refresh kontrolüyle daraltılır (Y3).
