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

import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.Holder;
import com.viaversion.viaversion.api.minecraft.SoundEvent;
import com.viaversion.viaversion.api.minecraft.data.StructuredDataContainer;
import com.viaversion.viaversion.api.minecraft.data.StructuredDataKey;
import com.viaversion.viaversion.api.minecraft.item.Item;
import com.viaversion.viaversion.api.minecraft.item.data.Equippable;
import com.viaversion.viaversion.api.minecraft.item.data.consumable.Consumable1_21_2;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ClientboundPacket26_3;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ServerboundPacket26_3;
import com.viaversion.viaversion.protocols.v26_3to26_4.Protocol26_3To26_4;
import com.viaversion.viaversion.rewriter.StructuredItemRewriter;

public final class BlockItemPacketRewriter26_4 extends StructuredItemRewriter<ClientboundPacket26_3, ServerboundPacket26_3, Protocol26_3To26_4> {

    public BlockItemPacketRewriter26_4(final Protocol26_3To26_4 protocol) {
        super(protocol);
    }

    @Override
    protected void handleItemDataComponentsToClient(final UserConnection connection, final Item item, final StructuredDataContainer container) {
        upgradeData(container);
        super.handleItemDataComponentsToClient(connection, item, container);
    }

    @Override
    protected void handleItemDataComponentsToServer(final UserConnection connection, final Item item, final StructuredDataContainer container) {
        downgradeData(container);
        super.handleItemDataComponentsToServer(connection, item, container);
    }

    public static void upgradeData(final StructuredDataContainer container) {
        // Sounds were always present before 26.4, so the values carry over unchanged
        container.replaceKey(StructuredDataKey.TOOLTIP_DISPLAY, StructuredDataKey.TOOLTIP_DISPLAY26_4);
        container.replaceKey(StructuredDataKey.CONSUMABLE26_3, StructuredDataKey.CONSUMABLE26_4);
        container.replaceKey(StructuredDataKey.EQUIPPABLE1_21_6, StructuredDataKey.EQUIPPABLE26_4);
    }

    private void downgradeData(final StructuredDataContainer container) {
        container.remove(StructuredDataKey.DISPENSE_BEHAVIOR);
        container.replaceKey(StructuredDataKey.TOOLTIP_DISPLAY26_4, StructuredDataKey.TOOLTIP_DISPLAY);

        // Ids are already 26.3 ids here, and 26.3 uses its intentionally empty sound event for silence
        container.replace(StructuredDataKey.CONSUMABLE26_4, StructuredDataKey.CONSUMABLE26_3, consumable -> consumable.sound() != null ? consumable
            : new Consumable1_21_2(consumable.consumeSeconds(), consumable.animationType(), emptySound(), consumable.hasConsumeParticles(), consumable.consumeEffects()));
        container.replace(StructuredDataKey.EQUIPPABLE26_4, StructuredDataKey.EQUIPPABLE1_21_6, equippable -> {
            if (equippable.soundEvent() != null && equippable.shearingSound() != null) {
                return equippable;
            }
            return new Equippable(equippable.equipmentSlot(), orEmptySound(equippable.soundEvent()), equippable.model(), equippable.cameraOverlay(),
                equippable.allowedEntities(), equippable.dispensable(), equippable.swappable(), equippable.damageOnHurt(), equippable.equipOnInteract(),
                equippable.canBeSheared(), orEmptySound(equippable.shearingSound()));
        });
    }

    private Holder<SoundEvent> orEmptySound(final Holder<SoundEvent> sound) {
        return sound != null ? sound : emptySound();
    }

    private Holder<SoundEvent> emptySound() {
        return Holder.of(protocol.getMappingData().getFullSoundMappings().id("intentionally_empty"));
    }
}
