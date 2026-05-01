package com.founder.debateapp.entity.user;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum TokenStatus {
    PENDING,
    USED,
    EXPIRED,
    REVOKED
}
