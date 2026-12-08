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
package com.viaversion.viaversion.protocols.v26_3to26_4.rewriter;

import com.viaversion.viaversion.api.protocol.Protocol;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.protocols.v1_19_3to1_19_4.rewriter.CommandRewriter1_19_4;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ClientboundPacket26_3;
import com.viaversion.viaversion.util.Key;

/**
 * Rewrites the 26.4 command tree format, where suggestion providers became a registry with data and some argument
 * types gained properties.
 */
public final class CommandRewriter26_4 extends CommandRewriter1_19_4<ClientboundPacket26_3> {

    private static final String[] SUGGESTION_TYPES = {"ask_server", "available_sounds", "summonable_entities", "post_effects"};
    private static final String[] STRING_TYPES = {"word", "quoted_string", "greedy_string"};
    // The generic set allows every parameter, so the client never rejects arguments the server accepts
    private static final int GENERIC_CONTEXT_KEY_SET = 1;

    public CommandRewriter26_4(final Protocol<ClientboundPacket26_3, ?, ?, ?> protocol) {
        super(protocol);

        parserHandlers.put("minecraft:time", wrapper -> {
            final int minimum = wrapper.read(Types.INT);
            wrapper.write(Types.BYTE, (byte) 1); // Only a minimum
            wrapper.write(Types.INT, minimum);
        });
        parserHandlers.put("minecraft:vec2", wrapper -> wrapper.write(Types.BOOLEAN, true)); // Center correct
        parserHandlers.put("minecraft:vec3", wrapper -> wrapper.write(Types.BOOLEAN, true)); // Center correct
        parserHandlers.put("minecraft:score_holder", wrapper -> {
            final byte flags = wrapper.read(Types.BYTE);
            wrapper.write(Types.BOOLEAN, (flags & 1) != 0); // Allows multiple
        });
        for (final String argument : new String[]{"loot_table", "loot_predicate", "loot_modifier", "slot_source", "context_float_provider", "context_int_provider"}) {
            parserHandlers.put(Key.namespaced(argument), wrapper -> wrapper.write(Types.VAR_INT, GENERIC_CONTEXT_KEY_SET));
        }
    }

    @Override
    public void handle1_19(final PacketWrapper wrapper) {
        final int size = wrapper.passthrough(Types.VAR_INT);
        for (int i = 0; i < size; i++) {
            final byte flags = wrapper.passthrough(Types.BYTE);
            wrapper.passthrough(Types.VAR_INT_ARRAY_PRIMITIVE); // Children indices
            if ((flags & 0x08) != 0) {
                wrapper.passthrough(Types.VAR_INT); // Redirect node index
            }

            final byte nodeType = (byte) (flags & 0x03);
            if (nodeType == 1 || nodeType == 2) { // Literal/argument node
                wrapper.passthrough(Types.STRING); // Name
            }
            if (nodeType != 2) {
                continue;
            }

            final int argumentTypeId = wrapper.read(Types.VAR_INT);
            final String argumentType = argumentType(argumentTypeId);
            if (argumentType == null) {
                // Older clients skipped unknown argument types, 26.4 clients fail to read them
                wrapper.write(Types.VAR_INT, mappedArgumentTypeId("greedy_string"));
                continue;
            }

            if (argumentType.equals("brigadier:string")) {
                final int mode = wrapper.read(Types.VAR_INT);
                wrapper.write(Types.VAR_INT, mappedArgumentTypeId(STRING_TYPES[mode >= 0 && mode < STRING_TYPES.length ? mode : 1]));
            } else {
                wrapper.write(Types.VAR_INT, mappedArgumentTypeId(handleArgumentType(argumentType)));
                handleArgument(wrapper, argumentType);
            }

            if ((flags & 0x10) != 0) {
                final String suggestionType = Key.stripMinecraftNamespace(wrapper.read(Types.STRING));
                wrapper.write(Types.VAR_INT, suggestionTypeId(suggestionType));
            }
        }

        wrapper.passthrough(Types.VAR_INT); // Root node index
    }

    private static int suggestionTypeId(final String suggestionType) {
        for (int i = 0; i < SUGGESTION_TYPES.length; i++) {
            if (SUGGESTION_TYPES[i].equals(suggestionType)) {
                return i;
            }
        }
        return 0; // Ask the server
    }
}
