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
package com.viaversion.viaversion.common.protocol;

import com.viaversion.nbt.tag.StringTag;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.Holder;
import com.viaversion.viaversion.api.minecraft.data.StructuredDataKey;
import com.viaversion.viaversion.api.minecraft.item.StructuredItem;
import com.viaversion.viaversion.api.minecraft.item.data.Equippable;
import com.viaversion.viaversion.api.protocol.packet.Direction;
import com.viaversion.viaversion.api.protocol.packet.PacketType;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.common.PlatformTestBase;
import com.viaversion.viaversion.connection.UserConnectionImpl;
import com.viaversion.viaversion.protocol.ProtocolPipelineImpl;
import com.viaversion.viaversion.protocol.packet.PacketWrapperImpl;
import com.viaversion.viaversion.protocols.base.ClientboundLoginPackets;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ClientboundPackets26_3;
import com.viaversion.viaversion.protocols.v26_3to26_4.Protocol26_3To26_4;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.UUID;
import java.util.function.Consumer;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class Protocol26_3To26_4Test extends PlatformTestBase {

    private Protocol26_3To26_4 protocol;
    private UserConnection user;

    @BeforeEach
    void createConnection() {
        protocol = Via.getManager().getProtocolManager().getProtocol(Protocol26_3To26_4.class);
        user = new UserConnectionImpl(null);
        user.getProtocolInfo().setProtocolVersion(ProtocolVersion.v26_4);
        user.getProtocolInfo().setServerProtocolVersion(ProtocolVersion.v26_3);
        new ProtocolPipelineImpl(user).add(protocol);
    }

    @Test
    void positionSyncCarriesLastHeadRotation() throws Exception {
        clientbound(State.PLAY, ClientboundPackets26_3.ROTATE_HEAD, buf -> {
            Types.VAR_INT.writePrimitive(buf, 5);
            buf.writeByte(64); // 90 degrees
        });

        final ByteBuf output = clientbound(State.PLAY, ClientboundPackets26_3.ENTITY_POSITION_SYNC, buf -> {
            Types.VAR_INT.writePrimitive(buf, 5);
            Types.VAR_INT.writePrimitive(buf, 1); // Stepped path
            Types.VAR_INT.writePrimitive(buf, 1); // One step
            buf.writeDouble(1).writeDouble(2).writeDouble(3);
            Types.VAR_INT.writePrimitive(buf, 3); // Tick offset
            buf.writeFloat(45).writeFloat(10); // Y and x rot
            buf.writeBoolean(true); // On ground
        });

        Assertions.assertEquals(5, Types.VAR_INT.readPrimitive(output));
        Assertions.assertEquals(1, Types.VAR_INT.readPrimitive(output));
        Assertions.assertEquals(1, Types.VAR_INT.readPrimitive(output));
        output.skipBytes(Double.BYTES * 3);
        Assertions.assertEquals(3, Types.VAR_INT.readPrimitive(output));
        Assertions.assertFalse(output.readBoolean(), "start immediately");
        Assertions.assertEquals(45, output.readFloat());
        Assertions.assertEquals(10, output.readFloat());
        Assertions.assertEquals(90, output.readFloat(), "head rotation");
        Assertions.assertTrue(output.readBoolean(), "on ground");
        Assertions.assertFalse(output.isReadable());
    }

    @Test
    void loginFinishedAddsNoConnectionOptions() throws Exception {
        final UUID uuid = UUID.randomUUID();
        final ByteBuf output = clientbound(State.LOGIN, ClientboundLoginPackets.LOGIN_FINISHED, buf -> {
            Types.UUID.write(buf, uuid);
            Types.STRING.write(buf, "player");
            Types.VAR_INT.writePrimitive(buf, 0); // Properties
            Types.UUID.write(buf, uuid); // Session id
        });

        output.skipBytes(16);
        Assertions.assertEquals("player", Types.STRING.read(output));
        Assertions.assertEquals(0, Types.VAR_INT.readPrimitive(output));
        output.skipBytes(16);
        Assertions.assertEquals(0, output.readByte(), "connection options");
        Assertions.assertFalse(output.isReadable());
    }

    @Test
    void commandTreeUsesNewStringTypesAndSuggestionRegistry() throws Exception {
        final ByteBuf output = clientbound(State.PLAY, ClientboundPackets26_3.COMMANDS, buf -> {
            Types.VAR_INT.writePrimitive(buf, 2);
            buf.writeByte(0); // Root
            Types.VAR_INT_ARRAY_PRIMITIVE.write(buf, new int[]{1});
            buf.writeByte(2 | 0x10); // Argument with suggestions
            Types.VAR_INT_ARRAY_PRIMITIVE.write(buf, new int[0]);
            Types.STRING.write(buf, "entity");
            Types.VAR_INT.writePrimitive(buf, 5); // brigadier:string
            Types.VAR_INT.writePrimitive(buf, 2); // Greedy phrase
            Types.STRING.write(buf, "minecraft:summonable_entities");
            Types.VAR_INT.writePrimitive(buf, 0); // Root index
        });

        Assertions.assertEquals(2, Types.VAR_INT.readPrimitive(output));
        output.readByte();
        Types.VAR_INT_ARRAY_PRIMITIVE.read(output);
        output.readByte();
        Types.VAR_INT_ARRAY_PRIMITIVE.read(output);
        Assertions.assertEquals("entity", Types.STRING.read(output));
        Assertions.assertEquals(20, Types.VAR_INT.readPrimitive(output), "minecraft:greedy_string");
        Assertions.assertEquals(2, Types.VAR_INT.readPrimitive(output), "minecraft:summonable_entities");
        Assertions.assertEquals(0, Types.VAR_INT.readPrimitive(output));
        Assertions.assertFalse(output.isReadable());
    }

    @Test
    void currentDownParticleGetsOldRadius() throws Exception {
        final ByteBuf output = clientbound(State.PLAY, ClientboundPackets26_3.LEVEL_PARTICLES, buf -> {
            Types.VAR_INT.writePrimitive(buf, 83); // current_down
            buf.writeBoolean(false).writeBoolean(false);
            buf.writeDouble(0).writeDouble(0).writeDouble(0);
        });

        Assertions.assertEquals(83, Types.VAR_INT.readPrimitive(output));
        Assertions.assertEquals(0.6F, output.readFloat(), "radius");
        Assertions.assertEquals(2 + Double.BYTES * 3, output.readableBytes());
    }

    @Test
    void missingEquipSoundBecomesIntentionallyEmptyForServer() {
        final StructuredItem item = new StructuredItem(1, 1);
        item.dataContainer().setIdLookup(protocol, true);
        item.dataContainer().set(StructuredDataKey.EQUIPPABLE26_4, new Equippable(0, null, null, null, null, true, true, true, false, false, Holder.of(50)));

        protocol.getItemRewriter().handleItemToServer(user, item);

        final Equippable equippable = item.dataContainer().get(StructuredDataKey.EQUIPPABLE1_21_6);
        Assertions.assertNotNull(equippable);
        Assertions.assertEquals(1119, equippable.soundEvent().id(), "minecraft:intentionally_empty");
        Assertions.assertEquals(70, equippable.shearingSound().id(), "minecraft:item.armor.equip_generic");
    }

    @Test
    void advancementsKeepEachPosition() throws Exception {
        final ByteBuf output = clientbound(State.PLAY, ClientboundPackets26_3.UPDATE_ADVANCEMENTS, buf -> {
            buf.writeBoolean(true); // Reset
            Types.VAR_INT.writePrimitive(buf, 2);

            Types.STRING.write(buf, "minecraft:story/root");
            Types.OPTIONAL_STRING.write(buf, null);
            buf.writeBoolean(true); // Display
            Types.TRUSTED_TAG.write(buf, new StringTag("Title"));
            Types.TRUSTED_TAG.write(buf, new StringTag("Description"));
            Types.VAR_INT.writePrimitive(buf, 1); // Icon id
            Types.VAR_INT.writePrimitive(buf, 1); // Icon amount
            Types.VAR_INT.writePrimitive(buf, 0); // Added components
            Types.VAR_INT.writePrimitive(buf, 0); // Removed components
            Types.VAR_INT.writePrimitive(buf, 0); // Frame type
            buf.writeInt(0); // Flags
            Types.VAR_INT.writePrimitive(buf, 0); // Requirements
            buf.writeBoolean(false); // Telemetry
            buf.writeFloat(1.5F).writeFloat(2.5F);

            Types.STRING.write(buf, "minecraft:story/mine_stone");
            Types.OPTIONAL_STRING.write(buf, "minecraft:story/root");
            buf.writeBoolean(false); // No display
            Types.VAR_INT.writePrimitive(buf, 0); // Requirements
            buf.writeBoolean(false); // Telemetry
            buf.writeFloat(3F).writeFloat(4F);

            Types.VAR_INT.writePrimitive(buf, 0); // Removed
            Types.VAR_INT.writePrimitive(buf, 0); // Progress
            buf.writeBoolean(false); // Show advancements
        });

        Assertions.assertTrue(output.readBoolean());
        Assertions.assertEquals(2, Types.VAR_INT.readPrimitive(output));
        Assertions.assertEquals("minecraft:story/root", Types.STRING.read(output));
        Assertions.assertNull(Types.OPTIONAL_STRING.read(output));
        Assertions.assertTrue(output.readBoolean());
        Types.TRUSTED_TAG.read(output);
        Types.TRUSTED_TAG.read(output);
        Types.VAR_INT.readPrimitive(output); // Icon id
        Assertions.assertEquals(1, Types.VAR_INT.readPrimitive(output));
        Assertions.assertEquals(0, Types.VAR_INT.readPrimitive(output));
        Assertions.assertEquals(0, Types.VAR_INT.readPrimitive(output));
        Assertions.assertEquals(0, Types.VAR_INT.readPrimitive(output));
        Assertions.assertEquals(0, output.readInt());
        Assertions.assertEquals(0, Types.VAR_INT.readPrimitive(output));
        Assertions.assertFalse(output.readBoolean());
        Assertions.assertEquals(1.5F, output.readFloat(), "first x");
        Assertions.assertEquals(2.5F, output.readFloat(), "first y");

        Assertions.assertEquals("minecraft:story/mine_stone", Types.STRING.read(output));
        Assertions.assertEquals("minecraft:story/root", Types.OPTIONAL_STRING.read(output));
        Assertions.assertFalse(output.readBoolean());
        Assertions.assertEquals(0, Types.VAR_INT.readPrimitive(output));
        Assertions.assertFalse(output.readBoolean());
        Assertions.assertEquals(3F, output.readFloat(), "second x");
        Assertions.assertEquals(4F, output.readFloat(), "second y");
        Assertions.assertEquals(3, output.readableBytes(), "removed, progress and show flag");
    }

    private ByteBuf clientbound(final State state, final PacketType type, final Consumer<ByteBuf> writer) throws Exception {
        final ByteBuf input = Unpooled.buffer();
        writer.accept(input);
        final PacketWrapperImpl wrapper = new PacketWrapperImpl(type.getId(), input, user);
        protocol.transform(Direction.CLIENTBOUND, state, wrapper);

        final ByteBuf output = Unpooled.buffer();
        wrapper.writeToBuffer(output);
        Types.VAR_INT.readPrimitive(output); // Packet id
        return output;
    }
}
