# task-05 — Kapasite Limitleri

Ön koşul: task-03. Kapsam: oda kapasitesi, debater tavanı, konuşmacı tavanı (yarı 2 — bu dokümanda).

## Limitler

| Limit | Değer | Sayılanlar |
|---|---|---|
| `maxParticipants` | 200 (varsayılan = max) | oda toplamı: creator + moderator + accepted FOR/AGAINST + accepted OBSERVER |
| `maxDebaters` | 20 | FOR + AGAINST toplamı (OBSERVER değil) |
| `maxSpeakers` | 10 | moderatör/creator hariç canPublish grant'li aynı anda konuşanlar (`LIVEKIT_MAX_SPEAKERS`) |

- `maxParticipants`/`maxDebaters` yalnızca debate **create** çağrısında set edilir (`DebateCreateRequest`); API güncellemesi ile `DebatePatchRequest`/`DebateUpdateRequest` limit alanlarını içermez ve update/patch mevcut limitleri değiştiremez.

## Zorlama noktaları

| Aksiyon | Kontrol |
|---|---|
| `join` | ACCEPTED'a giren her non-creator; oda doluysa reddedilir |
| `accept` / `approve` | ACCEPTED'a geçmeden önce oda doluluk (FOR UPDATE'li debate okuması) |
| `changeSide` | OBSERVER/null → FOR/AGAINST geçişte debater tavanı |
| `invite` | kapasite kontrolü yok — davet koltuk tüketmez |
| `grantMic` / `mic/team` / `grant-all` | konuşmacı tavanı |

## Hata kodları

| Kod | HTTP | Ne zaman |
|---|---|---|
| 404 `DEBATE_CAPACITY_REACHED` (mevcut) | 409 | oda tam |
| 407 `DEBATE_DEBATER_CAPACITY_REACHED` (yeni) | 409 | debater (FOR + AGAINST) tam |
| 452 `VOICE_SPEAKER_CAPACITY_REACHED` | 409 | konuşmacı (sahne) tavanı tam — grant/team/grant-all |

405 `CREATOR_PERMISSION_REQUIRED` ile çakışma yok; konuşmacı tavanı için eski 451 `VOICE_ACTION_FORBIDDEN` yerine 452 atanmıştır.

## UX sözleşmesi

- Oda kartında `x/200` gösterge (`participantCount` / `maxParticipants`).
- Oda doluysa join 409 döner; istemci sıra önerisi / benzer oda listesi gösterir (queue altyapısı yok).
- Sahne doluysa grant butonu pasif görüntülenir.

## Konuşmacı tavanı

- Sayım LiveKit `listParticipants` + `permission.canPublish` üzerinden yapılır; creator/moderator `cz.role` attribute'uyla hariç tutulur.
- Tavan (varsayılan 10, `LIVEKIT_MAX_SPEAKERS`) aşılırsa `grantMic` 452 döner; zaten granted hedef ve creator/moderator hedef tavanı umursamaz (idempotent no-op).
- Batch (`mic/team`, `grant-all`): `activeSpeakerCount + hedef sayısı > maxSpeakers` ise hiçbir LiveKit çağrısı yapılmaz — kısmi grant yok; hedef küme boşsa işlem tamamen no-op'tur (tavan kontrolü yapılmaz).
- Sayım-grant penceresi nedeniyle tekil grant'ta 1-2 overshoot toleransı gösterilir; 408 yerine 452 atanmıştır.

## Yarış notu

- Batch aksiyonlarda (toplu approve) tavan öncesi ön kontrol.
- Tekil grant'ta 1-2 overshoot toleransı (COUNT ile INSERT arasındaki pencere).

## Yapma

- LiveKit `max_participants` oda oluşturma parametresi bu task'ta değil (task-04).
- Redis sayaç yok — sayım PG `COUNT` + FOR UPDATE satır kilidiyle yapılır.
- Event/Mongo şeması değişmez: `maxDebaters` event'e ve session document'e taşınmaz; document tabanlı detail'de null kalır.
