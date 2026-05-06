# AGENTS.md — user-service

> Port: 8081 | Package: `com.founder.userservice` | DB: PostgreSQL (`user_db`)
> Kafka: **Producer only** — publishes to `user.events`

---

## Security

```
Gateway → X-Gateway-Secret + X-User-Id + X-User-Email + X-User-Roles
    → HeaderAuthFilter verifies secret → UserPrincipal → SecurityContext
    → Controller: @AuthenticationPrincipal UserPrincipal currentUser
```

- `HeaderAuthFilter` — downstream auth via headers (NO JWT validation here)
- `UserPrincipal` — record(id, email, authorities)
- `JwtService` — JWT **generation** only (register/authenticate endpoints)
- `UserDetailsServiceImpl` — loads User for AuthenticationService password check
- `/auth/**` endpoints are public (gateway forwards as-is, no JWT check)

### Files

```
security/
├── HeaderAuthFilter.java       ← verifies X-Gateway-Secret, creates UserPrincipal
├── UserPrincipal.java          ← record(Integer id, String email, Collection authorities)
├── JwtService.java             ← generateToken() only
├── SecurityConfig.java         ← HeaderAuthFilter + public /auth/**
└── UserDetailsServiceImpl.java ← loads User by email (for AuthenticationService)
```

---

## Package Structure

```
com.founder.userservice/
├── controller/
│   ├── AuthenticationController.java   ← /auth/** (public)
│   └── UserController.java             ← /user/me/** (authenticated)
├── entity/
│   ├── user/User.java                  ← implements UserDetails
│   ├── user/UserProfile.java           ← extends BaseEntity
│   ├── user/Token.java                 ← extends BaseEntity
│   └── role/Role.java                  ← extends BaseEntity
├── repository/
│   ├── user/UserRepository.java
│   ├── user/TokenRepository.java
│   ├── user/UserProfileRepository.java
│   └── role/RoleRepository.java
├── service/
│   ├── AuthenticationService.java      ← register, authenticate, activate, resendActivation
│   ├── UserService.java                ← CRUD, profile, email/password changes
│   └── EmailService.java               ← async email via Thymeleaf
├── kafka/
│   ├── UserEventProducer.java          ← publishes UserCreated/UserUpdated/ProfileUpdated/UserDeleted
│   └── event/                          ← event record classes
├── mapper/
│   └── UserMapper.java                 ← MapStruct
├── dto/
│   ├── request/                        ← Java records + Jakarta Validation
│   └── response/                       ← Java records + @Builder
├── exception/
│   ├── error/                          ← custom exceptions
│   └── handler/                        ← @RestControllerAdvice
└── security/                           ← (see above)
```

---

## API Endpoints

Base path: `/api/v1`

| Method | Path | Auth | Description |
|--------|------|------|-------------|
| POST | `/auth/register` | Public | Register |
| POST | `/auth/authenticate` | Public | Login → JWT |
| GET | `/auth/activate-account` | Public | Activate account via token |
| POST | `/auth/resend-activation` | Public | Resend activation email |
| GET | `/user/me` | Header | Get user info |
| PUT | `/user/me` | Header | Update user |
| PATCH | `/user/me` | Header | Partial update |
| DELETE | `/user/me` | Header | Soft-delete account |
| POST | `/user/me/change-email` | Header | Request email change |
| POST | `/user/me/confirm-email` | Header | Confirm email change |
| POST | `/user/me/change-password` | Header | Request password change |
| POST | `/user/me/confirm-password` | Header | Confirm password change |

---

## Entities

### User (extends BaseEntity, implements UserDetails)
- `id` Integer, `firstName`, `lastName`, `email` (unique), `password`
- `accountLocked` boolean, `enabled` boolean
- `roles` ManyToMany → Role
- `getUsername()` returns `email`

### UserProfile (extends BaseEntity)
- `id` Integer, `userId` Integer
- `bio`, `education`, `location`, `avatarUrl`

### Token (extends BaseEntity)
- `id` Integer, `token` String, `type` TokenType, `status` TokenStatus
- `createdAt`, `expiresAt`, `validatedAt` Instant
- `user` ManyToOne → User

### Role (extends BaseEntity)
- `id` Integer, `name` String (USER, ADMIN)

---

## Kafka Events

UserEventProducer publishes to `user.events` topic:

| Event | Fields | Trigger |
|-------|--------|---------|
| UserCreatedEvent | userId, email, firstName, lastName, roles | register() |
| UserUpdatedEvent | userId, email, firstName, lastName, enabled | updateUser() |
| ProfileUpdatedEvent | userId, bio, education, location, avatarUrl | profile update |
| UserDeletedEvent | userId | deleteAccount() |

---

## Flyway Migrations

| Version | File | Content |
|---------|------|---------|
| V1 | `create_enums.sql` | `token_type`, `token_status` |
| V2 | `create_tables.sql` | `role`, `users`, `user_role`, `tokens` |
| V3 | `create_user_profiles.sql` | `user_profiles` |

---

## Test Plan

### Unit Tests (`src/test/.../unit/`)

| Class | What to test |
|-------|-------------|
| AuthenticationServiceTest | register (duplicate email, success), authenticate (bad credentials, success), activate (expired, invalid, already activated), resendActivation |
| UserServiceTest | getUserInfo, updateUser, patchUser, deleteAccount (wrong password, success), changeEmail, changePassword |
| JwtServiceTest | generateToken, extractUsername, isTokenValid (expired, wrong user) |
| UserMapperTest | toResponse, toEntity, updateFromRequest, patchFromRequest |

### Integration Tests (`src/test/.../integration/`)

| Class | What to test |
|-------|-------------|
| AuthenticationControllerIT | register → 201, register duplicate → 409, authenticate → 200, activate → 200, resend → 200 |
| UserControllerIT | GET /me → 200, PUT /me → 200, PATCH /me → 200, DELETE /me → 204, email change flow, password change flow |

Containers: PostgreSQL only (Testcontainers)

---

## TODO

- [ ] Refresh token + Logout
- [ ] Password reset via email
- [ ] Unit tests (AuthenticationService, UserService, JwtService, UserMapper)
- [ ] Integration tests (AuthenticationControllerIT, UserControllerIT)
