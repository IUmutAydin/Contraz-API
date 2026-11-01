# task-05 — Kapasite Limitleri

Ön koşul: task-03. Kapsam: oda kapasitesi, debater tavanı, konuşmacı tavanı (konuşmacı tavanı yarı 2'de).

## Limitler

| Limit | Değer | Sayılanlar |
|---|---|---|
| `maxParticipants` | 200 (varsayılan = max) | oda toplamı: creator + moderator + accepted FOR/AGAINST + accepted OBSERVER |
| `maxDebaters` | 20 | FOR + AGAINST toplamı (OBSERVER değil) |
| `maxSpeakers` | 10 | moderatör/creator hariç aynı anda konuşanlar (yarı 2) |

## Zorlama noktaları

| Aksiyon | Kontrol |
|---|---|
| `join` | ACCEPTED'a giren her non-creator; oda doluysa reddedilir |
| `accept` / `approve` | ACCEPTED'a geçmeden önce oda doluluk (FOR UPDATE'li debate okuması) |
| `changeSide` | OBSERVER/null → FOR/AGAINST geçişte debater tavanı |
| `invite` | kapasite kontrolü yok — davet koltuk tüketmez |
| `grantMic` / `mic/team` / `grant-all` | konuşmacı tavanı (yarı 2) |

## Hata kodları

| Kod | HTTP | Ne zaman |
|---|---|---|
| 404 `DEBATE_CAPACITY_REACHED` (mevcut) | 409 | oda tam |
| 407 `DEBATE_DEBATER_CAPACITY_REACHED` (yeni) | 409 | debater (FOR + AGAINST) tam |
| konuşmacı tavanı (yarı 2) | 409 öngörü | 408 atanır |

405 ve 451 zaten `CREATOR_PERMISSION_REQUIRED` / `VOICE_ACTION_FORBIDDEN` için kullanımda; çakışmadan kaçınılır.

## UX sözleşmesi

- Oda kartında `x/200` gösterge (`participantCount` / `maxParticipants`).
- Oda doluysa join 409 döner; istemci sıra önerisi / benzer oda listesi gösterir (queue altyapısı yok).
- Sahne doluysa (yarı 2) grant butonu pasif görüntülenir.

## Yarış notu

- Batch aksiyonlarda (toplu approve) tavan öncesi ön kontrol.
- Tekil grant'ta 1-2 overshoot toleransı (COUNT ile INSERT arasındaki pencere).

## Yapma

- LiveKit `max_participants` oda oluşturma parametresi bu task'ta değil (task-04).
- Redis sayaç yok — sayım PG `COUNT` + FOR UPDATE satır kilidiyle yapılır.
- Event/Mongo şeması değişmez: `maxDebaters` event'e ve session document'e taşınmaz; document tabanlı detail'de null kalır.
