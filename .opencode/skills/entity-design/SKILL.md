---
name: entity-design
description: Create new JPA entities or modify existing ones following project conventions
---

## When to use
When you need to create a new entity class or modify fields/relationships on an existing entity.

## Prerequisites
Before creating or modifying an entity, **always read existing entity classes** in the target service:
- user-service: `src/main/java/com/founder/userservice/entity/`
- debate-service: `src/main/java/com/founder/debateapp/entity/`

Never create an entity based solely on assumptions.

## Service-Specific Rules

### user-service entities
- Package: `com.founder.userservice.entity.*`
- `User` entity implements `UserDetails` — `getUsername()` returns `email`
- `UserProfile`, `Token`, `Role` are standard entities
- User has `@ManyToMany` with Role

### debate-service entities
- Package: `com.founder.debateservice.entity.*`
- **NO User entity** — debate-service uses `Integer userId` columns only
- All user references are plain `Integer` (creatorId, userId, voterId) — **NEVER FK to a users table**
- Debate, DebateParticipant, Vote, Tag, DebateOutcome

## Base Requirements
- Extend `BaseEntity` (provides `createdAt`, `updatedAt`, `deleted`)
- ID type: `Integer` with `@GeneratedValue(strategy = GenerationType.IDENTITY)`
- Column naming: `@Column(name = "entity_id")` for ID field
- Table naming: `@Table(name = "plural_name")`

## Lombok Annotations (always all 6)
```java
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "table_name")
```

## Timestamps
- Use `Instant` (from `BaseEntity`) — do not add your own `createdAt`/`updatedAt`
- Exception: `Token` entity uses `Instant` directly (own timestamps)

## Relationships
- `@ManyToMany`: Use `EAGER` fetch on the owning side, `LAZY` on inverse
- `@OneToMany`: Always `cascade = CascadeType.ALL, orphanRemoval = true`
- `@ManyToOne`: Always `fetch = FetchType.LAZY`, `@JoinColumn(nullable = false)`

## Template
```java
package com.founder.<service>.entity.<feature>;

import com.founder.<service>.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "table_name")
public class EntityName extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "entity_id")
    private Integer id;

    @Column(unique = true)
    private String name;
}
```
