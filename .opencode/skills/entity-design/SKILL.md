---
name: entity-design
description: Create new JPA entities or modify existing ones following project conventions
---

## When to use
When you need to create a new entity class or modify fields/relationships on an existing entity.

## Prerequisites
Before creating or modifying an entity, **always read the schema design first**:

1. `docs/debate-core-schema.md` — PostgreSQL table definitions, ENUM types, column constraints, and entity relationships.
2. If the entity has a MongoDB counterpart, also check the MongoDB document structure in the same file (Section 2) and follow `.opencode/skills/document-design/SKILL.md` for the Document class.

Never create an entity based solely on assumptions — the schema doc is the source of truth.

## Rules

### Base Requirements
- Extend `BaseEntity` (provides `createdAt`, `updatedAt`, `deleted`)
- ID type: `Integer` with `@GeneratedValue(strategy = GenerationType.IDENTITY)`
- Column naming: `@Column(name = "entity_id")` for ID field
- Table naming: `@Table(name = "plural_name")`

### Lombok Annotations (always all 6)
```java
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "table_name")
```

### Timestamps
- Use `Instant` (from `BaseEntity`) — do not add your own `createdAt`/`updatedAt`
- Exception: `Token` entity uses `LocalDateTime` (legacy)

### Relationships
- `@ManyToMany`: Use `EAGER` fetch on the owning side, `LAZY` on inverse
- `@OneToMany`: Always `cascade = CascadeType.ALL, orphanRemoval = true`
- `@ManyToOne`: Always `fetch = FetchType.LAZY`, `@JoinColumn(nullable = false)`

### User Entity (implements UserDetails)
- `getUsername()` returns `email`
- `getAuthorities()` maps roles to `SimpleGrantedAuthority`
- Never expose password in any DTO or response

### Template
```java
package com.founder.debateapp.entity.<feature>;

import com.founder.debateapp.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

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

    @OneToMany(mappedBy = "entityName", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ChildEntity> children = new ArrayList<>();
}
```

