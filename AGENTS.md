# AGENTS.md — Debate App Project Rules

> Bu dosya AI agent'ların projeyle çalışırken uyması gereken kuralları ve mevcut projenin
> gerçek durumunu tanımlar. Roadmap'teki hedeflerle mevcut implementasyon arasında
> farklar olabilir — her zaman **gerçek kodu** baz al.

## Proje Özeti

Spring Boot 4.0.5 (Java 21) REST API. Kullanıcı kayıt olur, JWT ile authenticate olur,
tartışma odalarına katılır. Dil: **Türkçe** — agent Türkçe iletişim kurmalı.

## Tech Stack

| Teknoloji | Versiyon | Kullanım |
|-----------|----------|----------|
| Spring Boot | 4.0.5 | Framework |
| Java | 21 | Dil |
| Maven | — | Build |
| PostgreSQL | 17 | Primary DB |
| Flyway | managed | DB Migration (dev + prod) |
| Redis | 7 | Cache (henüz kullanılmıyor) |
| Spring Security | 6+ | JWT auth |
| JJWT | 0.12.6 | Token generate/validate |
| MapStruct | 1.6.3 | DTO ↔ Entity mapping |
| Lombok | managed | Boilerplate |
| Jakarta Validation | managed | Request validation |
| Thymeleaf | managed | Email templates |
| SpringDoc OpenAPI | 3.0.2 | Swagger UI |

## Geliştirme Komutları

```bash
./mvnw clean package -DskipTests          # Build
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev  # Dev server (port 8088)
./mvnw test                                # Test
docker compose up -d                        # PostgreSQL + Redis + MailDev
```

## Proje Yapısı (Gerçek Durum)

```
src/main/java/com/founder/debateapp/
├── DebateAppApplication.java              # @EnableJpaAuditing, "USER" role seed
├── config/
│   └── BeanConfig.java                    # DaoAuthenticationProvider, BCryptPasswordEncoder
├── controller/
│   ├── auth/AuthenticationController.java # register, authenticate, activate-account
│   └── user/UserController.java           # GET/PUT/PATCH/DELETE /user/me
├── dto/
│   ├── request/
│   │   ├── auth/                          # AuthenticationRequest, RegistrationRequest
│   │   └── user/                          # UserUpdateRequest, UserPatchRequest, PasswordChangeRequest (KULLANILMIYOR)
│   └── response/
│       ├── auth/AuthenticationResponse    # Sadece token alanı
│       └── user/UserResponse              # id, firstName, lastName, email, birthDate, enabled, createdAt
├── entity/
│   ├── BaseEntity.java                    # createdAt, updatedAt, deleted (@MappedSuperclass)
│   ├── role/Role.java                     # id, name, users (ManyToMany)
│   └── user/
│       ├── User.java                      # implements UserDetails, Integer id, tokens (OneToMany)
│       └── Token.java                     # Aktivasyon kodu (refresh token DEĞİL), LocalDateTime
├── mapper/
│   └── UserMapper.java                    # MapStruct: toUser, toResponse, updateFromRequest, patchFromRequest
├── repository/
│   ├── role/RoleRepository.java           # findByName
│   └── user/
│       ├── UserRepository.java            # findByEmail
│       └── TokenRepository.java           # findByToken
├── security/
│   ├── SecurityConfig.java                # Stateless JWT, /auth/** permitAll, CORS disabled
│   ├── JwtFilter.java                     # OncePerRequestFilter, Bearer token extract
│   ├── JwtService.java                    # JJWT 0.12.6 (parseSignedClaims, verifyWith)
│   └── UserDetailsServiceImpl.java        # loadUserByUsername (email)
├── service/
│   ├── auth/AuthenticationService.java    # register, authenticate, activate
│   ├── email/EmailService.java            # Thymeleaf + JavaMailSender
│   └── user/UserService.java              # getProfile, updateProfile, patchProfile, delete (soft)
├── exception/                             # BOŞ — henüz implement edilmedi
└── util/                                  # BOŞ — henüz implement edilmedi
```

## Mimari Kurallar

### Katmanlı Mimari
```
Controller → Service → Repository
                ↓
             Mapper (DTO ↔ Entity)
```
- Controller **asla** repository'ye doğrudan erişmez
- Controller **asla** entity'yi expose etmez (her zaman DTO)
- Service katmanı business logic içerir, mapper'ı kullanır

### DTO Pattern
- Request DTO'lar: Java `record`, Jakarta Validation ile
- Response DTO'lar: Java `record`
- Entity ↔ DTO dönüşümü: **MapStruct** (`UserMapper`)
- Asla entity'yi direkt response olarak döndürme

### Mapping Kuralları
- `@Mapper(unmappedTargetPolicy = ReportingPolicy.IGNORE)` — BaseEntity alanları otomatik ignore
- `nullValuePropertyMappingStrategy = IGNORE` — PATCH için null alanlar atlanır
- Password **asla** mapper'dan geçmez — her zaman service'te encode edilir
- Email değişikliği **ayrı akış** — mapper'da ignore edilir

### Auth Pattern
- `@AuthenticationPrincipal User currentUser` — JWT'den gelen user
- `/me` endpoint'leri — kullanıcı ID path'te yok, token'dan çözülür
- Public: `/auth/**`, Swagger yolları — diğer her şey authenticated

### Entity Kuralları
- `BaseEntity` → `createdAt` (Instant), `updatedAt` (Instant), `deleted` (boolean)
- ID: `Integer` + `GenerationType.IDENTITY` (UUID değil)
- Soft delete: `deleted = true`, hard delete YOK
- `@Builder.Default` ile collection alanları initialize edilmeli (`new ArrayList<>()`)
- Timestamp'ler: `Instant` (Token entity hariç — o `LocalDateTime` kullanıyor)

### Exception Handling (Henüz Yok — Implement Edilecek)
- Custom exception'lar `RuntimeException` extend eder
- `@RestControllerAdvice` ile global handler
- `ApiResponse<T>` wrapper DTO (henüz oluşturulmadı)
- Servisler `IllegalStateException` fırlatıyor — custom exception'lara çevrilecek

## API Endpoint'leri (Mevcut)

Base path: `/api/v1` (context-path)

| Method | Path | Auth | Açıklama |
|--------|------|------|----------|
| POST | `/auth/register` | Public | Kayıt ol, aktivasyon maili gönderilir |
| POST | `/auth/authenticate` | Public | Login, JWT döner |
| GET | `/auth/activate-account?token=` | Public | Hesabı aktifleştir (6 haneli kod) |
| GET | `/user/me` | JWT | Profilini görüntüle |
| PUT | `/user/me` | JWT | Tam profil güncelleme |
| PATCH | `/user/me` | JWT | Kısmi profil güncelleme |
| DELETE | `/user/me` | JWT | Hesabı soft-delete et |

## Config

| Dosya | Port | DB | Profil |
|-------|------|----|--------|
| application.yml | 8088 | — | dev (active) |
| application-dev.yml | — | localhost:5432/debate_app | ddl-auto: validate, flyway: enabled |
| application-prod.yml | — | env vars | ddl-auto: validate, flyway: enabled |

JWT dev secret: `u+qgOC7/7sHM+Ogi/g7Jl42YHAqB7ZXKhr56E5SE654=` (Base64 format — DÜZELTİLDİ)

## Bilinen Buglar ve Teknik Borç

| # | Sorun | Dosya | Öncelik |
|---|-------|-------|---------|
| 1 | ~~JWT secret Base64 değil~~ | ~~application-dev.yml~~ | DÜZELTİLDİ |
| 2 | Disabled user login yapabilir (enabled check yok) | AuthenticationService.authenticate() | YÜKSEK |
| 3 | activate() mantığı ters: `isAfter` yerine `isBefore` olmalı | AuthenticationService.java:116 | YÜKSEK |
| 4 | Duplicate email kontrolü yok (DB constraint'e bağımlı) | AuthenticationService.register() | ORTA |
| 5 | Global exception handler yok | exception/ (boş) | ORTA |
| 6 | ApiResponse wrapper yok | — | ORTA |
| 7 | CORS disabled | SecurityConfig.java | DÜŞÜK |
| 8 | Redis config class yok | config/ | DÜŞÜK |
| 9 | BCrypt strength 10 (roadmap 12 diyor) | BeanConfig.java | DÜŞÜK |
| 10 | Email template 15 dk diyor, kod 10 dk set ediyor | activate_account.html | DÜŞÜK |
| 11 | PasswordChangeRequest DTO var ama kullanılmıyor | dto/request/user/ | TEMİZLİK |
| 12 | ~~spring-boot-devtools pom.xml'de 2 kez~~ | ~~pom.xml~~ | DÜZELTİLDİ |

## Roadmap (Güncel Durum)

### Phase 0 — Infrastructure
- [x] Spring Boot project scaffold
- [x] Dockerfile (multi-stage build)
- [x] docker-compose.yml (PostgreSQL + Redis + MailDev)
- [x] application.yml with profiles
- [x] Redis dependency in pom.xml
- [x] Flyway dependency in pom.xml (spring-boot-starter-flyway + flyway-database-postgresql)
- [ ] Redis config class
- [ ] CORS config (şu an disabled)
- [ ] Global exception handler + ApiResponse wrapper
- [ ] .env.example

### Phase 1 — Authentication (KISMEN TAMAMLANMIŞ)
- [x] User entity + UserRepository
- [x] JwtService (generate + validate)
- [x] JwtFilter (OncePerRequestFilter)
- [x] UserDetailsServiceImpl
- [x] SecurityConfig
- [x] AuthenticationController (register, authenticate, activate-account)
- [x] AuthenticationService
- [x] Auth DTOs
- [x] Email activation flow
- [ ] RefreshToken entity + repository
- [ ] Refresh token mekanizması
- [ ] Logout endpoint
- [ ] Rate limiting
- [ ] Auth test'leri

### Phase 2 — User Profile (KISMEN TAMAMLANMIŞ)
- [x] UserController (GET/PUT/PATCH/DELETE /me)
- [x] UserService (profile CRUD + soft delete)
- [x] UserMapper (MapStruct — create, update, patch, response)
- [x] User DTOs (UserUpdateRequest, UserPatchRequest, UserResponse)
- [ ] Password change endpoint + service
- [ ] Email değişikliği akışı
- [ ] Password reset via email
- [ ] User test'leri

### Phase 3 — Debate Core (BAŞLANMADI)
### Phase 4 — Real-Time Debate (BAŞLANMADI)
### Phase 5 — Media & AWS S3 (BAŞLANMADI)
### Phase 6 — Notifications & Polish (BAŞLANMADI)

## Agent İletişim Kuralları

1. **Dil:** Türkçe yanıt ver
2. **Kısalık:** Gereksiz açıklama yapma, direkt çözüm üret
3. **Doğrulama:** Her değişiklikten sonra `./mvnw clean package -DskipTests` çalıştır
4. **Convention uyumu:** Mevcut kodun stilini takip et — record DTO, Lombok, constructor injection
5. **Sormadan:** Yeni dependency ekleme, büyük mimari değişiklik yapma
6. **Roadmap kontrolü:** Yeni özellik eklerken yukarıdaki tabloya bak — zaten yapılmış mı?
7. **Bug bilinci:** Yukarıdaki bilinen buglar listesini dikkate al
