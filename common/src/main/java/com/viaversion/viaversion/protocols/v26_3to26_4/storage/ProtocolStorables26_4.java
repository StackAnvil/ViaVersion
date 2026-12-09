/*
 * This file is part of ViaVersion - https://github.com/ViaVersion/ViaVersion
 * Copyright (C) 2016-2026 ViaVersion and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package com.viaversion.viaversion.protocols.v26_3to26_4.storage;

import com.viaversion.viaversion.connection.ProtocolStorablesBase;
import it.unimi.dsi.fastutil.ints.Int2IntMap;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;

public final class ProtocolStorables26_4 extends ProtocolStorablesBase {

    // Head rotations are only sent separately before 26.4, the position sync packet now contains them.
    // Stores float bits because the shaded jar excludes fastutil's float collections.
    private final Int2IntMap headRotations = new Int2IntOpenHashMap();

    public void setHeadRotation(final int entityId, final float headRotation) {
        headRotations.put(entityId, Float.floatToRawIntBits(headRotation));
    }

    public float headRotation(final int entityId, final float fallback) {
        return headRotations.containsKey(entityId) ? Float.intBitsToFloat(headRotations.get(entityId)) : fallback;
    }

    public void removeHeadRotation(final int entityId) {
        headRotations.remove(entityId);
    }

    public void clearHeadRotations() {
        headRotations.clear();
    }
}
