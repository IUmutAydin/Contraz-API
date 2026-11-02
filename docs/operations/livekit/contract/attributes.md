# Sözleşme — Voice Participant Attributes (`cz.*`)

Gerekçe: canlı katılımcı state'inin tek kaynağı LiveKit participant attributes'tır; kalıcı store eklenmez, client yalnız okur.

## Sahiplik
| Katman | Rol |
|---|---|
| LiveKit attributes | Voice state'in **tek gerçeği**; oda ömrü boyunca yaşar |
| Token | İlk render: aynı attribute'lar `accessToken.getAttributes().putAll(attributes)` ile gömülü (SDK'da setter yok; mutable map `attributes` claim'ine yazılır) |
| PG | Voice kalıcı store yok; voice state tutulmaz |
| Redis | Yeni anahtar yok; mevcut participant cache değişmez |
| Timeline | Yok; konuşma/el kaldırma geçmişi saklanmaz |

## Şema (11 anahtar, tümü string, prefix `cz.`)
| Anahtar | Tip | Yazan aksiyon | Client anlamı |
|---|---|---|---|
| `cz.v` | şema sürümü | her attribute yazımı | uyumsuz sürümde token state'ine dön |
| `cz.role` | CREATOR/MODERATOR/PARTICIPANT | `/voice/token` (`accessToken.getAttributes().putAll`) | rol |
| `cz.side` | FOR/AGAINST/OBSERVER | `/voice/token` (`accessToken.getAttributes().putAll`) | taraf |
| `cz.mic` | GRANTED/REVOKED | `/mic/grant|revoke|team|mute-all|grant-all` | mic izni |
| `cz.micBy` | userId | mic grant/revoke | izni veren/alan moderatör |
| `cz.micAt` | unix saniye | mic grant/revoke | izin zamanı; bütçe sayacı başlangıcı |
| `cz.hand` | 0/1 | `/mic/request`, `/voice/hand/lower`, `/voice/hand/{userId}/clear` | el kaldırma ikonu |
| `cz.handAt` | unix saniye | hand raise (yalnız ilk kaldırmada)/lower/clear | kuyruk sıralaması; el zaten kaldırılmışsa korunur |
| `cz.budget` | saniye | `/mic/grant` | verilen kürsü süresi (sunucu kesmez) |
| `cz.budgetLeft` | saniye | `/mic/grant` (`cz.budget` ile eşit başlar) | kalan süre tabanı |
| `cz.track` | trackSid | revoke akışında canlı `listParticipants` keşfi | `mutePublishedTrack` hedefi |

## Yazma kuralları
- Server-only: `CanUpdateOwnMetadata=false` + yazma grant yok; tek yazıcı `VoiceStateService` → [task-03](../tasks/task-03-attributes-state.md).
- `updateParticipant` semantiği: `attributes` **merge**, `metadata` **replace**; metadata state taşımaz.
- Silme yerine sıfırlama: el indirme `cz.hand=1` → `0`; alan kaldırılmaz.
- Attribute + permission set **tek** `updateParticipant` çağrısında; iki HTTP çağrısı veto.
- Sunucu `limit.max_attributes_size: 8192`; şema büyürse self-host config ile artırılır.

## Geçişler
| Aksiyon | Attribute yazımı | LiveKit çağrısı |
|---|---|---|
| Mic grant | `cz.mic=GRANTED`, `cz.micBy`, `cz.micAt` | `updateParticipant` (attributes + `canPublish=true`, tek çağrı) |
| Mic revoke | `cz.mic=REVOKED`, `cz.micBy`, `cz.micAt` | `updateParticipant` (`canPublish=false`) + `mutePublishedTrack` |
| Team mic | hedef tarafta grant yazımı | per-participant `updateParticipant`; yalnız FOR/AGAINST |
| Mute-all | bağlı herkese revoke yazımı | bulk per-participant; hariç tutulan tek rol CREATOR |
| Grant-all | bağlı herkese grant yazımı | bulk per-participant; ACCEPTED OBSERVER dahil |
| Hand raise | `cz.hand=1`, `cz.handAt=şimdi` | izin çağrısı yok; el zaten kaldırılmışsa yazım yok (204 no-op, `cz.handAt` korunur) |
| Hand lower | `cz.hand=0` | izin çağrısı yok; zaten 0 ise no-op (204) |
| Hand clear | `cz.hand=0` | izin çağrısı yok; moderatör temizliği; zaten 0 ise no-op (204) |
| Bütçe uyarısı | `cz.budgetLeft` güncelleme | izin çağrısı yok; bilgi amaçlı |

## Rejoin
- Refresh/rejoin yeni participant session açar; attribute'lar session'a bağlıdır ve taşınmaz.
- Yeni session attributes sıfır başlar: mic izni sıfırlanır, kullanıcı izni yeniden talep eder (kabul edilen sınır).
- `cz.role`/`cz.side` ilk state token attributes'ından yeniden kurulur.
- CREATOR/MODERATOR: token'da `canPublish=true` (D8 revize); join'de ek server grant verilmez.

## Client
- [ ] `ParticipantAttributesChanged` dinle; voice UI state'ini attribute diff'inden güncelle.
- [ ] İlk state'i token attributes'ından kur; rejoin'de yeniden yazılana kadar hareket etmez.
- [ ] `ParticipantPermissionsChanged` ile mic ikonunu `canPublish`'ten çapraz doğrula.
- [ ] Optimistik UI yok; bekleyen aksiyonlar ayrı spinner'da.
- [ ] Bütçe geri sayımı client'ta: `cz.budget`/`cz.budgetLeft` + `cz.micAt` başlangıcı.
- [ ] Clock skew ±3 sn; unix saniye alanları sunucu saatine referans.

## Test
- [ ] Mapper snapshot: her state kombinasyonu → `cz.*` map (B1 regresyon kesici), task-03 `VoiceAttributesMapperTest`.
- [ ] Merge semantiği: mic yazımı `cz.hand`/`cz.track` alanlarına dokunmaz.
- [ ] Tek çağrı: `cz.mic` yazımı ve `canPublish` set aynı `updateParticipant` isteğinde.
- [ ] Şema sürümü: `cz.v` mapper değişikliğinde artar; snapshot diff şema yapışını belirler.
