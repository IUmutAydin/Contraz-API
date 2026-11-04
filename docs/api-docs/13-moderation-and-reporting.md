# Moderation ve Report Client Sözleşmesi

Bu belge iki client akışını tanımlar:

- Son kullanıcı client'ı: içerik veya profil report'u oluşturur ve kendi moderation notification'larını okur.
- Admin client'ı: report'ları listeler, evidence'ı inceler, report'u dismiss eder veya content/user action uygular.

Kafka, outbox, consumer ve retry ayrıntıları client sözleşmesinin parçası değildir. Endpoint path'leri gateway üzerindeki API path'leridir; servis içi URL'ler gösterilmez.

## 1. Temel kurallar

`targetType` aşağıdaki enum değerlerinden biridir:

`PROFILE`, `PROFILE_PICTURE`, `CLUB`, `CLUB_BANNER`, `DEBATE`, `CHAT`, `ARGUMENT`

`VOICE` report kategorisi yoktur. Voice için bu sürümde evidence, admin content action veya notification akışı bulunmaz.

Report oluşturma isteğinde client yalnızca şunları gönderir:

```json
{
  "reasonCode": "HARASSMENT",
  "description": "İsteğe bağlı açıklama"
}
```

| Alan | Zorunlu | Kural |
|---|---:|---|
| `reasonCode` | Evet | Boş olamaz, en fazla 32 karakterdir. Sabit bir server enum'u yoktur; client kendi gösterim metnini code'a göre seçer. |
| `description` | Hayır | En fazla 1000 karakterdir. |

`reporterUserId`, `targetType`, `targetId`, `targetUserId` ve `evidence` client'tan alınmaz; server hedef endpoint'inden üretir. Kabul edilen her report'ta `reporterUserId`, boş olmayan `targetId` ve `targetUserId` bulunur.

Report gönderilmiş olması content'in kaldırıldığı veya kullanıcının banlandığı anlamına gelmez.

## 2. Report oluşturma

Tüm report endpoint'leri authentication gerektirir ve başarılı istek `202 Accepted` döner.

| Hedef | Endpoint | `targetId` formatı | `targetUserId` |
|---|---|---|---|
| Profil | `POST /users/{userId}/profile/reports` | Kullanıcı ID'si, string olarak | Raporlanan kullanıcı |
| Profil fotoğrafı | `POST /users/{userId}/profile-picture/reports` | Kullanıcı ID'si, string olarak | Fotoğraf sahibi |
| Club | `POST /clubs/{clubId}/reports` | Club ID'si, string olarak | Club creator'ı |
| Club banner | `POST /clubs/{clubId}/banner/reports` | Club ID'si, string olarak | Club creator'ı |
| Debate | `POST /debates/{debateId}/reports` | Debate ID'si, string olarak | Debate creator'ı |
| Chat mesajı | `POST /debates/{debateId}/chat/{messageId}/reports` | `debateId:messageId` | Mesaj yazarı |
| Argument | `POST /debates/{debateId}/argument/{argumentId}/reports` | `debateId:argumentId` | Argument yazarı |

Chat ve argument report'u oluşturmak için reporter'ın debate'i okuma yetkisi olmalıdır. Silinmiş veya artık mevcut olmayan hedefler report edilemez.

Başarılı response:

```json
{
  "requestId": "7a3f7b8a-0d2c-4f2a-bf7d-0f3a7d9a3e10"
}
```

`requestId` yalnızca korelasyon içindir; bunu report ID veya action sonucu olarak kullanmayın. Admin report listesinde görünen `id` farklıdır.

## 3. Admin report response'u

Admin listesi ve detail endpoint'leri `ModerationReportResponse` döndürür:

```json
{
  "id": 41,
  "reporterUserId": 12,
  "targetType": "CHAT",
  "targetId": "73:message-uuid",
  "targetUserId": 19,
  "reasonCode": "HARASSMENT",
  "description": "Kişisel saldırı içeriyor",
  "evidence": {},
  "status": "IN_REVIEW",
  "createdAt": "2026-09-24T10:00:00Z",
  "updatedAt": "2026-09-24T10:00:00Z"
}
```

`evidence` JSON object olarak gelir; string parse etmeye gerek yoktur. Evidence'ın discriminator'ı `evidence` içindeki bir alan değildir. Client `targetType` değerine göre farklı data class/union modeli seçmelidir.

Önerilen client modeli:

```text
ModerationReport {
  targetType: ModerationTargetType
  evidence: ModerationEvidence
}

ModerationEvidence =
    ProfileEvidence
  | ProfilePictureEvidence
  | ClubEvidence
  | ClubBannerEvidence
  | DebateDetailEvidence
  | DebateContentEvidence
```

`targetType` ile evidence eşleştirmesi:

| `targetType` | Client data class | Evidence'ın root yapısı |
|---|---|---|
| `PROFILE` | `ProfileEvidence` | Profil snapshot'ı |
| `PROFILE_PICTURE` | `ProfilePictureEvidence` | Kullanıcı ve medya ref'i |
| `CLUB` | `ClubEvidence` | Club snapshot'ı |
| `CLUB_BANNER` | `ClubBannerEvidence` | Club ve banner ref'i |
| `DEBATE` | `DebateDetailResponse` | Root doğrudan debate detail objesidir |
| `CHAT` | `DebateContentEvidence` | `debate`, `messages`, `arguments` wrapper'ı |
| `ARGUMENT` | `DebateContentEvidence` | `debate`, `messages`, `arguments` wrapper'ı |

Evidence bir inceleme anındaki snapshot'tır. Güncel public content yerine kullanılmaz; report oluşturulduktan sonra hedef değişmiş veya kaldırılmış olabilir.

### 3.1 Profil ve club evidence modelleri

`PROFILE`:

```json
{
  "userId": 19,
  "userName": "jane_doe",
  "firstName": "Jane",
  "lastName": "Doe",
  "bio": "...",
  "education": "...",
  "location": "Istanbul",
  "profilePictureId": "profile-file-ref"
}
```

`PROFILE_PICTURE`:

```json
{
  "userId": 19,
  "profilePictureId": "profile-file-ref"
}
```

`CLUB`:

```json
{
  "clubId": 73,
  "title": "Science Club",
  "description": "...",
  "rules": "...",
  "bannerRef": "club-banner-file-ref",
  "visibility": "PUBLIC",
  "creatorUserId": 19
}
```

`CLUB_BANNER`:

```json
{
  "clubId": 73,
  "bannerRef": "club-banner-file-ref",
  "creatorUserId": 19
}
```

Profil fotoğrafı ve banner alanları binary içerik veya garanti edilmiş download URL'si değildir; mevcut media/file görüntüleme akışıyla çözülmesi gereken ref değerleridir. Ref `null` veya artık erişilemez olduğunda placeholder gösterin.

### 3.2 Debate evidence modeli

`DEBATE` evidence'ı doğrudan mevcut `DebateDetailResponse` yapısındadır; ayrıca `debate` wrapper'ı yoktur. Alanlar şunlardır:

`id`, `title`, `description`, `status`, `format`, `visibility`, `language`, `maxParticipants`, `maxDebaters`, `scheduledAt`, `startedAt`, `endedAt`, `durationMinutes`, `rules`, `tags`, `creator`, `createdAt`, `updatedAt`, `participantCount`, `sideCount`, `outcome`, `club`.

`creator`, `outcome` veya `club` bazı debate'lerde `null` olabilir. Dolu `club`, yalnız `clubId`, `title` ve `bannerRef` alanlarını içeren minimal snapshot'tır. Client mevcut debate detail modelini tekrar kullanabilir; moderation için ayrı debate modeline gerek yoktur.

### 3.3 Chat ve argument evidence modeli

Chat ve argument aynı wrapper'ı kullanır:

```json
{
  "debate": {
    "id": 73,
    "title": "Should AI replace human teachers?"
  },
  "messages": [],
  "arguments": []
}
```

- `CHAT` report'unda `messages` doludur, `arguments` boş listedir.
- `ARGUMENT` report'unda `arguments` doludur, `messages` boş listedir.
- Hedef kayıt liste içinde bulunur; `messageId` veya `argumentId` ile işaretlenir.
- Hedefin öncesinden en fazla 5, hedefin kendisi ve sonrasından en fazla 5 kayıt gelir. Liste en eski kayıttan en yeni kayda doğru sıralıdır; toplam kayıt sayısı en fazla 11'dir.

Message item modeli:

```json
{
  "messageId": "message-uuid",
  "user": {
    "userId": 19,
    "firstName": "Jane",
    "lastName": "Doe",
    "userName": "jane_doe",
    "profilePictureId": "profile-file-ref"
  },
  "content": "Mesaj içeriği",
  "replyTo": null,
  "createdAt": "2026-09-24T10:00:00Z",
  "editedAt": null,
  "deleted": false
}
```

Argument item modeli:

```json
{
  "argumentId": "argument-uuid",
  "participantId": 14,
  "user": {
    "userId": 19,
    "firstName": "Jane",
    "lastName": "Doe",
    "userName": "jane_doe",
    "profilePictureId": "profile-file-ref"
  },
  "side": "FOR",
  "content": "Argument içeriği",
  "replyTo": null,
  "createdAt": "2026-09-24T10:00:00Z",
  "updatedAt": null,
  "reactionCounts": { "LIKE": 3 }
}
```

Evidence text'lerini HTML olarak çalıştırmayın; client tarafında escape ederek gösterin. `user`, `replyTo`, text alanları ve media ref'leri nullable olabilir.

## 4. Admin report akışı

Moderation endpoint'leri `ADMIN` veya `MODERATOR` rolü gerektirir. Rol atama endpoint'leri yalnız `ADMIN` rolü gerektirir. Normal kullanıcı client'ı bu endpoint'leri çağırmaz.

| İşlem | Endpoint | Başarılı response |
|---|---|---|
| Report listesi | `GET /admin/moderation/reports` | `200 Page<ModerationReportResponse>` |
| Report detail | `GET /admin/moderation/reports/{reportId}` | `200 ModerationReportResponse` |
| Dismiss | `POST /admin/moderation/reports/{reportId}/dismiss` | `204 No Content` |
| Content action | `POST /admin/moderation/reports/{reportId}/content-action` | `200 ModerationContentActionResponse` |
| User action | `POST /admin/moderation/reports/{reportId}/user-action` | `200 ModerationUserActionResponse` |

Liste filtreleri:

`status`, `reporterUserId`, `targetType`, `targetId`, `targetUserId`, `page`, `size`, `sort`.

Örnek:

```text
GET /admin/moderation/reports?status=IN_REVIEW&targetType=CHAT&page=0&size=20&sort=createdAt,desc
```

Varsayılan sıralama `createdAt,desc`, varsayılan page size 20'dir. Response standart Spring `Page` yapısındadır; report item'ları `content` alanında bulunur.

### 4.1 Report lifecycle

```text
IN_REVIEW ── dismiss ──> DISMISSED
    │
    └──── content action veya user action ──> ACTIONED

DISMISSED ── content action veya user action ──> ACTIONED
```

- Yeni report'un ilk status'u `IN_REVIEW`'dır; `OPEN` kullanılmaz.
- `DISMISSED` report'a sonradan action uygulanabilir; action sonrası status `ACTIONED` olur.
- `ACTIONED` report dismiss edilemez.
- Bir report'ta content action ve user action ayrı ayrı uygulanabilir. Birinin uygulanması diğerini otomatik uygulamaz.
- Report response'u action detaylarını embed etmez. Action endpoint response'larını admin ekranı kendi state'inde tutmalı veya report detail'i yeniden çekmelidir.
- `dismiss` herhangi bir content/user event'i veya notification üretmez.

## 5. Action sözleşmeleri

### 5.1 Content action: içerik kaldırma

Request body:

```json
{
  "reasonCode": "POLICY_VIOLATION",
  "note": "Admin açıklaması"
}
```

Her iki alan opsiyoneldir; uzunluk sınırı `reasonCode` için 32, `note` için 1000 karakterdir. Content action'da ayrı bir `decision` gönderilmez; karar her zaman ilgili içeriğin kaldırılmasıdır.

Response:

```json
{
  "id": 22,
  "reportId": 41,
  "targetUserId": 19,
  "reasonCode": "POLICY_VIOLATION",
  "note": "Admin açıklaması",
  "adminUserId": 3,
  "updatedByAdminId": null,
  "createdAt": "2026-09-24T10:10:00Z",
  "updatedAt": "2026-09-24T10:10:00Z"
}
```

Target davranışı:

| Hedef | Backend sonucu | Client beklentisi |
|---|---|---|
| `PROFILE` | Content action geçersizdir (`351`). | Profile report'u için user action veya dismiss kullanılır. |
| `PROFILE_PICTURE` | File metadata ve S3 objesi async olarak kaldırılır; profile ref mevcut profile event akışıyla `null` olur. | Placeholder gösterin; action response'undan hemen sonra refetch gerekebilir. |
| `CLUB_BANNER` | File metadata ve S3 objesi async olarak kaldırılır; club banner ref event akışıyla `null` olur. | Placeholder gösterin; eski ref ile indirme denemeyin. |
| `CLUB` | Club `deleted=true` yapılır. | Club list/detail response'unda göstermeyin; gerekiyorsa admin restore endpoint'ini kullanın. |
| `DEBATE` | Debate `deleted=true` yapılır. | Debate list/detail'dan kaldırın; normal kullanıcı için artık bulunamaz. |
| `CHAT` | Mesaj `deleted=true` yapılır. | Mesajı normal chat listesinden kaldırın. |
| `ARGUMENT` | Argument `deleted=true` yapılır. | Argument'ı normal argument listesinden kaldırın. |

Debate, chat, argument ve club kaldırmaları soft delete'tir; response'lardaki eski text alanlarını `null` kabul etmeyin. Normal list/detail endpoint'leri `deleted` içerikleri döndürmez.

Content action response'u action'ın kaydedildiğini gösterir; farklı servislerdeki event-driven silmenin tamamlandığını garanti etmez. Moderation'a özel bir WebSocket event'i beklemeyin. Admin client action sonrasında report'u yenileyebilir; içerik client'ı normal REST liste/detail akışında refetch/reconcile yapmalıdır.

Mevcut admin content endpoint'leri:

| İçerik | Remove | Restore |
|---|---|---|
| Club | `DELETE /clubs/admin/{clubId}` | `POST /clubs/admin/{clubId}/restore` |
| Debate | `DELETE /admin/moderation/content/debates/{debateId}` | `POST /admin/moderation/content/debates/{debateId}/restore` |
| Chat | `DELETE /admin/moderation/content/debates/{debateId}/chat/{messageId}` | `POST /admin/moderation/content/debates/{debateId}/chat/{messageId}/restore` |
| Argument | `DELETE /admin/moderation/content/debates/{debateId}/argument/{argumentId}` | `POST /admin/moderation/content/debates/{debateId}/argument/{argumentId}/restore` |

Profil fotoğrafı ve club banner için moderation content action file-service akışını başlatır; bu sürümde bunlar için ayrı client restore endpoint'i yoktur.

### 5.2 User action: uyarı veya hesap kilidi

Request body:

```json
{
  "decision": "TEMP_BAN",
  "reasonCode": "REPEATED_ABUSE",
  "note": "Tekrarlanan ihlal",
  "durationMs": 604800000
}
```

| `decision` | `durationMs` | Hesap sonucu | `endsAt` |
|---|---:|---|---|
| `WARNING` | Gönderilmez | Hesap kilitlenmez; yalnız uyarı notification'ı oluşur. | `null` |
| `TEMP_BAN` | Pozitif olması zorunlu | Hesap belirtilen süre boyunca kilitlenir. | Server tarafından hesaplanan Instant |
| `PERMANENT_BAN` | Gönderilmez | Hesap süresiz kilitlenir. | `null` |

Response:

```json
{
  "id": 23,
  "reportId": 41,
  "decision": "TEMP_BAN",
  "targetUserId": 19,
  "endsAt": "2026-10-01T10:10:00Z",
  "reasonCode": "REPEATED_ABUSE",
  "note": "Tekrarlanan ihlal",
  "adminUserId": 3,
  "updatedByAdminId": null,
  "createdAt": "2026-09-24T10:10:00Z",
  "updatedAt": "2026-09-24T10:10:00Z"
}
```

User action aynı report üzerindeki user action kaydını güncelleyebilir. İzin verilen yön tek yönlüdür: `WARNING → TEMP_BAN → PERMANENT_BAN`. `TEMP_BAN → WARNING` ve `PERMANENT_BAN` sonrası daha düşük bir karara dönüş geçersizdir. Action response'unu admin ekranında saklayın; network timeout sonrası aynı request'i otomatik olarak tekrar gönderip duplicate action/notification üretmeyin.

Ban report action'ıdır; unban report action'ı değildir. Bağımsız admin endpoint'leri:

```text
POST /admin/moderation/users/{userId}/ban?durationMs=604800000
POST /admin/moderation/users/{userId}/unban
```

`durationMs` verilmezse doğrudan ban endpoint'i permanent ban uygular. Unban `accountLocked=false` ve `accountLockedUntil=null` yapar. Public profile ve search response'larında `accountLocked` veya `accountLockedUntil` alanı beklenmez; aktif locked kullanıcı public profilde `USER_NOT_FOUND` gibi görünür.

### 5.3 Global admin ve moderator rolleri

User-service global rollerinde `ADMIN` birincil ve kalıcı yönetici rolüdür. `MODERATOR` yalnızca moderation işlemleri için kullanılan, geri alınabilir ikincil roldür. Club veya debate içindeki üyelik `MODERATOR` rolleri bundan bağımsızdır.

Moderation ve content endpoint'leri `ADMIN` veya `MODERATOR` kabul eder. Rol yönetimi endpoint'leri:

```text
PUT    /admin/users/{userId}/roles/admin
PUT    /admin/users/{userId}/roles/moderator
DELETE /admin/users/{userId}/roles/moderator
```

`ADMIN` yalnızca mevcut `ADMIN` kullanıcı tarafından atanabilir ve kaldırma endpoint'i yoktur. `MODERATOR` yalnızca `ADMIN` tarafından atanır; `ADMIN` veya `MODERATOR` tarafından kaldırılabilir. Bir kullanıcıda `ADMIN` ve `MODERATOR` birlikte tutulmaz. Rol değişiminden sonra yeni yetkinin access token'a yansıması için yeniden authentication gerekir; mevcut access token kendi süresi dolana kadar geçerli olabilir.

## 6. Moderation notification sözleşmesi

İlk sürümde yalnız user action notification üretir. Content removal için reporter'a, club/debate sahibine veya chat/argument yazarına notification gönderilmez. Notification yalnız yaptırım uygulanan `targetUserId` hesabının inbox'ına yazılır. Mevcut backend davranışında `WARNING`, `TEMP_BAN` ve `PERMANENT_BAN` için notification üretilir.

Notification transport, inbox REST ve WebSocket kuralları için [12-client-social-and-notifications.md](12-client-social-and-notifications.md) kullanılmalıdır. Moderation'a özel data modeli şöyledir:

Envelope:

```json
{
  "event": "MODERATION_NOTIFICATION",
  "timestamp": "2026-09-24T10:10:01Z",
  "data": {
    "id": 88,
    "category": "SECURITY",
    "notificationType": "MODERATION_TEMP_BAN",
    "decision": "TEMP_BAN",
    "endsAt": "2026-10-01T10:10:00Z",
    "createdAt": "2026-09-24T10:10:01Z",
    "readAt": null
  }
}
```

`event` her üç moderation kararında da `MODERATION_NOTIFICATION` değeridir. Union/discriminator olarak `data.notificationType` kullanılmalıdır:

| `notificationType` | `decision` | `endsAt` | Client metni/etkisi |
|---|---|---|---|
| `MODERATION_WARNING` | `WARNING` | `null` | Uyarı mesajı göster; session kapatma gerekmez. |
| `MODERATION_TEMP_BAN` | `TEMP_BAN` | Dolu | Session'ı kapat; bitiş zamanını kullanıcıya göster. |
| `MODERATION_PERMANENT_BAN` | `PERMANENT_BAN` | `null` | Session'ı kapat; hesabın süresiz kilitli olduğunu göster. |

Moderation notification data'sında `reportId`, `actionId`, `targetUserId`, `targetType`, `targetId` ve `occurredAt` bilerek client'a gönderilmez. Kullanıcı notification'ı report detail'e deep-link olarak kullanmamalıdır.

Notification REST ile yeniden okunabilir; WebSocket bağlantısı yokken de inbox çalışır. Aynı notification'ı `data.id` ile idempotent işleyin ve `readAt` güncellemesini notification API'si üzerinden yapın.

## 7. Hata davranışı

Client numeric code yerine response içindeki stabil `code` değerini temel almalıdır. Numeric `businessErrorCode` servis özelidir.

| Durum | user-service | debate-service |
|---|---|---|
| Report bulunamadı | `MODERATION_REPORT_NOT_FOUND` (350) | — |
| Action geçersiz, eksik süre veya desteklenmeyen target | `MODERATION_ACTION_INVALID` (351) | — |
| Lifecycle geçişi geçersiz | `MODERATION_REPORT_STATE_INVALID` (352) | — |
| Target metadata'sı geçersiz | `MODERATION_TARGET_INVALID` (354) | `MODERATION_TARGET_INVALID` (470) |
| Evidence oluşturulamadı | `MODERATION_EVIDENCE_FAILED` (353) | `MODERATION_EVIDENCE_FAILED` (471) |
| Hedef kullanıcı/club bulunamadı | `USER_NOT_FOUND` (310), `CLUB_NOT_FOUND` (330) | — |
| Debate/chat/argument bulunamadı | — | `DEBATE_NOT_FOUND` (400), `MESSAGE_NOT_FOUND` (432), `ARGUMENT_NOT_FOUND` (431) |
| Chat/argument erişimi yok | — | `DEBATE_ACCESS_FORBIDDEN` (402) |
| Body validation hatası | `VALIDATION_ERROR` (390) | `VALIDATION_ERROR` (490) |

Report oluşturma `202` döndürdüğü için client action veya notification beklememelidir. Admin action `200` döndürür; bu action kaydının oluşturulduğunu belirtir, downstream soft delete işleminin aynı HTTP çağrısında tamamlandığını garanti etmez.

## 8. Client uygulama özeti

- Report formunda yalnız `reasonCode` ve `description` gönderin.
- Admin ekranında `targetType` değerini evidence decoder'ın discriminator'ı yapın.
- `DEBATE` için mevcut `DebateDetailResponse`, `CHAT` ve `ARGUMENT` için ortak `DebateContentEvidence` modeli kullanın.
- Evidence'ı snapshot olarak gösterin; güncel content için normal detail/list endpoint'lerini kullanın.
- `CHAT` ve `ARGUMENT` `targetId` değerini `debateId:contentId` olarak ele alın.
- Content action ile user action'ı iki bağımsız admin işlemi olarak sunun.
- `DISMISSED` report'u kapanmış kabul etmeyin; sonradan `ACTIONED` olabilir.
- Moderation notification'ı `data.notificationType` ile parse edin; `event` değerini karar sanmayın.
- Content removal sonrası WebSocket notification beklemeyin; REST refetch/reconcile yapın.
