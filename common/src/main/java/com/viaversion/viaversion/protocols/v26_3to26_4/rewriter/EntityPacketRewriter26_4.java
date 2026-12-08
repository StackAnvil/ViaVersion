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

import com.viaversion.viaversion.api.minecraft.Vector3d;
import com.viaversion.viaversion.api.minecraft.entities.EntityType;
import com.viaversion.viaversion.api.minecraft.entities.EntityTypes26_4;
import com.viaversion.viaversion.api.minecraft.entitydata.types.EntityDataTypes26_3;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ClientboundPacket26_3;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ClientboundPackets26_3;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ServerboundPackets26_3;
import com.viaversion.viaversion.protocols.v26_3to26_4.Protocol26_3To26_4;
import com.viaversion.viaversion.protocols.v26_3to26_4.packet.ClientboundPackets26_4;
import com.viaversion.viaversion.protocols.v26_3to26_4.storage.ProtocolStorables26_4;
import com.viaversion.viaversion.rewriter.EntityRewriter;

public final class EntityPacketRewriter26_4 extends EntityRewriter<ClientboundPacket26_3, Protocol26_3To26_4> {

    private static final int LINEAR_PATH = 0;
    private static final int CANCEL_USE_ITEM_ACTION = 7;
    private static final float DEGREES_PER_ANGLE_STEP = 360F / 256F;

    public EntityPacketRewriter26_4(final Protocol26_3To26_4 protocol) {
        super(protocol);
    }

    @Override
    public void registerPackets() {
        protocol.registerClientbound(ClientboundPackets26_3.MOVE_ENTITY_POS, this::handleSteppedMovement);
        protocol.registerClientbound(ClientboundPackets26_3.MOVE_ENTITY_POS_ROT, this::handleSteppedMovement);

        protocol.registerClientbound(ClientboundPackets26_3.ENTITY_POSITION_SYNC, wrapper -> {
            final int entityId = wrapper.passthrough(Types.VAR_INT);
            final int pathType = wrapper.passthrough(Types.VAR_INT);
            if (pathType == LINEAR_PATH) {
                wrapper.passthrough(Types.DOUBLE); // X
                wrapper.passthrough(Types.DOUBLE); // Y
                wrapper.passthrough(Types.DOUBLE); // Z
            } else {
                final int steps = wrapper.passthrough(Types.VAR_INT);
                for (int i = 0; i < steps; i++) {
                    wrapper.passthrough(Types.DOUBLE); // X
                    wrapper.passthrough(Types.DOUBLE); // Y
                    wrapper.passthrough(Types.DOUBLE); // Z
                    wrapper.passthrough(Types.VAR_INT); // Tick offset
                }
                wrapper.write(Types.BOOLEAN, false); // Start immediately
            }

            final float yRot = wrapper.passthrough(Types.FLOAT);
            wrapper.passthrough(Types.FLOAT); // X rot

            // 26.3 clients kept the head rotation from the last head rotation packet
            final ProtocolStorables26_4 storables = wrapper.user().storables(protocol);
            wrapper.write(Types.FLOAT, storables.headRotation(entityId, yRot));
        });

        protocol.appendClientbound(ClientboundPackets26_3.ADD_ENTITY, wrapper -> {
            final int entityId = wrapper.get(Types.VAR_INT, 0);
            final byte headRotation = wrapper.get(Types.BYTE, 2);
            storables(wrapper).setHeadRotation(entityId, headRotation * DEGREES_PER_ANGLE_STEP);
        });

        protocol.registerClientbound(ClientboundPackets26_3.ROTATE_HEAD, wrapper -> {
            final int entityId = wrapper.passthrough(Types.VAR_INT);
            final byte headRotation = wrapper.passthrough(Types.BYTE);
            storables(wrapper).setHeadRotation(entityId, headRotation * DEGREES_PER_ANGLE_STEP);
        });

        protocol.appendClientbound(ClientboundPackets26_3.REMOVE_ENTITIES, wrapper -> {
            final ProtocolStorables26_4 storables = wrapper.user().storables(protocol);
            for (final int entityId : wrapper.get(Types.VAR_INT_ARRAY_PRIMITIVE, 0)) {
                storables.removeHeadRotation(entityId);
            }
        });

        protocol.appendClientbound(ClientboundPackets26_3.LOGIN, wrapper -> {
            wrapper.resetReader();
            wrapper.passthrough(Types.INT); // Entity ID
            wrapper.passthrough(Types.BOOLEAN); // Hardcore
            wrapper.passthrough(Types.STRING_ARRAY); // World List
            wrapper.passthrough(Types.VAR_INT); // Max players
            wrapper.passthrough(Types.VAR_INT); // View distance
            wrapper.passthrough(Types.VAR_INT); // Simulation distance
            wrapper.passthrough(Types.BOOLEAN); // Reduced debug info
            wrapper.passthrough(Types.BOOLEAN); // Show death screen
            wrapper.passthrough(Types.BOOLEAN); // Limited crafting
            handleSpawnInfo(wrapper);
        });
        protocol.appendClientbound(ClientboundPackets26_3.RESPAWN, wrapper -> {
            wrapper.resetReader();
            handleSpawnInfo(wrapper);
        });

        protocol.registerServerbound(ServerboundPackets26_3.PLAYER_ACTION, wrapper -> {
            final int action = wrapper.read(Types.VAR_INT);
            if (action == CANCEL_USE_ITEM_ACTION) {
                // 26.3 servers can only release the used item, which would also fire bows and tridents
                wrapper.cancel();
                return;
            }
            wrapper.write(Types.VAR_INT, action > CANCEL_USE_ITEM_ACTION ? action - 1 : action);
        });
    }

    private void handleSteppedMovement(final PacketWrapper wrapper) {
        wrapper.passthrough(Types.VAR_INT); // Entity ID
        final int properties = wrapper.passthrough(Types.VAR_INT);
        if (properties >> 1 > 0) { // Step count
            wrapper.write(Types.BOOLEAN, false); // Start immediately
        }
    }

    private void handleSpawnInfo(final PacketWrapper wrapper) {
        wrapper.passthrough(Types.VAR_INT); // Dimension type
        wrapper.passthrough(Types.STRING); // Dimension
        wrapper.read(Types.LONG); // Hashed seed, removed
        wrapper.passthrough(Types.VAR_INT); // Game type
        wrapper.passthrough(Types.OPTIONAL_VAR_INT); // Previous game type
        wrapper.read(Types.BOOLEAN); // Debug world, removed

        storables(wrapper).clearHeadRotations();
    }

    private ProtocolStorables26_4 storables(final PacketWrapper wrapper) {
        return wrapper.user().storables(protocol);
    }

    /**
     * Sends the explosion knockback that was part of the explosion packet before 26.4.
     *
     * @param wrapper   explosion packet wrapper
     * @param knockback knockback to add to the player's motion
     */
    public void sendExplosionKnockback(final PacketWrapper wrapper, final Vector3d knockback) {
        final PacketWrapper motion = wrapper.create(ClientboundPackets26_4.ADD_ENTITY_MOTION);
        motion.write(Types.VAR_INT, tracker(wrapper.user()).clientEntityId());
        motion.write(Types.MOVEMENT_VECTOR, knockback);
        motion.scheduleSend(Protocol26_3To26_4.class);
    }

    @Override
    protected void registerRewrites() {
        final EntityDataTypes26_3 entityDataTypes = protocol.mappedTypes().entityDataTypes();
        dataTypeMapper().register();
        registerEntityDataTypeHandler(
            entityDataTypes.itemType,
            entityDataTypes.blockStateType,
            entityDataTypes.optionalBlockStateType,
            entityDataTypes.particleType,
            entityDataTypes.particlesType,
            entityDataTypes.componentType,
            entityDataTypes.optionalComponentType
        );

        filter().type(EntityTypes26_4.ZOMBIE).addIndex(19); // Frostbite conversion
    }

    @Override
    public EntityType typeFromId(final int type) {
        return EntityTypes26_4.getTypeFromId(type);
    }
}
