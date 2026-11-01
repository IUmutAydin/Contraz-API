# task-01 — LiveKit SDK 0.8.1 → 0.10.0

Ön koşul: yok (task zincirinin girişi).

Kapsam: sürüm yükseltme + API diff denetimi + test mock uyumu; davranış değişimi yok.

## Dokunulacak dosyalar

- `debate-service/pom.xml` (satır 99-101 civarı `io.livekit:livekit-server`)
- `debate-service/src/test/java/com/founder/debateservice/unit/service/livekit/{LiveKitRoomServiceTest,VoiceServiceTest,LiveKitTokenServiceTest}.java`

## Adımlar

1. [ ] `pom.xml` → `livekit-server` sürüm **0.10.0**.
2. [ ] `scripts/dev.sh compile debate-service`; hata varsa API diff'e göre imza uyarla.
3. [ ] API diff denetimi (0.10.0'da imzaları birebir doğrula):
   - `updateParticipant(roomName, identity, metadata, name, permission, Map<String,String> attributes)` — metadata **replace**, attributes **merge** (`LiveKitRoomService`).
   - `mutePublishedTrack(roomName, identity, trackSid, muted)` — task-02 (B5).
   - `WebhookReceiver(apiKey, secret).receive(rawBody, authHeader)` — task-04.
   - `EgressServiceClient.startRoomCompositeEgress(room, output, layout, preset, options, audioOnly, videoOnly)` / `stopEgress` / `listEgress` — task-05.
   - `EncodingOptions` (`audioBitrate`, `audioFrequency`; `audioChannels` alanı yok) + `AudioCodec.OPUS` — task-05.
   - `AccessToken.getAttributes()` mutable map (setter yok) — JWT `attributes` claim'i; task-03.
4. [ ] `unit/service/livekit/*` `Call` mock'larını SDK uyumuna güncelle (B12).

## Kabul kriterleri

- [ ] `scripts/dev.sh compile debate-service` başarılı.
- [ ] `scripts/dev.sh test-unit debate-service` yeşil.

## Yapma

- Sürüm aralığı (`[0.10.0,)`) yazma; sürüm sabit dursun.
- `pom.xml`'e açıklama/yorum ekleme (kodda yorum yok).
- Başka bağımlılık yükseltme.
