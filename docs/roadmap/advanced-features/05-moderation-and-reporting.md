# Moderation ve Report — Backend Sözleşmesi

Bu dosya yalnız başka hiçbir dokümanda bulunmayan backend sözleşmesini taşır: moderation PostgreSQL tablo şemaları, event routing'i ve CHAT/ARGUMENT 5+5 evidence akışı. Client-facing moderation sözleşmesi (endpoint'ler, karar tipleri, notification davranışı) `../../api-docs/13-moderation-and-reporting.md` içindedir.

## Moderation tabloları (user-service PostgreSQL, `V5__moderation.sql`)

### moderation_reports

| Alan | Tip | Not |
|---|---|---|
| id | SERIAL PK | |
| source_request_id | UUID NOT NULL UNIQUE | Idempotency anahtarı |
| reporter_user_id | INTEGER NOT NULL | |
| target_type | moderation_target_type NOT NULL | Tek kategori enum'u |
| target_id | VARCHAR(120) NOT NULL | `CHAT`/`ARGUMENT` için `debateId:contentId` |
| target_user_id | INTEGER NOT NULL | Evidence ile doğrulanan gerçek içerik sahibi |
| reason_code | VARCHAR(32) NOT NULL | |
| description | VARCHAR(1000) | Kullanıcı açıklaması |
| evidence | JSONB NOT NULL DEFAULT '{}' | Server-side inceleme snapshot'ı |
| status | moderation_report_status NOT NULL DEFAULT 'IN_REVIEW' | `IN_REVIEW` → `ACTIONED`/`DISMISSED` |

Partial index'ler: `(status, created_at DESC)` ve `(target_type, target_id)` — `deleted = FALSE`.

### moderation_content_actions

| Alan | Tip | Not |
|---|---|---|
| id | SERIAL PK | |
| report_id | INTEGER → moderation_reports(id) | |
| target_user_id | INTEGER | İçerik sahibi |
| reason_code | VARCHAR(32) | |
| note | VARCHAR(1000) | Admin notu |
| admin_user_id | INTEGER NOT NULL | İlk kararı veren admin |
| updated_by_admin_id | INTEGER | Son güncelleyen admin |

Report başına tek content action: `uq_moderation_content_actions_report` partial unique index (`report_id IS NOT NULL AND deleted = FALSE`). Content action karar alanı taşımaz; yalnız kaldırma kaydıdır.

### moderation_user_actions

| Alan | Tip | Not |
|---|---|---|
| id | SERIAL PK | |
| report_id | INTEGER → moderation_reports(id) | Report dışı ban için NULL olabilir |
| decision | moderation_action_decision NOT NULL | `WARNING`, `TEMP_BAN`, `PERMANENT_BAN` |
| target_user_id | INTEGER NOT NULL | |
| ends_at | TIMESTAMPTZ | Yalnız `TEMP_BAN`; `chk_moderation_user_action_duration` constraint'i `TEMP_BAN ↔ ends_at NOT NULL`, `WARNING/PERMANENT_BAN ↔ ends_at NULL` zorunlu tutar |
| reason_code | VARCHAR(32) | |
| note | VARCHAR(1000) | |
| admin_user_id | INTEGER NOT NULL | |
| updated_by_admin_id | INTEGER | |

Report başına tek user action: `uq_moderation_user_actions_report` partial unique index + `(target_user_id, decision)` index'i.

Tüm tablolar BaseEntity sütunlarını taşır: `created_at`, `updated_at`, `deleted`.

## Moderation event routing

`ModerationEventPublisher` sınıfı yoktur; event üretimi ilgili transaction içinde mevcut `OutboxHelper` ile yapılır. Topic'ler servis `TopicConfig`'lerinde tanımlıdır (user-service üçünü, debate-service `moderation.events` + `moderation.debate.events`, file-service `moderation.file.events` declare eder):

| Topic | Üretici | Tüketici (groupId) | İçerik |
|---|---|---|---|
| `moderation.events` | user-service (user report/sanction) ve debate-service (`moderation.report.created`, outbox aggregate `moderation`) | user-service (`user-moderation-sync` — event tipine göre report kayıtlarını işler, kendi sanction event'ini tekrar tüketmez) + notification-service (`notification-moderation-sync`) | Report created + user action kararları (`aggregate_type=moderation`) |
| `moderation.debate.events` | user-service | debate-service (`debate-moderation-content-sync`) | Debate/CHAT/ARGUMENT content remove kararları (`aggregate_type=moderation.debate`) |
| `moderation.file.events` | user-service | file-service (`file-moderation-content-sync`) | `PROFILE_PICTURE`/`CLUB_BANNER` metadata + S3 cleanup kararları (`aggregate_type=moderation.file`) |

Tüm topic'ler 3 partition'lıdır ve `DefaultErrorHandler` standardını izler: 3 retry (2s) → DLT.

`targetUserId` client beyanı kabul edilmez; hedef servis evidence üretirken gerçek içerik sahibini event içine ve report kaydına yazar.

## CHAT/ARGUMENT 5+5 evidence akışı

1. Client report isteğini hedef domain controller'a gönderir (debate-service: `DEBATE`/`CHAT`/`ARGUMENT`; user-service: `PROFILE`/`PROFILE_PICTURE`/`CLUB`/`CLUB_BANNER`).
2. Hedef servis target erişimini doğrular ve evidence'ı kendisi üretir — client evidence gönderemez; servisler arası sync REST çağrısı yapılmaz.
3. `CHAT` ve `ARGUMENT` evidence wrapper'ı `debate`, `messages` ve `arguments` alanlarını taşır; kronolojik liste `5 önce → hedef → 5 sonra` düzenindedir. `targetId` event metadata'sında bulunduğu için listede ayrı `target` alanı tutulmaz; Mongo document'ları doğrudan serialize edilmez.
4. `DEBATE` evidence'ı title/description/rules/creator/zaman, `CLUB` evidence'ı title/description/rules/bannerRef/creator, `PROFILE` public profil snapshot'ı (password/email yok), medya kategorileri file/ref metadata (binary yok) taşır.
5. Debate-service event'i kendi transaction outbox'ına `moderation.report.created` olarak yazar; user-service dış servis event'lerini tüketip `moderation_reports` kaydını oluşturur. Admin report detail, report metadata'sını ve evidence snapshot'ını birlikte döner.

Evidence silme kararından önce üretildiği için içerik sonradan `deleted=true` olsa bile admin incelemesi devam eder. İçerik metni null yapılmaz; `CLUB`/`DEBATE`/`CHAT`/`ARGUMENT` için `deleted=true` kullanılır. Admin restore, hedef servisin bağımsız `POST .../restore` endpoint'i ile yapılır; moderation action'ının undo'su değildir ve `LIVE` şartına bağlı değildir.

## Kalan işler

- Duplicate report koruması (`source_request_id` idempotency + aynı hedef için tekrar report engeli) ve report endpoint rate limit'i.
- Moderation consumer'ları için DLT/retry/idempotency testleri (Swagger anotasyonları ve `ModerationControllerIT` controller tarafında mevcut; kalan boşluk consumer DLT/retry/idempotency kapsamındadır).
- Report priority alanı: önceliklendirme ayrı bir sonraki adım olarak değerlendirilir.
