/*
 * Decompiled with CFR 0.152.
 */
package io.combatturbo.agent.campaign;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;

public final class MarketSnapshots {
    private MarketSnapshots() {
    }

    public static Iterator<?> iterator(List<?> list) {
        if (list != null && list.getClass() == ArrayList.class && list.isEmpty()) {
            return Collections.emptyIterator();
        }
        return new ArrayList(list).iterator();
    }
}

