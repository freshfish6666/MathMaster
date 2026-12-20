package com.freshfish.mathmaster.entity;

import javax.annotation.Nullable;

/** Each native pathfinding context owns its support reference; the global block-type cache stays untouched. */
public interface FivePathContext {
    @Nullable FiveEntity mathmaster$fiveSupport();
}
