package com.founder.debateservice.service.sync.reaction;

import java.util.Map;

public record ReactionState(Map<ReactionKey, StateEntry> entries, int skippedCount) {}
